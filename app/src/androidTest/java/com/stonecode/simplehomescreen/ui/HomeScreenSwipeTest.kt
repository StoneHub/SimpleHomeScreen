package com.stonecode.simplehomescreen.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Swipe-up in the real launcher: [HomeActivity] with its real view model, loading the apps
 * installed on the test device. This is the check that HomeScreen is actually wired to
 * [drawerSwipe]; [SwipeUpDrawerGestureTest] covers the gesture's edges with fixed content.
 *
 * It needs a device with at least one launchable app besides the launcher, which every
 * emulator image has.
 */
class HomeScreenSwipeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<HomeActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Before
    fun waitForHomeScreen() {
        // A category tab next to Dashboard means the installed apps have loaded.
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodes(isSelectable()).fetchSemanticsNodes().size > 1
        }
        // The first launch after an install asks whether to become the default home app.
        composeRule.waitForIdle()
        val preview = composeRule.onAllNodesWithText(string(R.string.onboarding_preview))
        if (preview.fetchSemanticsNodes().isNotEmpty()) {
            preview[0].performClick()
            composeRule.waitForIdle()
        }
    }

    private fun assertDrawerOpen() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.search_hint)).assertIsDisplayed()
    }

    @Test
    fun swipeUpFromTheCategoryStripOpensTheDrawer() {
        composeRule.onNode(isSelectable() and hasText(string(R.string.dashboard))).swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpFromTheMiddleOfTheDashboardOpensTheDrawer() {
        composeRule.onRoot().performTouchInput {
            swipe(start = center, end = center - Offset(0f, 250.dp.toPx()), durationMillis = 200)
        }
        assertDrawerOpen()
    }
}
