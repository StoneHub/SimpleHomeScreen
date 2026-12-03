package com.stonecode.simplehomescreen.widgets

import android.os.Bundle
import android.util.SizeF
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun WidgetTile(
    controller: WidgetController,
    appWidgetId: Int,
    modifier: Modifier = Modifier,
    committedSize: DpSize? = null,
    interactive: Boolean = true,
) {
    AndroidView(
        factory = { controller.createHostView(appWidgetId) },
        modifier = modifier,
        update = { view ->
            view.importantForAccessibility = if (interactive) {
                View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            } else {
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            // Send only committed grid sizes, never a drag preview or the overflow dialog's size.
            if (committedSize != null && view.appWidgetInfo != null) {
                view.updateAppWidgetSize(
                    Bundle(),
                    listOf(SizeF(committedSize.width.value, committedSize.height.value)),
                )
            }
        },
    )
}
