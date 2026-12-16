package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback

private const val PINCH_ZOOM_IN_THRESHOLD = 1.18f
private const val PINCH_ZOOM_OUT_THRESHOLD = 0.84f

/**
 * Two-finger pinch-to-zoom modifier that steps the page's icon grid size up or down.
 *
 * Single-finger gestures (taps, long-presses, vertical scrolling, swipe-up drawer, horizontal
 * paging) are untouched: events are only consumed while two or more pointers are pressed.
 */
@Composable
internal fun Modifier.pinchToZoom(
    enabled: Boolean = true,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
): Modifier {
    if (!enabled) return this
    val currentZoomIn by rememberUpdatedState(onZoomIn)
    val currentZoomOut by rememberUpdatedState(onZoomOut)
    val haptics = LocalHapticFeedback.current
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var scale = 1f
            var activePinch = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    activePinch = true
                    val zoom = event.calculateZoom()
                    if (zoom.isFinite() && zoom > 0f) {
                        scale *= zoom
                        if (scale >= PINCH_ZOOM_IN_THRESHOLD) {
                            currentZoomIn()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scale = 1f
                        } else if (scale <= PINCH_ZOOM_OUT_THRESHOLD) {
                            currentZoomOut()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scale = 1f
                        }
                    }
                    event.changes.forEach { it.consume() }
                } else if (activePinch) {
                    // Consume the trailing finger lift of a pinch so it never fires a tap or fling.
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}
