package com.stonecode.simplehomescreen.domain

/** How one app has been used. */
data class AppUsage(
    val appId: AppId,
    val label: String,
    /** When the app came to the foreground, oldest first. */
    val visits: List<Long> = emptyList(),
) {
    init {
        require(label.isNotBlank()) { "label must not be blank" }
    }

    val lastUsedAtMillis: Long? get() = visits.lastOrNull()
    val launchCount: Int get() = visits.size
}

/** An app's package in one user profile. Usage events and the user's hidden apps are per package. */
internal fun AppId.packageProfile(): Pair<String, Long> = packageName to userSerial

/**
 * When each package came to the foreground, built from usage events fed in time order.
 *
 * Moving between screens of one app is a single visit. The visit ends when another app comes to
 * the foreground or the phone is locked.
 */
internal class UsageHistory {
    private val visits = mutableMapOf<String, MutableList<Long>>()
    private var foregroundPackage: String? = null

    fun onResumed(packageName: String, atMillis: Long) {
        if (packageName != foregroundPackage) visits.getOrPut(packageName, ::mutableListOf) += atMillis
        foregroundPackage = packageName
    }

    fun onLocked() {
        foregroundPackage = null
    }

    fun forgetBefore(millis: Long) {
        visits.values.forEach { times -> times.removeAll { it < millis } }
        visits.values.removeAll { it.isEmpty() }
    }

    fun visitsByPackage(): Map<String, List<Long>> = visits.mapValues { (_, times) -> times.toList() }
}

/**
 * Launches made from this launcher. They fill in what usage events leave out: apps in another
 * profile, every app while usage access is off, and the app that was opened a moment ago.
 */
internal class LaunchLog {
    private val launches = mutableMapOf<AppId, MutableList<Long>>()

    fun record(appId: AppId, atMillis: Long) {
        launches.getOrPut(appId, ::mutableListOf) += atMillis
    }

    /** [visits] from usage events, plus the launches they have not caught up with. */
    fun addTo(appId: AppId, visits: List<Long>): List<Long> {
        val launched = launches[appId] ?: return visits
        val newest = visits.lastOrNull() ?: Long.MIN_VALUE
        return visits + launched.filter { it > newest }
    }
}
