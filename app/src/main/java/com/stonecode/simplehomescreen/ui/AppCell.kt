package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppId

/** An app as the home screen draws it. */
@Immutable
internal data class AppTile(
    val appId: AppId,
    val label: String,
    val icon: ImageBitmap,
    /** Null for a pinned app that is not installed any more. */
    val launch: (() -> Unit)?,
) {
    /** [appId] as text, because lazy layouts can only save simple keys. */
    val key: String get() = "${appId.componentName}@${appId.userSerial}"
}

internal val AppCellShape = RoundedCornerShape(18.dp)

/** Opens [app] on a tap, and its [menu] on a long-press or when there is nothing to open. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppButton(
    app: AppTile,
    menu: (AppTile) -> List<MenuAction>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.combinedClickable(
            onLongClickLabel = stringResource(R.string.app_options),
            onLongClick = { menuOpen = true },
            onClick = app.launch ?: { menuOpen = true },
        ),
        contentAlignment = Alignment.Center,
    ) {
        content()
        ActionMenu(expanded = menuOpen, actions = { menu(app) }, onDismiss = { menuOpen = false })
    }
}

/** An app as its icon with its name below. */
@Composable
internal fun AppCell(
    app: AppTile,
    menu: (AppTile) -> List<MenuAction>,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    AppButton(app, menu, modifier.appCellSize().clip(AppCellShape)) {
        IconWithLabel(app.label) {
            // No description: the label below already says it.
            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(iconSize))
        }
    }
}

internal fun Modifier.appCellSize(): Modifier = widthIn(max = 104.dp).fillMaxWidth()

@Composable
internal fun IconWithLabel(label: String, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = AppCellPadding),
        verticalArrangement = Arrangement.spacedBy(AppCellPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        FittedLabel(label, MaterialTheme.typography.labelSmall.copy(shadow = LocalWallpaperShadow.current))
    }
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

internal val AppCellPadding = 4.dp

/** Space an app cell adds above, between and below its icon and label. */
internal val AppCellVerticalChrome = AppCellPadding * 3

/** Line height of the one-line app label (Material labelSmall). */
internal val AppLabelLineHeight = 16.sp
