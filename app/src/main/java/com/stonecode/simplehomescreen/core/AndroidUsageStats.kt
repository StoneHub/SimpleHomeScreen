package com.stonecode.simplehomescreen.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PackageUsage(val lastUsedAtMillis: Long, val launchCount: Int)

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
    suspend fun readCurrentUser(nowMillis: Long): Map<String, PackageUsage> =
        withContext(Dispatchers.IO) {
            val start = (nowMillis - LOOKBACK_MS).coerceAtLeast(0)
            val events = try {
                usageStats?.queryEvents(start, nowMillis)
            } catch (_: SecurityException) {
                // Access can be revoked after the app-ops check.
                null
            } ?: return@withContext emptyMap()

            val entries = mutableMapOf<String, PackageUsage>()
            val event = UsageEvents.Event()
            while (events.getNextEvent(event)) {
                if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
                val packageName = event.packageName ?: continue
                val previous = entries[packageName]
                entries[packageName] = PackageUsage(
                    lastUsedAtMillis = maxOf(event.timeStamp, previous?.lastUsedAtMillis ?: 0),
                    launchCount = (previous?.launchCount ?: 0) + 1,
                )
            }
            entries
        }

    private companion object {
        const val LOOKBACK_MS = 30L * 24 * 60 * 60 * 1_000
    }
}
