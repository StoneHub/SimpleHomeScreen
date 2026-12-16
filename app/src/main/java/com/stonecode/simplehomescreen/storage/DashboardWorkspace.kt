package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.DashboardItem as PlacementItem
import com.stonecode.simplehomescreen.domain.DashboardLayout
import com.stonecode.simplehomescreen.domain.DashboardPlacementEngine
import com.stonecode.simplehomescreen.domain.GridPosition as PlacementPosition
import com.stonecode.simplehomescreen.domain.GridSize
import com.stonecode.simplehomescreen.domain.GridSpan as PlacementSpan
import com.stonecode.simplehomescreen.domain.PlacementFailure
import com.stonecode.simplehomescreen.domain.PlacementResult

private const val DASHBOARD_PAGE = 0

/**
 * Saved positions may use up to this many rows. Each page shows as many rows as fit its screen
 * and icon size (at least what its items use), so a shorter screen scrolls instead of moving apps.
 */
internal const val MAX_DASHBOARD_ROWS = 12

/** Rows assumed to be visible before the dashboard has been measured. */
internal const val DEFAULT_DASHBOARD_ROWS = 6
internal const val MAX_DASHBOARD_PAGES = 20

internal fun dashboardPageCount(items: List<DashboardItem>): Int =
    (items.maxOfOrNull { it.position.page } ?: DASHBOARD_PAGE) + 1

internal sealed interface DashboardChange {
    data class Success(val items: List<DashboardItem>) : DashboardChange
    data class Rejected(val reason: PlacementFailure) : DashboardChange
}

/**
 * The boundary between saved workspace items and the pure placement engine.
 *
 * [fillRows] is how many rows are on screen: new items go there first, and only use the rows
 * below when the visible part of every page is full.
 */
internal class DashboardWorkspace(
    private val grid: GridSize,
    fillRows: Int = grid.rows,
) {
    private val engine = DashboardPlacementEngine(grid)
    private val fillRows = fillRows.coerceIn(1, grid.rows)
    private val visibleEngine = DashboardPlacementEngine(GridSize(grid.columns, this.fillRows))

    private fun findFirstAvailable(layout: DashboardLayout, span: PlacementSpan, maxPages: Int) =
        visibleEngine.findFirstAvailable(layout, span, maxPages)
            ?: engine.findFirstAvailable(layout, span, maxPages)

    fun pin(items: List<DashboardItem>, appId: AppId): DashboardChange {
        if (items.filterIsInstance<DashboardItem.AppShortcut>().any { it.appId == appId.toStoredAppId() }) {
            return DashboardChange.Rejected(PlacementFailure.DUPLICATE_ID)
        }
        val item = PlacementItem.AppShortcut(
            id = "app:${appId.userSerial}:${appId.componentName}",
            appId = appId,
            position = PlacementPosition(DASHBOARD_PAGE, 0, 0),
        )
        return add(items, item)
    }

    fun addWidget(
        items: List<DashboardItem>,
        id: Int,
        provider: String,
        span: GridSpan,
    ): DashboardChange = add(
        items,
        PlacementItem.Widget(
            id = "widget:$id",
            appWidgetId = id,
            providerComponentName = provider,
            position = PlacementPosition(DASHBOARD_PAGE, 0, 0),
            span = fitSpan(span),
        ),
    )

    fun remove(items: List<DashboardItem>, id: String): DashboardChange {
        // Removal also works for saved items that cannot be displayed in the grid.
        val layout = DashboardLayout(items.map { it.toPlacement() })
        return when (val result = engine.remove(layout, id)) {
            is PlacementResult.Success -> {
                val remaining = result.layout.items.mapTo(mutableSetOf()) { it.id }
                DashboardChange.Success(items.filter { it.id in remaining })
            }
            is PlacementResult.Rejected -> DashboardChange.Rejected(result.reason)
        }
    }

    fun edit(items: List<DashboardItem>, id: String, edit: DashboardEdit): DashboardChange {
        val (layout, unplacedIndices) = partition(items)
        val index = items.indices.firstOrNull { it !in unplacedIndices && items[it].id == id }
            ?: return DashboardChange.Rejected(PlacementFailure.ITEM_NOT_FOUND)
        val result = when (edit) {
            is DashboardEdit.Move -> {
                val position = edit.position
                val span = items[index].span
                if (position.page != items[index].position.page ||
                    position.column !in 0..(grid.columns - span.columns) ||
                    position.row !in 0..(grid.rows - span.rows)
                ) return DashboardChange.Rejected(PlacementFailure.OUT_OF_BOUNDS)

                engine.move(layout, id, PlacementPosition(position.page, position.column, position.row))
            }
            is DashboardEdit.MoveToPage -> {
                val item = layout.items.first { it.id == id }
                if (item !is PlacementItem.AppShortcut ||
                    edit.page !in 0 until MAX_DASHBOARD_PAGES ||
                    kotlin.math.abs(edit.page - item.position.page) != 1
                ) return DashboardChange.Rejected(PlacementFailure.OUT_OF_BOUNDS)

                moveToAdjacentPage(layout, item, edit.page)
            }
            is DashboardEdit.Resize -> {
                val span = edit.span
                if (items[index] !is DashboardItem.Widget) {
                    return DashboardChange.Rejected(PlacementFailure.RESIZE_NOT_SUPPORTED)
                }
                if (span.columns !in 1..grid.columns || span.rows !in 1..grid.rows) {
                    return DashboardChange.Rejected(PlacementFailure.OUT_OF_BOUNDS)
                }
                engine.resize(layout, id, PlacementSpan(span.columns, span.rows))
            }
        }
        return when (result) {
            is PlacementResult.Success -> {
                val original = items[index]
                val raw = result.layout.items.first { it.id == id }.toStored()
                val replacement = if (raw is DashboardItem.Widget && original is DashboardItem.Widget) {
                    raw.copy(widgetSize = original.widgetSize)
                } else raw
                DashboardChange.Success(items.toMutableList().apply { set(index, replacement) })
            }
            is PlacementResult.Rejected -> DashboardChange.Rejected(result.reason)
        }
    }

    private fun moveToAdjacentPage(
        layout: DashboardLayout,
        item: PlacementItem.AppShortcut,
        page: Int,
    ): PlacementResult {
        val entersFromStart = page > item.position.page
        val lastColumn = grid.columns - item.span.columns
        val columns = if (entersFromStart) 0..lastColumn else lastColumn downTo 0
        // Prefer the rows on screen, nearest to the row the app left from.
        val rows = (0..(grid.rows - item.span.rows)).sortedWith(
            compareBy<Int> { it + item.span.rows > fillRows }.thenBy { kotlin.math.abs(it - item.position.row) },
        )
        for (row in rows) {
            for (column in columns) {
                val result = engine.move(layout, item.id, PlacementPosition(page, column, row))
                if (result is PlacementResult.Success) return result
            }
        }
        return PlacementResult.Rejected(PlacementFailure.NO_SPACE)
    }

    fun displayItems(items: List<DashboardItem>): Pair<List<DashboardItem>, List<DashboardItem>> {
        val (_, unplacedIndices) = partition(items)
        return items.filterIndexed { index, _ -> index !in unplacedIndices } to
            unplacedIndices.map(items::get)
    }

    fun repair(items: List<DashboardItem>): List<DashboardItem> {
        val (originalLayout, unplacedIndices) = partition(items)
        if (unplacedIndices.isEmpty()) return items

        var layout = originalLayout
        val repaired = items.toMutableList()
        for (index in unplacedIndices) {
            val item = items[index]
            if (item.unplaced) continue
            val span = fitSpan(item.span)
            val position = findFirstAvailable(layout, span, maxPages = (layout.items.maxOfOrNull { it.position.page } ?: DASHBOARD_PAGE) + 1)
            val result = position?.let { engine.place(layout, item.toPlacement(it, span)) }
            repaired[index] = if (result is PlacementResult.Success) {
                layout = result.layout
                val raw = layout.items.last().toStored()
                if (raw is DashboardItem.Widget && item is DashboardItem.Widget) {
                    raw.copy(widgetSize = item.widgetSize)
                } else raw
            } else {
                // Older versions had no capacity limit. Keep anything that cannot fit, without
                // silently promoting it into a cell later when a user removes a different item.
                when (item) {
                    is DashboardItem.AppShortcut -> item.copy(unplaced = true)
                    is DashboardItem.Widget -> item.copy(unplaced = true)
                }
            }
        }
        return repaired
    }

    private fun add(items: List<DashboardItem>, item: PlacementItem): DashboardChange {
        if (items.any { it.id == item.id }) {
            return DashboardChange.Rejected(PlacementFailure.DUPLICATE_ID)
        }
        val layout = partition(items).layout
        val position = findFirstAvailable(layout, item.span, maxPages = (layout.items.maxOfOrNull { it.position.page } ?: DASHBOARD_PAGE) + 1)
            ?: return DashboardChange.Rejected(PlacementFailure.NO_SPACE)
        return when (val result = engine.place(layout, item.withPlacement(position))) {
            is PlacementResult.Success -> DashboardChange.Success(items + result.layout.items.last().toStored())
            is PlacementResult.Rejected -> DashboardChange.Rejected(result.reason)
        }
    }

    /**
     * Re-flows the 1x1 app shortcuts on [page] into the free cells in reading order, following
     * [order] (item ids). Widgets and larger items keep their cells; items not in [order] keep
     * their relative order after the ordered ones.
     */
    fun arrange(items: List<DashboardItem>, page: Int, order: List<String>): DashboardChange {
        val (layout, unplacedIndices) = partition(items)
        val movable = items.withIndex().filter { (index, item) ->
            index !in unplacedIndices && item.position.page == page &&
                item is DashboardItem.AppShortcut && item.span == GridSpan(1, 1)
        }
        if (movable.isEmpty()) return DashboardChange.Success(items)
        val rank = order.withIndex().associate { it.value to it.index }
        val sorted = movable.sortedWith(
            compareBy<IndexedValue<DashboardItem>> { rank[it.value.id] ?: Int.MAX_VALUE }
                .thenBy { it.value.position.row }
                .thenBy { it.value.position.column },
        )
        val movableIds = movable.mapTo(mutableSetOf()) { it.value.id }
        val fixed = layout.items.filter { it.position.page == page && it.id !in movableIds }
        val occupied = mutableSetOf<Pair<Int, Int>>()
        for (item in fixed) {
            for (row in item.position.row until item.position.row + item.span.rows) {
                for (column in item.position.column until item.position.column + item.span.columns) {
                    occupied += column to row
                }
            }
        }
        val freeCells = (0 until grid.rows).flatMap { row ->
            (0 until grid.columns).map { column -> column to row }
        }.filterNot { it in occupied }
        // Every movable app already occupied a free cell, so there is always room.
        if (freeCells.size < sorted.size) return DashboardChange.Rejected(PlacementFailure.NO_SPACE)
        val result = items.toMutableList()
        sorted.forEachIndexed { slot, (index, item) ->
            val (column, row) = freeCells[slot]
            result[index] = (item as DashboardItem.AppShortcut)
                .copy(position = GridPosition(page, column, row))
        }
        return DashboardChange.Success(result)
    }

    private data class Partition(val layout: DashboardLayout, val unplacedIndices: Set<Int>)

    private fun partition(items: List<DashboardItem>): Partition {
        var layout = DashboardLayout()
        val unplacedIndices = mutableSetOf<Int>()
        for ((index, item) in items.withIndex()) {
            val span = item.span
            val position = item.position
            val fits = !item.unplaced && position.page in 0 until MAX_DASHBOARD_PAGES &&
                span.columns in 1..grid.columns && span.rows in 1..grid.rows &&
                position.column in 0..(grid.columns - span.columns) &&
                position.row in 0..(grid.rows - span.rows)
            val result = if (fits) engine.place(layout, item.toPlacement()) else null
            if (result is PlacementResult.Success) {
                layout = result.layout
            } else {
                unplacedIndices += index
            }
        }
        return Partition(layout, unplacedIndices)
    }

    private fun fitSpan(span: GridSpan) =
        PlacementSpan(span.columns.coerceIn(1, grid.columns), span.rows.coerceIn(1, grid.rows))
}

internal fun AppId.toStoredAppId() = StoredAppId(componentName, userSerial)

/** Stable identity for a dock entry, distinct from dashboard shortcut ids. */
internal fun StoredAppId.toDockId(): String = "dock:$componentName@$userSerial"

internal fun AppId.toDockId(): String = toStoredAppId().toDockId()

internal fun DashboardItem.toPlacement(
    position: PlacementPosition = PlacementPosition(this.position.page, this.position.column, this.position.row),
    span: PlacementSpan = PlacementSpan(this.span.columns, this.span.rows),
): PlacementItem = when (this) {
    is DashboardItem.AppShortcut -> PlacementItem.AppShortcut(
        id, AppId(appId.componentName, appId.userSerial), position, span,
    )
    is DashboardItem.Widget -> PlacementItem.Widget(id, appWidgetId, provider, position, span)
}

internal fun PlacementItem.toStored(): DashboardItem {
    val position = GridPosition(position.page, position.column, position.row)
    val span = GridSpan(span.columns, span.rows)
    return when (this) {
        is PlacementItem.AppShortcut -> DashboardItem.AppShortcut(id, appId.toStoredAppId(), position, span)
        is PlacementItem.Widget -> DashboardItem.Widget(id, appWidgetId, providerComponentName, position, span)
        else -> error("Unexpected dashboard item: $id")
    }
}
