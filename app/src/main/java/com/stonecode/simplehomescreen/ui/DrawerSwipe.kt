package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How far up a finger has to travel, past touch slop, for the swipe to open the drawer. */
internal val DrawerSwipeDistance = 32.dp

/**
 * Opens the app drawer on an upward swipe that starts anywhere on the home screen.
 *
 * A swipe reaches this in one of two ways, and each needs its own detector:
 *
 * - Nothing under the finger scrolls (the dock, the category strip's tabs, the page title, the
 *   gaps between them). [drawerSwipe] watches for a vertical drag there. Children see the touch
 *   first, so taps, long-presses and the sideways scrolling of the pager and the strip keep
 *   working.
 * - The finger is on a page. Pages scroll vertically, so the page takes the drag and nothing
 *   is left for the detector above. Here the swipe counts when the drag ended without the page
 *   moving: its content fits, or it is already at its end. A page that did scroll keeps the
 *   gesture, so scrolling to the end of a long category page never opens the drawer by accident.
 *
 * For the second case the page's own nested scroll says how far it moved, but not how far the
 * finger went: once a page starts its overscroll stretch it stops passing drag distance on. So
 * the finger's travel is watched separately, without consuming anything.
 *
 * Either way the drawer opens when the finger lifts after a net upward travel of
 * [DrawerSwipeDistance] past touch slop, and only if it went further up than sideways. Without
 * that second rule a sideways swipe that drifts upward opens the drawer wherever nothing can
 * scroll sideways: on the first and last page, and on a strip whose tabs all fit.
 *
 * A widget that handles its own touches keeps them, and a swipe that starts on the system's
 * gesture area at the bottom edge never reaches the app.
 */
internal class DrawerSwipe(
    private val thresholdPx: Float,
    private val touchSlopPx: Float,
    private val scrollTolerancePx: Float,
    private val onOpen: () -> Unit,
) : NestedScrollConnection {
    /** Net upward travel of the gesture in progress, or of the last one, touch slop included. */
    private var travelUp = 0f

    /** Net sideways travel of the same gesture, in either direction. */
    private var travelSideways = 0f

    /** How far the page, the pager or the strip actually scrolled during that gesture. */
    private var scrolled = Offset.Zero

    /** True once a second pointer joined this gesture (e.g. pinch-to-zoom). */
    private var multiTouch = false

    fun onGestureStart() {
        travelUp = 0f
        travelSideways = 0f
        scrolled = Offset.Zero
        multiTouch = false
    }

    fun onMultiTouch() {
        multiTouch = true
    }

    /** [fromDown] is where the finger is now, relative to where it went down. */
    fun onGestureTravel(fromDown: Offset) {
        travelUp = -fromDown.y
        travelSideways = abs(fromDown.x)
    }

    private val mostlyUpward get() = travelUp > travelSideways

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) scrolled += consumed
        return Offset.Zero
    }

    // A scrollable reports the end of every drag it took as a fling, even at zero velocity.
    override suspend fun onPreFling(available: Velocity): Velocity {
        // The dashboard grid can come out a pixel taller than its page from rounding, which
        // makes the page scroll by that pixel. That is not the page using the gesture.
        val nothingMoved = abs(scrolled.x) <= scrollTolerancePx && abs(scrolled.y) <= scrollTolerancePx
        val swipedUp = !multiTouch && nothingMoved && mostlyUpward && travelUp >= thresholdPx + touchSlopPx
        onGestureStart()
        if (swipedUp) onOpen()
        return Velocity.Zero
    }

    /** A vertical drag that no child consumed, finished with [distanceUp] of travel past slop. */
    fun onDragEnd(distanceUp: Float) {
        if (!multiTouch && mostlyUpward && distanceUp >= thresholdPx) onOpen()
    }
}

@Composable
internal fun rememberDrawerSwipe(onOpen: () -> Unit): DrawerSwipe {
    val open by rememberUpdatedState(onOpen)
    val density = LocalDensity.current
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    return remember(density, touchSlopPx) {
        with(density) {
            DrawerSwipe(
                thresholdPx = DrawerSwipeDistance.toPx(),
                touchSlopPx = touchSlopPx,
                scrollTolerancePx = 2.dp.toPx(),
                onOpen = { open() },
            )
        }
    }
}

/** Makes this element a swipe-up target for the app drawer; see [DrawerSwipe]. */
internal fun Modifier.drawerSwipe(swipe: DrawerSwipe, enabled: Boolean = true): Modifier =
    if (!enabled) {
        this
    } else {
        nestedScroll(swipe)
            // Watches how far the finger goes, before any child sees the touch. Consumes nothing.
            .pointerInput(swipe) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    swipe.onGestureStart()
                    do {
                        val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                        if (changes.count { it.pressed } > 1) swipe.onMultiTouch()
                        val change = changes.firstOrNull { it.id == down.id }
                        if (change != null) swipe.onGestureTravel(change.position - down.position)
                    } while (change != null && change.pressed)
                }
            }
            .pointerInput(swipe) {
                var distanceUp = 0f
                detectVerticalDragGestures(
                    onDragStart = { distanceUp = 0f },
                    onVerticalDrag = { _, amount -> distanceUp -= amount },
                    onDragEnd = { swipe.onDragEnd(distanceUp) },
                )
            }
    }
