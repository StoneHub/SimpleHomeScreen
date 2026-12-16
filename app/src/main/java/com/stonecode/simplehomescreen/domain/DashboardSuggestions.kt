package com.stonecode.simplehomescreen.domain

internal const val SUGGESTION_INACTIVITY_MS = 72L * 60 * 60 * 1_000

/** Suggestions fill this many rows of the dashboard grid's width. */
internal const val SUGGESTION_ROWS = 2

internal fun suggestionSlotCount(columns: Int) = columns.coerceAtLeast(1) * SUGGESTION_ROWS

/**
 * Apps that qualify as suggestions, best first. Like usage ranking, but based on foreground
 * visits rather than activity resumes, and skipping packages already pinned to the dashboard.
 */
internal fun dashboardSuggestions(
    usage: List<AppUsage>,
    pinned: List<AppId>,
    nowMillis: Long,
    inactivityMillis: Long = SUGGESTION_INACTIVITY_MS,
): List<AppUsage> {
    val eligible = eligibleSuggestions(usage, pinned, nowMillis, inactivityMillis)
    return UsageRanking.rank(eligible, nowMillis)
        .map { it.app }
        .distinctBy { it.appId.packageProfile() }
}

private fun eligibleSuggestions(
    usage: List<AppUsage>,
    pinned: List<AppId>,
    nowMillis: Long,
    inactivityMillis: Long,
): List<AppUsage> {
    val pinnedPackages = pinned.mapTo(mutableSetOf()) { it.packageProfile() }
    return usage.filter { app ->
        app.launchCount >= 2 && app.lastUsedAtMillis?.let {
            nowMillis - it in 0 until inactivityMillis
        } == true && app.appId.packageProfile() !in pinnedPackages
    }
}

/**
 * Lays suggestions out in fixed slots so each app stays where the user learned to find it.
 *
 * An app that stops qualifying (unused for too long, pinned, uninstalled) leaves a gap rather
 * than letting the apps after it slide over. Newly qualifying apps, best ranked first, fill the
 * earliest gaps. Nothing that is already shown moves, and a newcomer waits for a gap instead of
 * pushing a shown app out. Returns [suggestionSlotCount] entries; null is a gap.
 */
internal fun arrangeSuggestions(
    previous: List<AppId?>,
    usage: List<AppUsage>,
    pinned: List<AppId>,
    nowMillis: Long,
    columns: Int,
    inactivityMillis: Long = SUGGESTION_INACTIVITY_MS,
): List<AppUsage?> {
    val slotCount = suggestionSlotCount(columns)
    val ranked = dashboardSuggestions(usage, pinned, nowMillis, inactivityMillis)
    val byPackage = ranked.associateBy { it.appId.packageProfile() }
    val eligibleById = eligibleSuggestions(usage, pinned, nowMillis, inactivityMillis).associateBy { it.appId }
    val shown = mutableSetOf<Pair<String, Long>>()
    val slots = MutableList(slotCount) { index ->
        val appId = previous.getOrNull(index) ?: return@MutableList null
        val packageProfile = appId.packageProfile()
        // Keep the exact activity the user saw when it is still around.
        val app = byPackage[packageProfile]?.let { eligibleById[appId] ?: it } ?: return@MutableList null
        if (!shown.add(packageProfile)) return@MutableList null
        app
    }
    val newcomers = ranked.filter { it.appId.packageProfile() !in shown }.iterator()
    for (index in slots.indices) {
        if (!newcomers.hasNext()) break
        if (slots[index] == null) slots[index] = newcomers.next()
    }
    return slots
}

private fun AppId.packageProfile() = componentName.substringBefore('/') to userSerial

/**
 * Frequency-weighted ranking for the dynamic dashboard app list. Frequently opened apps rise to
 * the top and rotate automatically, with recent activity breaking ties.
 */
internal val FREQUENCY_RANKING_CONFIG = UsageRankingConfig(
    recencyWeight = 0.30,
    frequencyWeight = 0.70,
    recencyHalfLifeMillis = 7L * 24 * 60 * 60 * 1_000,
    frequencySaturationCount = 40,
)

/**
 * Ranks all non-excluded installed apps by frequency of use (or alphabetically when usage access
 * is unavailable). Used for the auto-rotating app grid on dashboard pages.
 */
internal fun rankFrequencyApps(
    apps: List<AppUsage>,
    excluded: List<AppId>,
    nowMillis: Long,
    usageEnabled: Boolean,
): List<AppUsage> {
    val excludedPackages = excluded.mapTo(mutableSetOf()) { it.packageProfile() }
    val eligible = apps.filter { it.appId.packageProfile() !in excludedPackages }
    return UsageRanking.rank(
        apps = eligible,
        nowMillis = nowMillis,
        enabled = usageEnabled,
        config = FREQUENCY_RANKING_CONFIG,
    ).map { it.app }
}

internal data class PackageUsage(
    val lastUsedAtMillis: Long,
    val launchCount: Int,
    val foregroundVisits: Int,
)

/** Coalesce consecutive activity resumes from the same package into one foreground visit. */
internal class UsageHistory {
    private var foregroundPackage: String? = null
    private val entries = mutableMapOf<String, PackageUsage>()

    fun recordResume(packageName: String, timestamp: Long) {
        val previous = entries[packageName]
        val newVisit = foregroundPackage != packageName
        foregroundPackage = packageName
        entries[packageName] = PackageUsage(
            lastUsedAtMillis = maxOf(timestamp, previous?.lastUsedAtMillis ?: 0),
            launchCount = (previous?.launchCount ?: 0) + 1,
            foregroundVisits = (previous?.foregroundVisits ?: 0) + if (newVisit) 1 else 0,
        )
    }

    fun endForegroundVisit() {
        foregroundPackage = null
    }

    fun snapshot(): Map<String, PackageUsage> = entries.toMap()
}
