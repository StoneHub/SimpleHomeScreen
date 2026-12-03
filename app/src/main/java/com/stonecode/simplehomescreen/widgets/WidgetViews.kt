package com.stonecode.simplehomescreen.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun WidgetTile(
    controller: WidgetController,
    appWidgetId: Int,
    modifier: Modifier = Modifier
) {
    AndroidView(factory = { controller.createHostView(appWidgetId) }, modifier = modifier)
}
