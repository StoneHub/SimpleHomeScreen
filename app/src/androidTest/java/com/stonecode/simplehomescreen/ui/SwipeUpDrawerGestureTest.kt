package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.HomeList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Swiping up opens the app drawer from anywhere on the home screen.
 *
 * [HomeSurface] lays out the pieces the way HomeScreen does, from the same production parts: a
 * column carrying [drawerSwipe], a title, a pager of vertically scrolling pages with the real
 * [HomeListPanel] below them, the real [BottomDock], the real [CategoryStrip], and the real
 * [AppDrawer] opened by the swipe. Only the view model is missing. [HomeScreenTest] checks the
 * wiring in the real activity.
 */
class SwipeUpDrawerGestureTest : ComposeUiTest() {

    private val dockApps = listOf("Camera", "Chrome", "Clock", "Contacts", "Messages", "Phone").map { testTile(it) }
    private val strip = listOf(
        StripEntry("Dashboard", DashboardStripIcon),
        StripEntry("Games", categoryIcon(CategoryId("games"))),
        StripEntry("Media", categoryIcon(CategoryId("media"))),
    )

    private val drawer = DrawerState()
    private var selectedTab by mutableIntStateOf(0)
    private val pageScroll = ScrollState(0)

    /**
     * [pageContentHeight] is how tall the page's content is; null makes it exactly one pixel
     * taller than the page, which is what rounding does to the real dashboard on some screens.
     */
    @Composable
    private fun HomeSurface(pageContentHeight: Dp?, editing: Boolean = false) {
        val swipe = rememberDrawerSwipe(
            // Without a keyboard, which would only slow these tests down.
            onOpen = { drawer.open(DrawerMode.BROWSE) },
        )
        Column(Modifier.fillMaxSize().drawerSwipe(swipe, enabled = !editing)) {
            Text("Page title", Modifier.fillMaxWidth().padding(20.dp).testTag(TITLE))
            HorizontalPager(
                state = rememberPagerState { 2 },
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                Column {
                    // DashboardPage and CategoryPage both scroll vertically inside the pager.
                    BoxWithConstraints(Modifier.weight(1f).testTag(PAGE)) {
                        val contentHeight = pageContentHeight
                            ?: with(LocalDensity.current) { (constraints.maxHeight + 1).toDp() }
                        Column(Modifier.fillMaxSize().verticalScroll(pageScroll)) {
                            Spacer(Modifier.fillMaxWidth().height(contentHeight - 1.dp))
                            Spacer(Modifier.fillMaxWidth().height(1.dp).testTag(PAGE_END))
                        }
                    }
                    HomeListPanel(
                        list = HomeList(likely = listOf(testTile("Maps"))),
                        loading = false,
                        needsUsageAccess = false,
                        appMenu = { emptyList() },
                        onAllowUsageAccess = {},
                    )
                }
            }
            BottomDock(apps = dockApps, appMenu = { emptyList() })
            CategoryStrip(
                entries = strip,
                selected = selectedTab,
                enabled = !editing,
                onSelect = { selectedTab = it },
            )
        }
        AppDrawer(
            state = drawer,
            apps = dockApps,
            suggestions = emptyList(),
            timesOpened = { 0 },
            appMenu = { emptyList() },
            moreMenu = { emptyList() },
            onOpenSettings = {},
        )
    }

    private fun setHome(pageContentHeight: Dp? = 100.dp, editing: Boolean = false) {
        selectedTab = 0
        setContentThemed { HomeSurface(pageContentHeight, editing) }
    }

    private fun assertDrawerOpen() {
        composeRule.waitForIdle()
        assertTrue("The swipe should have opened the drawer", drawer.isOpen)
        composeRule.onNodeWithText(string(R.string.search_hint)).assertIsDisplayed()
    }

    private fun assertDrawerClosed() {
        composeRule.waitForIdle()
        assertFalse("The drawer should have stayed closed", drawer.isOpen)
        composeRule.onNodeWithText(string(R.string.search_hint)).assertDoesNotExist()
    }

    @Test
    fun swipeUpFromADockIconOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithContentDescription("Chrome").swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpFromACategoryStripTabOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithContentDescription("Games").swipeUpFromCenter()
        assertDrawerOpen()
        assertEquals("The swipe must not also select the tab", 0, selectedTab)
    }

    @Test
    fun swipeUpFromTheSelectedCategoryStripTabOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithText("Dashboard").swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpFromAPageThatFitsOpensTheDrawer() {
        setHome(pageContentHeight = 100.dp)
        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpFromTheAppListOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithText("Maps").swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpFromThePageTitleOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithTag(TITLE).swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun swipeUpOnAPageThatScrollsScrollsItAndLeavesTheDrawerClosed() {
        setHome(pageContentHeight = 4000.dp)
        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter()
        assertDrawerClosed()
        assertTrue("The page should have scrolled instead", pageScroll.value > 0)
    }

    @Test
    fun swipeUpOnAPageAlreadyAtItsEndOpensTheDrawer() {
        setHome(pageContentHeight = 4000.dp)
        composeRule.onNodeWithTag(PAGE_END).performScrollTo()
        composeRule.waitForIdle()
        assertEquals("Precondition: the page is at its end", pageScroll.maxValue, pageScroll.value)

        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter()
        assertDrawerOpen()
    }

    /** The real dashboard's grid can round to a pixel more than its page; that must not matter. */
    @Test
    fun swipeUpOnAPageOnePixelTallerThanItsViewportOpensTheDrawer() {
        setHome(pageContentHeight = null)
        composeRule.waitForIdle()
        assertTrue(
            "Precondition: the page can scroll by a pixel or two, got ${pageScroll.maxValue}",
            pageScroll.maxValue in 1..2,
        )

        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter()
        assertDrawerOpen()
    }

    @Test
    fun shortDragOnAPageBelowTheThresholdDoesNotOpenTheDrawer() {
        setHome()
        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter(distance = 20.dp)
        assertDrawerClosed()
    }

    @Test
    fun shortDragBelowTheThresholdDoesNotOpenTheDrawer() {
        setHome()
        // 20dp of travel is past touch slop but short of the 32dp the swipe needs.
        composeRule.onNodeWithContentDescription("Games").swipeUpFromCenter(distance = 20.dp)
        assertDrawerClosed()
    }

    @Test
    fun swipeDownNeverOpensTheDrawer() {
        setHome()
        composeRule.onNodeWithContentDescription("Chrome").swipeDownFromCenter()
        assertDrawerClosed()
        composeRule.onNodeWithTag(PAGE).swipeDownFromCenter()
        assertDrawerClosed()
    }

    @Test
    fun sidewaysSwipeOnTheStripDoesNotOpenTheDrawer() {
        setHome()
        composeRule.onNodeWithContentDescription("Media").performTouchInput {
            swipe(start = center, end = center - Offset(150.dp.toPx(), 0f), durationMillis = 200)
        }
        assertDrawerClosed()
    }

    /**
     * Nothing here can scroll sideways in the direction of the swipe: the pager is on its first
     * page, the strip's tabs all fit, and the dock never scrolls. So nothing uses the swipe up,
     * and only its direction says it was not meant for the drawer.
     */
    @Test
    fun sidewaysSwipeThatDriftsUpDoesNotOpenTheDrawerWhereNothingScrollsSideways() {
        setHome()
        val towardsTheStart = SidewaysWithDrift
        val towardsTheEnd = Offset(-SidewaysWithDrift.x, SidewaysWithDrift.y)

        composeRule.onNodeWithTag(PAGE).swipeFromCenterBy(towardsTheStart)
        assertDrawerClosed()
        composeRule.onNodeWithContentDescription("Media").swipeFromCenterBy(towardsTheEnd)
        assertDrawerClosed()
        composeRule.onNodeWithContentDescription("Games").swipeFromCenterBy(towardsTheStart)
        assertDrawerClosed()
        composeRule.onNodeWithContentDescription("Chrome").swipeFromCenterBy(towardsTheStart)
        assertDrawerClosed()
        composeRule.onNodeWithTag(TITLE).swipeFromCenterBy(towardsTheEnd)
        assertDrawerClosed()
    }

    @Test
    fun swipeUpThatDriftsALittleSidewaysStillOpensTheDrawerFromAPage() {
        setHome()
        composeRule.onNodeWithTag(PAGE).swipeFromCenterBy(UpWithDrift)
        assertDrawerOpen()
    }

    @Test
    fun swipeUpThatDriftsALittleSidewaysStillOpensTheDrawerFromTheDock() {
        setHome()
        composeRule.onNodeWithContentDescription("Chrome").swipeFromCenterBy(UpWithDrift)
        assertDrawerOpen()
    }

    @Test
    fun swipeUpThatDriftsALittleSidewaysStillOpensTheDrawerFromTheStrip() {
        setHome()
        composeRule.onNodeWithContentDescription("Games").swipeFromCenterBy(UpWithDrift)
        assertDrawerOpen()
    }

    /** A finger-speed swipe from the middle of the node by [dp], given in dp; up is negative y. */
    private fun SemanticsNodeInteraction.swipeFromCenterBy(dp: Offset) {
        performTouchInput {
            swipe(start = center, end = center + Offset(dp.x.dp.toPx(), dp.y.dp.toPx()), durationMillis = 200)
        }
    }

    @Test
    fun tappingAStripTabStillSelectsIt() {
        setHome()
        composeRule.onNodeWithContentDescription("Games").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selectedTab)
        composeRule.onNodeWithText("Games").assertIsSelected()
        assertDrawerClosed()
    }

    @Test
    fun swipeUpDoesNothingWhileTheDashboardIsBeingEdited() {
        setHome(editing = true)
        composeRule.onNodeWithContentDescription("Chrome").swipeUpFromCenter()
        assertDrawerClosed()
        composeRule.onNodeWithTag(PAGE).swipeUpFromCenter()
        assertDrawerClosed()
    }

    private companion object {
        const val TITLE = "home_title"
        const val PAGE = "home_page"
        const val PAGE_END = "home_page_end"

        /** A page swipe with a thumb's arc in it: 60dp of upward drift, enough to pass the threshold. */
        val SidewaysWithDrift = Offset(250f, -60f)
        val UpWithDrift = Offset(40f, -200f)
    }
}
