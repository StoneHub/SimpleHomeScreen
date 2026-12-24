package com.stonecode.simplehomescreen.ui

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldMotionTest {
    private val motion = FoldMotion()
    private var now = 10_000L
    private var moving = false

    private fun frame() {
        now += 10
        moving = motion.onFrame(0.01f, now)
    }

    /** Lets time pass with the hinge still. Returns [FoldMotion.swap] at every frame. */
    private fun wait(millis: Int): List<Float> = List(millis / 10) { frame(); motion.swap }

    /** Turns the hinge evenly. Returns [FoldMotion.swap] at every frame. */
    private fun turn(from: Int, to: Int, millis: Int): List<Float> = List(millis / 10) {
        motion.onHinge(from + (to - from) * (it + 1f) / (millis / 10), now)
        frame()
        motion.swap
    }

    private fun show(inner: Boolean, isUpright: Boolean = true) =
        motion.onScreen(if (inner) IntSize(2256, 2504) else IntSize(1080, 2520), inner, isUpright, now)

    /** The home screen has been in view for a while with the hinge at [angle]. */
    private fun atRest(inner: Boolean, angle: Int) {
        show(inner)
        motion.start(angle.toFloat(), now)
        wait(1_000)
        assertEquals(0f, motion.swap)
        assertFalse(moving)
    }

    private fun assertFalling(values: List<Float>) = assertEquals(values.sortedDescending(), values)

    @Test
    fun `opening the phone blurs the front screen and then clears the inner one`() {
        atRest(inner = false, angle = 0)
        val opening = turn(0, 60, millis = 1_000)
        assertFalling(opening.reversed())
        assertTrue("$opening", opening.last() > 0.8f)

        show(inner = true)
        assertEquals(1f, motion.swap)
        val clearing = turn(60, 180, millis = 1_000) + wait(1_000)
        assertFalling(clearing)
        assertEquals(0.5f, clearing[50], 0.2f)
        assertEquals(0f, clearing.last())
        assertEquals(0f, motion.turn)
        assertFalse(moving)
    }

    @Test
    fun `the inner screen shows the whole way even when the phone is flat before it lights up`() {
        atRest(inner = false, angle = 0)
        turn(0, 180, millis = 200)
        show(inner = true)
        val clearing = wait(1_000)
        assertFalling(clearing)
        assertEquals("the screen is still dark", 1f, clearing[20])
        assertTrue("$clearing", clearing[35] > 0.3f)
        assertEquals(0f, clearing.last())
    }

    @Test
    fun `closing the phone runs it backwards`() {
        atRest(inner = true, angle = 180)
        val closing = turn(180, 80, millis = 1_000)
        assertFalling(closing.reversed())
        assertTrue("$closing", closing.last() > 0.8f)

        show(inner = false)
        assertEquals(1f, motion.swap)
        turn(80, 0, millis = 500)
        assertEquals(0f, wait(1_000).last())
    }

    @Test
    fun `a phone left half open is sharp`() {
        atRest(inner = false, angle = 0)
        turn(0, 60, millis = 500)
        show(inner = true)
        turn(60, 100, millis = 300)
        assertTrue(motion.swap > 0.5f)
        assertEquals(0f, wait(1_500).last())
        assertEquals(0f, motion.turn)
        assertFalse(moving)

        assertTrue("opening it further changes nothing", turn(100, 180, millis = 500).all { it == 0f })
        assertTrue("closing it does", turn(180, 90, millis = 500).last() > 0.5f)
    }

    @Test
    fun `a hand that is not quite still moves nothing`() {
        atRest(inner = true, angle = 180)
        repeat(20) {
            assertTrue(turn(180, 176, millis = 50).all { it == 0f })
            assertTrue(turn(176, 180, millis = 50).all { it == 0f })
        }
        assertEquals(0f, motion.turn)
    }

    @Test
    fun `coming back to the home screen on the other screen is not folding`() {
        atRest(inner = false, angle = 0)
        motion.stop(now)
        now += 60_000
        show(inner = true)
        motion.start(180f, now)
        assertTrue(wait(500).all { it == 0f })

        // The hinge can also report before the first layout.
        motion.stop(now)
        now += 60_000
        motion.start(0f, now)
        show(inner = false)
        assertTrue(wait(500).all { it == 0f })
    }

    @Test
    fun `a home screen that is stopped while the screens swap still unfolds`() {
        atRest(inner = false, angle = 0)
        turn(0, 90, millis = 300)
        motion.stop(now)
        now += 800
        motion.start(170f, now)
        show(inner = true)
        assertEquals(1f, motion.swap)
        assertEquals(0f, wait(1_000).last())
    }

    // The next six are a Galaxy Z Fold, which only reports 0, 90 and 180, with the times it took by hand.

    @Test
    fun `with three positions the front screen keeps changing until the inner one takes over`() {
        atRest(inner = false, angle = 0)
        motion.onHinge(90f, now)
        val opening = wait(3_100)
        assertFalling(opening.reversed())
        assertTrue("still on its way after a second: ${opening[100]}", opening[100] in 0.5f..0.9f)
        assertTrue(opening.last() > 0.95f)

        show(inner = true)
        assertEquals(1f, motion.swap)
        val clearing = wait(1_500)
        assertFalling(clearing)
        assertTrue("long enough to see: ${clearing[50]}", clearing[50] > 0.3f)
        assertEquals(0f, clearing.last())

        motion.onHinge(180f, now)
        assertTrue(wait(1_000).all { it == 0f })
        assertEquals(0f, motion.turn)
        assertFalse(moving)
    }

    @Test
    fun `a front screen that turns sideways on the way still hands over to the inner one`() {
        atRest(inner = false, angle = 0)
        motion.onHinge(90f, now)
        wait(900)
        show(inner = false, isUpright = false)
        assertEquals("sideways it is sharp", 0f, wait(1_300).last())
        show(inner = false)
        assertTrue(wait(1_000).last() > 0.5f)

        show(inner = true)
        assertEquals(1f, motion.swap)
        assertEquals(0f, wait(1_500).last())
    }

    @Test
    fun `the inner screen can light up before the hinge has reported anything`() {
        atRest(inner = false, angle = 0)
        show(inner = true)
        assertEquals(1f, motion.swap)
        val before = wait(100)
        motion.onHinge(90f, now)
        val clearing = before + wait(1_500)
        assertFalling(clearing)
        assertEquals(0f, clearing.last())
    }

    @Test
    fun `with three positions nothing moves on the inner screen while the phone is folded`() {
        atRest(inner = true, angle = 180)
        for ((angle, millis) in listOf(90 to 2_600, 180 to 800, 90 to 170, 0 to 270)) {
            motion.onHinge(angle.toFloat(), now)
            assertTrue("at $angle", wait(millis).all { it == 0f })
            assertEquals(0f, motion.turn)
        }

        // Only when the phone is set to stay on.
        show(inner = false)
        assertEquals(1f, motion.swap)
        assertEquals(0f, wait(1_500).last())
    }

    @Test
    fun `with three positions a phone closed again halfway is sharp`() {
        atRest(inner = false, angle = 0)
        motion.onHinge(90f, now)
        assertTrue(wait(600).last() > 0.3f)
        motion.onHinge(0f, now)
        assertEquals(0f, wait(2_000).last())
        assertFalse(moving)
    }

    @Test
    fun `with three positions a front screen left half open is sharp`() {
        atRest(inner = false, angle = 0)
        motion.onHinge(90f, now)
        assertEquals(0f, wait(7_000).last())
        assertFalse(moving)
    }

    @Test
    fun `a phone that folds the other way has nothing to swap`() {
        // The first angle can take a moment.
        show(inner = false)
        wait(100)
        atRest(inner = false, angle = 180)
        assertTrue(turn(180, 60, millis = 1_000).all { it == 0f })
        assertTrue(turn(60, 180, millis = 1_000).all { it == 0f })
        assertEquals(0f, motion.turn)
    }

    @Test
    fun `on its side the phone folds without it`() {
        atRest(inner = true, angle = 180)
        show(inner = true, isUpright = false)
        assertTrue(turn(180, 80, millis = 1_000).all { it == 0f })
        show(inner = false, isUpright = false)
        assertEquals(0f, motion.swap)
    }
}
