package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.HomeList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The self-organizing list: two rows of icons, or a line for every app where there is room. */
class HomeListPanelTest : ComposeUiTest() {

    private val launched = mutableListOf<String>()
    private var accessRequests = 0
    private var list by mutableStateOf(HomeList<AppTile>())
    private var needsUsageAccess by mutableStateOf(false)

    private val likely = listOf("Maps", "Music", "Notes", "News", "Weather")
    private val recent = listOf("Mail", "Phone", "Photos", "Chat", "Clock")
    private val full = HomeList(likely = tiles(likely), recent = tiles(recent))

    private fun tiles(labels: List<String>) = labels.map { label -> testTile(label) { launched += label } }

    private fun setPanel(named: Boolean = false) = setContentAtWidth(360) {
        HomeListPanel(
            list = list,
            loading = false,
            needsUsageAccess = needsUsageAccess,
            appMenu = { app -> listOf(MenuAction(R.string.category_remove_widget, labelArgument = app.label) {}) },
            onAllowUsageAccess = { accessRequests++ },
            named = named,
            modifier = Modifier.testTag(PANEL).then(if (named) Modifier.height(NamedListMinHeight) else Modifier),
        )
    }

    private fun top(label: String) = composeRule.onNodeWithText(label).fetchSemanticsNode().positionInRoot.y

    private fun panelHeight(): Int {
        composeRule.waitForIdle()
        return composeRule.onNodeWithTag(PANEL).fetchSemanticsNode().size.height
    }

    @Test
    fun likelyAppsAreInOneRowAndRecentAppsInTheNext() {
        list = full
        setPanel()

        assertEquals("One row of likely apps", 1, likely.map(::top).distinct().size)
        assertEquals("One row of recent apps", 1, recent.map(::top).distinct().size)
        assertTrue(top(string(R.string.home_list_likely)) < top("Maps"))
        assertTrue(top("Maps") < top(string(R.string.home_list_recent)))
        assertTrue(top(string(R.string.home_list_recent)) < top("Mail"))
        val lefts = likely.map { composeRule.onNodeWithText(it).leftPx() }
        assertEquals("In order", lefts.sorted(), lefts)
    }

    @Test
    fun withRoomEveryAppHasItsOwnLine() {
        list = full
        setPanel(named = true)

        val tops = (likely + recent).map { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed()
            top(label)
        }
        assertEquals("One below the other", tops.distinct().sorted(), tops)
    }

    @Test
    fun aTapOpensTheAppAndALongPressItsMenu() {
        list = full
        setPanel()

        composeRule.onNodeWithText("Music").performClick()
        assertEquals(listOf("Music"), launched)

        composeRule.onNodeWithText("Photos").performTouchInput { longClick() }
        composeRule.onNodeWithText("Remove Photos").assertIsDisplayed()
        assertEquals("The long-press opened nothing", listOf("Music"), launched)
    }

    @Test
    fun thePanelKeepsItsSizeWhateverIsInIt() {
        setPanel()
        val empty = panelHeight()

        list = HomeList(recent = tiles(recent.take(2)))
        assertEquals(empty, panelHeight())
        list = full
        assertEquals(empty, panelHeight())
        needsUsageAccess = true
        assertEquals(empty, panelHeight())
        list = HomeList(recent = tiles(recent))
        assertEquals(empty, panelHeight())
    }

    @Test
    fun withoutUsageAccessItAsksForItAndStillShowsRecentApps() {
        list = HomeList(recent = tiles(recent))
        needsUsageAccess = true
        setPanel()

        composeRule.onNodeWithText("Mail").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.usage_access_prompt)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.usage_access_allow)).performClick()
        assertEquals(1, accessRequests)
    }

    @Test
    fun withoutUsageAccessGuessesTakeThePlaceOfTheQuestionButItCanStillBeAllowed() {
        // Launches from the home screen are known without access, so there can be guesses too.
        list = full
        needsUsageAccess = true
        setPanel()

        composeRule.onNodeWithText("Maps").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.usage_access_prompt)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.usage_access_link)).performClick()
        assertEquals(1, accessRequests)

        needsUsageAccess = false
        composeRule.onNodeWithText(string(R.string.usage_access_link)).assertDoesNotExist()
    }

    @Test
    fun aNewPhoneIsToldWhatWillShowUp() {
        setPanel()
        assertEquals(2, composeRule.onAllNodesWithText(string(R.string.home_list_empty)).fetchSemanticsNodes().size)
    }

    private companion object {
        const val PANEL = "home_list_panel"
    }
}
