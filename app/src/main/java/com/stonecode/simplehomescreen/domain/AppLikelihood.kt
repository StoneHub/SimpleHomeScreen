package com.stonecode.simplehomescreen.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Guesses how likely an app is to be opened now, from when it was opened before.
 *
 * Every day in its history counts for two things: how close to this time of day the app was
 * opened, and how often. Newer days count more. So do days of the same kind, because weekdays and
 * weekends have different routines.
 *
 * Days are counted back from now in steps of 24 hours, not by date, so an app opened every night
 * at 23:50 is still a good guess at 00:10.
 *
 * The constants come from replaying simulated phone use; see `HomeListReplayTest`. Time of day does
 * most of the work, and the result barely moves when the others change by half.
 */
internal class AppLikelihood(private val nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()) {

    /** Weight of each day, indexed by how many times 24 hours ago it was. */
    private val dayWeights = isWeekend(nowMillis, zone).let { weekendNow ->
        DoubleArray(DAYS) { day ->
            val sameKindOfDay = isWeekend(nowMillis - day * DAY_MS, zone) == weekendNow
            0.5.pow(day / HALF_LIFE_DAYS) * if (sameKindOfDay) 1.0 else OTHER_KIND_OF_DAY
        }
    }

    /** Comparable between apps at the same moment; 0 for an app that was never opened. */
    fun of(visits: List<Long>): Double {
        val timeOfDay = DoubleArray(DAYS)
        val count = IntArray(DAYS)
        for (visit in visits) {
            val age = max(nowMillis - visit, 0L)
            val day = (age.toDouble() / DAY_MS).roundToInt()
            if (day >= DAYS) continue
            val offset = (age - day * DAY_MS).toDouble() / SAME_TIME_MS
            timeOfDay[day] = max(timeOfDay[day], exp(-0.5 * offset * offset))
            count[day]++
        }
        return (0 until DAYS).sumOf { day ->
            val busy = min(1.0, ln(count[day] + 1.0) / ln(BUSY_VISITS + 1.0))
            dayWeights[day] * (TIME_OF_DAY_SHARE * timeOfDay[day] + (1 - TIME_OF_DAY_SHARE) * busy)
        }
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1_000
        const val DAYS = 31

        /** Opening an app this much earlier or later still counts about 60% as "the same time". */
        const val SAME_TIME_MS = 75L * 60 * 1_000
        const val TIME_OF_DAY_SHARE = 0.6
        const val HALF_LIFE_DAYS = 5.0
        const val OTHER_KIND_OF_DAY = 0.5

        /** Opening an app more than this in one day says nothing more about it. */
        const val BUSY_VISITS = 8

        fun isWeekend(millis: Long, zone: ZoneId): Boolean =
            Instant.ofEpochMilli(millis).atZone(zone).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }
    }
}
