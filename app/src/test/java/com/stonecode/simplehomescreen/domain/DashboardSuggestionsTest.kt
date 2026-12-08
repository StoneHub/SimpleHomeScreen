package com.stonecode.simplehomescreen.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1_000

class DashboardSuggestionsTest {
    private val notes = AppId("notes/.Main", 0)
    private val camera = AppId("camera/.Main", 0)
    private val maps = AppId("maps/.Main", 0)
    private val music = AppId("music/.Main", 0)
    private val mail = AppId("mail/.Main", 0)

    @Test
    fun replayRepeatUseAndCompareInactivityWindows() {
        val history = UsageHistory()
        fun suggestions(now: Long, window: Long = SUGGESTION_INACTIVITY_MS): List<AppId> {
            val usage = history.snapshot().getValue("notes")
            val apps = listOf(AppUsage(notes, "Notes", usage.lastUsedAtMillis, usage.foregroundVisits))
            return dashboardSuggestions(apps, emptyList(), now, inactivityMillis = window)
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
    fun skipsPinnedPackagesInTheSameProfile() {
        val now = 5 * HOUR
        val notesAlias = AppId("notes/.Alias", 0)
        val usage = listOf(
            AppUsage(notes, "Notes", now, 8),
            AppUsage(notesAlias, "Notes", now, 8),
            AppUsage(camera, "Camera", now, 7),
            AppUsage(maps, "Maps", now, 6),
            AppUsage(music, "Music", now, 5),
        )
        fun displayed(pins: List<AppId>) = dashboardSuggestions(usage, pins, now).map { it.appId }

        assertEquals(listOf(notesAlias, camera, maps, music), displayed(listOf(camera.copy(userSerial = 10))))
        assertEquals(listOf(camera, maps, music), displayed(listOf(notes)))
        assertTrue(dashboardSuggestions(emptyList(), listOf(notes), now).isEmpty())
    }

    @Test
    fun fillsTwoRowsOfTheGrid() {
        val now = 5 * HOUR
        val usage = listOf(notes, camera, maps, music, mail).mapIndexed { index, app ->
            AppUsage(app, app.componentName, now, 10 - index)
        }
        val slots = arrangeSuggestions(emptyList(), usage, emptyList(), now, columns = 2)

        assertEquals(4, slots.size)
        assertEquals(listOf(notes, camera, maps, music), slots.map { it?.appId })
    }

    @Test
    fun expiredAppsLeaveGapsAndNewcomersFillTheFirstOne() {
        // Camera was last used long ago; the rest are fresh.
        val usage = mutableListOf(
            AppUsage(notes, "Notes", 80 * HOUR, 9),
            AppUsage(camera, "Camera", 1 * HOUR, 8),
            AppUsage(maps, "Maps", 80 * HOUR, 7),
        )
        val before = listOf(notes, camera, maps, null, null, null)

        // Camera timed out: nothing slides left into its place.
        val afterExpiry = arrangeSuggestions(before, usage, emptyList(), 80 * HOUR, columns = 3)
        assertEquals(listOf(notes, null, maps, null, null, null), afterExpiry.map { it?.appId })

        // Usage changes the ranking, but shown apps keep their slots.
        usage[2] = usage[2].copy(launchCount = 50)
        val reRanked = arrangeSuggestions(afterExpiry.map { it?.appId }, usage, emptyList(), 80 * HOUR, columns = 3)
        assertEquals(listOf(notes, null, maps, null, null, null), reRanked.map { it?.appId })

        // The next app to qualify takes the earliest gap.
        usage += AppUsage(music, "Music", 81 * HOUR, 3)
        val refilled = arrangeSuggestions(reRanked.map { it?.appId }, usage, emptyList(), 81 * HOUR, columns = 3)
        assertEquals(listOf(notes, music, maps, null, null, null), refilled.map { it?.appId })
    }

    @Test
    fun newcomersWaitForAGapAndPinnedAppsLeaveOne() {
        val now = 5 * HOUR
        val usage = listOf(
            AppUsage(notes, "Notes", now, 3),
            AppUsage(camera, "Camera", now, 2),
            AppUsage(maps, "Maps", now, 90),
        )
        val full = listOf(notes, camera)

        // Maps outranks both, but the slots are full, so nothing gets pushed out.
        val slots = arrangeSuggestions(full, usage, emptyList(), now, columns = 1)
        assertEquals(full, slots.map { it?.appId })

        // Pinning Notes to the dashboard frees its slot, and Maps moves in there.
        val afterPin = arrangeSuggestions(full, usage, listOf(notes), now, columns = 1)
        assertEquals(listOf(maps, camera), afterPin.map { it?.appId })
    }

    @Test
    fun dropsDuplicateSlotsAndRefitsWhenTheGridNarrows() {
        val now = 5 * HOUR
        val usage = listOf(notes, camera, maps).map { AppUsage(it, it.componentName, now, 5) }

        val deduplicated = arrangeSuggestions(listOf(maps, notes, maps, camera), usage, emptyList(), now, columns = 2)
        assertEquals(listOf(maps, notes, null, camera), deduplicated.map { it?.appId })

        // Notes sat past the end of a narrower grid, so it comes back into the first gap.
        val narrowed = arrangeSuggestions(listOf(maps, null, camera, null, notes, null), usage, emptyList(), now, columns = 2)
        assertEquals(listOf(maps, notes, camera, null), narrowed.map { it?.appId })
    }
}
