package com.stonecode.simplehomescreen.storage

import android.content.Context
import android.content.SharedPreferences
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.DefaultCategories

class PreferencesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("simple_home_prefs", Context.MODE_PRIVATE)

    private var hiddenCategoryIds: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_CATEGORIES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN_CATEGORIES, value).apply()

    init {
        val saved = hiddenCategoryIds
        val migrated = migrateHiddenCategoryIds(saved)
        if (migrated != saved) hiddenCategoryIds = migrated
    }

    var gridColumns: Int
        get() = prefs.getInt(KEY_GRID_COLUMNS, DEFAULT_GRID_COLUMNS)
        set(value) = prefs.edit().putInt(KEY_GRID_COLUMNS, value.coerceIn(3, 6)).apply()

    var favoritesCount: Int
        get() = prefs.getInt(KEY_FAVORITES_COUNT, DEFAULT_FAVORITES_COUNT)
        set(value) = prefs.edit().putInt(KEY_FAVORITES_COUNT, value).apply()

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, value).apply()

    fun isCategoryVisible(categoryId: CategoryId): Boolean {
        return categoryId.value !in hiddenCategoryIds
    }

    fun setCategoryVisible(categoryId: CategoryId, visible: Boolean) {
        hiddenCategoryIds = if (visible) {
            hiddenCategoryIds - categoryId.value
        } else {
            hiddenCategoryIds + categoryId.value
        }
    }

    companion object {
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_FAVORITES_COUNT = "favorites_count"
        private const val KEY_HIDDEN_CATEGORIES = "hidden_categories"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

        const val DEFAULT_GRID_COLUMNS = 5
        const val DEFAULT_FAVORITES_COUNT = 10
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
