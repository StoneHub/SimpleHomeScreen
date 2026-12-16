package com.stonecode.simplehomescreen.domain

import com.stonecode.simplehomescreen.storage.DashboardFlowOperations
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.WidgetSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardFlowLayoutTest {

    private data class FakeWidget(val id: String, val size: WidgetSize)

    @Test
    fun smallWidgetKeepsFixedHeightWhileAppsReflowAroundItOnZoom() {
        val widgets = listOf(FakeWidget("w1", WidgetSize.SMALL))
        val apps = (1..10).map { "app$it" }

        // Large icons: 4 columns, 96dp row height -> 2 side columns x 1 side row = 2 side apps.
        val largeBands = buildDashboardFlowBands(widgets, { it.size }, apps, columns = 4, appRowHeightDp = 96f)
        val largeWidgetBand = largeBands[0] as FlowBand.SmallWidgetWithApps
        assertEquals(WIDGET_SMALL_HEIGHT_DP, largeWidgetBand.heightDp)
        assertEquals(2, largeWidgetBand.sideColumns)
        assertEquals(1, largeWidgetBand.sideRows)
        assertEquals(listOf("app1", "app2"), largeWidgetBand.sideApps)
        assertEquals(3, largeBands.size) // 1 widget band + 2 rows of 4 apps below

        // Medium icons: 5 columns, 86dp row height -> 2 side columns x 2 side rows = 4 side apps.
        val mediumBands = buildDashboardFlowBands(widgets, { it.size }, apps, columns = 5, appRowHeightDp = 86f)
        val mediumWidgetBand = mediumBands[0] as FlowBand.SmallWidgetWithApps
        assertEquals(WIDGET_SMALL_HEIGHT_DP, mediumWidgetBand.heightDp)
        assertEquals(2, mediumWidgetBand.sideColumns)
        assertEquals(2, mediumWidgetBand.sideRows)
        assertEquals(listOf("app1", "app2", "app3", "app4"), mediumWidgetBand.sideApps)
        assertEquals(3, mediumBands.size) // 1 widget band + 5 apps + 1 app

        // Small icons: 6 columns, 76dp row height -> 3 side columns x 2 side rows = 6 side apps.
        val smallBands = buildDashboardFlowBands(widgets, { it.size }, apps, columns = 6, appRowHeightDp = 76f)
        val smallWidgetBand = smallBands[0] as FlowBand.SmallWidgetWithApps
        assertEquals(WIDGET_SMALL_HEIGHT_DP, smallWidgetBand.heightDp)
        assertEquals(3, smallWidgetBand.sideColumns)
        assertEquals(2, smallWidgetBand.sideRows)
        assertEquals(listOf("app1", "app2", "app3", "app4", "app5", "app6"), smallWidgetBand.sideApps)
        assertEquals(2, smallBands.size) // 1 widget band + 1 row of 4 remaining apps
    }

    @Test
    fun consecutiveSmallWidgetsPairSideBySideAndPushAppsBelow() {
        val widgets = listOf(
            FakeWidget("w1", WidgetSize.SMALL),
            FakeWidget("w2", WidgetSize.SMALL),
        )
        val apps = listOf("a", "b", "c", "d", "e")
        val bands = buildDashboardFlowBands(widgets, { it.size }, apps, columns = 5, appRowHeightDp = 86f)

        assertEquals(2, bands.size)
        val pair = bands[0] as FlowBand.WidgetPair
        assertEquals("w1", pair.left.id)
        assertEquals("w2", pair.right.id)
        assertEquals(WIDGET_SMALL_HEIGHT_DP, pair.heightDp)
        assertEquals(FlowBand.AppRow(apps, 5), bands[1])
    }

    @Test
    fun mediumAndLargeWidgetsSpanFullWidthAndPreserveFixedHeights() {
        val widgets = listOf(
            FakeWidget("m", WidgetSize.MEDIUM),
            FakeWidget("l", WidgetSize.LARGE),
        )
        val bands = buildDashboardFlowBands(widgets, { it.size }, listOf("a"), columns = 4, appRowHeightDp = 86f)

        assertEquals(3, bands.size)
        assertEquals(FlowBand.FullWidget(widgets[0], WIDGET_MEDIUM_HEIGHT_DP), bands[0])
        assertEquals(FlowBand.FullWidget(widgets[1], WIDGET_LARGE_HEIGHT_DP), bands[1])
        assertEquals(FlowBand.AppRow(listOf("a"), 4), bands[2])
    }

    @Test
    fun inferWidgetSizeUsesTargetCellsFirstThenDpFallback() {
        assertEquals(WidgetSize.SMALL, inferWidgetSize(110, 110, targetCellWidth = 2, targetCellHeight = 2))
        assertEquals(WidgetSize.MEDIUM, inferWidgetSize(110, 110, targetCellWidth = 4, targetCellHeight = 2))
        assertEquals(WidgetSize.LARGE, inferWidgetSize(110, 110, targetCellWidth = 4, targetCellHeight = 4))
        assertEquals(WidgetSize.SMALL, inferWidgetSize(140, 140))
        assertEquals(WidgetSize.MEDIUM, inferWidgetSize(260, 120))
        assertEquals(WidgetSize.LARGE, inferWidgetSize(260, 260))
    }

    @Test
    fun flowOperationsAddWidgetsAndAppsWithoutFullRejectionsAndSupportReorderAndResize() {
        val app1 = AppId("com.example.a/.Main", 0)
        val app2 = AppId("com.example.b/.Main", 0)
        var items: List<DashboardItem> = emptyList()

        items = assertNotNullReturn(DashboardFlowOperations.pinApp(items, page = 0, appId = app1))
        items = assertNotNullReturn(DashboardFlowOperations.pinApp(items, page = 0, appId = app2))
        assertNull(DashboardFlowOperations.pinApp(items, page = 0, appId = app1))

        items = DashboardFlowOperations.addWidget(items, page = 0, appWidgetId = 10, provider = "p/1", size = WidgetSize.SMALL)
        items = DashboardFlowOperations.addWidget(items, page = 0, appWidgetId = 11, provider = "p/2", size = WidgetSize.MEDIUM)
        assertEquals(4, items.size)

        // Resize widget 10 from SMALL to LARGE.
        items = assertNotNullReturn(DashboardFlowOperations.setWidgetSize(items, "widget:10", WidgetSize.LARGE))
        val w10 = items.filterIsInstance<DashboardItem.Widget>().first { it.id == "widget:10" }
        assertEquals(WidgetSize.LARGE, w10.widgetSize)

        // Reorder widgets: move widget 11 earlier.
        items = assertNotNullReturn(DashboardFlowOperations.reorderItem(items, "widget:11", delta = -1))
        assertEquals(
            listOf("widget:11", "widget:10"),
            items.filterIsInstance<DashboardItem.Widget>().map { it.id },
        )

        // Move app2 to page 1.
        items = assertNotNullReturn(DashboardFlowOperations.moveToPage(items, "app:0:com.example.b/.Main", targetPage = 1))
        val movedApp = items.first { it.id == "app:0:com.example.b/.Main" }
        assertEquals(1, movedApp.position.page)
    }

    @Test
    fun rankFrequencyAppsOrdersByFrequencyAndExcludesPinnedAndDocked() {
        val now = 1_000_000_000L
        val a = AppUsage(AppId("com.a/.Main", 0), "Alpha", lastUsedAtMillis = now - 60_000, launchCount = 2)
        val b = AppUsage(AppId("com.b/.Main", 0), "Beta", lastUsedAtMillis = now - 3_600_000, launchCount = 25)
        val c = AppUsage(AppId("com.c/.Main", 0), "Gamma", lastUsedAtMillis = now - 10_000, launchCount = 15)
        val pinned = AppUsage(AppId("com.pinned/.Main", 0), "Pinned", lastUsedAtMillis = now, launchCount = 100)

        val ranked = rankFrequencyApps(
            apps = listOf(a, b, c, pinned),
            excluded = listOf(pinned.appId),
            nowMillis = now,
            usageEnabled = true,
        )

        assertEquals(listOf(b.appId, c.appId, a.appId), ranked.map { it.appId })

        // Without usage access, falls back to alphabetical order.
        val fallback = rankFrequencyApps(
            apps = listOf(c, a, b),
            excluded = emptyList(),
            nowMillis = now,
            usageEnabled = false,
        )
        assertEquals(listOf(a.appId, b.appId, c.appId), fallback.map { it.appId })
        assertTrue(fallback.size == 3)
    }

    private fun <T> assertNotNullReturn(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
