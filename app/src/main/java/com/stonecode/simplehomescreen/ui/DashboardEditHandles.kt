package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.DASHBOARD_ROWS
import com.stonecode.simplehomescreen.storage.DashboardEdit
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.storage.MAX_DASHBOARD_PAGES
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val PageDropEdge = 24.dp

internal data class DashboardDrop(val item: DashboardItem, val edit: DashboardEdit, val valid: Boolean)

internal data class WidgetResizeLimits(val columns: IntRange?, val rows: IntRange?)

internal fun WidgetResizeLimits?.allow(item: DashboardItem, edit: DashboardEdit): Boolean =
    when (edit) {
        is DashboardEdit.Move, is DashboardEdit.MoveToPage -> true
        is DashboardEdit.Resize -> this != null &&
            allowsSpan(edit.span.columns, item.span.columns, columns) &&
            allowsSpan(edit.span.rows, item.span.rows, rows)
    }

private fun allowsSpan(proposed: Int, current: Int, range: IntRange?): Boolean =
    proposed == current ||
        (range != null && proposed in minOf(current, range.first)..maxOf(current, range.last))

internal fun Density.widgetResizeLimits(
    info: AppWidgetProviderInfo,
    cell: DpSize,
    columns: Int,
): WidgetResizeLimits {
    // AppWidgetManager resolves provider dimensions to px. Compare both sizes in dp.
    val widthRange = if (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0) {
        resizeRange(info.minResizeWidth, info.minWidth, info.maxResizeWidth, cell.width, columns)
    } else null
    val heightRange = if (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0) {
        resizeRange(info.minResizeHeight, info.minHeight, info.maxResizeHeight, cell.height, DASHBOARD_ROWS)
    } else null
    return WidgetResizeLimits(widthRange, heightRange)
}

private fun Density.resizeRange(min: Int, initial: Int, max: Int, cell: Dp, cells: Int): IntRange {
    val padding = DashboardCellPadding * 2
    val minimum = (if (min > 0) min else initial).toDp()
    val minCells = ceil((minimum + padding) / cell).toInt().coerceIn(1, cells)
    val maxCells = if (max > 0 && max >= initial) {
        floor((max.toDp() + padding) / cell).toInt().coerceIn(minCells, cells)
    } else cells
    return minCells..maxCells
}

@Composable
internal fun BoxScope.DashboardEditGrid(columns: Int, drop: () -> DashboardDrop?) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val validColor = MaterialTheme.colorScheme.primary
    val rejectedColor = MaterialTheme.colorScheme.error
    Canvas(Modifier.matchParentSize()) {
        val cellWidth = size.width / columns
        val cellHeight = size.height / DASHBOARD_ROWS
        for (column in 0..columns) {
            val x = column * cellWidth
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        for (row in 0..DASHBOARD_ROWS) {
            val y = row * cellHeight
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        val target = drop() ?: return@Canvas
        val edit = target.edit
        if (edit is DashboardEdit.MoveToPage) {
            val forward = edit.page > target.item.position.page
            val edgeWidth = PageDropEdge.toPx()
            val x = if (forward != rtl) size.width - edgeWidth else 0f
            drawRect(
                color = (if (target.valid) validColor else rejectedColor).copy(alpha = 0.55f),
                topLeft = Offset(x, 0f),
                size = Size(edgeWidth, size.height),
            )
            return@Canvas
        }
        val position = (edit as? DashboardEdit.Move)?.position ?: target.item.position
        val span = (target.edit as? DashboardEdit.Resize)?.span ?: target.item.span
        // If a proposed rectangle is completely off-grid, mark the original tile instead.
        val visible = span.columns > 0 && span.rows > 0 &&
            position.column < columns && position.column + span.columns > 0 &&
            position.row < DASHBOARD_ROWS && position.row + span.rows > 0
        val drawnPosition = if (visible) position else target.item.position
        val drawnSpan = if (visible) span else target.item.span
        val physicalColumn = if (rtl) columns - drawnPosition.column - drawnSpan.columns else drawnPosition.column
        val origin = Offset(physicalColumn * cellWidth, drawnPosition.row * cellHeight)
        val footprint = Size(drawnSpan.columns * cellWidth, drawnSpan.rows * cellHeight)
        val color = if (target.valid) validColor else rejectedColor
        drawRect(color.copy(alpha = 0.23f), origin, footprint)
        drawRect(color, origin, footprint, style = Stroke(2.dp.toPx()))
    }
}

@Composable
internal fun BoxScope.DashboardEditHandles(
    item: DashboardItem,
    label: String,
    cell: DpSize,
    columns: Int,
    resizeLimits: WidgetResizeLimits?,
    onPreview: (DashboardEdit?) -> Unit,
    onDrop: (DashboardEdit) -> Unit,
) {
    fun move(column: Int, row: Int) = DashboardEdit.Move(
        item.position.copy(column = item.position.column + column, row = item.position.row + row),
    )
    fun resize(columns: Int, rows: Int) = DashboardEdit.Resize(
        GridSpan(item.span.columns + columns, item.span.rows + rows),
    )

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val start = stringResource(if (rtl) R.string.dashboard_move_right else R.string.dashboard_move_left)
    val end = stringResource(if (rtl) R.string.dashboard_move_left else R.string.dashboard_move_right)
    val up = stringResource(R.string.dashboard_move_up)
    val down = stringResource(R.string.dashboard_move_down)
    val wider = stringResource(R.string.dashboard_grow_width)
    val narrower = stringResource(R.string.dashboard_shrink_width)
    val taller = stringResource(R.string.dashboard_grow_height)
    val shorter = stringResource(R.string.dashboard_shrink_height)
    val horizontal = resizeLimits?.columns != null
    val vertical = resizeLimits?.rows != null
    val previousPage = DashboardEdit.MoveToPage(item.position.page - 1)
    val nextPage = DashboardEdit.MoveToPage(item.position.page + 1)
    val previousPageLabel = stringResource(R.string.dashboard_move_to_previous_page)
    val nextPageLabel = stringResource(R.string.dashboard_move_to_next_page)
    val canMoveBetweenPages = item is DashboardItem.AppShortcut
    val actions = buildList {
        fun addAction(label: String, edit: DashboardEdit) {
            add(CustomAccessibilityAction(label) {
                onDrop(edit)
                true
            })
        }
        addAction(start, move(-1, 0))
        addAction(end, move(1, 0))
        addAction(up, move(0, -1))
        addAction(down, move(0, 1))
        if (canMoveBetweenPages && previousPage.page >= 0) addAction(previousPageLabel, previousPage)
        if (canMoveBetweenPages && nextPage.page < MAX_DASHBOARD_PAGES) addAction(nextPageLabel, nextPage)
        if (horizontal) {
            addAction(wider, resize(1, 0))
            addAction(narrower, resize(-1, 0))
        }
        if (vertical) {
            addAction(taller, resize(0, 1))
            addAction(shorter, resize(0, -1))
        }
    }
    Box(
        Modifier.matchParentSize()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .dashboardDrag(
                item = item,
                cell = cell,
                editBy = ::move,
                onPreview = onPreview,
                onDrop = onDrop,
                pageColumns = columns.takeIf { canMoveBetweenPages },
            )
            .semantics {
                contentDescription = label
                customActions = actions
            },
    ) {
        Icon(
            Icons.Default.OpenWith,
            contentDescription = null,
            modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(18.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
        )
    }
    if (horizontal || vertical) {
        val icon = when {
            horizontal && vertical -> Icons.Default.OpenInFull
            horizontal -> Icons.Default.SwapHoriz
            else -> Icons.Default.SwapVert
        }
        Box(
            modifier = Modifier.align(Alignment.BottomEnd).size(32.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                .dashboardDrag(item, cell, { column, row ->
                    resize(if (horizontal) column else 0, if (vertical) row else 0)
                }, onPreview, onDrop),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Modifier.dashboardDrag(
    item: DashboardItem,
    cell: DpSize,
    editBy: (Int, Int) -> DashboardEdit,
    onPreview: (DashboardEdit?) -> Unit,
    onDrop: (DashboardEdit) -> Unit,
    pageColumns: Int? = null,
): Modifier {
    val density = LocalDensity.current
    val horizontalDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val cellWidth = with(density) { cell.width.toPx() }
    val cellHeight = with(density) { cell.height.toPx() }
    val currentEditBy by rememberUpdatedState(editBy)
    val currentPreview by rememberUpdatedState(onPreview)
    val currentDrop by rememberUpdatedState(onDrop)
    return pointerInput(item, cellWidth, cellHeight, horizontalDirection, pageColumns) {
        var distance = Offset.Zero
        var candidate: DashboardEdit? = null
        detectDragGestures(
            onDragStart = {
                distance = Offset.Zero
                candidate = null
            },
            onDragCancel = { currentPreview(null) },
            onDragEnd = {
                currentPreview(null)
                candidate?.let(currentDrop)
            },
        ) { change, delta ->
            change.consume()
            distance += delta
            val column = (distance.x * horizontalDirection / cellWidth).roundToInt()
            val row = (distance.y / cellHeight).roundToInt()
            val pageEdit = pageColumns?.let { columns ->
                val width = columns * cellWidth
                val physicalColumn = if (horizontalDirection == 1) item.position.column
                    else columns - item.position.column - item.span.columns
                val x = physicalColumn * cellWidth + DashboardCellPadding.toPx() + change.position.x
                val edge = PageDropEdge.toPx()
                val direction = when {
                    distance.x > edge && x >= width - edge -> horizontalDirection
                    distance.x < -edge && x <= edge -> -horizontalDirection
                    else -> 0
                }
                val target = item.position.page + direction
                if (direction != 0 && target in 0 until MAX_DASHBOARD_PAGES) {
                    DashboardEdit.MoveToPage(target)
                } else null
            }
            val next = pageEdit ?: currentEditBy(column, row)
            if (candidate != next) {
                candidate = next
                currentPreview(next)
            }
        }
    }
}
