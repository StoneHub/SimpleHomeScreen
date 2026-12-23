package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bottom dock sits in the middle of the screen at any width and never cuts an icon off.
 * The widths are a Galaxy Fold's two screens: about 700dp unfolded and about 360dp on the cover.
 */
class BottomDockTest : ComposeUiTest() {

    private val sixApps = listOf("Camera", "Chrome", "Clock", "Contacts", "Messages", "Phone")

    private fun setDock(widthDp: Int, labels: List<String>) {
        setContentAtWidth(widthDp) {
            // Placed the way HomeScreen places it: a child of a plain full-size column.
            Column(Modifier.fillMaxSize()) {
                BottomDock(apps = labels.map { testTile(it) }, appMenu = { emptyList() })
            }
        }
    }

    private fun icon(label: String): SemanticsNodeInteraction =
        composeRule.onNodeWithContentDescription(label, useUnmergedTree = true)

    private fun rootWidthPx(): Int = composeRule.onRoot().fetchSemanticsNode().size.width

    private fun assertCentred(labels: List<String>) {
        val dockMiddle = (icon(labels.first()).leftPx() + icon(labels.last()).rightPx()) / 2f
        assertEquals("The dock should sit in the middle of the screen", rootWidthPx() / 2f, dockMiddle, 2f)
    }

    @Test
    fun fullDockIsCentredOnAnUnfoldedFold() {
        setDock(widthDp = 700, labels = sixApps)

        sixApps.forEach { icon(it).assertIsDisplayed() }
        assertCentred(sixApps)
        // It hugs its icons rather than stretching across the screen.
        assertTrue(
            "A centred dock leaves room on its left",
            icon(sixApps.first()).leftPx() > rootWidthPx() * 0.15f,
        )
    }

    @Test
    fun fullDockFitsAFoldCoverScreenWithoutClipping() {
        setDock(widthDp = 360, labels = sixApps)

        val pxPerDp = rootWidthPx() / 360f
        val widths = sixApps.map { label ->
            icon(label).assertIsDisplayed()
            assertTrue("$label starts inside the screen", icon(label).leftPx() >= 16 * pxPerDp - 1f)
            assertTrue("$label ends inside the screen", icon(label).rightPx() <= rootWidthPx() - 16 * pxPerDp + 1f)
            icon(label).widthPx()
        }
        assertTrue("Every icon keeps the same size: $widths", widths.max() - widths.min() <= 1)
        assertTrue("Icons stay a usable size: $widths", widths.min() >= 32 * pxPerDp)
        assertCentred(sixApps)
    }

    @Test
    fun shortDockStaysCentred() {
        val two = sixApps.take(2)
        setDock(widthDp = 700, labels = two)

        two.forEach { icon(it).assertIsDisplayed() }
        assertCentred(two)
    }
}
