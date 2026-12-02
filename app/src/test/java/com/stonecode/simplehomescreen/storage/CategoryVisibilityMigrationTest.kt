package com.stonecode.simplehomescreen.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryVisibilityMigrationTest {
    @Test
    fun mapsEveryLegacyNameToItsStableId() {
        val legacy = mapOf(
            "GAMES" to "games",
            "PROFESSIONAL" to "work_finance",
            "PERSONAL_DEV" to "personal_apps",
            "UTILITIES" to "tools",
            "OTHER" to "other",
        )
        for ((oldName, id) in legacy) {
            assertEquals(setOf(id), migrateHiddenCategoryIds(setOf(oldName)))
        }
    }

    @Test
    fun preservesCurrentIdsAndDoesNotRemigrate() {
        val migrated = migrateHiddenCategoryIds(setOf("OTHER", "other", "communication", "future_id"))
        assertEquals(setOf("other", "communication", "future_id"), migrated)
        assertEquals(migrated, migrateHiddenCategoryIds(migrated))
        assertEquals(emptySet<String>(), migrateHiddenCategoryIds(emptySet()))
    }
}
