package com.stonecode.simplehomescreen.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import androidx.compose.ui.graphics.asImageBitmap


val EmptyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()


/**
 * App drawer modal bottom sheet with search functionality
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppDrawer(
    visible: Boolean,
    apps: List<AppTile>,
    suggestions: List<AppTile> = emptyList(),
    searchQuery: String,
    searchResults: List<AppTile>,
    onDismiss: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onEditDashboard: (() -> Unit)? = null,
    onAddWidget: (() -> Unit)? = null,
    dashboardAction: (AppTile) -> DashboardMenuAction? = { null },
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
) {
    if (!visible) return

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = false
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp
    ) {
        CompositionLocalProvider(LocalWallpaperShadow provides null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.drawer_all_apps),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (onOpenSettings != null) {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenSettings()
                    }) { Text(stringResource(R.string.settings_title)) }
                }
                if (onAddWidget != null) {
                    var showActions by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { showActions = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.dashboard_actions))
                        }
                        DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.dashboard_edit)) },
                                enabled = onEditDashboard != null,
                                onClick = {
                                    onDismiss()
                                    onEditDashboard?.invoke()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.home_add_widget)) },
                                onClick = {
                                    onDismiss()
                                    onAddWidget()
                                },
                            )
                        }
                    }
                }
            }

            // Search Bar
            SearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // App Count
            val displayApps = if (searchQuery.isBlank()) apps else searchResults
            Text(
                text = stringResource(R.string.search_results_count, displayApps.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // App List
            if (displayApps.isEmpty() && searchQuery.isNotBlank()) {
                // Empty state
                EmptySearchResults(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp)
                )
            } else {
                // Grouped app list with sections
                AppListWithSections(
                    apps = displayApps,
                    suggestions = if (searchQuery.isBlank()) suggestions else emptyList(),
                    dashboardAction = dashboardAction,
                    dockAction = dockAction,
                    hideAction = hideAction,
                    showSections = searchQuery.isBlank(),
                    onAppClick = { app ->
                        app.launch()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
    }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun AppDrawerPreview() {
    val apps = listOf(
        AppTile(key = "app1", label = "App 1", icon = EmptyBitmap, launch = {}),
        AppTile(key = "app2", label = "App 2", icon = EmptyBitmap, launch = {})
    )
    AppDrawer(
        visible = true,
        apps = apps,
        searchQuery = "",
        searchResults = emptyList(),
        onDismiss = {},
        onSearchQueryChange = {})
}

/**
 * Search bar component
 */
@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = null)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

@Preview
@Composable
private fun SearchBarPreview() {
    var query by remember { mutableStateOf("Search query") }
    SearchBar(
        query = query,
        onQueryChange = { query = it })
}

/**
 * App list with optional alphabetical sections
 */
@Composable
private fun AppListWithSections(
    apps: List<AppTile>,
    showSections: Boolean,
    onAppClick: (AppTile) -> Unit,
    modifier: Modifier = Modifier,
    suggestions: List<AppTile> = emptyList(),
    dashboardAction: (AppTile) -> DashboardMenuAction? = { null },
    dockAction: (AppTile) -> DashboardMenuAction? = { null },
    hideAction: (AppTile) -> DashboardMenuAction? = { null },
) {
    val orderedApps = if (showSections) apps.sortedBy { it.label.lowercase() } else apps
    val showSuggestions = suggestions.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(88.dp),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showSuggestions) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "suggestions_header") {
                Text(
                    text = stringResource(R.string.drawer_suggestions),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp),
                )
            }
            gridItems(
                items = suggestions,
                key = { "suggestion_${it.key}" }
            ) { app ->
                DrawerAppItem(
                    app = app,
                    dashboardAction = dashboardAction(app),
                    dockAction = dockAction(app),
                    hideAction = hideAction(app),
                    onClick = { onAppClick(app) }
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "suggestions_divider") {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
        gridItems(
            items = orderedApps,
            key = { it.key }
        ) { app ->
            DrawerAppItem(
                app = app,
                dashboardAction = dashboardAction(app),
                dockAction = dockAction(app),
                hideAction = hideAction(app),
                onClick = { onAppClick(app) }
            )
        }
    }
}

@Preview
@Composable
private fun AppListWithSectionsPreview() {
    val apps = listOf(
        AppTile(key = "app1", label = "App One", icon = EmptyBitmap, launch = {}),
        AppTile(key = "app2", label = "Another App", icon = EmptyBitmap, launch = {}),
        AppTile(key = "app3", label = "Browser", icon = EmptyBitmap, launch = {})
    )
    AppListWithSections(
        apps = apps,
        showSections = true,
        onAppClick = {}
    )
}

/**
 * Section header for alphabetical grouping
 */
@Composable
private fun SectionHeader(letter: String) {
    Text(
        text = letter,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    )
}

@Preview
@Composable
private fun SectionHeaderPreview() {
    SectionHeader(letter = "A")
}

/**
 * Individual app item in drawer
 */
@Composable
private fun DrawerAppItem(
    app: AppTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dashboardAction: DashboardMenuAction? = null,
    dockAction: DashboardMenuAction? = null,
    hideAction: DashboardMenuAction? = null,
) {
    AppMenuAnchor(
        packageName = app.packageName,
        dashboardAction = dashboardAction,
        dockAction = dockAction,
        hideAction = hideAction,
        appId = app.appId,
        onClick = onClick,
        modifier = modifier.widthIn(min = 80.dp),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
            )
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview
@Composable
private fun DrawerAppItemPreview() {
    DrawerAppItem(
        app = AppTile(
            key = "preview_app",
            label = "Preview App",
            icon = EmptyBitmap,
            launch = {} // Replaced TODO() with an empty lambda
        ),
        // The 'launch' parameter here seems redundant, see next point.
        onClick = {}
    )
}

/**
 * Empty state when no search results found
 */
@Composable
private fun EmptySearchResults(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier
                .size(48.dp)
                .padding(bottom = 16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.search_no_results),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Preview
@Composable
private fun EmptySearchResultsPreview() {
    EmptySearchResults()
}
