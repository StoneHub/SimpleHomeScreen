package com.stonecode.simplehomescreen.storage

import android.content.Context
import android.content.SharedPreferences
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.DefaultCategories
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NavigationLayout(val storageKey: String) {
    MINIMAL("minimal"),
    CATEGORY_STRIP("category_strip"),
}

/** Per-page icon size. Smaller sizes fit more columns; larger sizes fit fewer. */
enum class IconSize(val storageKey: String) {
    EXTRA_SMALL("extra_small"),
    SMALL("small"),
    MEDIUM("medium"),
    LARGE("large"),
    EXTRA_LARGE("extra_large");

    /** Next larger icon tier (fewer columns), or self if already largest. */
    fun zoomIn(): IconSize = entries.getOrElse(ordinal + 1) { this }

    /** Next smaller icon tier (more columns), or self if already smallest. */
    fun zoomOut(): IconSize = entries.getOrElse(ordinal - 1) { this }
}

data class LauncherPreferences(
    val gridColumns: Int = PreferencesStore.DEFAULT_GRID_COLUMNS,
    val hiddenCategoryIds: Set<String> = emptySet(),
    val hiddenAppIds: Set<String> = emptySet(),
    val navigationLayout: NavigationLayout = NavigationLayout.CATEGORY_STRIP,
    val stripVisibleTabs: Int = PreferencesStore.DEFAULT_STRIP_VISIBLE_TABS,
    /** Icon sizes by page (see `dashboardPageKey` / `categoryPageKey`); pages that are not in it are medium. */
    val pageIconSizes: Map<String, IconSize> = emptyMap(),
    val onboardingCompleted: Boolean = false,
) {
    fun isCategoryVisible(categoryId: CategoryId): Boolean = categoryId.value !in hiddenCategoryIds

    /** True when the app is hidden from the home screen. */
    fun isAppHidden(appId: StoredAppId): Boolean = encodeHiddenAppKey(appId) in hiddenAppIds
}

class PreferencesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("simple_home_prefs", Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readSnapshot())
    val preferences: StateFlow<LauncherPreferences> = _preferences.asStateFlow()

    /** Suppresses redundant `readSnapshot()` reloads triggered synchronously by our own writes. */
    private var selfWriteDepth = 0

    // Keep a strong reference because SharedPreferences stores listeners weakly.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (selfWriteDepth == 0) {
            _preferences.value = readSnapshot()
        }
    }

    init {
        val savedCategories = rawHiddenCategoryIds()
        val migratedCategories = migrateHiddenCategoryIds(savedCategories)
        val savedApps = rawHiddenAppIds()
        val migratedApps = migrateHiddenAppIds(savedApps)
        if (migratedCategories != savedCategories || migratedApps != savedApps) {
            prefs.edit().apply {
                if (migratedCategories != savedCategories) {
                    putStringSet(KEY_HIDDEN_CATEGORIES, migratedCategories)
                }
                if (migratedApps != savedApps) {
                    putStringSet(KEY_HIDDEN_APPS, migratedApps)
                }
            }.apply()
            _preferences.value = _preferences.value.copy(
                hiddenCategoryIds = migratedCategories,
                hiddenAppIds = migratedApps,
            )
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun close() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private inline fun editSelf(block: SharedPreferences.Editor.() -> Unit) {
        selfWriteDepth++
        try {
            prefs.edit().apply(block).apply()
        } finally {
            selfWriteDepth--
        }
    }

    var gridColumns: Int
        get() = _preferences.value.gridColumns
        set(value) {
            val clamped = value.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
            editSelf { putInt(KEY_GRID_COLUMNS, clamped) }
            _preferences.value = _preferences.value.copy(gridColumns = clamped)
        }

    var navigationLayout: NavigationLayout
        get() = _preferences.value.navigationLayout
        set(value) {
            editSelf { putString(KEY_NAVIGATION_LAYOUT, value.storageKey) }
            _preferences.value = _preferences.value.copy(navigationLayout = value)
        }

    var stripVisibleTabs: Int
        get() = _preferences.value.stripVisibleTabs
        set(value) {
            val clamped = value.coerceIn(MIN_STRIP_VISIBLE_TABS, MAX_STRIP_VISIBLE_TABS)
            editSelf { putInt(KEY_STRIP_VISIBLE_TABS, clamped) }
            _preferences.value = _preferences.value.copy(stripVisibleTabs = clamped)
        }

    fun setPageIconSize(pageKey: String, size: IconSize) {
        val key = KEY_ICON_SIZE_PREFIX + pageKey
        val updated = if (size == IconSize.MEDIUM) {
            editSelf { remove(key) }
            _preferences.value.pageIconSizes - pageKey
        } else {
            editSelf { putString(key, size.storageKey) }
            _preferences.value.pageIconSizes + (pageKey to size)
        }
        _preferences.value = _preferences.value.copy(pageIconSizes = updated)
    }

    var onboardingCompleted: Boolean
        get() = _preferences.value.onboardingCompleted
        set(value) {
            editSelf { putBoolean(KEY_ONBOARDING_COMPLETED, value) }
            _preferences.value = _preferences.value.copy(onboardingCompleted = value)
        }

    fun isCategoryVisible(categoryId: CategoryId): Boolean =
        _preferences.value.isCategoryVisible(categoryId)

    fun setCategoryVisible(categoryId: CategoryId, visible: Boolean) {
        val updated = if (visible) {
            _preferences.value.hiddenCategoryIds - categoryId.value
        } else {
            _preferences.value.hiddenCategoryIds + categoryId.value
        }
        editSelf { putStringSet(KEY_HIDDEN_CATEGORIES, updated) }
        _preferences.value = _preferences.value.copy(hiddenCategoryIds = updated)
    }

    /**
     * Hides an app from the home screen: its self-organizing list and its pins. The app stays in
     * the All Apps drawer and its category page, so hiding never removes access to it. See
     * [encodeHiddenAppKey] for what counts as one app.
     */
    fun isAppHidden(appId: StoredAppId): Boolean = _preferences.value.isAppHidden(appId)

    fun setAppHidden(appId: StoredAppId, hidden: Boolean) {
        val key = encodeHiddenAppKey(appId)
        val updated = if (hidden) {
            _preferences.value.hiddenAppIds + key
        } else {
            _preferences.value.hiddenAppIds - key
        }
        editSelf { putStringSet(KEY_HIDDEN_APPS, updated) }
        _preferences.value = _preferences.value.copy(hiddenAppIds = updated)
    }

    private fun rawHiddenCategoryIds(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_CATEGORIES, emptySet())?.toSet().orEmpty()

    private fun readPageIconSizes(): Map<String, IconSize> = prefs.all.mapNotNull { (key, value) ->
        if (!key.startsWith(KEY_ICON_SIZE_PREFIX)) return@mapNotNull null
        val size = IconSize.entries.firstOrNull { it.storageKey == value } ?: return@mapNotNull null
        key.removePrefix(KEY_ICON_SIZE_PREFIX) to size
    }.toMap()

    private fun readSnapshot(): LauncherPreferences = LauncherPreferences(
        gridColumns = prefs.getInt(KEY_GRID_COLUMNS, DEFAULT_GRID_COLUMNS)
            .coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS),
        hiddenCategoryIds = migrateHiddenCategoryIds(rawHiddenCategoryIds()),
        hiddenAppIds = migrateHiddenAppIds(rawHiddenAppIds()),
        navigationLayout = parseNavigationLayout(prefs.getString(KEY_NAVIGATION_LAYOUT, null)),
        stripVisibleTabs = prefs.getInt(KEY_STRIP_VISIBLE_TABS, DEFAULT_STRIP_VISIBLE_TABS)
            .coerceIn(MIN_STRIP_VISIBLE_TABS, MAX_STRIP_VISIBLE_TABS),
        pageIconSizes = readPageIconSizes(),
        onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false),
    )

    private fun rawHiddenAppIds(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_APPS, emptySet())?.toSet().orEmpty()

    companion object {
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_HIDDEN_CATEGORIES = "hidden_categories"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_NAVIGATION_LAYOUT = "navigation_layout"
        private const val KEY_STRIP_VISIBLE_TABS = "strip_visible_tabs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_ICON_SIZE_PREFIX = "icon_size:"

        const val MIN_GRID_COLUMNS = 3
        const val MAX_GRID_COLUMNS = 8
        const val DEFAULT_GRID_COLUMNS = 5

        const val MIN_STRIP_VISIBLE_TABS = 4
        const val MAX_STRIP_VISIBLE_TABS = 10
        const val DEFAULT_STRIP_VISIBLE_TABS = 6
    }
}

private val legacyCategoryIds = mapOf(
    "GAMES" to DefaultCategories.Games.id,
    "PROFESSIONAL" to DefaultCategories.WorkAndFinance.id,
    "PERSONAL_DEV" to DefaultCategories.PersonalApps.id,
    "UTILITIES" to DefaultCategories.Tools.id,
    "OTHER" to DefaultCategories.Other.id,
)

internal fun migrateHiddenCategoryIds(saved: Set<String>): Set<String> =
    saved.mapTo(mutableSetOf()) { legacyCategoryIds[it]?.value ?: it }

/** Normalizes any legacy component-level hidden keys (`0:pkg/activity`) to package-profile keys (`0:pkg`). */
internal fun migrateHiddenAppIds(saved: Set<String>): Set<String> =
    saved.mapTo(mutableSetOf()) { it.substringBefore('/') }

/**
 * Key for hiding an app: package plus user profile, ignoring the component. Hiding one activity of
 * a multi-component package therefore hides the whole package, and the choice survives an app whose
 * launcher activity changes between releases.
 */
internal fun encodeHiddenAppKey(appId: StoredAppId): String =
    "${appId.userSerial}:${appId.componentName.substringBefore('/')}"

internal fun parseNavigationLayout(raw: String?): NavigationLayout =
    NavigationLayout.entries.firstOrNull { it.storageKey == raw } ?: NavigationLayout.CATEGORY_STRIP
