package com.stonecode.simplehomescreen.ui

import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import com.stonecode.simplehomescreen.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app drawer: every app with the suggestions above them, the search that takes their place,
 * and the ways to close it. [HomeScreenTest] checks it with the device's own keyboard.
 */
class AppDrawerTest : ComposeUiTest() {

    private val launched = mutableListOf<String>()
    private val apps = listOf("Alpha", "Beta", "Calendar", "Camera", "Google Calendar").map { label ->
        testTile(label) { launched += label }
    }
    private val drawer = DrawerState()
    private lateinit var view: View

    private fun setDrawer(
        openAs: DrawerMode = DrawerMode.BROWSE,
        suggestions: List<AppTile> = emptyList(),
        timesOpened: (AppTile) -> Int = { 0 },
        widthDp: Int = 360,
        heightDp: Int? = null,
    ) {
        drawer.open(openAs)
        setContentAtWidth(widthDp, heightDp) {
            view = LocalView.current
            AppDrawer(
                state = drawer,
                apps = apps,
                suggestions = suggestions,
                timesOpened = timesOpened,
                appMenu = { emptyList() },
                moreMenu = { emptyList() },
                onOpenSettings = {},
            )
        }
    }

    private val field get() = composeRule.onNode(hasSetTextAction())

    private fun SemanticsNodeInteraction.bounds(): Rect = fetchSemanticsNode().boundsInRoot

    private fun type(text: String) {
        field.performTextInput(text)
        composeRule.waitForIdle()
    }

    /** Tells the drawer that a keyboard covers this much of the bottom, whatever the device shows. */
    private fun coverBottom(heightPx: Int) {
        composeRule.runOnUiThread {
            val keyboard = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, heightPx))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, keyboard)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun suggestionsAreAboveTheAppsUntilTheUserTypes() {
        setDrawer(suggestions = listOf(testTile("Suggested")))
        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertIsDisplayed()
        composeRule.onNodeWithText("Suggested").assertIsDisplayed()
        composeRule.onNodeWithText("Alpha").assertIsDisplayed()

        type("alp")

        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
        composeRule.onNodeWithText("Beta").assertDoesNotExist()
        composeRule.onNodeWithText("Suggested").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertDoesNotExist()
    }

    @Test
    fun noSuggestionsSectionWhenThereAreNone() {
        setDrawer()
        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertDoesNotExist()
    }

    @Test
    fun suggestionsFillWholeRowsOnly() {
        // Four columns at this width, so the fifth would be alone in its row.
        setDrawer(suggestions = (1..5).map { testTile("Suggested $it") })
        composeRule.onNodeWithText("Suggested 4").assertIsDisplayed()
        composeRule.onNodeWithText("Suggested 5").assertDoesNotExist()
    }

    @Test
    fun theBestMatchIsHighlightedInTheRowNextToTheFieldAndSearchOpensIt() {
        setDrawer(timesOpened = { if (it.label == "Camera") 9 else 0 })
        type("ca")

        val best = composeRule.onNodeWithText("Camera").assertIsSelected()
        // Three matches fit in one row, and that row is the one right above the field.
        val rowHeight = best.bounds().height
        listOf("Camera", "Calendar", "Google Calendar").forEach { label ->
            val gap = field.bounds().top - composeRule.onNodeWithText(label).bounds().bottom
            assertTrue("$label is $gap px above the field", gap >= 0 && gap < rowHeight)
        }
        assertTrue(best.leftPx() < composeRule.onNodeWithText("Calendar").leftPx())

        field.performImeAction()
        assertEquals(listOf("Camera"), launched)
    }

    @Test
    fun searchWithoutAMatchSaysSoAndOpensNothing() {
        setDrawer()
        type("zzz")
        composeRule.onNodeWithText(string(R.string.search_no_results)).assertIsDisplayed()

        field.performImeAction()
        assertEquals(emptyList<String>(), launched)
    }

    @Test
    fun aSwipeOpensItReadyToTypeAndTheButtonDoesNot() {
        setDrawer(openAs = DrawerMode.BROWSE)
        field.assertIsNotFocused()

        drawer.close()
        composeRule.waitForIdle()
        drawer.open(DrawerMode.SEARCH)
        composeRule.waitForIdle()
        field.assertIsFocused()
    }

    @Test
    fun itForgetsTheSearchWhenItCloses() {
        setDrawer()
        type("ca")
        drawer.close()
        composeRule.waitForIdle()
        field.assertDoesNotExist()

        drawer.open(DrawerMode.BROWSE)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
        composeRule.onNode(isSelected()).assertDoesNotExist()
    }

    @Test
    fun backClosesIt() {
        setDrawer()
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertFalse(drawer.isOpen)
    }

    @Test
    fun draggingItDownClosesItButANudgeDoesNot() {
        setDrawer()
        val title = composeRule.onNodeWithText(string(R.string.drawer_all_apps))
        val top = title.bounds().top

        title.swipeDownFromCenter(distance = 40.dp)
        composeRule.waitForIdle()
        assertTrue(drawer.isOpen)
        assertEquals("It springs back", top, title.bounds().top, 1f)

        title.swipeDownFromCenter(distance = 300.dp)
        composeRule.waitForIdle()
        assertFalse(drawer.isOpen)
        title.assertDoesNotExist()
    }

    @Test
    fun theFieldAndTheAppsStayAboveTheKeyboard() {
        setDrawer(widthDp = 360, heightDp = 780)
        val before = field.bounds()
        val keyboard = (view.width * 300 / 360f).toInt()
        coverBottom(keyboard)

        val screenBottom = view.width * 780 / 360f
        assertTrue("The field moved up from $before", field.bounds().bottom <= screenBottom - keyboard)
        assertTrue(composeRule.onNodeWithText("Alpha").bounds().bottom <= field.bounds().top)
        composeRule.onNodeWithText(string(R.string.drawer_all_apps)).assertIsDisplayed()
    }

    /** On its side, a phone has less than 200dp left above the keyboard: enough for one row. */
    @Test
    fun onAPhoneOnItsSideTheAppsAreBesideTheField() {
        setDrawer(widthDp = 840, heightDp = 360)
        val keyboard = (view.width * 200 / 840f).toInt()
        coverBottom(keyboard)

        val keyboardTop = view.width * 360 / 840f - keyboard
        val app = composeRule.onNodeWithText("Alpha").assertIsDisplayed().bounds()
        assertTrue("The app is above the keyboard", app.bottom <= keyboardTop)
        assertTrue("The field is above the keyboard", field.bounds().bottom <= keyboardTop)
        assertTrue("They are side by side", app.left >= field.bounds().right && app.top < field.bounds().bottom)
        composeRule.onNodeWithText(string(R.string.drawer_all_apps)).assertDoesNotExist()
    }
}
