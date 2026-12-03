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
internal const val DASHBOARD_ROWS = 4

internal sealed interface DashboardChange {
    data class Success(val items: List<DashboardItem>) : DashboardChange
    data class Rejected(val reason: PlacementFailure) : DashboardChange
}

/** The boundary between saved workspace items and the pure placement engine. */
internal class DashboardWorkspace(private val grid: GridSize) {
    private val engine = DashboardPlacementEngine(grid)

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
                if (position.page != DASHBOARD_PAGE ||
                    position.column !in 0..(grid.columns - span.columns) ||
                    position.row !in 0..(grid.rows - span.rows)
                ) return DashboardChange.Rejected(PlacementFailure.OUT_OF_BOUNDS)

                engine.move(layout, id, PlacementPosition(position.page, position.column, position.row))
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
                val replacement = result.layout.items.first { it.id == id }.toStored()
                DashboardChange.Success(items.toMutableList().apply { set(index, replacement) })
            }
            is PlacementResult.Rejected -> DashboardChange.Rejected(result.reason)
        }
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
            val position = engine.findFirstAvailable(layout, span, maxPages = 1)
            val result = position?.let { engine.place(layout, item.toPlacement(it, span)) }
            repaired[index] = if (result is PlacementResult.Success) {
                layout = result.layout
                layout.items.last().toStored()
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
        val position = engine.findFirstAvailable(layout, item.span, maxPages = 1)
            ?: return DashboardChange.Rejected(PlacementFailure.NO_SPACE)
        return when (val result = engine.place(layout, item.withPlacement(position))) {
            is PlacementResult.Success -> DashboardChange.Success(items + result.layout.items.last().toStored())
            is PlacementResult.Rejected -> DashboardChange.Rejected(result.reason)
        }
    }

    private data class Partition(val layout: DashboardLayout, val unplacedIndices: Set<Int>)

    private fun partition(items: List<DashboardItem>): Partition {
        var layout = DashboardLayout()
        val unplacedIndices = mutableSetOf<Int>()
        for ((index, item) in items.withIndex()) {
            val span = item.span
            val position = item.position
            val fits = !item.unplaced && position.page == DASHBOARD_PAGE &&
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
