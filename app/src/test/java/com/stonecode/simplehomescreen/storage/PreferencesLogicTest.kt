package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesLogicTest {
    @Test
    fun parsesKnownNavigationLayoutsAndFallsBackToCategoryStrip() {
        assertEquals(NavigationLayout.MINIMAL, parseNavigationLayout("minimal"))
        assertEquals(NavigationLayout.CATEGORY_STRIP, parseNavigationLayout("category_strip"))
        assertEquals(NavigationLayout.CATEGORY_STRIP, parseNavigationLayout(null))
        assertEquals(NavigationLayout.CATEGORY_STRIP, parseNavigationLayout("unknown_value"))
    }

    @Test
    fun launcherPreferencesRespectsHiddenCategories() {
        val prefs = LauncherPreferences(
            hiddenCategoryIds = setOf(DefaultCategories.Games.id.value),
        )
        assertFalse(prefs.isCategoryVisible(DefaultCategories.Games.id))
        assertTrue(prefs.isCategoryVisible(DefaultCategories.Tools.id))
    }

    @Test
    fun suggestionSlotsRoundTripWithGaps() {
        val slots = listOf(StoredAppId("com.a/.Main", 0), null, StoredAppId("com.b/com.b.Home", 10), null)
        assertEquals(slots, decodeSuggestionSlots(encodeSuggestionSlots(slots)))
        assertEquals(emptyList<StoredAppId?>(), decodeSuggestionSlots(null))
        assertEquals(listOf(null, null), decodeSuggestionSlots("garbage\nx:noslash"))
    }
}
