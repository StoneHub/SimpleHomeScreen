package com.stonecode.simplehomescreen.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.stonecode.simplehomescreen.domain.UsageHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidUsageStats(private val context: Context) {

    private val usageStats: UsageStatsManager? =
        context.getSystemService(UsageStatsManager::class.java)

    private var history = UsageHistory()

    /** When the newest event in [history] happened; the next read starts after it. */
    private var newestEventAt = NEVER

    fun hasAccess(): Boolean {
        if (usageStats == null) return false
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    /**
     * When each package was opened during the last [LOOKBACK_MS], for this process's user: Android
     * shows no events from other profiles. Android itself keeps them for about ten days.
     *
     * The first call reads everything. Later calls read only what happened since, which makes this
     * cheap enough to call on every return to the home screen. Calls must not overlap.
     */
    internal suspend fun visitsByPackage(nowMillis: Long): Map<String, List<Long>> = withContext(Dispatchers.IO) {
        val hasAccess = hasAccess()
        // Start over without access, so nothing learned before it was taken away stays in use, and
        // when the clock was set back, because the old times are then in the future.
        if (!hasAccess || nowMillis < newestEventAt) {
            history = UsageHistory()
            newestEventAt = NEVER
        }
        if (hasAccess) readNewEvents(nowMillis)
        history.visitsByPackage()
    }

    private fun readNewEvents(nowMillis: Long) {
        val oldest = nowMillis - LOOKBACK_MS
        history.forgetBefore(oldest)
        val events = try {
            usageStats?.queryEvents(maxOf(oldest, newestEventAt + 1), nowMillis)
        } catch (_: SecurityException) {
            // Access can be taken away after the check.
            null
        } ?: return

        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            newestEventAt = maxOf(newestEventAt, event.timeStamp)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED ->
                    event.packageName?.let { history.onResumed(it, event.timeStamp) }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN ->
                    history.onLocked()
            }
        }
    }

    private companion object {
        const val LOOKBACK_MS = 30L * 24 * 60 * 60 * 1_000
        const val NEVER = 0L
    }
}

/** Opens the system screen where the user allows this app to see which apps they use. */
internal fun Context.openUsageAccessSettings() {
    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
