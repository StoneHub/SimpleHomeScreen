package com.stonecode.simplehomescreen.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.stonecode.simplehomescreen.domain.CategoryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The category strip: unselected tabs are icon-only capsules, the selected tab expands to show
 * its label, and the selected tab is always wholly inside the strip once it has expanded.
 */
class CategoryStripTest : ComposeUiTest() {

    private val entries = listOf(
        StripEntry("Dashboard", DashboardStripIcon),
        StripEntry("Games", categoryIcon(CategoryId("games"))),
        StripEntry("Finance", categoryIcon(CategoryId("finance"))),
    )

    @Test
    fun selectedTabShowsItsLabelAndTheOthersAreIconsOnly() {
        setContentThemed {
            CategoryStrip(entries = entries, selected = 2, enabled = true, onSelect = {})
        }

        composeRule.onNodeWithText("Finance").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("Games").assertDoesNotExist()
        composeRule.onNodeWithText("Dashboard").assertDoesNotExist()
        // An icon-only tab is still named for accessibility.
        composeRule.onNodeWithContentDescription("Games").assertIsDisplayed()
    }

    @Test
    fun tappingATabSelectsItAndMovesTheLabel() {
        var selected by mutableIntStateOf(0)
        setContentThemed {
            CategoryStrip(entries = entries, selected = selected, enabled = true, onSelect = { selected = it })
        }
        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Games").performClick()
        composeRule.waitForIdle()

        assertEquals("Tapping Games should select index 1", 1, selected)
        composeRule.onNodeWithText("Games").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithText("Dashboard").assertDoesNotExist()
    }

    @Test
    fun disabledStripDoesNotRespondToTaps() {
        var selected by mutableIntStateOf(0)
        setContentThemed {
            CategoryStrip(entries = entries, selected = selected, enabled = false, onSelect = { selected = it })
        }

        composeRule.onNodeWithContentDescription("Games").performClick()
        composeRule.waitForIdle()

        assertEquals("A disabled strip must not change selection", 0, selected)
    }

    /**
     * A tab that is fully visible as an icon at the right edge grows past the edge when its
     * label expands. The strip has to scroll it back in.
     */
    @Test
    fun tabSelectedAtTheRightEdgeEndsUpWhollyInsideTheStrip() {
        val wide = listOf(
            StripEntry("Home", DashboardStripIcon),
            StripEntry("One", categoryIcon(CategoryId("games"))),
            StripEntry("Two", categoryIcon(CategoryId("media"))),
            StripEntry("Three", categoryIcon(CategoryId("ai"))),
            StripEntry("Smart Home & Devices", categoryIcon(CategoryId("smart_home"))),
            StripEntry("Five", categoryIcon(CategoryId("tools"))),
            StripEntry("Six", categoryIcon(CategoryId("other"))),
        )
        var selected by mutableIntStateOf(0)
        val widthDp = 360
        setContentAtWidth(widthDp) {
            CategoryStrip(entries = wide, selected = selected, enabled = true, onSelect = { selected = it })
        }
        // Precondition: the tab is a fully visible icon before it is selected.
        composeRule.onNodeWithContentDescription("Smart Home & Devices").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Smart Home & Devices").performClick()
        composeRule.waitForIdle()

        assertEquals(4, selected)
        val rootWidth = composeRule.onRoot().fetchSemanticsNode().size.width
        val pxPerDp = rootWidth / widthDp.toFloat()
        // 16dp outside the strip plus the 8dp content padding inside it.
        val inset = 24 * pxPerDp
        val tab = composeRule.onNodeWithText("Smart Home & Devices").assertIsDisplayed()
        assertTrue(
            "The tab's right edge (${tab.rightPx()}) should be inside the strip (${rootWidth - inset})",
            tab.rightPx() <= rootWidth - inset + 1f,
        )
        assertTrue(
            "The tab's left edge (${tab.leftPx()}) should be inside the strip ($inset)",
            tab.leftPx() >= inset - 1f,
        )
    }
}
