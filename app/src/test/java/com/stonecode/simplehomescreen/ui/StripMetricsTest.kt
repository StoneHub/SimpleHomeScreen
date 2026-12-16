package com.stonecode.simplehomescreen.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class StripMetricsTest {
    @Test
    fun moreVisibleTabsProducesCompactTabsAndFewerProducesWiderTabs() {
        val wide = computeStripMetrics(availableWidthDp = 300f, visibleTabs = 4)
        val medium = computeStripMetrics(availableWidthDp = 300f, visibleTabs = 6)
        val dense = computeStripMetrics(availableWidthDp = 300f, visibleTabs = 10)

        assertTrue(wide.unselectedWidthDp > medium.unselectedWidthDp)
        assertTrue(medium.unselectedWidthDp > dense.unselectedWidthDp)
        assertTrue(wide.iconDp >= medium.iconDp)
        assertTrue(medium.iconDp >= dense.iconDp)
    }

    @Test
    fun requestedVisibleTabsApproximatelyFitWithinAvailableWidth() {
        val available = 300f
        for (tabs in 4..9) {
            val metrics = computeStripMetrics(available, tabs)
            val totalWidth = (tabs - 1) * metrics.unselectedWidthDp +
                (metrics.unselectedWidthDp + metrics.labelMaxWidthDp) +
                (tabs - 1) * metrics.spacingDp
            assertTrue(
                "Expected $tabs tabs ($totalWidth dp) to fit within $available dp",
                totalWidth <= available + 2f,
            )
        }
    }
}
