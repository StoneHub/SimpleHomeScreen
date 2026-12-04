package com.stonecode.simplehomescreen.core

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.stonecode.simplehomescreen.domain.IconColor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val SAMPLE_SIZE = 32

/**
 * Finds the icon's dominant hue. Pixels are weighted by saturation so the white or grey
 * backgrounds of adaptive icons don't drown out the logo color.
 */
internal fun ImageBitmap.dominantColor(): IconColor? = runCatching {
    var source = asAndroidBitmap()
    if (source.config == Bitmap.Config.HARDWARE) source = source.copy(Bitmap.Config.ARGB_8888, false)
    val sample = Bitmap.createScaledBitmap(source, SAMPLE_SIZE, SAMPLE_SIZE, true)
    val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
    sample.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE)

    val hsv = FloatArray(3)
    var x = 0.0
    var y = 0.0
    var weightSum = 0.0
    var valueSum = 0.0
    var opaque = 0
    for (pixel in pixels) {
        val alpha = Color.alpha(pixel) / 255f
        if (alpha < 0.5f) continue
        Color.colorToHSV(pixel, hsv)
        opaque++
        valueSum += hsv[2]
        // Dark pixels have unreliable hue; favour vivid, reasonably bright ones.
        val weight = (hsv[1] * hsv[1] * hsv[2]).toDouble()
        val radians = Math.toRadians(hsv[0].toDouble())
        x += cos(radians) * weight
        y += sin(radians) * weight
        weightSum += weight
    }
    if (opaque == 0) return@runCatching null
    val hue = if (weightSum > 0) ((Math.toDegrees(atan2(y, x)) + 360) % 360).toFloat() else 0f
    // Saturation of the colorful part, so a small vivid logo on white still counts as colorful.
    val vividShare = weightSum / opaque
    IconColor(
        hue = hue,
        saturation = (vividShare * 2).coerceIn(0.0, 1.0).toFloat(),
        lightness = (valueSum / opaque).toFloat(),
    )
}.getOrNull()
