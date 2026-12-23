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
        now += 60_000
        show(inner = true)
        motion.start(180f, now)
        assertTrue(wait(500).all { it == 0f })

        // The hinge can also report before the first layout.
        now += 60_000
        motion.start(0f, now)
        show(inner = false)
        assertTrue(wait(500).all { it == 0f })
    }

    @Test
    fun `a home screen that is stopped while the screens swap still unfolds`() {
        atRest(inner = false, angle = 0)
        turn(0, 90, millis = 300)
        now += 800
        motion.start(170f, now)
        show(inner = true)
        assertEquals(1f, motion.swap)
        assertEquals(0f, wait(1_000).last())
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
