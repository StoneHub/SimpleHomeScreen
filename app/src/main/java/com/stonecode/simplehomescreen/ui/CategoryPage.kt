package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.storage.CategoryWidget
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile
import kotlin.math.roundToInt

private val PagePadding = 16.dp
private val ItemSpacing = 16.dp

/**
 * One category's apps, with any widgets the user added to this category stacked
 * full-width above them. Long-press empty space to add or remove widgets.
 */
@Composable
internal fun CategoryPage(
    apps: List<AppTile>,
    widgets: List<CategoryWidget>,
    columns: Int,
    controller: WidgetController,
    dashboardAction: (AppTile) -> DashboardMenuAction?,
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
    onAddWidget: () -> Unit,
    onRemoveWidget: (CategoryWidget) -> Unit,
    iconSize: IconSize = IconSize.MEDIUM,
    onIconSize: (IconSize) -> Unit = {},
    /** Set when this page is a category the user created, which they can rename or delete. */
    customCategory: AppCategory? = null,
    onRenameCategory: (AppCategory) -> Unit = {},
    onDeleteCategory: (AppCategory) -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val packages = LocalContext.current.packageManager
    var menuPosition by remember { mutableStateOf<Offset?>(null) }
    // Items register their on-screen bounds so a long-press can tell empty space from content.
    val itemCoordinates = remember { mutableMapOf<Any, LayoutCoordinates>() }
    var gridCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pinchToZoom(
                onZoomIn = { onIconSize(iconSize.zoomIn()) },
                onZoomOut = { onIconSize(iconSize.zoomOut()) },
            ),
    ) {
        val widgetWidth = maxWidth - PagePadding * 2
        LazyVerticalGrid(
            columns = GridCells.Fixed(iconSize.columns(columns)),
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { gridCoordinates = it }
                .pointerInput(Unit) {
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
                },
            contentPadding = PaddingValues(PagePadding),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
            horizontalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            items(widgets, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { widget ->
                val height = widget.heightDp.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .clip(RoundedCornerShape(20.dp))
                        .registerBounds(widget.id, itemCoordinates),
                    contentAlignment = Alignment.Center,
                ) {
                    if (controller.getAppWidgetInfo(widget.appWidgetId) != null) {
                        WidgetTile(
                            controller,
                            widget.appWidgetId,
                            Modifier.fillMaxSize(),
                            committedSize = DpSize(widgetWidth, height),
                        )
                    } else {
                        Text(
                            text = widget.provider?.substringBefore('/') ?: stringResource(R.string.dashboard_widget),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            items(apps, key = { it.key }) { app ->
                Box(Modifier.registerBounds(app.key, itemCoordinates)) {
                    AppCell(
                        app,
                        dashboardAction = dashboardAction(app),
                        dockAction = dockAction(app),
                        hideAction = hideAction(app),
                    )
                }
            }
        }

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
                    widgets.forEach { widget ->
                        val label = controller.getAppWidgetInfo(widget.appWidgetId)?.loadLabel(packages)
                            ?: widget.provider?.substringBefore('/')
                            ?: stringResource(R.string.dashboard_widget)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.category_remove_widget, label)) },
                            onClick = {
                                menuPosition = null
                                onRemoveWidget(widget)
                            },
                        )
                    }
                    if (customCategory != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.category_rename)) },
                            onClick = {
                                menuPosition = null
                                onRenameCategory(customCategory)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.category_delete)) },
                            onClick = {
                                menuPosition = null
                                onDeleteCategory(customCategory)
                            },
                        )
                    }
                    IconSizeMenuItems(iconSize) {
                        menuPosition = null
                        onIconSize(it)
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.registerBounds(key: Any, registry: MutableMap<Any, LayoutCoordinates>): Modifier {
    DisposableEffect(key) { onDispose { registry.remove(key) } }
    return onGloballyPositioned { registry[key] = it }
}
