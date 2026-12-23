package com.stonecode.simplehomescreen.domain

import java.time.ZoneId

/** How many apps each row of the home list holds. */
internal const val HOME_ROW_APPS = 5

/** The home screen's self-organizing list. An app is in at most one of the three. */
internal data class HomeList<out T>(
    /** Best guesses for this time of day. */
    val likely: List<T> = emptyList(),
    /** Used last, newest first. */
    val recent: List<T> = emptyList(),
    /** The next best guesses, best first. They don't fit on the home screen; search suggests them. */
    val more: List<T> = emptyList(),
) {
    fun <R : Any> mapNotNull(transform: (T) -> R?): HomeList<R> =
        HomeList(likely.mapNotNull(transform), recent.mapNotNull(transform), more.mapNotNull(transform))
}

/**
 * Builds the list from [usage]. The apps used last fill one row, and the best guesses among the
 * rest fill the other, so an app that was just closed never pushes out a guess.
 *
 * [elsewhere] are the apps the home screen already shows, pinned or in the dock. An app keeps its
 * place in the likely row for as long as it stays there ([previousLikely]), so the icons don't
 * shuffle between two looks at the screen.
 */
internal fun buildHomeList(
    usage: Collection<AppUsage>,
    elsewhere: Collection<AppId>,
    nowMillis: Long,
    previousLikely: List<AppId> = emptyList(),
    zone: ZoneId = ZoneId.systemDefault(),
): HomeList<AppId> {
    val shown = elsewhere.mapTo(mutableSetOf()) { it.packageProfile() }
    val newestFirst = usage
        .filter { it.visits.isNotEmpty() && it.appId.packageProfile() !in shown }
        .sortedWith(
            compareByDescending<AppUsage> { it.lastUsedAtMillis }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label },
        )
        // Usage is known per package, so a package with two launcher icons would show up twice.
        .distinctBy { it.appId.packageProfile() }

    val likelihood = AppLikelihood(nowMillis, zone)
    val guesses = newestFirst.drop(HOME_ROW_APPS)
        .map { it to likelihood.of(it.visits) }
        // One visit is not a habit. Such apps only fill places that would stay empty.
        .sortedWith(compareBy<Pair<AppUsage, Double>> { it.first.visits.size < 2 }.thenByDescending { it.second })
        .map { it.first.appId }

    return HomeList(
        likely = guesses.take(HOME_ROW_APPS).keepingPlaces(previousLikely),
        recent = newestFirst.take(HOME_ROW_APPS).map { it.appId },
        more = guesses.drop(HOME_ROW_APPS),
    )
}

/** The same apps, with those already in [previous] back in their old place and the rest in the gaps. */
private fun List<AppId>.keepingPlaces(previous: List<AppId>): List<AppId> {
    val kept = previous.take(size).map { app -> app.takeIf { it in this } }
    val newcomers = (this - kept.filterNotNull().toSet()).iterator()
    return List(size) { place -> kept.getOrNull(place) ?: newcomers.next() }
}
