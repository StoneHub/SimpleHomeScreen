package com.stonecode.simplehomescreen.domain

import com.stonecode.simplehomescreen.storage.CustomCategory
import com.stonecode.simplehomescreen.storage.StoredAppId
import com.stonecode.simplehomescreen.storage.toStoredAppId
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

    @Test
    fun appsFromAGalaxyPhoneLandOutsideOther() {
        val examples = mapOf(
            "com.wf.wellsfargomobile" to DefaultCategories.WorkAndFinance,
            "com.konylabs.capitalone" to DefaultCategories.WorkAndFinance,
            "com.citi.citimobile" to DefaultCategories.WorkAndFinance,
            "com.squareup.cash" to DefaultCategories.WorkAndFinance,
            "com.sec.android.app.clockpackage" to DefaultCategories.Tools,
            "com.sec.android.app.popupcalculator" to DefaultCategories.Tools,
            "com.samsung.android.app.contacts" to DefaultCategories.Tools,
            "com.onepassword.android" to DefaultCategories.Tools,
            "net.mullvad.mullvadvpn" to DefaultCategories.Tools,
            "com.amazon.mShop.android.shopping" to DefaultCategories.ShoppingAndFood,
            "com.chipotle.ordering" to DefaultCategories.ShoppingAndFood,
            "com.samsung.android.oneconnect" to DefaultCategories.SmartHome,
            "com.google.android.apps.chromecast.app" to DefaultCategories.SmartHome,
            "com.irobot.home" to DefaultCategories.SmartHome,
            "com.anthropic.claude" to DefaultCategories.AI,
            "com.openai.chatgpt" to DefaultCategories.AI,
            "com.google.android.apps.bard" to DefaultCategories.AI,
            "com.sec.android.app.shealth" to DefaultCategories.Health,
            "com.selectcomfort.SleepIQ" to DefaultCategories.Health,
            "com.monroestone.wikiradius" to DefaultCategories.PersonalApps,
            "net.stonehub.shadowspider" to DefaultCategories.PersonalApps,
            "com.monroe.splatcapture" to DefaultCategories.PersonalApps,
        )
        for ((packageName, category) in examples) {
            assertEquals(packageName, category.id, engine.categorize(packageName).categoryId)
        }
    }

    @Test
    fun keywordsCatchUnlistedAppsWithoutFalseFriends() {
        fun category(packageName: String, label: String) =
            engine.categorize(packageName, label = label).categoryId

        assertEquals(DefaultCategories.ShoppingAndFood.id, category("com.example.pp", "Pizza Planet"))
        assertEquals(DefaultCategories.WorkAndFinance.id, category("org.firstlocalbank.client", "First Local"))
        assertEquals(DefaultCategories.SmartHome.id, category("com.example.lamp", "Porch Lights"))
        assertEquals(DefaultCategories.Health.id, category("com.example.steps", "Daily Fitness"))
        assertEquals(DefaultCategories.Other.id, category("com.flightaware.android.liveFlightTracker", "FlightAware"))
        assertEquals(DefaultCategories.Other.id, category("com.example.planner", "Trip Planner"))
    }

    @Test
    fun customCategoriesSitBeforeOtherAndAcceptOverrides() {
        val app = AppId("com.example.feed/.Main", 0)
        val workspace = Workspace(
            customCategories = listOf(CustomCategory("custom:farm", "Farm")),
            categoryOverrides = mapOf(
                app.toStoredAppId() to "custom:farm",
                StoredAppId("com.example.gone/.Main", 0) to "custom:deleted",
            ),
        )

        val ids = workspace.categories().map { it.id.value }
        assertEquals(listOf("custom:farm", "other"), ids.takeLast(2))
        assertEquals(CategoryId("custom:farm"), workspace.categoryOverrideFor(app))
        // An override to a category that no longer exists falls back to the rules.
        assertEquals(null, workspace.categoryOverrideFor(AppId("com.example.gone/.Main", 0)))
    }
}
