package com.stonecode.simplehomescreen.widgets

import android.os.Bundle
import android.util.SizeF
import android.view.View
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView

/** A widget, or its name when the app it came from is gone. */
@Composable
internal fun WidgetTile(
    controller: WidgetController,
    appWidgetId: Int,
    provider: String?,
    size: DpSize,
    modifier: Modifier = Modifier,
    /** False keeps screen readers out of the widget. Touches are up to whoever covers it. */
    interactive: Boolean = true,
) {
    Box(
        // Not every widget takes touches itself. They all count as handled, so that a long-press
        // on a widget never opens the menu that belongs to the empty space around it.
        modifier = modifier.size(size).pointerInput(Unit) {
            awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (controller.getAppWidgetInfo(appWidgetId) == null) {
            Text(controller.nameOf(appWidgetId, provider), style = MaterialTheme.typography.labelMedium)
        } else {
            // A view belongs to one widget for good, and keeps the pixel sizes it was made with.
            key(appWidgetId, LocalDensity.current.density) { WidgetView(controller, appWidgetId, size, interactive) }
        }
    }
}

@Composable
private fun WidgetView(controller: WidgetController, appWidgetId: Int, size: DpSize, interactive: Boolean) {
    AndroidView(
        factory = { controller.createHostView(appWidgetId) },
        modifier = Modifier.fillMaxSize(),
        update = { view ->
            view.importantForAccessibility = if (interactive) {
                View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            } else {
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            if (view.appWidgetInfo != null) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(size.width.value, size.height.value)))
            }
        },
    )
}
