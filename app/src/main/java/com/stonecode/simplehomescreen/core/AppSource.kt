package com.stonecode.simplehomescreen.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.AppMetadataCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface AppSource {
    suspend fun loadLaunchables(): List<Launchable>
    fun registerCallbacks(callback: (PackageEvent) -> Unit)
    fun unregisterCallbacks()
}

data class Launchable(
    val id: AppId,
    val component: ComponentName,
    val label: String,
    val userHandle: UserHandle,
    val metadataCategory: AppMetadataCategory,
    val isSystemApp: Boolean,
)

sealed interface PackageEvent {
    data class Added(val pkg: String, val user: UserHandle) : PackageEvent
    data class Removed(val pkg: String, val user: UserHandle) : PackageEvent
    data class Changed(val pkg: String, val user: UserHandle) : PackageEvent
}

class LauncherAppSource(
    private val context: Context,
    private val launcherApps: LauncherApps
) : AppSource {
    private val packageManager = context.packageManager
    private val userManager = checkNotNull(context.getSystemService(UserManager::class.java))

    private val mainHandler = Handler(Looper.getMainLooper())
    private var callback: LauncherApps.Callback? = null

    override suspend fun loadLaunchables(): List<Launchable> = withContext(Dispatchers.IO) {
        val launchables = linkedMapOf<AppId, Launchable>()

        launcherApps.profiles.forEach { user ->
            val userSerial = userManager.getSerialNumberForUser(user)
            if (userSerial < 0) return@forEach
            runCatching { launcherApps.getActivityList(null, user) }
                .getOrDefault(emptyList())
                .forEach { activity ->
                    val launchable = launchable(
                        component = activity.componentName,
                        label = activity.label?.toString(),
                        user = user,
                        userSerial = userSerial,
                        appInfo = activity.applicationInfo,
                    )
                    launchables.putIfAbsent(launchable.id, launchable)
                }
        }

        queryCurrentUserLaunchables().forEach { launchable ->
            launchables.putIfAbsent(launchable.id, launchable)
        }

        launchables.values.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER, Launchable::label)
                .thenBy { it.id.componentName }
                .thenBy { it.id.userSerial },
        )
    }

    override fun registerCallbacks(callback: (PackageEvent) -> Unit) {
        if (this.callback != null) return
        val cb = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                callback(PackageEvent.Added(packageName, user))
            }

            override fun onPackageChanged(
                packageName: String?,
                user: UserHandle?
            ) {
                if (packageName != null && user != null) {
                    callback(PackageEvent.Changed(packageName, user))
                }
            }

            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                callback(PackageEvent.Removed(packageName, user))
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String?>?,
                user: UserHandle?,
                replacing: Boolean
            ) {
                if (user != null) {
                    packageNames?.filterNotNull()?.forEach { pkg ->
                        callback(PackageEvent.Added(pkg, user))
                    }
                }
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String?>?,
                user: UserHandle?,
                replacing: Boolean
            ) {
                if (user != null) {
                    packageNames?.filterNotNull()?.forEach { pkg ->
                        callback(PackageEvent.Removed(pkg, user))
                    }
                }
            }
        }
        launcherApps.registerCallback(cb, mainHandler)
        this.callback = cb
    }

    override fun unregisterCallbacks() {
        callback?.let { launcherApps.unregisterCallback(it) }
        callback = null
    }

    private fun queryCurrentUserLaunchables(): List<Launchable> {
        val user = Process.myUserHandle()
        val userSerial = userManager.getSerialNumberForUser(user)
        if (userSerial < 0) return emptyList()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())

        return packageManager.queryIntentActivities(intent, flags).mapNotNull { resolveInfo ->
            val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
            val component = ComponentName(activityInfo.packageName, activityInfo.name)
            launchable(
                component = component,
                label = resolveInfo.loadLabel(packageManager)?.toString()?.takeIf { it.isNotBlank() }
                    ?: activityInfo.loadLabel(packageManager)?.toString(),
                user = user,
                userSerial = userSerial,
                appInfo = activityInfo.applicationInfo,
            )
        }
    }

    private fun launchable(
        component: ComponentName,
        label: String?,
        user: UserHandle,
        userSerial: Long,
        appInfo: ApplicationInfo,
    ) = Launchable(
        id = AppId(component.flattenToShortString(), userSerial),
        component = component,
        label = label?.takeIf { it.isNotBlank() } ?: component.className,
        userHandle = user,
        metadataCategory = when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> AppMetadataCategory.GAME
            ApplicationInfo.CATEGORY_AUDIO -> AppMetadataCategory.AUDIO
            ApplicationInfo.CATEGORY_VIDEO -> AppMetadataCategory.VIDEO
            ApplicationInfo.CATEGORY_IMAGE -> AppMetadataCategory.IMAGE
            ApplicationInfo.CATEGORY_SOCIAL -> AppMetadataCategory.SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> AppMetadataCategory.NEWS
            ApplicationInfo.CATEGORY_MAPS -> AppMetadataCategory.MAPS
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppMetadataCategory.PRODUCTIVITY
            else -> AppMetadataCategory.UNDEFINED
        },
        isSystemApp = appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
    )
}
