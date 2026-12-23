package com.stonecode.simplehomescreen.domain

import java.time.ZoneOffset
import java.util.Random
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

/**
 * Replays three weeks of phone use, opening by opening, and counts how often the app that was
 * opened next was already on the home list. Two simpler lists of ten apps get the same replay.
 *
 * The people are made up, so the numbers compare the lists with each other. They don't say how
 * often the list is right on a real phone.
 */
class HomeListReplayTest {

    private enum class Person(val unplannedPerDay: Int, val hasRoutines: Boolean = true) {
        /** Opens most apps around the same time every day. */
        ROUTINE(unplannedPerDay = 14),
        MIXED(unplannedPerDay = 26),

        /** Trades most routines for new ones halfway. */
        CHANGING(unplannedPerDay = 18),
        RANDOM(unplannedPerDay = 45, hasRoutines = false),
    }

    private class Opening(val at: Long, val app: AppId)

    private val lists = linkedMapOf<String, (List<AppUsage>, Long) -> List<AppId>>(
        // What the home screen showed before there was a home list.
        "used most" to { usage, now ->
            val config = UsageRankingConfig(
                recencyWeight = 0.3,
                frequencyWeight = 0.7,
                recencyHalfLifeMillis = 7 * DAY,
                frequencySaturationCount = 40,
            )
            UsageRanking.rank(usage, now, config = config).take(2 * HOME_ROW_APPS).map { it.app.appId }
        },
        "used last" to { usage, _ ->
            usage.sortedByDescending { it.lastUsedAtMillis }.take(2 * HOME_ROW_APPS).map { it.appId }
        },
        "home list" to { usage, now ->
            buildHomeList(usage, elsewhere = emptyList(), now, zone = ZoneOffset.UTC).run { likely + recent }
        },
    )

    @Test
    fun theHomeListHoldsTheNextAppMoreOftenThanSimplerListsDo() {
        val shares = Person.entries.associateWith { person ->
            val replays = (0L until SEEDS).map { seed -> replay(openings(person, seed)) }
            lists.keys.associateWith { list -> replays.map { it.getValue(list) }.average() }
        }

        println("Share of openings that were already on the list, not counting the $PINNED most used apps:")
        println(" ".repeat(10) + lists.keys.joinToString("") { it.padStart(11) })
        shares.forEach { (person, share) ->
            println(person.name.lowercase().padEnd(10) + share.values.joinToString("") { "%11.3f".format(it) })
        }

        shares.forEach { (person, share) ->
            val best = maxOf(share.getValue("used most"), share.getValue("used last"))
            // Without routines there is little to predict, but guessing must not cost anything.
            val gain = if (person.hasRoutines) 0.15 else 0.0
            assertTrue("$person: $share", share.getValue("home list") >= best + gain)
        }
    }

    /** The share of openings that each list got right, leaving out the first days and the pinned apps. */
    private fun replay(openings: List<Opening>): Map<String, Double> {
        val pinned = openings.groupingBy { it.app }.eachCount().entries
            .sortedByDescending { it.value }.take(PINNED).map { it.key }.toSet()
        val history = UsageHistory()
        val right = lists.mapValuesTo(mutableMapOf()) { 0 }
        var asked = 0
        for (opening in openings) {
            if (opening.at > WARM_UP && opening.app !in pinned) {
                history.forgetBefore(opening.at - ANDROID_KEEPS)
                val usage = history.visitsByPackage()
                    .map { (name, visits) -> AppUsage(AppId("$name/.Main", 0), name, visits) }
                    .filter { it.appId !in pinned }
                asked++
                lists.forEach { (name, list) ->
                    if (opening.app in list(usage, opening.at)) right[name] = right.getValue(name) + 1
                }
            }
            history.onResumed(opening.app.packageName, opening.at)
        }
        return right.mapValues { it.value.toDouble() / asked }
    }

    /** Three weeks of one person's openings, in order. Time starts on a Monday at midnight. */
    private fun openings(person: Person, seed: Long): List<Opening> {
        val random = Random(seed)
        val apps = (0 until 45).map { AppId("app$it/.Main", 0) }.shuffled(random)
        val everyday = apps.take(12)
        val others = apps.drop(12)
        val routines = List(16) { Routine(others[it], random) }
        val laterRoutines = if (person == Person.CHANGING) List(16) { Routine(others[it + 2], random) } else routines

        val planned = mutableListOf<Opening>()
        for (day in 0 until DAYS) {
            val midnight = day * DAY
            val weekend = day % 7 >= 5
            if (person.hasRoutines) {
                (if (day < DAYS / 2) routines else laterRoutines)
                    .filter { if (weekend) it.onWeekends else it.onWeekdays }
                    .filter { random.nextDouble() < it.chance }
                    .mapTo(planned) { Opening(midnight + it.time(random), it.app) }
            }
            repeat(person.unplannedPerDay) {
                val app = if (random.nextDouble() < 0.75) random.favorite(everyday) else random.anyOf(others)
                planned += Opening(midnight + random.wakingTime(), app)
            }
        }

        // People go back and forth between the apps they just used.
        val openings = mutableListOf<Opening>()
        for (opening in planned.sortedBy { it.at }) {
            openings += opening
            var at = opening.at
            while (openings.size > 2 && random.nextDouble() < 0.3) {
                at += random.between(1.0, 6.0).minutes
                openings += Opening(at, random.anyOf(openings.takeLast(4)).app)
            }
        }
        openings.sortBy { it.at }
        return openings.filterIndexed { index, opening -> index == 0 || openings[index - 1].app != opening.app }
    }

    /** One app that a person tends to open around the same time. */
    private class Routine(val app: AppId, random: Random) {
        private val usualTime = random.between(6.5 * 60, 23.3 * 60)
        private val spread = random.between(12.0, 50.0)
        val chance = random.between(0.55, 0.95)
        private val kind = random.nextInt(6)
        val onWeekdays = kind != 0
        val onWeekends = kind < 3

        fun time(random: Random): Long = (usualTime + random.nextGaussian() * spread).minutes
    }

    private companion object {
        const val SEEDS = 12
        const val DAYS = 21
        const val PINNED = 8
        const val WARM_UP = 5 * DAY

        /** Android drops usage events after somewhat more than a week. */
        const val ANDROID_KEEPS = 8 * DAY

        val Double.minutes: Long get() = (this * MINUTE).toLong()

        fun Random.between(low: Double, high: Double): Double = low + nextDouble() * (high - low)

        fun <T> Random.anyOf(items: List<T>): T = items[nextInt(items.size)]

        /** Mostly the first few of [items]. */
        fun <T> Random.favorite(items: List<T>): T {
            val weights = items.indices.map { 1 / (it + 1.0).pow(0.9) }
            var left = nextDouble() * weights.sum()
            return items[weights.indexOfFirst { left -= it; left <= 0 }.coerceAtLeast(0)]
        }

        /** Between 6:30 and midnight, most often around 19:00. */
        fun Random.wakingTime(): Long {
            val (first, peak, last) = Triple(6.5 * 60, 19.0 * 60, 24.0 * 60)
            val at = nextDouble()
            val rising = (peak - first) / (last - first)
            return if (at < rising) {
                (first + sqrt(at * (last - first) * (peak - first))).minutes
            } else {
                (last - sqrt((1 - at) * (last - first) * (last - peak))).minutes
            }
        }
    }
}
