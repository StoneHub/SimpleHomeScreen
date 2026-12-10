package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glass(RoundedCornerShape(28.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.forEach { app ->
                DockItem(
                    app = app,
                    onRemove = { onRemove(app) },
                    modifier = Modifier.weight(1f),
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.size(DockIconSize),
            )
        }
    }
}

private val DockIconSize = 44.dp