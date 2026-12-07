package com.stonecode.simplehomescreen.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.stonecode.simplehomescreen.domain.PackageUsage
import com.stonecode.simplehomescreen.domain.UsageHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidUsageStats(private val context: Context) {

    private val usageStats: UsageStatsManager? =
        context.getSystemService(UsageStatsManager::class.java)

    fun hasAccess(): Boolean {
        if (usageStats == null) return false
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    /** Android only exposes these events for this process's user. */
    internal suspend fun readCurrentUser(nowMillis: Long): Map<String, PackageUsage> =
        withContext(Dispatchers.IO) {
            val start = (nowMillis - LOOKBACK_MS).coerceAtLeast(0)
            val events = try {
                usageStats?.queryEvents(start, nowMillis)
            } catch (_: SecurityException) {
                // Access can be revoked after the app-ops check.
                null
            } ?: return@withContext emptyMap()

            val history = UsageHistory()
            val event = UsageEvents.Event()
            while (events.getNextEvent(event)) {
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED ->
                        event.packageName?.let { history.recordResume(it, event.timeStamp) }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN ->
                        history.endForegroundVisit()
                }
            }
            history.snapshot()
        }

    private companion object {
        const val LOOKBACK_MS = 30L * 24 * 60 * 60 * 1_000
    }
}
