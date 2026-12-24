package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.storage.CategoryWidget
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile

private val PagePadding = 16.dp

/** The apps of one category, below the widgets the user added to it. */
@Composable
internal fun CategoryPage(
    title: String,
    apps: List<AppTile>,
    widgets: List<CategoryWidget>,
    columns: Int,
    iconSize: IconSize,
    onIconSize: (IconSize) -> Unit,
    controller: WidgetController,
    appMenu: (AppTile) -> List<MenuAction>,
    pageMenu: () -> List<MenuAction>,
) {
    EmptySpaceMenu(
        actions = pageMenu,
        modifier = Modifier.fillMaxSize().pinchToZoom(
            onZoomIn = { onIconSize(iconSize.zoomIn()) },
            onZoomOut = { onIconSize(iconSize.zoomOut()) },
        ),
    ) {
        Column {
            PageTitle(title)
            BoxWithConstraints {
                val widgetWidth = maxWidth - PagePadding * 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(iconSize.columns(columns)),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(PagePadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(widgets, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { widget ->
                        WidgetTile(
                            controller = controller,
                            appWidgetId = widget.appWidgetId,
                            provider = widget.provider,
                            size = DpSize(widgetWidth, widget.heightDp.dp),
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)),
                        )
                    }
                    items(apps, key = { it.key }) { app ->
                        Box(contentAlignment = Alignment.Center) {
                            AppCell(app, appMenu, iconSize.iconDp, Modifier.gliding(app.key))
                        }
                    }
                }
            }
        }
    }
}
