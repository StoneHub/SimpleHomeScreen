package com.stonecode.simplehomescreen.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppId

@Immutable
data class AppTile(
    val key: String,
    val label: String,
    val icon: ImageBitmap,
    val packageName: String = "",
    val appId: AppId? = null,
    val launch: () -> Unit
)

@Composable
fun AppGrid(
    apps: List<AppTile>,
    columns: Int,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(apps, key = { it.key }) { tile ->
            AppCell(tile)
        }
    }
}

@Preview
@Composable
fun AppGridPreview() {
    val apps = listOf(
        AppTile("1", "App 1", ImageBitmap(1, 1), launch = {}),
        AppTile("2", "App 2", ImageBitmap(1, 1), launch = {}),
        AppTile("3", "App 3", ImageBitmap(1, 1), launch = {}),
        AppTile("4", "App 4", ImageBitmap(1, 1), launch = {}),
    )
    AppGrid(apps = apps, columns = 4)
}

internal data class DashboardMenuAction(val label: Int, val invoke: () -> Unit)

@Composable
internal fun AppCell(
    app: AppTile?,
    dashboardAction: DashboardMenuAction? = null,
    dockAction: DashboardMenuAction? = null,
    hideAction: DashboardMenuAction? = null,
    fallbackLabel: String = "",
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val label = app?.label ?: fallbackLabel
    AppMenuAnchor(
        packageName = app?.packageName.orEmpty(),
        dashboardAction = dashboardAction,
        dockAction = dockAction,
        hideAction = hideAction,
        appId = app?.appId,
        onClick = app?.launch,
        enabled = interactive,
        modifier = modifier.widthIn(max = 104.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = AppCellPadding),
            verticalArrangement = Arrangement.spacedBy(AppCellPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val iconModifier = Modifier.size(LocalIconSize.current.iconDp)
            if (app != null) {
                Image(bitmap = app.icon, contentDescription = label, modifier = iconModifier)
            } else {
                Icon(Icons.Rounded.Category, contentDescription = null, modifier = iconModifier)
            }
            FittedLabel(label, MaterialTheme.typography.labelSmall.copy(shadow = LocalWallpaperShadow.current))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppMenuAnchor(
    packageName: String,
    dashboardAction: DashboardMenuAction?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    appId: AppId? = null,
    dockAction: DashboardMenuAction? = null,
    hideAction: DashboardMenuAction? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val moveToCategory = LocalMoveToCategory.current
    var showMenu by remember { mutableStateOf(false) }
    val canShowMenu = packageName.isNotEmpty() || dashboardAction != null || dockAction != null || hideAction != null

    Box(
        modifier = modifier.combinedClickable(
            enabled = enabled,
            onClick = onClick ?: { showMenu = canShowMenu },
            onLongClick = if (canShowMenu) ({ showMenu = true }) else null,
        )
    ) {
        content()
        GlassDropdownMenu(expanded = enabled && showMenu, onDismissRequest = { showMenu = false }) {
            if (dashboardAction != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(dashboardAction.label)) },
                    onClick = {
                        showMenu = false
                        dashboardAction.invoke()
                    },
                )
            }
            if (dockAction != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(dockAction.label)) },
                    onClick = {
                        showMenu = false
                        dockAction.invoke()
                    },
                )
            }
            if (hideAction != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(hideAction.label)) },
                    onClick = {
                        showMenu = false
                        hideAction.invoke()
                    },
                )
            }
            if (appId != null && moveToCategory != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_to_category)) },
                    onClick = {
                        showMenu = false
                        moveToCategory(appId)
                    },
                )
            }
            if (packageName.isNotEmpty()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.app_info)) },
                    onClick = {
                        showMenu = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.uninstall)) },
                    onClick = {
                        showMenu = false
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.fromParts("package", packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

@Preview
@Composable
internal fun AppCellPreview() {
    val app = AppTile(
        key = "preview",
        label = "Sample App",
        icon = ImageBitmap(54, 54),
        launch = {})
    AppCell(app = app)
}

/** One-line label that shrinks a little before it truncates, so narrow columns keep whole names. */
@Composable
private fun FittedLabel(text: String, style: TextStyle) {
    var scale by remember(text) { mutableFloatStateOf(1f) }
    Text(
        text = text,
        style = style.copy(fontSize = style.fontSize * scale),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && scale > MIN_LABEL_SCALE) {
                scale = (scale - 0.08f).coerceAtLeast(MIN_LABEL_SCALE)
            }
        },
    )
}

private const val MIN_LABEL_SCALE = 0.70f

private val AppCellPadding = 4.dp

/** Space an app cell adds above, between and below its icon and label. */
internal val AppCellVerticalChrome = AppCellPadding * 3

/** Line height of the one-line app label (Material labelSmall). */
internal val AppLabelLineHeight = 16.sp
