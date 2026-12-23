package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetHost
import com.stonecode.simplehomescreen.widgets.WidgetTile
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** A long-press opens the menu of what is under the finger: an app, or the page around it. */
class LongPressMenuTest : ComposeUiTest() {

    private var launches = 0
    private var infosOpened = 0

    @Before
    fun setPage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val widgets = WidgetController(context, AppWidgetManager.getInstance(context), WidgetHost(context))
        setContentThemed {
            EmptySpaceMenu(
                actions = { listOf(MenuAction(R.string.dashboard_edit) {}) },
                modifier = Modifier.fillMaxSize().testTag(PAGE),
            ) {
                Column {
                    Box(Modifier.width(90.dp)) {
                        AppCell(
                            app = testTile("Camera") { launches++ },
                            menu = { listOf(MenuAction(R.string.app_info) { infosOpened++ }) },
                            iconSize = 54.dp,
                        )
                    }
                    // There is no widget with this number, so the tile shows a name instead. It
                    // treats touches the same way for every widget.
                    WidgetTile(widgets, appWidgetId = -1, provider = null, DpSize(200.dp, 120.dp), Modifier.testTag(WIDGET))
                }
            }
        }
    }

    private val pageMenu get() = composeRule.onNodeWithText(string(R.string.dashboard_edit))
    private val appMenu get() = composeRule.onNodeWithText(string(R.string.app_info))

    @Test
    fun emptySpaceOpensTheMenuOfThePage() {
        composeRule.onNodeWithTag(PAGE).performTouchInput { longClick(Offset(centerX, bottom - 100f)) }
        pageMenu.assertIsDisplayed()
        appMenu.assertDoesNotExist()
    }

    @Test
    fun anAppOpensItsOwnMenu() {
        composeRule.onNodeWithText("Camera").performTouchInput { longClick() }
        appMenu.assertIsDisplayed()
        pageMenu.assertDoesNotExist()

        appMenu.performClick()
        composeRule.waitForIdle()
        assertEquals(1, infosOpened)
        appMenu.assertDoesNotExist()
        assertEquals("Neither the long-press nor the menu opens the app", 0, launches)
    }

    @Test
    fun aWidgetKeepsTheLongPressForItself() {
        composeRule.onNodeWithTag(WIDGET).performTouchInput { longClick() }
        composeRule.waitForIdle()
        pageMenu.assertDoesNotExist()
    }

    private companion object {
        const val PAGE = "page"
        const val WIDGET = "widget"
    }
}
