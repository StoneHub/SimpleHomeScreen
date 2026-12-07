package com.stonecode.simplehomescreen.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1_000

class DashboardSuggestionsTest {
    private val notes = AppId("notes/.Main", 0)

    @Test
    fun replayRepeatUseAndCompareInactivityWindows() {
        val history = UsageHistory()
        fun suggestions(now: Long, window: Long = SUGGESTION_INACTIVITY_MS): List<AppId> {
            val usage = history.snapshot().getValue("notes")
            val apps = listOf(AppUsage(notes, "Notes", usage.lastUsedAtMillis, usage.foregroundVisits))
            return dashboardSuggestions(apps, emptyList(), now, columns = 5, inactivityMillis = window)
                .map { it.appId }
        }

        history.recordResume("notes", HOUR)
        history.recordResume("notes", HOUR + 1_000) // an in-app activity, not another visit
        assertTrue(suggestions(2 * HOUR).isEmpty())
        assertEquals(2, history.snapshot().getValue("notes").launchCount) // existing category ranking

        history.recordResume("launcher", 2 * HOUR)
        history.recordResume("notes", 3 * HOUR)
        assertEquals(listOf(notes), suggestions(3 * HOUR))

        // An every-other-day app falls out with 24 hours but stays with 72.
        assertTrue(suggestions(51 * HOUR, window = 24 * HOUR).isEmpty())
        assertEquals(listOf(notes), suggestions(51 * HOUR))
        assertTrue(suggestions(75 * HOUR).isEmpty())

        history.endForegroundVisit()
        history.recordResume("notes", 60 * HOUR)
        assertEquals(listOf(notes), suggestions(75 * HOUR))
        assertEquals(listOf(notes), suggestions(132 * HOUR - 1))
        assertTrue(suggestions(132 * HOUR).isEmpty())
    }

    @Test
    fun skipsPinnedPackagesInTheSameProfileAndLimitsTheRow() {
        val now = 5 * HOUR
        val notesAlias = AppId("notes/.Alias", 0)
        val camera = AppId("camera/.Main", 0)
        val maps = AppId("maps/.Main", 0)
        val music = AppId("music/.Main", 0)
        val usage = listOf(
            AppUsage(notes, "Notes", now, 8),
            AppUsage(notesAlias, "Notes", now, 8),
            AppUsage(camera, "Camera", now, 7),
            AppUsage(maps, "Maps", now, 6),
            AppUsage(music, "Music", now, 5),
        )
        fun displayed(pins: List<AppId>) =
            dashboardSuggestions(usage, pins, now, columns = 3).map { it.appId }

        assertEquals(listOf(notesAlias, camera, maps), displayed(listOf(camera.copy(userSerial = 10))))
        assertEquals(listOf(camera, maps, music), displayed(listOf(notes)))
        assertTrue(dashboardSuggestions(emptyList(), listOf(notes), now, columns = 3).isEmpty())
    }
}
