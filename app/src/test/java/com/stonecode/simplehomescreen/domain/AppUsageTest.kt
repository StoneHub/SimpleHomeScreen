package com.stonecode.simplehomescreen.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUsageTest {
    private val history = UsageHistory()

    @Test
    fun movingBetweenScreensOfOneAppIsOneVisit() {
        history.onResumed("notes", 1)
        history.onResumed("notes", 2)
        history.onResumed("maps", 3)
        history.onResumed("notes", 4)

        assertEquals(mapOf("notes" to listOf(1L, 4L), "maps" to listOf(3L)), history.visitsByPackage())
    }

    @Test
    fun unlockingThePhoneIntoTheSameAppIsANewVisit() {
        history.onResumed("notes", 1)
        history.onLocked()
        history.onResumed("notes", 2)

        assertEquals(mapOf("notes" to listOf(1L, 2L)), history.visitsByPackage())
    }

    @Test
    fun oldVisitsAreForgottenAndAppsWithoutVisitsDropOut() {
        history.onResumed("notes", 1)
        history.onResumed("maps", 2)
        history.onResumed("notes", 3)
        history.forgetBefore(3)

        assertEquals(mapOf("notes" to listOf(3L)), history.visitsByPackage())
    }

    @Test
    fun launchesFillInUntilUsageEventsCatchUp() {
        val notes = AppId("notes/.Main", 0)
        val workNotes = AppId("notes/.Main", 10)
        val log = LaunchLog()
        log.record(notes, 5)
        log.record(workNotes, 6)

        // Usage access is off, or the app belongs to another profile.
        assertEquals(listOf(5L), log.addTo(notes, emptyList()))
        assertEquals(listOf(6L), log.addTo(workNotes, emptyList()))
        // The newest usage event is older than the launch.
        assertEquals(listOf(1L, 5L), log.addTo(notes, listOf(1L)))
        // Android reports the launch itself a moment later, which must not count twice.
        assertEquals(listOf(1L, 7L), log.addTo(notes, listOf(1L, 7L)))
        assertEquals(listOf(1L), log.addTo(AppId("maps/.Main", 0), listOf(1L)))
    }

    @Test
    fun lastUseAndLaunchCountComeFromTheVisits() {
        val used = AppUsage(AppId("notes/.Main", 0), "Notes", listOf(1L, 4L, 9L))
        assertEquals(9L, used.lastUsedAtMillis)
        assertEquals(3, used.launchCount)

        val unused = used.copy(visits = emptyList())
        assertEquals(null, unused.lastUsedAtMillis)
        assertEquals(0, unused.launchCount)
    }
}
