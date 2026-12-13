package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R

/**
 * The persistent bottom dock: a fixed row of the user's must-have apps (Messages, Camera, Phone,
 * …) that stays on every home page. It is distinct from the editable dashboard grid and from the
 * page navigation ([CategoryStrip] / [PageIndicator]). Rendered only when at least one app is
 * pinned, so an untouched launcher shows nothing here.
 */
@Composable
internal fun BottomDock(
    apps: List<AppTile>,
    onRemove: (AppTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (apps.isEmpty()) return
    // The dock hugs its icons and sits in the middle of the screen at any width. The outer box
    // takes the full width so the dock is centred wherever it is placed, not just when its
    // parent happens to centre it.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = DockMaxWidth)
                .height(64.dp)
                .glass(RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.forEach { app ->
                DockItem(
                    app = app,
                    onRemove = { onRemove(app) },
                    // An equal share of the row at most, so a full dock shrinks its icons to fit
                    // a narrow screen instead of pushing the last one out of the row. With
                    // fill = false a short dock still hugs its icons.
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
private fun DockItem(
    app: AppTile,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppMenuAnchor(
        packageName = app.packageName,
        dashboardAction = DashboardMenuAction(R.string.dock_remove) { onRemove() },
        appId = app.appId,
        onClick = app.launch,
        modifier = modifier.clip(RoundedCornerShape(18.dp)),
    ) {
        Box(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                // Square, and no larger than DockIconSize; smaller when the dock is squeezed.
                modifier = Modifier.sizeIn(maxWidth = DockIconSize, maxHeight = DockIconSize).aspectRatio(1f),
            )
        }
    }
}

private val DockIconSize = 46.dp
private val DockMaxWidth = 488.dp