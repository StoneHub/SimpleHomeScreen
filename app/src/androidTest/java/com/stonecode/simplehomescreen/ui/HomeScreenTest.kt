package com.stonecode.simplehomescreen.ui

import android.app.Dialog
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.stonecode.simplehomescreen.R
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The real launcher: [HomeActivity] with its real view model, loading the apps installed on the
 * test device. This is the check that HomeScreen wires its parts together; the tests of the parts
 * cover their edges with fixed content.
 *
 * It needs a device with at least one launchable app besides the launcher, which every
 * emulator image has.
 */
class HomeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<HomeActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private val searchField get() = composeRule.onNode(hasSetTextAction())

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

    private fun swipeUpFromTheBottomBar() {
        composeRule.onNode(isSelectable() and hasText(string(R.string.dashboard))).swipeUpFromCenter()
        composeRule.waitForIdle()
    }

    @Test
    fun swipeUpFromTheBottomBarOpensTheSearch() {
        swipeUpFromTheBottomBar()
        searchField.assertIsDisplayed().assertIsFocused()
    }

    /** Pins that don't fit the screen scroll first. At their end the next swipe opens the search. */
    @Test
    fun swipingUpTheMiddleOfTheDashboardOpensTheSearch() {
        composeRule.waitUntil("the search is open", timeoutMillis = 30_000) {
            composeRule.onRoot().performTouchInput {
                swipe(start = center, end = center - Offset(0f, 250.dp.toPx()), durationMillis = 200)
            }
            composeRule.waitForIdle()
            composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
        searchField.assertIsDisplayed().assertIsFocused()
    }

    @Test
    fun theButtonOpensAllAppsWithoutTheKeyboard() {
        composeRule.onNodeWithContentDescription(string(R.string.drawer_all_apps)).performClick()
        composeRule.waitForIdle()
        searchField.assertIsDisplayed().assertIsNotFocused()
    }

    private fun pressHome() {
        composeRule.runOnUiThread {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(composeRule.activity, home)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun homeClosesTheDrawer() {
        swipeUpFromTheBottomBar()
        searchField.assertIsDisplayed()

        pressHome()
        searchField.assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.dashboard)).assertIsDisplayed()
    }

    /** Some apps leave the home screen in view: a small window, or a button that only does something. */
    @Test
    fun theDrawerIsGoneAfterAnAppThatDidNotCoverIt() {
        swipeUpFromTheBottomBar()
        with(composeRule.activityRule.scenario) {
            moveToState(Lifecycle.State.STARTED)
            moveToState(Lifecycle.State.RESUMED)
        }
        composeRule.waitForIdle()
        searchField.assertDoesNotExist()
    }

    /** The assistant, for one, is a window in front of the home screen rather than another app. */
    @Test
    fun homeClosesTheDrawerAlsoBehindAnotherWindow() {
        swipeUpFromTheBottomBar()
        val window = composeRule.runOnUiThread { Dialog(composeRule.activity).apply { show() } }
        composeRule.waitUntil(5_000) { !composeRule.activity.hasWindowFocus() }

        pressHome()
        composeRule.runOnUiThread { window.dismiss() }
        composeRule.waitForIdle()
        searchField.assertDoesNotExist()
    }

    /** Android starts the activity again when the phone is folded or unfolded. */
    @Test
    fun unfoldingThePhoneKeepsTheSearch() {
        swipeUpFromTheBottomBar()
        searchField.performTextInput("s")

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        assertEquals("s", searchText())
        composeRule.onNode(isSelected()).assertIsDisplayed()
    }

    @Test
    fun theNextSearchStartsEmptyAlsoWhenThePhoneWasUnfoldedInAnotherApp() {
        swipeUpFromTheBottomBar()
        searchField.performTextInput("s")

        with(composeRule.activityRule.scenario) {
            moveToState(Lifecycle.State.CREATED)
            recreate()
            moveToState(Lifecycle.State.RESUMED)
        }
        composeRule.waitForIdle()
        searchField.assertDoesNotExist()
        swipeUpFromTheBottomBar()
        assertEquals("", searchText())
    }

    private fun searchText(): String =
        searchField.fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /** With the keyboard of the device, so that it covers how the window and the layout work together. */
    @Test
    fun theKeyboardCoversNeitherTheSearchFieldNorTheBestMatch() {
        swipeUpFromTheBottomBar()
        assumeTrue("The device shows no keyboard on its screen", keyboardComesUp())
        // Every Android device has an app called Settings.
        searchField.performTextInput("s")

        composeRule.waitUntil("the best match is above the field and the field above the keyboard", 5_000) {
            val match = composeRule.onNode(isSelected()).fetchSemanticsNode().boundsInWindow
            val field = searchField.fetchSemanticsNode().boundsInWindow
            match.height > 0 && match.bottom <= field.top && field.bottom <= keyboardTop()
        }
    }

    private fun keyboardComesUp(): Boolean = runCatching {
        composeRule.waitUntil(5_000) { keyboardTop() < composeRule.activity.window.decorView.height }
    }.isSuccess

    /** Where the keyboard is, or is going to be when it is still sliding in. */
    private fun keyboardTop(): Int {
        val window = composeRule.activity.window.decorView
        val keyboard = ViewCompat.getRootWindowInsets(window)?.getInsets(WindowInsetsCompat.Type.ime())
        return window.height - (keyboard?.bottom ?: 0)
    }
}
