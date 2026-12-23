package com.stonecode.simplehomescreen.domain

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

class AppLikelihoodTest {
    /** March 2026 starts on a Sunday, so the 13th is a Friday. */
    private fun march(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 3, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun likelihood(now: Long, visits: List<Long>) = AppLikelihood(now, ZoneOffset.UTC).of(visits)

    private fun daily(days: IntRange, hour: Int, minute: Int = 0) = days.map { march(it, hour, minute) }

    @Test
    fun anAppThatWasNeverOpenedIsNotLikely() {
        assertEquals(0.0, likelihood(march(13, 8), emptyList()), 0.0)
    }

    @Test
    fun theAppOfThisTimeOfDayBeatsOneOpenedJustAsOftenAtAnotherTime() {
        // Half an hour later than now still counts as the same time.
        val mornings = daily(9..12, hour = 8, minute = 30)
        val evenings = daily(9..12, hour = 20)

        assertTrue(likelihood(march(13, 8), mornings) > likelihood(march(13, 8), evenings))
        assertTrue(likelihood(march(13, 20), evenings) > likelihood(march(13, 20), mornings))
    }

    @Test
    fun aNightlyAppStaysLikelyPastMidnight() {
        val nightly = daily(9..12, hour = 23, minute = 50)
        val afternoons = daily(9..12, hour = 15)
        val justAfterMidnight = march(13, 0, 10)

        assertTrue(likelihood(justAfterMidnight, nightly) > likelihood(justAfterMidnight, afternoons))
    }

    @Test
    fun yesterdaySaysLessWhenItWasAnotherKindOfDay() {
        // Friday looks back on Thursday, Saturday on Friday, and Sunday on Saturday.
        val (friday, saturday, sunday) = (13..15).map { day ->
            likelihood(march(day, 8), listOf(march(day - 1, 8)))
        }

        assertEquals(friday, sunday, 1e-9)
        assertEquals(friday / 2, saturday, 1e-9)
    }

    @Test
    fun aDailyHabitBeatsOneBusyDay() {
        val habit = daily(9..12, hour = 8)
        val busyDay = List(12) { march(12, 14) + it * 5 * MINUTE }

        assertTrue(likelihood(march(13, 8), habit) > likelihood(march(13, 8), busyDay))
    }

    @Test
    fun visitsFadeAndDropOutAfterAMonth() {
        val now = march(13, 8)
        val byAge = listOf(1, 7, 14, 28).map { days -> likelihood(now, listOf(now - days * DAY)) }

        assertEquals(byAge.sortedDescending(), byAge)
        assertTrue(byAge.last() > 0)
        assertEquals(0.0, likelihood(now, listOf(now - 40 * DAY)), 0.0)
    }

    @Test
    fun aVisitFromAfterNowCountsAsNow() {
        // The clock can be set back between two visits to the home screen.
        val now = march(13, 8)
        assertEquals(likelihood(now, listOf(now)), likelihood(now, listOf(now + 3 * HOUR)), 0.0)
    }
}
