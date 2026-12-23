package com.stonecode.simplehomescreen.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSortOrderTest {
    private val now = 10L * 24 * 60 * 60 * 1_000

    /** An app opened [launches] times, all at [lastUsed]. */
    private fun app(id: String, label: String, lastUsed: Long = 0, launches: Int = 0, color: IconColor? = null) =
        SortableApp(id, label, AppUsage(AppId("example/.$id", 0), label, List(launches) { lastUsed }), color)

    private val zoom = app("zoom", "Zoom", lastUsed = now - 1_000, launches = 2, color = IconColor(220f, 0.9f, 0.8f))
    private val maps = app("maps", "maps", lastUsed = now - 5 * 24 * 60 * 60 * 1_000L, launches = 40, color = IconColor(120f, 0.8f, 0.7f))
    private val clock = app("clock", "Clock", color = IconColor(0f, 0.05f, 0.9f))
    private val apps = listOf(zoom, maps, clock)

    private fun order(mode: AppSortMode) = AppSortOrder.sort(apps, mode, now).map { it.id }

    @Test
    fun alphabeticalIgnoresCase() = assertEquals(listOf("clock", "maps", "zoom"), order(AppSortMode.ALPHABETICAL))

    @Test
    fun mostUsedRanksByLaunchCount() = assertEquals(listOf("maps", "zoom", "clock"), order(AppSortMode.MOST_USED))

    @Test
    fun lastUsedPutsNeverUsedLast() = assertEquals(listOf("zoom", "maps", "clock"), order(AppSortMode.LAST_USED))

    @Test
    fun smartUsesTheBlendedScore() = assertEquals(listOf("zoom", "maps", "clock"), order(AppSortMode.SMART))

    @Test
    fun iconColorWalksTheHueWheelThenNeutrals() =
        assertEquals(listOf("maps", "zoom", "clock"), order(AppSortMode.ICON_COLOR))
}
