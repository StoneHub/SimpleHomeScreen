package com.stonecode.simplehomescreen.ui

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/** How far up a finger has to travel, past touch slop, for the swipe to open the drawer. */
internal val DrawerSwipeDistance = 32.dp

/**
 * Opens the app drawer on an upward swipe that starts anywhere on the home screen.
 *
 * A swipe reaches this in one of two ways, and each needs its own detector:
 *
 * - Nothing under the finger scrolls vertically (the dock, the category strip, the page title,
 *   the gaps between them). [drawerSwipe] watches for a vertical drag there. Children see the
 *   touch first, so taps, long-presses and the sideways scrolling of the pager and the strip
 *   keep working.
 * - The finger is on a page, and pages scroll vertically. The page takes the drag, and what it
 *   cannot scroll comes back here as nested scroll. On a page whose content fits, that is the
 *   whole drag, so the swipe opens the drawer. A page that really scrolls keeps its vertical
 *   drags: while it moves nothing comes back, and at its end the overscroll stretch absorbs the
 *   rest. A drag that scrolled the page at all never counts, so reaching the end of a long
 *   category page does not open the drawer by accident.
 *
 * Either way the drawer opens when the finger lifts after a net upward travel of
 * [DrawerSwipeDistance]. A swipe that starts on the system's own gesture area at the bottom
 * edge never reaches the app.
 */
internal class DrawerSwipe(
    private val thresholdPx: Float,
    private val onOpen: () -> Unit,
) : NestedScrollConnection {
    private var leftoverUp = 0f
    private var pageScrolled = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            if (consumed.y != 0f) pageScrolled = true
            // Dragging up arrives as a negative y.
            leftoverUp -= available.y
        }
        return Offset.Zero
    }

    // Every scrollable reports the end of its drag as a fling, even at zero velocity.
    override suspend fun onPreFling(available: Velocity): Velocity {
        val swipedUp = !pageScrolled && leftoverUp >= thresholdPx
        leftoverUp = 0f
        pageScrolled = false
        if (swipedUp) onOpen()
        return Velocity.Zero
    }

    /** A drag that no child consumed, finished with [distanceUp] of net upward travel. */
    fun onDragEnd(distanceUp: Float) {
        if (distanceUp >= thresholdPx) onOpen()
    }
}

@Composable
internal fun rememberDrawerSwipe(onOpen: () -> Unit): DrawerSwipe {
    val open by rememberUpdatedState(onOpen)
    val thresholdPx = with(LocalDensity.current) { DrawerSwipeDistance.toPx() }
    return remember(thresholdPx) { DrawerSwipe(thresholdPx) { open() } }
}

/** Makes this element a swipe-up target for the app drawer; see [DrawerSwipe]. */
internal fun Modifier.drawerSwipe(swipe: DrawerSwipe, enabled: Boolean = true): Modifier =
    if (!enabled) {
        this
    } else {
        nestedScroll(swipe).pointerInput(swipe) {
            var distanceUp = 0f
            detectVerticalDragGestures(
                onDragStart = { distanceUp = 0f },
                onVerticalDrag = { _, amount -> distanceUp -= amount },
                onDragEnd = { swipe.onDragEnd(distanceUp) },
            )
        }
    }
