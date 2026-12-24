package com.stonecode.simplehomescreen.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** The inner screen of a phone that opens like a book is at least this wide and high. */
private val InnerScreenMinSize = 600.dp

/**
 * The moving half of the phone as a pane of glass in front of a picture that stays where it is.
 * The glass is clear at the hinge and more and more frosted towards its free edge.
 */
private const val GLASS = """
uniform shader content;
uniform float hinge;    // Where the pane turns.
uniform float pane;     // How far it reaches from there, negative to the left.
uniform float covers;   // How much of the picture it covers seen from the front, at most 1.
uniform float frost;    // How far the light scatters at the free edge.

half4 main(float2 at) {
    float reach = (at.x - hinge) / pane;
    if (reach <= 0.0) return content.eval(at);
    float2 behind = float2(hinge + (at.x - hinge) * covers, at.y);
    float radius = frost * reach * reach * reach;
    if (radius < 0.5) return content.eval(behind);
    float turn = 6.2831853 * fract(52.9829189 * fract(dot(at, float2(0.06711056, 0.00583715))));
    half4 sum = half4(0.0);
    for (int i = 0; i < 24; i++) {
        float angle = turn + float(i) * 2.3999632;
        float away = radius * sqrt((float(i) + 0.5) / 24.0);
        sum += content.eval(behind + away * float2(cos(angle), sin(angle)));
    }
    return sum / 24.0;
}
"""

/**
 * Shows the home screen through the glass of the moving half while [fold] is between two screens.
 * An app cannot blur the wallpaper, so that disappears in a haze of its own color, [haze].
 */
@Composable
internal fun Modifier.foldGlass(fold: FoldMotion?, haze: Color): Modifier {
    if (fold == null) return this
    val view = LocalView.current
    val glass = remember { RuntimeShader(GLASS) }
    // The front screen turns on its left edge, the left half of the inner screen on its right one.
    fun hinge(size: Size) = if (fold.inner == true) size.width / 2 else 0f
    fun freeEdge(size: Size) = if (fold.inner == true) 0f else size.width
    return this
        .layout { measurable, constraints ->
            val screen = IntSize(constraints.maxWidth, constraints.maxHeight)
            fold.onScreen(
                size = screen,
                isInner = minOf(screen.width, screen.height) >= InnerScreenMinSize.roundToPx(),
                isUpright = view.display?.rotation == Surface.ROTATION_0,
                now = SystemClock.uptimeMillis(),
            )
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        .drawWithContent {
            val swap = fold.swap
            if (swap == 0f) {
                drawContent()
                return@drawWithContent
            }
            fun fromHinge(vararg stops: Pair<Float, Color>) =
                Brush.horizontalGradient(*stops, startX = hinge(size), endX = freeEdge(size))
            drawRect(
                fromHinge(
                    0f to haze.copy(alpha = 0f),
                    0.25f to haze.copy(alpha = 0.10f * swap),
                    0.5f to haze.copy(alpha = 0.35f * swap),
                    0.75f to haze.copy(alpha = 0.65f * swap),
                    1f to haze.copy(alpha = 0.90f * swap),
                ),
            )
            drawContent()
            val still = (if (fold.inner == true) 0.35f else 0.25f) * swap
            val moving = 1 - (1 - still) * (1 - 0.35f * swap)
            drawRect(fromHinge(0f to Color.Black.copy(alpha = still), 1f to Color.Black.copy(alpha = moving)))
        }
        .graphicsLayer {
            if (fold.swap == 0f && fold.turn == 0f) return@graphicsLayer
            val pane = freeEdge(size) - hinge(size)
            glass.setFloatUniform("hinge", hinge(size))
            glass.setFloatUniform("pane", pane)
            // Less than the hinge really turns, since the phone is rarely looked at straight from the front.
            glass.setFloatUniform("covers", cos((fold.turn * 0.6f).coerceAtMost(75f) * PI.toFloat() / 180))
            glass.setFloatUniform("frost", 0.18f * abs(pane) * fold.swap)
            renderEffect = RenderEffect.createRuntimeShaderEffect(glass, "content").asComposeRenderEffect()
        }
}
