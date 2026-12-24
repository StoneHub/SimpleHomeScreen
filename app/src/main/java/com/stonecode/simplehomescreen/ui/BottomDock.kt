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

private val DockIconSize = 46.dp
private val DockMaxWidth = 488.dp

/**
 * The user's must-have apps (Messages, Camera, Phone, …) in one row that stays on every page of
 * the home screen. Shows nothing until the user puts an app in it.
 */
@Composable
internal fun BottomDock(
    apps: List<AppTile>,
    appMenu: (AppTile) -> List<MenuAction>,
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
                .gliding("dock")
                .widthIn(max = DockMaxWidth)
                .height(64.dp)
                .glass(RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.forEach { app ->
                // An equal share of the row at most, so a full dock shrinks its icons to fit a
                // narrow screen instead of pushing the last one out of the row. With fill = false
                // a short dock still hugs its icons.
                AppButton(app, appMenu, Modifier.weight(1f, fill = false).clip(AppCellShape)) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.label,
                        // Square, and no larger than DockIconSize; smaller when the dock is squeezed.
                        modifier = Modifier
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .sizeIn(maxWidth = DockIconSize, maxHeight = DockIconSize)
                            .aspectRatio(1f),
                    )
                }
            }
        }
    }
}
