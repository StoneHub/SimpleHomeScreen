package com.stonecode.simplehomescreen.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * A sheet that slides up over the whole home screen, up to the status bar. Back, a tap beside it
 * or a swipe down closes it.
 *
 * It is part of the home screen's window, unlike Material's bottom sheet, which opens a window of
 * its own. That way it knows where the keyboard is on every frame, and it can stay up until the
 * app that was opened from it covers it.
 */
@Composable
internal fun SlideUpSheet(
    open: Boolean,
    onClose: () -> Unit,
    /** What screen readers call it. */
    title: String,
    /** The content starts afresh, with nothing remembered, when this changes. */
    contentKey: Any,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val close by rememberUpdatedState(onClose)
    val sheet = remember { SheetState(open, density, onClose = { close() }) }
    LaunchedEffect(open, sheet.dragged) {
        if (!open || !sheet.dragged) sheet.settle(open)
    }
    if (!open && sheet.hidden) return

    BackHandler(enabled = open) { close() }
    val activity = LocalContext.current as? Activity
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // Something else covers the screen now, so the sheet can go without anyone seeing it. The
        // activity also stops to start over, for example in dark mode, but then the sheet stays.
        if (activity?.isChangingConfigurations != true) {
            sheet.position = 0f
            close()
        }
    }

    // An app that was opened from the sheet may not cover it, like a small window or a button that
    // only does something. Then the sheet closes when the user is back.
    var left by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (left) close()
        onPauseOrDispose { left = true }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = 0.5f * sheet.position) }
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = 8.dp)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .onSizeChanged { sheet.heightPx = it.height.toFloat() }
                .draggable(
                    state = rememberDraggableState { sheet.dragBy(it) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> sheet.letGo(velocity) },
                )
                .nestedScroll(sheet)
                .graphicsLayer { translationY = (1 - sheet.position) * size.height }
                .semantics {
                    paneTitle = title
                    dismiss { close(); true }
                },
        ) {
            CompositionLocalProvider(LocalWallpaperShadow provides null) {
                key(contentKey) { content() }
            }
        }
    }
}

/**
 * Where the sheet is. A finger moves it, either on the sheet itself or by scrolling its content
 * further down than it goes. Otherwise it is at rest or on its way there.
 */
@Stable
private class SheetState(open: Boolean, density: Density, private val onClose: () -> Unit) : NestedScrollConnection {
    /** 0 when the sheet is out of sight below the screen, 1 when it is all the way up. */
    var position by mutableFloatStateOf(if (open) 1f else 0f)
    val hidden by derivedStateOf { position == 0f }
    var heightPx = 1f

    var dragged by mutableStateOf(false)
        private set

    /** How fast the finger was going when it let go. Down is positive, as for all distances here. */
    private var velocityPx = 0f

    private val closeDistancePx = with(density) { 96.dp.toPx() }
    private val flickPx = with(density) { 500.dp.toPx() }

    /** Returns how much of [deltaPx] the sheet moved. */
    fun dragBy(deltaPx: Float): Float {
        val before = position
        position = (before - deltaPx / heightPx).coerceIn(0f, 1f)
        if (position != before) dragged = true
        return (before - position) * heightPx
    }

    fun letGo(velocityPx: Float) {
        if (!dragged) return
        dragged = false
        this.velocityPx = velocityPx
        val loweredPx = (1 - position) * heightPx
        if (velocityPx > flickPx || (loweredPx > closeDistancePx && velocityPx > -flickPx)) onClose()
    }

    suspend fun settle(open: Boolean) {
        val velocity = -velocityPx / heightPx
        velocityPx = 0f
        animate(
            initialValue = position,
            targetValue = if (open) 1f else 0f,
            initialVelocity = velocity,
            // The default threshold would make the sheet jump the last few pixels.
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.0005f),
        ) { value, _ -> position = value.coerceIn(0f, 1f) }
    }

    // Dragging the content up first brings a lowered sheet back.
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.y < 0) Offset(0f, dragBy(available.y)) else Offset.Zero

    // Dragging it down at its start lowers the sheet.
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.y > 0) Offset(0f, dragBy(available.y)) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!dragged) return Velocity.Zero
        letGo(available.y)
        return available
    }
}
