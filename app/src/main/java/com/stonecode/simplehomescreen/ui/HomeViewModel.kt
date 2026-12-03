package com.stonecode.simplehomescreen.ui

import android.app.Application
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.os.Process
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stonecode.simplehomescreen.core.AndroidUsageStats
import com.stonecode.simplehomescreen.core.IconCache
import com.stonecode.simplehomescreen.core.LauncherAppSource
import com.stonecode.simplehomescreen.core.PackageEvent
import com.stonecode.simplehomescreen.core.SearchEngine
import com.stonecode.simplehomescreen.domain.AppUsage
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.CategoryRuleEngine
import com.stonecode.simplehomescreen.domain.DefaultCategories
import com.stonecode.simplehomescreen.domain.UsageRanking
import com.stonecode.simplehomescreen.domain.launcherCategoryRules
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.GridPosition
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.storage.PreferencesStore
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.storage.WorkspaceLoadResult
import com.stonecode.simplehomescreen.storage.WorkspaceSaveResult
import com.stonecode.simplehomescreen.storage.WorkspaceStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WidgetTileState(
    val appWidgetId: Int,
    val provider: ComponentName? = null
)

data class PageInfo(
    val title: String,
    val category: CategoryId? = null,
    val isFavorites: Boolean = false
)

data class HomeState(
    val apps: List<AppTile> = emptyList(),
    val categorizedApps: Map<CategoryId, List<AppTile>> = emptyMap(),
    val favorites: List<AppTile> = emptyList(),
    val activePages: List<PageInfo> = emptyList(),
    val currentPage: Int = 0,
    val widgets: List<WidgetTileState> = emptyList(),
    val columns: Int = PreferencesStore.DEFAULT_GRID_COLUMNS,
    val showUsageAccessPrompt: Boolean = false,
    val drawerOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<AppTile> = emptyList(),
    val loading: Boolean = true,
    val loadError: String? = null,
    val workspaceError: String? = null,
    val onboardingCompleted: Boolean = false
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val iconCache = IconCache(application)
    private val launcherApps =
        application.getSystemService(LauncherApps::class.java) ?: throw IllegalStateException(
            "LauncherApps unavailable"
        )
    private val appSource = LauncherAppSource(application, launcherApps)
    private val usageStats = AndroidUsageStats(application)
    private val workspaceStore = WorkspaceStore(application)
    private val searchEngine = SearchEngine()
    private val categoryRules = CategoryRuleEngine(launcherCategoryRules)
    val preferencesStore = PreferencesStore(application)
    private val initialWorkspaceResult = workspaceStore.loadWorkspace()
    private var workspace = (initialWorkspaceResult as? WorkspaceLoadResult.Loaded)?.workspace
        ?: Workspace()
    private val initialWidgets = workspace.dashboardItems
        .filterIsInstance<DashboardItem.Widget>()
        .map { widget ->
            WidgetTileState(
                appWidgetId = widget.appWidgetId,
                provider = widget.provider?.let(ComponentName::unflattenFromString)
            )
        }
    private val initialWorkspaceError =
        (initialWorkspaceResult as? WorkspaceLoadResult.RecoveryRequired)?.problem?.toString()

    private val _state = MutableStateFlow(
        HomeState(
            widgets = initialWidgets,
            columns = preferencesStore.gridColumns,
            showUsageAccessPrompt = !usageStats.hasAccess(),
            workspaceError = initialWorkspaceError,
            onboardingCompleted = preferencesStore.onboardingCompleted
        )
    )
    val state: StateFlow<HomeState> = _state

    private var refreshJob: Job? = null
    private var refreshRequested = false

    init {
        appSource.registerCallbacks { event ->
            when (event) {
                is PackageEvent.Added,
                is PackageEvent.Removed,
                is PackageEvent.Changed -> enqueueRefresh()
            }
        }
        enqueueRefresh()
    }

    override fun onCleared() {
        super.onCleared()
        appSource.unregisterCallbacks()
        iconCache.clear()
    }

    fun onUsageAccessChanged() {
        _state.update { it.copy(showUsageAccessPrompt = !usageStats.hasAccess()) }
        enqueueRefresh()
    }

    fun onWidgetPlaced(id: Int, provider: ComponentName?) {
        var updated: HomeState? = null
        _state.update { current ->
            val widgets = if (current.widgets.any { it.appWidgetId == id }) {
                current.widgets
            } else {
                current.widgets + WidgetTileState(id, provider)
            }
            val newState = current.copy(widgets = widgets)
            updated = newState
            newState
        }
        updated?.let { persistWidgets(it.widgets) }
    }

    fun onWidgetRemoved(id: Int) {
        var updated: HomeState? = null
        _state.update { current ->
            val newWidgets = current.widgets.filterNot { it.appWidgetId == id }
            val newState = current.copy(widgets = newWidgets)
            updated = newState
            newState
        }
        updated?.let { persistWidgets(it.widgets) }
    }

    fun onDrawerToggle(open: Boolean) {
        _state.update { current ->
            current.copy(
                drawerOpen = open,
                searchQuery = if (!open) "" else current.searchQuery
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _state.update { current ->
            val results = if (query.isBlank()) {
                emptyList()
            } else {
                searchEngine.search(query, current.apps)
            }
            current.copy(
                searchQuery = query,
                searchResults = results
            )
        }
    }

    fun onPageChanged(page: Int) {
        _state.update { it.copy(currentPage = page) }
    }

    fun onPreferencesChanged() {
        _state.update { current ->
            val columns = preferencesStore.gridColumns
            val favCount = preferencesStore.favoritesCount
            val favorites = current.apps.take(favCount)
            val pages = buildPages(current.categorizedApps, favorites)
            current.copy(
                columns = columns,
                favorites = favorites,
                activePages = pages
            )
        }
    }

    fun completeOnboarding() {
        preferencesStore.onboardingCompleted = true
        _state.update { it.copy(onboardingCompleted = true) }
    }

    private fun persistWidgets(widgets: List<WidgetTileState>) {
        val existingWidgets = workspace.dashboardItems
            .filterIsInstance<DashboardItem.Widget>()
            .associateBy { it.appWidgetId }
        val persistedWidgets = widgets.mapIndexed { index, widget ->
            existingWidgets[widget.appWidgetId] ?: DashboardItem.Widget(
                id = "widget:${widget.appWidgetId}",
                appWidgetId = widget.appWidgetId,
                provider = widget.provider?.flattenToString(),
                position = GridPosition(page = 0, column = 0, row = index * 2),
                span = GridSpan(columns = 2, rows = 2)
            )
        }
        val candidate = workspace.copy(
            dashboardItems = workspace.dashboardItems.filterNot { it is DashboardItem.Widget } +
                persistedWidgets
        )
        when (val result = workspaceStore.saveWorkspace(candidate)) {
            WorkspaceSaveResult.Saved -> {
                workspace = candidate
                _state.update { it.copy(workspaceError = null) }
            }
            is WorkspaceSaveResult.Failed -> {
                _state.update { it.copy(workspaceError = result.problem.toString()) }
            }
        }
    }

    private fun enqueueRefresh() {
        if (refreshJob?.isActive == true) {
            refreshRequested = true
            return
        }
        refreshJob = viewModelScope.launch {
            do {
                refreshRequested = false
                refreshOnce()
            } while (refreshRequested)
        }
    }

    private suspend fun refreshOnce() {
        _state.update { it.copy(loading = it.apps.isEmpty(), loadError = null) }
        val launchablesResult = runCatching { appSource.loadLaunchables() }
        val ownPackage = getApplication<Application>().packageName
        val launchables = launchablesResult.getOrElse { failure ->
            _state.update {
                it.copy(
                    loading = false,
                    loadError = failure.message ?: "Installed apps could not be loaded"
                )
            }
            return
        }.filterNot { it.component.packageName == ownPackage }

        val hasUsageAccess = usageStats.hasAccess()
        val nowMillis = System.currentTimeMillis()
        val usageByPackage = if (hasUsageAccess) usageStats.readCurrentUser(nowMillis) else emptyMap()
        val currentUser = Process.myUserHandle()
        val tiles = launchables.associate { app ->
            app.id to AppTile(
                key = "${app.id.componentName}@${app.id.userSerial}",
                label = app.label,
                icon = iconCache.get(app.component, app.userHandle),
                packageName = app.component.packageName,
                launch = {
                    runCatching {
                        launcherApps.startMainActivity(app.component, app.userHandle, null, null)
                    }
                }
            )
        }

        val usageByApp = launchables.associate { app ->
            // Usage events only cover this process's user, so other profiles rank by label.
            val usage = usageByPackage[app.component.packageName]
                ?.takeIf { app.userHandle == currentUser }
            app.id to AppUsage(app.id, app.label, usage?.lastUsedAtMillis, usage?.launchCount ?: 0)
        }
        fun ranked(apps: List<AppUsage>) =
            UsageRanking.rank(apps, nowMillis, enabled = hasUsageAccess)
                .map { tiles.getValue(it.app.appId) }

        val categorized = launchables.groupBy { app ->
            categoryRules.categorize(
                packageName = app.component.packageName,
                metadataCategory = app.metadataCategory,
                isSystemApp = app.isSystemApp,
                override = workspace.categoryOverrideFor(app.id),
            ).categoryId
        }.mapValues { (_, categoryApps) -> ranked(categoryApps.map { usageByApp.getValue(it.id) }) }

        val apps = tiles.values.toList()
        // Favorites stays the most-used page until the dashboard replaces it.
        val favorites = ranked(usageByApp.values.toList()).take(preferencesStore.favoritesCount)
        _state.update { current ->
            current.copy(
                apps = apps,
                categorizedApps = categorized,
                favorites = favorites,
                activePages = buildPages(categorized, favorites),
                columns = preferencesStore.gridColumns,
                showUsageAccessPrompt = !hasUsageAccess,
                loading = false,
                loadError = null
            )
        }
    }

    private fun buildPages(
        categorizedApps: Map<CategoryId, List<AppTile>>,
        favorites: List<AppTile>
    ): List<PageInfo> {
        val pages = mutableListOf<PageInfo>()
        if (favorites.isNotEmpty()) {
            pages.add(PageInfo(title = "Favorites", isFavorites = true))
        }
        for (category in DefaultCategories.all) {
            if (!categorizedApps[category.id].isNullOrEmpty() &&
                preferencesStore.isCategoryVisible(category.id)
            ) {
                pages.add(PageInfo(title = category.displayName, category = category.id))
            }
        }
        return pages
    }
}
