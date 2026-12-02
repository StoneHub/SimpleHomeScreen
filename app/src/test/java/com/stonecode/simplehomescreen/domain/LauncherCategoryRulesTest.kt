package com.stonecode.simplehomescreen.domain

import com.stonecode.simplehomescreen.storage.StoredAppId
import com.stonecode.simplehomescreen.storage.Workspace
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherCategoryRulesTest {
    private val engine = CategoryRuleEngine(launcherCategoryRules)

    @Test
    fun driveIsNotMistakenForTheDocsEditor() {
        // Drive declares itself a productivity app, which would otherwise mean Work & Finance.
        assertEquals(
            DefaultCategories.Tools.id,
            engine.categorize("com.google.android.apps.docs", AppMetadataCategory.PRODUCTIVITY).categoryId,
        )
        assertEquals(
            DefaultCategories.WorkAndFinance.id,
            engine.categorize("com.google.android.apps.docs.editors.docs").categoryId,
        )
    }

    @Test
    fun seededRulesCoverExactAppsAndPackageFamilies() {
        val examples = mapOf(
            "com.google.android.gm" to DefaultCategories.Communication.id,
            "com.google.android.youtube" to DefaultCategories.Media.id,
            "com.microsoft.office.word" to DefaultCategories.WorkAndFinance.id,
            "com.stonecode.example" to DefaultCategories.PersonalApps.id,
            "com.stonecodeexample" to DefaultCategories.Other.id,
        )
        for ((packageName, categoryId) in examples) {
            assertEquals(packageName, categoryId, engine.categorize(packageName).categoryId)
        }
    }

    @Test
    fun savedOverrideBeatsMetadataAndRulesOnlyForTheMatchingActivityAndProfile() {
        val packageName = "com.stonecode.example"
        val app = AppId("$packageName/.MainActivity", 42)
        val workspace = Workspace(
            categoryOverrides = mapOf(
                StoredAppId(app.componentName, app.userSerial) to DefaultCategories.Tools.id.value,
            ),
        )

        fun categorize(id: AppId) = engine.categorize(
            packageName = packageName,
            metadataCategory = AppMetadataCategory.GAME,
            override = workspace.categoryOverrideFor(id),
        )

        assertEquals(
            CategoryAssignment(DefaultCategories.Tools.id, CategoryAssignmentSource.USER_OVERRIDE),
            categorize(app),
        )
        assertEquals(DefaultCategories.Games.id, categorize(app.copy(userSerial = 43)).categoryId)
        assertEquals(
            DefaultCategories.Games.id,
            categorize(app.copy(componentName = "$packageName/.OtherActivity")).categoryId,
        )
    }
}
