package com.stonecode.simplehomescreen.domain

internal const val SUGGESTION_INACTIVITY_MS = 72L * 60 * 60 * 1_000

private const val MAX_SUGGESTIONS = 5

/** Like usage ranking, but based on foreground visits rather than activity resumes. */
internal fun dashboardSuggestions(
    usage: List<AppUsage>,
    pinned: List<AppId>,
    nowMillis: Long,
    columns: Int,
    inactivityMillis: Long = SUGGESTION_INACTIVITY_MS,
): List<AppUsage> {
    val pinnedPackages = pinned.mapTo(mutableSetOf()) { it.packageProfile() }
    val eligible = usage.filter { app ->
        app.launchCount >= 2 && app.lastUsedAtMillis?.let {
            nowMillis - it in 0 until inactivityMillis
        } == true && app.appId.packageProfile() !in pinnedPackages
    }
    return UsageRanking.rank(eligible, nowMillis)
        .map { it.app }
        .distinctBy { it.appId.packageProfile() }
        .take(minOf(columns, MAX_SUGGESTIONS))
}

private fun AppId.packageProfile() = componentName.substringBefore('/') to userSerial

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
