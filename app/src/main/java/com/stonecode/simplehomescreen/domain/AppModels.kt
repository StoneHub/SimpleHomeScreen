package com.stonecode.simplehomescreen.domain

/** Stable launcher identity for an activity in a specific Android user profile. */
data class AppId(
    val componentName: String,
    val userSerial: Long,
) {
    init {
        require(componentName.isNotBlank()) { "componentName must not be blank" }
        require(userSerial >= 0) { "userSerial must not be negative" }
    }

    val packageName: String get() = componentName.substringBefore('/')
}

@JvmInline
value class CategoryId(val value: String) {
    init {
        require(value.isNotBlank()) { "CategoryId must not be blank" }
    }
}

data class AppCategory(
    val id: CategoryId,
    val displayName: String,
)

object DefaultCategories {
    val Games = AppCategory(CategoryId("games"), "Games")
    // Finance has its own category since v0.3.0. The id and the property keep their old names
    // because saved workspaces and preferences refer to the id.
    val WorkAndFinance = AppCategory(CategoryId("work_finance"), "Work")
    val Finance = AppCategory(CategoryId("finance"), "Finance")
    val Communication = AppCategory(CategoryId("communication"), "Communication")
    val Media = AppCategory(CategoryId("media"), "Media")
    val ShoppingAndFood = AppCategory(CategoryId("shopping_food"), "Shopping & Food")
    val SmartHome = AppCategory(CategoryId("smart_home"), "Smart Home & Devices")
    val AI = AppCategory(CategoryId("ai"), "AI")
    val Health = AppCategory(CategoryId("health"), "Health & Fitness")
    val Tools = AppCategory(CategoryId("tools"), "Tools")
    val PersonalApps = AppCategory(CategoryId("personal_apps"), "Personal Apps")
    val Other = AppCategory(CategoryId("other"), "Other")

    val all = listOf(
        Games,
        WorkAndFinance,
        Finance,
        Communication,
        Media,
        ShoppingAndFood,
        SmartHome,
        AI,
        Health,
        Tools,
        PersonalApps,
        Other,
    )
}
