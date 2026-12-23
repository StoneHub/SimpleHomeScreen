package com.stonecode.simplehomescreen.domain

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1_000
private const val DAY = 24 * HOUR

class HomeListTest {
    /** A Friday, 8:00. */
    private val now = 1_773_388_800_000L

    private fun app(name: String, profile: Long = 0) = AppId("$name/.Main", profile)

    private fun used(name: String, vararg visits: Long, profile: Long = 0) =
        AppUsage(app(name, profile), name, visits.toList())

    /** An app opened at this time of day on each of the last [days] days. */
    private fun habit(name: String, days: Int) = AppUsage(app(name), name, (days downTo 1).map { now - it * DAY })

    /** Five apps used within the last hour, which fill the recent row. The first is the newest. */
    private val justUsed = (1..5).map { used("recent$it", now - it * HOUR / 10) }

    private fun list(
        usage: List<AppUsage>,
        elsewhere: List<AppId> = emptyList(),
        previousLikely: List<AppId> = emptyList(),
    ) = buildHomeList(usage, elsewhere, now, previousLikely, ZoneOffset.UTC)

    private fun List<AppId>.names() = map { it.packageName }

    @Test
    fun theLastFiveAppsAreRecentAndTheBestGuessesAmongTheRestAreLikely() {
        val habits = (1..7).map { habit("habit$it", days = it) }
        val list = list((habits + justUsed).shuffled())

        assertEquals(listOf("recent1", "recent2", "recent3", "recent4", "recent5"), list.recent.names())
        assertEquals(listOf("habit7", "habit6", "habit5", "habit4", "habit3"), list.likely.names())
        assertEquals(listOf("habit2", "habit1"), list.more.names())
    }

    @Test
    fun aGuessThatWasJustUsedMovesToRecentAndLeavesItsPlaceToTheNextGuess() {
        val habits = (1..6).map { habit("habit$it", days = it + 1) }
        val before = list(habits + justUsed)
        assertEquals(listOf("habit6", "habit5", "habit4", "habit3", "habit2"), before.likely.names())

        val afterUse = habits.map { if (it.label == "habit4") it.copy(visits = it.visits + (now - 1)) else it }
        val after = list(afterUse + justUsed, previousLikely = before.likely)

        assertEquals("habit4", after.recent.names().first())
        assertEquals("The others keep their places", listOf("habit6", "habit5", "habit1", "habit3", "habit2"), after.likely.names())
    }

    @Test
    fun guessesKeepTheirPlacesWhenOnlyTheirOrderChanges() {
        val habits = (1..5).map { habit("habit$it", days = it) }
        val shown = listOf("habit3", "habit1", "habit5", "habit2", "habit4").map(::app)

        assertEquals(shown, list(habits + justUsed, previousLikely = shown).likely)
    }

    @Test
    fun aRowWithFewerAppsThanBeforeHasNoGaps() {
        val habits = listOf(habit("habit1", days = 2), habit("habit2", days = 3))
        val shown = listOf("gone1", "gone2", "gone3", "habit1", "habit2").map(::app)

        assertEquals(setOf("habit1", "habit2"), list(habits + justUsed, previousLikely = shown).likely.names().toSet())
    }

    @Test
    fun oneVisitIsNotAHabit() {
        val once = used("once", now - DAY)
        val weeksAgo = used("twice", now - 20 * DAY - 6 * HOUR, now - 19 * DAY - 6 * HOUR)

        assertEquals(listOf("twice", "once"), list(justUsed + once + weeksAgo).likely.names())
    }

    @Test
    fun appsThatTheHomeScreenAlreadyShowsAreLeftOut() {
        val usage = justUsed + habit("pinned", days = 5) + habit("free", days = 4) +
            used("pinned", now - DAY, now - HOUR, profile = 10)
        val list = list(usage, elsewhere = listOf(AppId("pinned/.OtherIcon", 0), app("recent1")))

        // The same app in another profile is another app. Another icon of the same app is not.
        assertEquals(listOf(app("recent2"), app("recent3"), app("recent4"), app("recent5"), app("pinned", 10)), list.recent)
        assertEquals(listOf(app("free")), list.likely)
    }

    @Test
    fun anAppWithTwoIconsIsListedOnce() {
        val visits = longArrayOf(now - 2 * HOUR, now - HOUR)
        val list = list(listOf(used("maps", *visits), AppUsage(AppId("maps/.Navigation", 0), "Navigation", visits.toList())))

        assertEquals(1, (list.recent + list.likely + list.more).size)
    }

    @Test
    fun appsThatWereNeverUsedAreNotListed() {
        val list = list(listOf(used("unused")))
        assertTrue((list.recent + list.likely + list.more).isEmpty())
    }
}
