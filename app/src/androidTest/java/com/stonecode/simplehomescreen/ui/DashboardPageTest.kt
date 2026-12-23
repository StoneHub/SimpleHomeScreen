package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.HomeList
import com.stonecode.simplehomescreen.storage.DashboardFlowOperations
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetHost
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two parts of the home screen: what the user pinned, and the list that organizes itself. */
class DashboardPageTest : ComposeUiTest() {

    private val pinned = testTile("Pinned")
    private val suggested = testTile("Suggested")
    private val state = HomeState(
        workspace = Workspace(
            dashboardItems = checkNotNull(DashboardFlowOperations.pinApp(emptyList(), page = 0, pinned.appId)),
        ),
        apps = listOf(pinned, suggested).associateBy { it.appId },
        loading = false,
        homeList = HomeList(likely = listOf(suggested)),
    )

    private fun setPage(state: HomeState, widthDp: Int = 360, heightDp: Int = 600, editor: DashboardEditor? = null) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val widgets = WidgetController(context, AppWidgetManager.getInstance(context), WidgetHost(context))
        setContentAtWidth(widthDp, heightDp) {
            DashboardPage(
                state = state,
                page = 0,
                title = null,
                columns = 5,
                iconSize = IconSize.MEDIUM,
                onIconSize = {},
                editor = editor,
                widgets = widgets,
                appMenu = { listOf(MenuAction(R.string.dashboard_remove_app) {}) },
                pageMenu = { emptyList() },
                onAllowUsageAccess = {},
            )
        }
    }

    private fun bounds(label: String): Rect =
        composeRule.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot

    @Test
    fun onANarrowScreenTheAppListIsBelowThePins() {
        setPage(state)
        assertTrue(bounds("Pinned").bottom <= bounds("Suggested").top)
    }

    @Test
    fun theAppListIsOnTopWhenThePinsAreAtTheBottom() {
        setPage(state.copy(workspace = state.workspace.copy(dashboardPinnedBottomPages = setOf(0))))
        assertTrue(bounds("Suggested").bottom <= bounds("Pinned").top)
    }

    @Test
    fun onAWideScreenTheAppListIsBesideThePins() {
        setPage(state, widthDp = 750, heightDp = 700)
        assertTrue(bounds("Pinned").right <= bounds("Suggested").left)
    }

    @Test
    fun theAppListIsGoneWhileTheDashboardIsEdited() {
        val editor = DashboardEditor(selectedId = null, onSelect = {}, onWidgetSize = { _, _ -> }, onReorder = { _, _ -> }, onRemove = {})
        setPage(state.copy(dashboardDraft = state.workspace.dashboardItems), editor = editor)
        composeRule.onNodeWithText("Suggested").assertDoesNotExist()
    }

    @Test
    fun thePinOfAnUninstalledAppStaysAndATapOffersToRemoveIt() {
        setPage(state.copy(apps = emptyMap(), homeList = HomeList()))
        composeRule.onNodeWithText("example.Pinned").performClick()
        composeRule.onNodeWithText(string(R.string.dashboard_remove_app)).assertIsDisplayed()
    }
}
