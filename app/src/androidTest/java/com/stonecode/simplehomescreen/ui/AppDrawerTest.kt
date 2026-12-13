package com.stonecode.simplehomescreen.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.stonecode.simplehomescreen.R
import org.junit.Test

/**
 * The app drawer: the usage-based suggestions section sits above the app grid when there are
 * suggestions and no search, it goes away once the user types, and the search filters the list.
 */
class AppDrawerTest : ComposeUiTest() {

    private val allApps = listOf("Alpha", "Beta", "Gamma").map(::testTile)
    private val suggestions = listOf(testTile("Frequently Used"))

    @Test
    fun suggestionsSectionShowsWhenThereAreSuggestions() {
        setContentThemed {
            AppDrawer(
                visible = true,
                apps = allApps,
                suggestions = suggestions,
                searchQuery = "",
                searchResults = emptyList(),
                onDismiss = {},
                onSearchQueryChange = {},
            )
        }

        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertIsDisplayed()
        composeRule.onNodeWithText("Frequently Used").assertIsDisplayed()
        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
    }

    @Test
    fun noSuggestionsSectionWhenThereAreNone() {
        setContentThemed {
            AppDrawer(
                visible = true,
                apps = allApps,
                suggestions = emptyList(),
                searchQuery = "",
                searchResults = emptyList(),
                onDismiss = {},
                onSearchQueryChange = {},
            )
        }

        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertDoesNotExist()
    }

    @Test
    fun typingFiltersTheAppsAndHidesSuggestions() {
        var query by mutableStateOf("")
        setContentThemed {
            AppDrawer(
                visible = true,
                apps = allApps,
                suggestions = suggestions,
                searchQuery = query,
                searchResults = allApps.filter { it.label.contains(query, ignoreCase = true) },
                onDismiss = {},
                onSearchQueryChange = { query = it },
            )
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("Alp")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Alpha").assertIsDisplayed()
        composeRule.onNodeWithText("Beta").assertDoesNotExist()
        composeRule.onNodeWithText("Gamma").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.drawer_suggestions)).assertDoesNotExist()
        composeRule.onNodeWithText("Frequently Used").assertDoesNotExist()
    }

    @Test
    fun searchWithNoMatchShowsTheEmptyState() {
        setContentThemed {
            AppDrawer(
                visible = true,
                apps = allApps,
                suggestions = emptyList(),
                searchQuery = "zzz",
                searchResults = emptyList(),
                onDismiss = {},
                onSearchQueryChange = {},
            )
        }

        composeRule.onNodeWithText(string(R.string.search_no_results)).assertIsDisplayed()
    }
}
