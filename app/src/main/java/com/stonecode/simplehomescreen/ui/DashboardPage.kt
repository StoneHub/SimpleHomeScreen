package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppSortMode
import com.stonecode.simplehomescreen.domain.FlowBand
import com.stonecode.simplehomescreen.domain.buildDashboardFlowBands
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.MAX_DASHBOARD_PAGES
import com.stonecode.simplehomescreen.storage.WidgetSize
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile
import kotlin.math.roundToInt

private val SidePadding = 12.dp
private val TopPadding = 8.dp
private val BottomPadding = 12.dp
private val EditBarHeight = 52.dp
private val BandSpacing = 10.dp
private val WidgetGap = 10.dp
private val AppGap = 6.dp
internal val DashboardCellPadding = 4.dp
private val DashboardAppPadding = 2.dp

/** One dashboard app row: icon + one-line label + padding. */
private fun Density.dashboardRowHeight(iconSize: IconSize): Dp =
    iconSize.iconDp + AppCellVerticalChrome + AppLabelLineHeight.toDp() + DashboardAppPadding * 2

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
    onWidgetSize: (String, WidgetSize) -> Unit,
    onReorderItem: (String, Int) -> Unit,
    onMoveItemToPage: (String, Int) -> Unit,
    pageName: String,
    onRename: (String) -> Unit,
    pinnedAtBottom: Boolean,
    onTogglePinnedPosition: () -> Unit,
    onAutoSort: (AppSortMode) -> Unit,
    suggestionAction: (AppTile) -> DashboardMenuAction?,
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
    iconSize: IconSize = IconSize.MEDIUM,
    onIconSize: (IconSize) -> Unit = {},
) {
    var renaming by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val editing = state.dashboardDraft != null
    val allItems = state.dashboardDraft ?: state.dashboardItems
    val pageItems = remember(allItems, page) { allItems.filter { it.position.page == page } }
    val widgets = remember(pageItems) { pageItems.filterIsInstance<DashboardItem.Widget>() }
    val pinnedApps = remember(pageItems) { pageItems.filterIsInstance<DashboardItem.AppShortcut>() }
    val frequencyApps = if (!editing) state.frequencyApps else emptyList()

    var selectedId by remember(editing, page) { mutableStateOf<String?>(null) }
    val selectedItem = selectedId?.let { id -> pageItems.firstOrNull { it.id == id } }
    if (selectedId != null && selectedItem == null) selectedId = null

    val effectiveColumns = iconSize.columns(state.columns)
    val density = LocalDensity.current
    val appRowHeightDp = with(density) { dashboardRowHeight(iconSize).value }
    val bands = remember(widgets, pinnedApps, effectiveColumns, appRowHeightDp) {
        buildDashboardFlowBands(
            widgets = widgets,
            widgetSize = { it.widgetSize },
            apps = pinnedApps,
            columns = effectiveColumns,
            appRowHeightDp = appRowHeightDp,
        )
    }

    val haptics = LocalHapticFeedback.current
    var menuPosition by remember { mutableStateOf<Offset?>(null) }
    val itemCoordinates = remember { mutableMapOf<Any, LayoutCoordinates>() }
    var gridCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pinchToZoom(
                enabled = !editing,
                onZoomIn = { onIconSize(iconSize.zoomIn()) },
                onZoomOut = { onIconSize(iconSize.zoomOut()) },
            ),
    ) {
        val contentWidth = (maxWidth - SidePadding * 2).coerceAtLeast(1.dp)

        Column(Modifier.fillMaxSize()) {
            key(pinnedAtBottom) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(effectiveColumns),
                    reverseLayout = pinnedAtBottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onPlaced { gridCoordinates = it }
                        .then(
                            if (editing) {
                                Modifier
                            } else {
                                Modifier.pointerInput(Unit) {
                                    detectTapGestures(onLongPress = { point ->
                                        val grid = gridCoordinates
                                        val onItem = grid != null && grid.isAttached && itemCoordinates.values.any {
                                            it.isAttached && grid.localBoundingBoxOf(it).contains(point)
                                        }
                                        if (!onItem) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuPosition = point
                                        }
                                    })
                                }
                            },
                        ),
                    contentPadding = PaddingValues(
                        start = SidePadding,
                        end = SidePadding,
                        top = TopPadding,
                        bottom = BottomPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(AppGap),
                    verticalArrangement = Arrangement.spacedBy(BandSpacing),
                ) {
                    if (bands.isNotEmpty()) {
                        item(key = "pinned_section", span = { GridItemSpan(maxLineSpan) }) {
                            PinnedFlowSection(
                                bands = bands,
                                contentWidth = contentWidth,
                                state = state,
                                controller = controller,
                                editing = editing,
                                selectedId = selectedId,
                                onSelect = { id -> selectedId = if (selectedId == id) null else id },
                                onRemove = onRemove,
                                onWidgetSize = onWidgetSize,
                                onReorderItem = onReorderItem,
                                dockAction = dockAction,
                                hideAction = hideAction,
                                itemCoordinates = itemCoordinates,
                            )
                        }
                    }

                    if (bands.isNotEmpty() && frequencyApps.isNotEmpty()) {
                        item(key = "section_divider", span = { GridItemSpan(maxLineSpan) }) {
                            val onWallpaper = LocalContentColor.current
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                HorizontalDivider(
                                    color = onWallpaper.copy(alpha = 0.22f),
                                )
                                Text(
                                    text = stringResource(
                                        if (pinnedAtBottom) R.string.dashboard_pinned else R.string.dashboard_frequent_apps,
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        shadow = LocalWallpaperShadow.current,
                                    ),
                                    color = onWallpaper.copy(alpha = 0.82f),
                                    modifier = Modifier
                                        .padding(horizontal = DashboardAppPadding)
                                        .semantics { heading() },
                                )
                            }
                        }
                    }

                    items(frequencyApps, key = { "freq:${it.key}" }) { app ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .registerDashboardBounds("freq:${app.key}", itemCoordinates),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppCell(
                                app = app,
                                dashboardAction = suggestionAction(app),
                                dockAction = dockAction(app),
                                hideAction = hideAction(app),
                            )
                        }
                    }
                }
            }

            if (editing) {
                DashboardEditBar(
                    selectedItem = selectedItem,
                    page = page,
                    pageCount = pageCount,
                    pinnedAtBottom = pinnedAtBottom,
                    sortMenuExpanded = sortMenu,
                    onSortMenuChange = { sortMenu = it },
                    onPageSelected = onPageSelected,
                    onTogglePinnedPosition = onTogglePinnedPosition,
                    onRename = { renaming = true },
                    onAutoSort = onAutoSort,
                    onReorder = { id, delta -> onReorderItem(id, delta) },
                    onMoveToPage = { id, target ->
                        selectedId = null
                        onMoveItemToPage(id, target)
                    },
                    onRemoveSelected = { item ->
                        selectedId = null
                        onRemove(item)
                    },
                    onCancel = onCancel,
                    onDone = onDone,
                )
            }
        }

        if (!editing) {
            menuPosition?.let { point ->
                Box(Modifier.absoluteOffset { IntOffset(point.x.roundToInt(), point.y.roundToInt()) }) {
                    GlassDropdownMenu(expanded = true, onDismissRequest = { menuPosition = null }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_add_widget)) },
                            onClick = {
                                menuPosition = null
                                onAddWidget()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.dashboard_edit)) },
                            enabled = allItems.isNotEmpty(),
                            onClick = {
                                menuPosition = null
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (pinnedAtBottom) R.string.dashboard_pinned_at_top else R.string.dashboard_pinned_at_bottom,
                                    ),
                                )
                            },
                            onClick = {
                                menuPosition = null
                                onTogglePinnedPosition()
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
}

@Composable
private fun PinnedFlowSection(
    bands: List<FlowBand<DashboardItem.Widget, DashboardItem.AppShortcut>>,
    contentWidth: Dp,
    state: HomeState,
    controller: WidgetController,
    editing: Boolean,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onRemove: (DashboardItem) -> Unit,
    onWidgetSize: (String, WidgetSize) -> Unit,
    onReorderItem: (String, Int) -> Unit,
    dockAction: (AppTile) -> DashboardMenuAction?,
    hideAction: (AppTile) -> DashboardMenuAction?,
    itemCoordinates: MutableMap<Any, LayoutCoordinates>,
) {
    val halfWidth = ((contentWidth - WidgetGap) / 2).coerceAtLeast(1.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BandSpacing),
    ) {
        bands.forEachIndexed { bandIndex, band ->
            key("band:$bandIndex") {
                when (band) {
                    is FlowBand.FullWidget -> {
                        val height = band.heightDp.dp
                        DashboardWidgetCard(
                            item = band.widget,
                            controller = controller,
                            committedSize = DpSize(contentWidth, height),
                            editing = editing,
                            selected = selectedId == band.widget.id,
                            onSelect = { onSelect(band.widget.id) },
                            onRemove = { onRemove(band.widget) },
                            onWidgetSize = { onWidgetSize(band.widget.id, it) },
                            onReorder = { delta -> onReorderItem(band.widget.id, delta) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(height)
                                .registerDashboardBounds(band.widget.id, itemCoordinates),
                        )
                    }

                    is FlowBand.WidgetPair -> {
                        val height = band.heightDp.dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(height),
                            horizontalArrangement = Arrangement.spacedBy(WidgetGap),
                        ) {
                            DashboardWidgetCard(
                                item = band.left,
                                controller = controller,
                                committedSize = DpSize(halfWidth, height),
                                editing = editing,
                                selected = selectedId == band.left.id,
                                onSelect = { onSelect(band.left.id) },
                                onRemove = { onRemove(band.left) },
                                onWidgetSize = { onWidgetSize(band.left.id, it) },
                                onReorder = { delta -> onReorderItem(band.left.id, delta) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .registerDashboardBounds(band.left.id, itemCoordinates),
                            )
                            DashboardWidgetCard(
                                item = band.right,
                                controller = controller,
                                committedSize = DpSize(halfWidth, height),
                                editing = editing,
                                selected = selectedId == band.right.id,
                                onSelect = { onSelect(band.right.id) },
                                onRemove = { onRemove(band.right) },
                                onWidgetSize = { onWidgetSize(band.right.id, it) },
                                onReorder = { delta -> onReorderItem(band.right.id, delta) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .registerDashboardBounds(band.right.id, itemCoordinates),
                            )
                        }
                    }

                    is FlowBand.SmallWidgetWithApps -> {
                        val height = band.heightDp.dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(height),
                            horizontalArrangement = Arrangement.spacedBy(WidgetGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DashboardWidgetCard(
                                item = band.widget,
                                controller = controller,
                                committedSize = DpSize(halfWidth, height),
                                editing = editing,
                                selected = selectedId == band.widget.id,
                                onSelect = { onSelect(band.widget.id) },
                                onRemove = { onRemove(band.widget) },
                                onWidgetSize = { onWidgetSize(band.widget.id, it) },
                                onReorder = { delta -> onReorderItem(band.widget.id, delta) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .registerDashboardBounds(band.widget.id, itemCoordinates),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                val rows = band.sideApps.chunked(band.sideColumns)
                                for (rowApps in rows) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AppGap),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        for (slot in 0 until band.sideColumns) {
                                            val app = rowApps.getOrNull(slot)
                                            Box(
                                                modifier = Modifier.weight(1f),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (app != null) {
                                                    key(app.id) {
                                                        DashboardAppTile(
                                                            item = app,
                                                            state = state,
                                                            editing = editing,
                                                            selected = selectedId == app.id,
                                                            onSelect = { onSelect(app.id) },
                                                            onRemove = onRemove,
                                                            dockAction = dockAction,
                                                            hideAction = hideAction,
                                                            modifier = Modifier.registerDashboardBounds(app.id, itemCoordinates),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is FlowBand.AppRow -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (slot in 0 until band.columns) {
                                val app = band.apps.getOrNull(slot)
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (app != null) {
                                        key(app.id) {
                                            DashboardAppTile(
                                                item = app,
                                                state = state,
                                                editing = editing,
                                                selected = selectedId == app.id,
                                                onSelect = { onSelect(app.id) },
                                                onRemove = onRemove,
                                                dockAction = dockAction,
                                                hideAction = hideAction,
                                                modifier = Modifier.registerDashboardBounds(app.id, itemCoordinates),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardAppTile(
    item: DashboardItem.AppShortcut,
    state: HomeState,
    editing: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onRemove: (DashboardItem) -> Unit,
    dockAction: (AppTile) -> DashboardMenuAction?,
    hideAction: (AppTile) -> DashboardMenuAction?,
    modifier: Modifier = Modifier,
) {
    val tile = state.appsById[item.appId]
    val fallback = item.appId.componentName.substringBefore('/')
    val editBorder = if (editing) {
        val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        val width = if (selected) 2.dp else 1.dp
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .border(width, color, RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(editBorder),
        contentAlignment = Alignment.Center,
    ) {
        AppCell(
            app = tile,
            fallbackLabel = fallback,
            dashboardAction = DashboardMenuAction(R.string.dashboard_remove_app) { onRemove(item) },
            dockAction = tile?.let(dockAction),
            hideAction = tile?.let(hideAction),
            modifier = if (editing) Modifier.clearAndSetSemantics {} else Modifier,
            interactive = !editing,
        )
    }
}

@Composable
private fun DashboardWidgetCard(
    item: DashboardItem.Widget,
    controller: WidgetController,
    committedSize: DpSize,
    editing: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
    onWidgetSize: (WidgetSize) -> Unit,
    onReorder: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val info: AppWidgetProviderInfo? = controller.getAppWidgetInfo(item.appWidgetId)
    val shape = RoundedCornerShape(20.dp)
    val moveEarlierLabel = stringResource(R.string.move_earlier)
    val moveLaterLabel = stringResource(R.string.move_later)
    val smallDesc = stringResource(R.string.widget_size_small_desc)
    val mediumDesc = stringResource(R.string.widget_size_medium_desc)
    val largeDesc = stringResource(R.string.widget_size_large_desc)
    val widgetLabel = item.provider?.substringBefore('/') ?: stringResource(R.string.dashboard_widget)

    val borderModifier = if (editing) {
        val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        val width = if (selected) 2.dp else 1.dp
        Modifier
            .border(width, color, shape)
            .clickable(onClick = onSelect)
            .semantics {
                contentDescription = widgetLabel
                customActions = listOf(
                    CustomAccessibilityAction(moveEarlierLabel) { onReorder(-1); true },
                    CustomAccessibilityAction(moveLaterLabel) { onReorder(1); true },
                    CustomAccessibilityAction(smallDesc) { onWidgetSize(WidgetSize.SMALL); true },
                    CustomAccessibilityAction(mediumDesc) { onWidgetSize(WidgetSize.MEDIUM); true },
                    CustomAccessibilityAction(largeDesc) { onWidgetSize(WidgetSize.LARGE); true },
                )
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(borderModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (info != null) {
            WidgetTile(
                controller = controller,
                appWidgetId = item.appWidgetId,
                modifier = Modifier.fillMaxSize(),
                committedSize = committedSize,
                interactive = !editing,
            )
        } else {
            Text(
                text = widgetLabel,
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }

        if (editing) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(6.dp)
                    .zIndex(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    WidgetSizeChip(
                        label = stringResource(R.string.widget_size_small),
                        description = smallDesc,
                        active = item.widgetSize == WidgetSize.SMALL,
                        onClick = { onWidgetSize(WidgetSize.SMALL) },
                    )
                    WidgetSizeChip(
                        label = stringResource(R.string.widget_size_medium),
                        description = mediumDesc,
                        active = item.widgetSize == WidgetSize.MEDIUM,
                        onClick = { onWidgetSize(WidgetSize.MEDIUM) },
                    )
                    WidgetSizeChip(
                        label = stringResource(R.string.widget_size_large),
                        description = largeDesc,
                        active = item.widgetSize == WidgetSize.LARGE,
                        onClick = { onWidgetSize(WidgetSize.LARGE) },
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.remove_widget),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetSizeChip(
    label: String,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val container = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    val content = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = Modifier
            .size(28.dp)
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = content,
            )
        }
    }
}

@Composable
private fun DashboardEditBar(
    selectedItem: DashboardItem?,
    page: Int,
    pageCount: Int,
    pinnedAtBottom: Boolean,
    sortMenuExpanded: Boolean,
    onSortMenuChange: (Boolean) -> Unit,
    onPageSelected: (Int) -> Unit,
    onTogglePinnedPosition: () -> Unit,
    onRename: () -> Unit,
    onAutoSort: (AppSortMode) -> Unit,
    onReorder: (String, Int) -> Unit,
    onMoveToPage: (String, Int) -> Unit,
    onRemoveSelected: (DashboardItem) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(EditBarHeight)
            .padding(horizontal = SidePadding),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectedItem != null) {
            IconButton(onClick = { onReorder(selectedItem.id, -1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.move_earlier))
            }
            IconButton(onClick = { onReorder(selectedItem.id, 1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.move_later))
            }
            if (page > 0) {
                TextButton(onClick = { onMoveToPage(selectedItem.id, page - 1) }) {
                    Text("P$page")
                }
            }
            if (page + 1 < MAX_DASHBOARD_PAGES) {
                TextButton(onClick = { onMoveToPage(selectedItem.id, page + 1) }) {
                    Text("P${page + 2}")
                }
            }
            IconButton(onClick = { onRemoveSelected(selectedItem) }) {
                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete))
            }
        } else {
            if (pageCount > 1) {
                IconButton(onClick = { onPageSelected(page - 1) }, enabled = page > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.dashboard_previous_page))
                }
                IconButton(onClick = { onPageSelected(page + 1) }, enabled = page + 1 < pageCount) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.dashboard_next_page))
                }
            }
            IconButton(onClick = onTogglePinnedPosition) {
                Icon(
                    Icons.Rounded.SwapVert,
                    contentDescription = stringResource(
                        if (pinnedAtBottom) R.string.dashboard_pinned_at_top else R.string.dashboard_pinned_at_bottom,
                    ),
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.dashboard_rename_page))
            }
            Box {
                IconButton(onClick = { onSortMenuChange(true) }) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.dashboard_auto_sort))
                }
                GlassDropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { onSortMenuChange(false) }) {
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
                                onSortMenuChange(false)
                                onAutoSort(mode)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text(stringResource(android.R.string.cancel)) }
        TextButton(onClick = onDone) { Text(stringResource(R.string.dashboard_done)) }
    }
}

@Composable
private fun Modifier.registerDashboardBounds(key: Any, registry: MutableMap<Any, LayoutCoordinates>): Modifier {
    DisposableEffect(key) { onDispose { registry.remove(key) } }
    return onGloballyPositioned { registry[key] = it }
}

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
