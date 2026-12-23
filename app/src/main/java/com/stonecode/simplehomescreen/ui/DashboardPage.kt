package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.toAppId
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile

/** From this width on there is room for the app list beside the pins. */
private val SideBySideMinWidth = 600.dp
private const val PINS_SHARE = 0.62f

private val EdgePadding = 12.dp
private val VerticalPadding = 8.dp
private val WidgetShape = RoundedCornerShape(20.dp)

/**
 * A page of the dashboard: what the user pinned to it, and the self-organizing app list.
 *
 * On a narrow screen the list is at the bottom, where a thumb reaches it, or at the top when the
 * user moved the pins of this page to the bottom. On a wide screen it stands beside the pins.
 * While the dashboard is being edited the list is gone, since nothing in it can be edited.
 */
@Composable
internal fun DashboardPage(
    state: HomeState,
    page: Int,
    title: String?,
    columns: Int,
    iconSize: IconSize,
    onIconSize: (IconSize) -> Unit,
    /** Null outside edit mode. */
    editor: DashboardEditor?,
    widgets: WidgetController,
    appMenu: (AppTile) -> List<MenuAction>,
    pageMenu: () -> List<MenuAction>,
    onAllowUsageAccess: () -> Unit,
) {
    val pinsAtBottom = page in state.workspace.dashboardPinnedBottomPages

    @Composable
    fun PinsArea(width: Dp, modifier: Modifier) {
        Box(
            modifier = modifier
                .verticalScroll(rememberScrollState(), reverseScrolling = pinsAtBottom)
                .wrapContentWidth(Alignment.Start)
                .width(width)
                .padding(horizontal = EdgePadding, vertical = VerticalPadding),
            contentAlignment = if (pinsAtBottom) Alignment.BottomCenter else Alignment.TopCenter,
        ) {
            Pins(state, page, width - EdgePadding * 2, columns, iconSize, editor, widgets, appMenu)
        }
    }

    @Composable
    fun AppList(modifier: Modifier, named: Boolean = false) {
        HomeListPanel(
            list = state.homeList,
            loading = state.loading,
            needsUsageAccess = state.needsUsageAccess,
            appMenu = appMenu,
            onAllowUsageAccess = onAllowUsageAccess,
            named = named,
            modifier = modifier,
        )
    }

    EmptySpaceMenu(
        actions = pageMenu,
        enabled = editor == null,
        modifier = Modifier.fillMaxSize().pinchToZoom(
            enabled = editor == null,
            onZoomIn = { onIconSize(iconSize.zoomIn()) },
            onZoomOut = { onIconSize(iconSize.zoomOut()) },
        ),
    ) {
        Column {
            if (title != null) PageTitle(title)
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val pageWidth = maxWidth
                if (pageWidth < SideBySideMinWidth) {
                    val listPadding = Modifier.padding(horizontal = EdgePadding, vertical = VerticalPadding)
                    Column {
                        if (pinsAtBottom && editor == null) AppList(listPadding)
                        PinsArea(pageWidth, Modifier.weight(1f))
                        if (!pinsAtBottom && editor == null) AppList(listPadding)
                    }
                } else {
                    val named = maxHeight >= NamedListMinHeight + VerticalPadding * 2
                    val fold = LocalFoldMotion.current
                    val gliding by remember(fold) { derivedStateOf { fold != null && fold.swap > 0f } }
                    Box {
                        // On their way in from the right the pins pass over the list. So they have the
                        // whole page to move in, but at rest the list is on top and gets the touches.
                        PinsArea(pageWidth * PINS_SHARE, Modifier.zIndex(if (gliding) 1f else 0f).fillMaxSize())
                        if (editor == null) {
                            val listPadding = Modifier
                                .align(Alignment.TopEnd)
                                .width(pageWidth * (1 - PINS_SHARE))
                                .padding(top = VerticalPadding, end = EdgePadding, bottom = VerticalPadding)
                            val listScroll = rememberScrollState()
                            AppList(
                                modifier = when {
                                    named -> listPadding.heightIn(max = NamedListMaxHeight).fillMaxHeight()
                                    // Scrolling would cut off what is still outside the list.
                                    gliding -> listPadding
                                    else -> listPadding.verticalScroll(listScroll)
                                },
                                named = named,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pins(
    state: HomeState,
    page: Int,
    width: Dp,
    columns: Int,
    iconSize: IconSize,
    editor: DashboardEditor?,
    widgets: WidgetController,
    appMenu: (AppTile) -> List<MenuAction>,
) {
    val everything = state.dashboardDraft ?: state.workspace.dashboardItems
    val items = remember(everything, page) { everything.filter { it.position.page == page } }
    if (items.isEmpty()) {
        Text(
            text = stringResource(R.string.dashboard_empty),
            style = MaterialTheme.typography.bodyMedium.copy(shadow = LocalWallpaperShadow.current),
            textAlign = TextAlign.Center,
            modifier = Modifier.emerging().padding(horizontal = 32.dp, vertical = 48.dp),
        )
        return
    }
    DashboardFlow(
        items = items,
        width = width,
        columns = iconSize.columns(columns),
        iconSize = iconSize.iconDp,
        widget = { item, size -> PinnedWidget(item, size, widgets, editor) },
        app = { item ->
            val app = state.apps[item.appId.toAppId()]
            when {
                app != null -> PinnedApp(item, app, iconSize.iconDp, editor, appMenu)
                // Holds the place of an app that has not loaded yet.
                state.loading -> IconWithLabel("") { Spacer(Modifier.size(iconSize.iconDp)) }
                else -> PinnedApp(item, missingApp(item), iconSize.iconDp, editor, appMenu)
            }
        },
    )
}

/** Stands in for a pinned app that is not installed any more, so that the user can remove the pin. */
@Composable
private fun missingApp(item: DashboardItem.AppShortcut): AppTile {
    val packages = LocalContext.current.packageManager
    return remember(item.appId) {
        val appId = item.appId.toAppId()
        AppTile(appId, appId.packageName, packages.defaultActivityIcon.toBitmap().asImageBitmap(), launch = null)
    }
}

@Composable
private fun PinnedApp(
    item: DashboardItem.AppShortcut,
    app: AppTile,
    iconSize: Dp,
    editor: DashboardEditor?,
    appMenu: (AppTile) -> List<MenuAction>,
) {
    Box(Modifier.gliding(item.id).appCellSize()) {
        AppCell(app, appMenu, iconSize, if (editor == null) Modifier else Modifier.clearAndSetSemantics {})
        if (editor != null) EditCover(item, app.label, editor, AppCellShape, Modifier.matchParentSize())
    }
}

@Composable
private fun PinnedWidget(
    item: DashboardItem.Widget,
    size: DpSize,
    widgets: WidgetController,
    editor: DashboardEditor?,
) {
    Box(Modifier.gliding(item.id).size(size)) {
        WidgetTile(widgets, item.appWidgetId, item.provider, size, Modifier.clip(WidgetShape), interactive = editor == null)
        if (editor != null) {
            val name = widgets.nameOf(item.appWidgetId, item.provider)
            EditCover(item, name, editor, WidgetShape, Modifier.matchParentSize())
            WidgetEditControls(item, editor)
        }
    }
}
