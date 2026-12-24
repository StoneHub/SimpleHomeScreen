package com.stonecode.simplehomescreen.ui

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Leaves the live wallpaper clear and only adds soft scrims behind the status bar and the
 * bottom navigation, so they stay readable. Frosted glass belongs on the UI elements
 * themselves (see [Glass]), not over the whole home screen.
 *
 * Text drawn directly on the wallpaper follows the wallpaper, not the system theme: light
 * text with a shadow by default, dark text when the wallpaper says it suits dark text.
 *
 * On a folding phone everything in it also moves with the hinge, see [FoldMotion].
 */
@Composable
internal fun PolarizedAcrylicBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val wallpaper = rememberWallpaperColors()
    val darkText = wallpaper.supportsDarkText()
    val scrim = if (darkText) Color.White else Color.Black
    val onWallpaper = if (darkText) Color(0xFF111318) else Color.White
    val shadow = Shadow(
        color = if (darkText) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1f),
        blurRadius = 6f,
    )
    val fold = rememberFoldMotion()

    Box(
        modifier = modifier
            .fillMaxSize()
            .foldGlass(fold, haze = wallpaper?.let { Color(it.primaryColor.toArgb()) } ?: scrim)
            .drawWithCache {
                val top = Brush.verticalGradient(
                    0f to scrim.copy(alpha = 0.28f),
                    1f to Color.Transparent,
                    endY = 140.dp.toPx(),
                )
                val bottomHeight = 200.dp.toPx()
                val bottom = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to scrim.copy(alpha = 0.32f),
                    startY = size.height - bottomHeight,
                    endY = size.height,
                )
                onDrawBehind {
                    drawRect(top)
                    drawRect(bottom, topLeft = Offset(0f, size.height - bottomHeight))
                }
            },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides onWallpaper,
            LocalWallpaperShadow provides shadow,
            LocalFoldMotion provides fold,
        ) {
            content()
        }
    }
}

/** Shadow for text drawn straight on the wallpaper; null inside opaque surfaces. */
internal val LocalWallpaperShadow = staticCompositionLocalOf<Shadow?> { null }

@Composable
private fun rememberWallpaperColors(): WallpaperColors? {
    val context = LocalContext.current
    val wallpapers = remember(context) { WallpaperManager.getInstance(context) }
    var current by remember {
        mutableStateOf(runCatching { wallpapers.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
    }
    DisposableEffect(wallpapers) {
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) current = colors
        }
        wallpapers.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { wallpapers.removeOnColorsChangedListener(listener) }
    }
    return current
}

private fun WallpaperColors?.supportsDarkText(): Boolean =
    this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
