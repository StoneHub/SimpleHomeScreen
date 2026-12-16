package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.domain.CategoryId
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the v0.4 dynamic bottom strip scaling and layout metrics on a real Compose runtime.
 */
class DynamicDashboardUiTest : ComposeUiTest() {

    private val entries = listOf(
        StripEntry("Dashboard", DashboardStripIcon),
        StripEntry("Games", categoryIcon(CategoryId("games"))),
        StripEntry("Work", categoryIcon(CategoryId("work_finance"))),
        StripEntry("Finance", categoryIcon(CategoryId("finance"))),
        StripEntry("Chat", categoryIcon(CategoryId("communication"))),
        StripEntry("Media", categoryIcon(CategoryId("media"))),
        StripEntry("Shopping", categoryIcon(CategoryId("shopping_food"))),
        StripEntry("Home", categoryIcon(CategoryId("smart_home"))),
        StripEntry("Tools", categoryIcon(CategoryId("tools"))),
    )

    @Test
    fun higherVisibleTabScaleShowsMoreCategoryTabsWithoutScrolling() {
        setContentAtWidth(360) {
            CategoryStrip(
                entries = entries,
                selected = 0,
                enabled = true,
                visibleTabs = 9,
                outerPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                onSelect = {},
            )
        }

        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Games").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Home").assertIsDisplayed()
        val gamesLeft = composeRule.onNodeWithContentDescription("Games").leftPx()
        val homeRight = composeRule.onNodeWithContentDescription("Home").rightPx()
        assertTrue("Expected tabs to lay out left-to-right", homeRight > gamesLeft)
    }
}
