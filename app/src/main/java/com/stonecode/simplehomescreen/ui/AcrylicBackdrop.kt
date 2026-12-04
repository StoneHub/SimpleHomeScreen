package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Renders a two-layer polarized acrylic sheet over the live Android system wallpaper.
 *
 * Layer A (positive polarity): diagonal light-catching frosted sheen falling off from top-left
 * toward bottom-right, paired with a subtle inner specular highlight.
 *
 * Layer B (opposing polarity): complementary dark absorption/contrast veil strongest from
 * bottom-right toward top-left, paired with a cross-axis refraction band so icons and labels
 * stay readable across bright, dark, and high-contrast wallpapers alike.
 */
@Composable
internal fun PolarizedAcrylicBackdrop(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height

                // Layer A (+): Top-left -> Bottom-right specular frost alpha mask
                val positiveMask = if (darkTheme) {
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color.White.copy(alpha = 0.24f),
                            0.36f to Color.White.copy(alpha = 0.10f),
                            0.72f to Color.White.copy(alpha = 0.02f),
                            1.00f to Color.Transparent,
                        ),
                        start = Offset.Zero,
                        end = Offset(width, height),
                    )
                } else {
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color.White.copy(alpha = 0.78f),
                            0.40f to Color.White.copy(alpha = 0.74f),
                            0.76f to Color.White.copy(alpha = 0.70f),
                            1.00f to Color.White.copy(alpha = 0.68f),
                        ),
                        start = Offset.Zero,
                        end = Offset(width, height),
                    )
                }

                // Layer B (-): Polarized opposite (Bottom-right -> Top-left) absorption contrast veil
                val negativeMask = if (darkTheme) {
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF070C1A).copy(alpha = 0.76f),
                            0.42f to Color(0xFF070C1A).copy(alpha = 0.70f),
                            0.78f to Color(0xFF070C1A).copy(alpha = 0.65f),
                            1.00f to Color(0xFF070C1A).copy(alpha = 0.62f),
                        ),
                        start = Offset(width, height),
                        end = Offset.Zero,
                    )
                } else {
                    Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF0E172A).copy(alpha = 0.26f),
                            0.44f to Color(0xFF0E172A).copy(alpha = 0.14f),
                            0.80f to Color(0xFF0E172A).copy(alpha = 0.05f),
                            1.00f to Color(0xFF0E172A).copy(alpha = 0.01f),
                        ),
                        start = Offset(width, height),
                        end = Offset.Zero,
                    )
                }

                // Subtle cross-polarized refraction sheen perpendicular to the primary axis
                val crossSheen = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.45f to Color.White.copy(alpha = if (darkTheme) 0.05f else 0.12f),
                        0.55f to Color(0xFF34F2B0).copy(alpha = if (darkTheme) 0.03f else 0.04f),
                        1.00f to Color.Transparent,
                    ),
                    start = Offset(width, 0f),
                    end = Offset(0f, height),
                )

                val edgeStroke = Stroke(width = 1.dp.toPx())
                val edgeBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (darkTheme) 0.20f else 0.45f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (darkTheme) 0.24f else 0.10f),
                    ),
                    start = Offset.Zero,
                    end = Offset(width, height),
                )

                onDrawBehind {
                    drawRect(brush = positiveMask)
                    drawRect(brush = negativeMask)
                    drawRect(brush = crossSheen)
                    drawRect(brush = edgeBrush, style = edgeStroke)
                }
            },
        content = content,
    )
}
