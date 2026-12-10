package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.MAX_DASHBOARD_ROWS
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import com.stonecode.simplehomescreen.storage.DashboardEdit
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile
import kotlin.math.ceil
import com.stonecode.simplehomescreen.domain.AppSortMode
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.layout.absoluteOffset

private val SidePadding = 12.dp
private val TopPadding = 12.dp
private val EditBarHeight = 48.dp
private val BottomPadding = 8.dp
private val MinRowHeight = 68.dp
internal val DashboardCellPadding = 4.dp
private val DashboardAppPadding = 2.dp
private const val MIN_FIT_ROWS = 4

private class PageCoordinates {
    var page: LayoutCoordinates? = null
    var grid: LayoutCoordinates? = null
}

/** One dashboard row: an app's icon and one-line label, with the cell's padding. */
private fun Density.dashboardRowHeight(iconSize: IconSize): Dp =
    iconSize.iconDp + AppCellVerticalChrome + AppLabelLineHeight.toDp() + DashboardAppPadding * 2

/** Cell size and how many rows of apps fit a dashboard page at its icon size. */
internal data class DashboardMetrics(val cell: DpSize, val fitRows: Int)

/** [height] is the page's height without the edit bar. */
internal fun Density.dashboardMetrics(width: Dp, height: Dp, columns: Int, iconSize: IconSize): DashboardMetrics {
    val gridHeight = height - TopPadding - BottomPadding
    val fitRows = floor(gridHeight / dashboardRowHeight(iconSize)).toInt()
        .coerceIn(MIN_FIT_ROWS, MAX_DASHBOARD_ROWS)
    return DashboardMetrics(
        cell = DpSize(
            width = ((width - SidePadding * 2) / columns).coerceAtLeast(1.dp),
            height = (gridHeight / fitRows).coerceAtLeast(MinRowHeight),
        ),
        fitRows = fitRows,
    )
}

internal fun widgetSpan(minWidth: Dp, minHeight: Dp, cell: DpSize, columns: Int, rows: Int) = GridSpan(
    columns = ceil((minWidth + DashboardCellPadding * 2) / cell.width).toInt().coerceIn(1, columns),
    rows = ceil((minHeight + DashboardCellPadding * 2) / cell.height).toInt().coerceIn(1, rows),
)

/** Rows a page draws: all that fit, plus any further down that saved items still use. */
private fun drawnRows(fitRows: Int, items: List<DashboardItem>): Int =
    maxOf(fitRows, items.maxOfOrNull { it.position.row + it.span.rows } ?: 0)
        .coerceAtMost(MAX_DASHBOARD_ROWS)

/** Suggestion slots split into grid rows, without trailing rows that are all gaps. */
private fun visibleSuggestionRows(slots: List<AppTile?>, columns: Int): List<List<AppTile?>> =
    slots.chunked(columns.coerceAtLeast(1)).dropLastWhile { row -> row.all { it == null } }

private fun DashboardEdit.fitsRows(item: DashboardItem, rows: Int): Boolean = when (this) {
    is DashboardEdit.Move -> position.row + item.span.rows <= rows
    is DashboardEdit.Resize -> item.position.row + span.rows <= rows
    is DashboardEdit.MoveToPage -> true
}

@Composable
internal fun DashboardPage(
    state: HomeState,
    page: Int,
    pageCount: Int,
    onPageSelected: (Int) -> Unit,
    controller: WidgetController,
    onRemove: (DashboardItem) -> Unit,
    onEdit: () -> Unit,
    onAddWidget: () -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    canStage: (String, DashboardEdit) -> Boolean,
    onStage: (String, DashboardEdit) -> Boolean,
    onRejected: () -> Unit,
    pageName: String,
    onRename: (String) -> Unit,
    onAutoSort: (AppSortMode) -> Unit,
    suggestionAction: (AppTile) -> DashboardMenuAction?,
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
    iconSize: IconSize = IconSize.MEDIUM,
    onIconSize: (IconSize) -> Unit = {},
    onFitRows: (Int) -> Unit = {},
) {
    var renaming by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val editing = state.dashboardDraft != null
    val allItems = state.dashboardDraft ?: state.dashboardItems
    val items = remember(allItems, page) { allItems.filter { it.position.page == page } }
    val suggestions = if (page == 0 && !editing) visibleSuggestionRows(state.suggestionSlots, state.columns) else emptyList()
    val density = LocalDensity.current
    val packages = LocalContext.current.packageManager
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentItems by rememberUpdatedState(items)
    var menuPosition by remember { mutableStateOf<Offset?>(null) }
    var showUnplaced by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val coords = remember { PageCoordinates() }
    BoxWithConstraints(Modifier.fillMaxSize().onPlaced { coords.page = it }) {
        // The edit bar takes the space the All Apps button leaves, so the grid doesn't move.
        val metrics = density.dashboardMetrics(
            maxWidth, if (editing) maxHeight - EditBarHeight else maxHeight, state.columns, iconSize,
        )
        val cell = metrics.cell
        val rows = drawnRows(if (suggestions.isEmpty()) metrics.fitRows else 0, items)
        val reportFitRows by rememberUpdatedState(onFitRows)
        LaunchedEffect(metrics.fitRows) { reportFitRows(metrics.fitRows) }
        // Long-press anywhere on the page that isn't an app or widget opens the menu,
        // including the margins, the gaps between rows and the space below the grid.
        val emptySpaceMenu = if (editing) Modifier else Modifier.pointerInput(cell, rtl, state.columns) {
            val cellWidth = cell.width.toPx()
            val cellHeight = cell.height.toPx()
            detectTapGestures(onLongPress = { point ->
                val page = coords.page
                val grid = coords.grid
                val local = if (page != null && grid != null && page.isAttached && grid.isAttached) {
                    grid.localPositionOf(page, point)
                } else null
                val occupied = local != null && local.x >= 0f && local.y >= 0f &&
                    local.x < grid!!.size.width && local.y < grid.size.height && run {
                        val physicalColumn = (local.x / cellWidth).toInt()
                        val column = if (rtl) state.columns - 1 - physicalColumn else physicalColumn
                        val row = (local.y / cellHeight).toInt()
                        currentItems.any {
                            column in it.position.column until it.position.column + it.span.columns &&
                                row in it.position.row until it.position.row + it.span.rows
                        }
                    }
                if (!occupied) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuPosition = point
                }
            })
        }
        var drop by remember(editing, cell, items) { mutableStateOf<DashboardDrop?>(null) }
        Column(Modifier.fillMaxSize().then(emptySpaceMenu).padding(horizontal = SidePadding)) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = TopPadding, bottom = BottomPadding),
            ) {
                Box(Modifier.fillMaxWidth().height(cell.height * rows).clipToBounds().onPlaced { coords.grid = it }) {
                    for (item in items) {
                        key(item.id) {
                            Box(
                                modifier = Modifier
                                    .offset(cell.width * item.position.column, cell.height * item.position.row)
                                    .size(cell.width * item.span.columns, cell.height * item.span.rows)
                                    .padding(if (item is DashboardItem.Widget) DashboardCellPadding else DashboardAppPadding)
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val info = (item as? DashboardItem.Widget)?.let {
                                    controller.getAppWidgetInfo(it.appWidgetId)
                                }
                                when (item) {
                                    is DashboardItem.AppShortcut -> DashboardApp(item, state, onRemove, editing, dockAction, hideAction)
                                    is DashboardItem.Widget -> DashboardWidget(
                                        item,
                                        controller,
                                        info,
                                        committedSize = if (editing) null else widgetCellSize(cell, item.span),
                                        editing = editing,
                                    )
                                }
                                if (editing) {
                                    val label = when (item) {
                                        is DashboardItem.AppShortcut ->
                                            state.appsById[item.appId]?.label ?: item.appId.componentName.substringBefore('/')
                                        is DashboardItem.Widget ->
                                            info?.loadLabel(packages) ?: stringResource(R.string.dashboard_widget)
                                    }
                                    val resizeLimits = if (info != null) {
                                        with(density) { widgetResizeLimits(info, cell, state.columns, rows) }
                                    } else null
                                    DashboardEditHandles(
                                        item = item,
                                        label = label,
                                        cell = cell,
                                        columns = state.columns,
                                        resizeLimits = resizeLimits,
                                        onPreview = { edit ->
                                            drop = edit?.let {
                                                val valid = it.fitsRows(item, rows) &&
                                                    resizeLimits.allow(item, it) && canStage(item.id, it)
                                                DashboardDrop(item, it, valid)
                                            }
                                        },
                                        onDrop = { edit ->
                                            if (!edit.fitsRows(item, rows) || !resizeLimits.allow(item, edit) ||
                                                !onStage(item.id, edit)
                                            ) {
                                                onRejected()
                                            }
                                        },
                                    )
                                    if (item is DashboardItem.Widget) {
                                        RemoveWidgetButton { onRemove(item) }
                                    }
                                }
                            }
                        }
                    }
                    if (editing) DashboardEditGrid(state.columns, rows) { drop }
                }
                if (suggestions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.dashboard_suggested_apps),
                        style = MaterialTheme.typography.titleSmall.copy(shadow = LocalWallpaperShadow.current),
                        modifier = Modifier.padding(start = DashboardAppPadding, top = 8.dp)
                            .semantics { heading() },
                    )
                    // Each app keeps its slot; an empty one stays empty until a new suggestion takes it.
                    for (row in suggestions) {
                        Row {
                            for (app in row) {
                                Box(
                                    Modifier.size(cell.width, cell.height).padding(DashboardAppPadding),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (app != null) {
                                        key(app.key) {
                                            AppCell(
                                                app,
                                                dashboardAction = suggestionAction(app),
                                                dockAction = dockAction(app),
                                                hideAction = hideAction(app),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!editing && state.unplacedDashboardItems.isNotEmpty()) {
                    TextButton(onClick = { showUnplaced = true }) {
                        Text(stringResource(R.string.dashboard_unplaced))
                    }
                }
            }
            if (editing) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(EditBarHeight),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pageCount > 1) {
                        IconButton(onClick = { onPageSelected(page - 1) }, enabled = page > 0) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.dashboard_previous_page))
                        }
                        IconButton(onClick = { onPageSelected(page + 1) }, enabled = page + 1 < pageCount) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.dashboard_next_page))
                        }
                    }
                    IconButton(onClick = { renaming = true }) {
                        Icon(Icons.Rounded.Edit, stringResource(R.string.dashboard_rename_page))
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.dashboard_auto_sort))
                        }
                        GlassDropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            Text(
                                text = stringResource(R.string.dashboard_auto_sort),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            AppSortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(mode.label)) },
                                    onClick = {
                                        sortMenu = false
                                        onAutoSort(mode)
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onCancel) { Text(stringResource(android.R.string.cancel)) }
                    TextButton(onClick = onDone) { Text(stringResource(R.string.dashboard_done)) }
                }
            }
        }
        if (!editing) {
            menuPosition?.let { point ->
                Box(Modifier.absoluteOffset { IntOffset(point.x.roundToInt(), point.y.roundToInt()) }) {
                    GlassDropdownMenu(expanded = true, onDismissRequest = { menuPosition = null }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.dashboard_edit)) },
                            enabled = allItems.isNotEmpty(),
                            onClick = {
                                menuPosition = null
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_add_widget)) },
                            onClick = {
                                menuPosition = null
                                onAddWidget()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.dashboard_rename_page)) },
                            onClick = {
                                menuPosition = null
                                renaming = true
                            },
                        )
                        IconSizeMenuItems(iconSize) {
                            menuPosition = null
                            onIconSize(it)
                        }
                    }
                }
            }
        }
    }

    if (renaming) {
        RenamePageDialog(
            current = pageName,
            onDismiss = { renaming = false },
            onSave = { name ->
                renaming = false
                onRename(name)
            },
        )
    }

    if (!editing && showUnplaced && state.unplacedDashboardItems.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showUnplaced = false },
            title = { Text(stringResource(R.string.dashboard_unplaced)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(state.unplacedDashboardItems) { item ->
                        when (item) {
                            is DashboardItem.AppShortcut -> DashboardApp(item, state, onRemove, dockAction = dockAction, hideAction = hideAction)
                            is DashboardItem.Widget -> Box(Modifier.fillMaxWidth().height(120.dp)) {
                                DashboardWidget(item, controller, controller.getAppWidgetInfo(item.appWidgetId))
                                RemoveWidgetButton { onRemove(item) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUnplaced = false }) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
}

@Composable
private fun DashboardApp(
    item: DashboardItem.AppShortcut,
    state: HomeState,
    onRemove: (DashboardItem) -> Unit,
    editing: Boolean = false,
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
) {
    val tile = state.appsById[item.appId]
    AppCell(
        app = tile,
        fallbackLabel = item.appId.componentName.substringBefore('/'),
        dashboardAction = DashboardMenuAction(R.string.dashboard_remove_app) { onRemove(item) },
        dockAction = tile?.let(dockAction),
        hideAction = tile?.let(hideAction),
        modifier = if (editing) Modifier.clearAndSetSemantics {} else Modifier,
        interactive = !editing,
    )
}

@Composable
private fun DashboardWidget(
    item: DashboardItem.Widget,
    controller: WidgetController,
    info: AppWidgetProviderInfo?,
    committedSize: DpSize? = null,
    editing: Boolean = false,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (info != null) {
            WidgetTile(controller, item.appWidgetId, Modifier.fillMaxSize(), committedSize, interactive = !editing)
        } else {
            Text(
                text = item.provider?.substringBefore('/') ?: stringResource(R.string.dashboard_widget),
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BoxScope.RemoveWidgetButton(onRemove: () -> Unit) {
    Box(
        modifier = Modifier.align(Alignment.TopEnd).size(32.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onRemove)
            .zIndex(1f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.Close,
            contentDescription = stringResource(R.string.remove_widget),
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun widgetCellSize(cell: DpSize, span: GridSpan) = DpSize(
    (cell.width * span.columns - DashboardCellPadding * 2).coerceAtLeast(1.dp),
    (cell.height * span.rows - DashboardCellPadding * 2).coerceAtLeast(1.dp),
)

internal val AppSortMode.label: Int
    get() = when (this) {
        AppSortMode.SMART -> R.string.sort_smart
        AppSortMode.MOST_USED -> R.string.sort_most_used
        AppSortMode.LAST_USED -> R.string.sort_last_used
        AppSortMode.ALPHABETICAL -> R.string.sort_alphabetical
        AppSortMode.ICON_COLOR -> R.string.sort_icon_color
    }

@Composable
private fun RenamePageDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_rename_page)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.dashboard_page_name)) },
                supportingText = { Text(stringResource(R.string.dashboard_page_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(text.text) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text.text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
