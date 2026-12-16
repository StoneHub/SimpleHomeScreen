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
    fun launcherPreferencesRespectsHiddenApps() {
        val secureFolder = StoredAppId("com.sec.knox.folder/.FolderActivity", 0)
        val other = StoredAppId("com.example.app/.Main", 0)
        val prefs = LauncherPreferences(
            hiddenAppIds = setOf(encodeHiddenAppKey(secureFolder)),
        )
        assertTrue(prefs.isAppHidden(secureFolder))
        assertFalse(prefs.isAppHidden(other))
    }

    @Test
    fun hiddenAppKeyIsStableAndProfileSpecific() {
        val a = StoredAppId("com.sec.knox.folder/.FolderActivity", 0)
        val sameDifferentProfile = StoredAppId("com.sec.knox.folder/.FolderActivity", 10)
        assertEquals(encodeHiddenAppKey(a), encodeHiddenAppKey(StoredAppId("com.sec.knox.folder/.FolderActivity", 0)))
        // A different user profile is a different app, so it must not collide.
        assertFalse(encodeHiddenAppKey(a) == encodeHiddenAppKey(sameDifferentProfile))
    }

    @Test
    fun hiddenAppKeyIgnoresComponentSoMultiComponentPackagesHideTogether() {
        // Two activities of the same package and profile share one hidden key, so hiding one
        // hides the whole package and the choice survives a launcher-activity rename.
        val main = StoredAppId("com.sec.knox.folder/.FolderActivity", 0)
        val renamed = StoredAppId("com.sec.knox.folder/.NewFolderActivity", 0)
        assertEquals(encodeHiddenAppKey(main), encodeHiddenAppKey(renamed))
        val prefs = LauncherPreferences(hiddenAppIds = setOf(encodeHiddenAppKey(main)))
        assertTrue(prefs.isAppHidden(renamed))
    }

    @Test
    fun legacyComponentLevelHiddenKeysMigrateToPackageProfileKeys() {
        val migrated = migrateHiddenAppIds(
            setOf("0:com.sec.knox.folder/.FolderActivity", "10:com.example.app")
        )
        assertEquals(setOf("0:com.sec.knox.folder", "10:com.example.app"), migrated)
    }

    @Test
    fun suggestionSlotsRoundTripWithGaps() {
        val slots = listOf(StoredAppId("com.a/.Main", 0), null, StoredAppId("com.b/com.b.Home", 10), null)
        assertEquals(slots, decodeSuggestionSlots(encodeSuggestionSlots(slots)))
        assertEquals(emptyList<StoredAppId?>(), decodeSuggestionSlots(null))
        assertEquals(listOf(null, null), decodeSuggestionSlots("garbage\nx:noslash"))
    }

    @Test
    fun iconSizeStepsUpAndDownWithinBounds() {
        assertEquals(IconSize.SMALL, IconSize.MEDIUM.zoomOut())
        assertEquals(IconSize.EXTRA_SMALL, IconSize.SMALL.zoomOut())
        assertEquals(IconSize.EXTRA_SMALL, IconSize.EXTRA_SMALL.zoomOut())
        assertEquals(IconSize.LARGE, IconSize.MEDIUM.zoomIn())
        assertEquals(IconSize.EXTRA_LARGE, IconSize.LARGE.zoomIn())
        assertEquals(IconSize.EXTRA_LARGE, IconSize.EXTRA_LARGE.zoomIn())
    }
}
