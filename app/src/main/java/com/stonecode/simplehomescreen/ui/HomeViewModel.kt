package com.stonecode.simplehomescreen.ui

import android.app.Application
import android.content.pm.LauncherApps
import android.os.Process
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stonecode.simplehomescreen.core.AndroidUsageStats
import com.stonecode.simplehomescreen.core.IconCache
import com.stonecode.simplehomescreen.core.LauncherAppSource
import com.stonecode.simplehomescreen.core.PackageEvent
import com.stonecode.simplehomescreen.core.SearchEngine
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.AppUsage
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.CategoryRuleEngine
import com.stonecode.simplehomescreen.domain.DefaultCategories
import com.stonecode.simplehomescreen.domain.GridSize
import com.stonecode.simplehomescreen.domain.PlacementFailure
import com.stonecode.simplehomescreen.domain.UsageRanking
import com.stonecode.simplehomescreen.domain.launcherCategoryRules
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.DASHBOARD_ROWS
import com.stonecode.simplehomescreen.storage.DashboardChange
import com.stonecode.simplehomescreen.storage.DashboardEdit
import com.stonecode.simplehomescreen.storage.DashboardEditSession
import com.stonecode.simplehomescreen.storage.DashboardWorkspace
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.storage.PreferencesStore
import com.stonecode.simplehomescreen.storage.StoredAppId
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.storage.WorkspaceLoadResult
import com.stonecode.simplehomescreen.storage.WorkspaceSaveResult
import com.stonecode.simplehomescreen.storage.WorkspaceStore
import com.stonecode.simplehomescreen.storage.toStoredAppId
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PageInfo(
    val title: String,
    val category: CategoryId? = null
)

internal enum class DashboardEditStatus {
    SAVED, FULL, FAILED
}

data class HomeState(
    val apps: List<AppTile> = emptyList(),
    val categorizedApps: Map<CategoryId, List<AppTile>> = emptyMap(),
    val appsById: Map<StoredAppId, AppTile> = emptyMap(),
    val activePages: List<PageInfo> = emptyList(),
    val currentPage: Int = 0,
    val dashboardItems: List<DashboardItem> = emptyList(),
    val dashboardDraft: List<DashboardItem>? = null,
    val unplacedDashboardItems: List<DashboardItem> = emptyList(),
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
    private val recoveryRequired = initialWorkspaceResult as? WorkspaceLoadResult.RecoveryRequired
    private val dashboardPage = PageInfo(application.getString(R.string.dashboard))

    private val _state = MutableStateFlow(
        HomeState(
            activePages = listOf(dashboardPage),
            columns = preferencesStore.gridColumns,
            showUsageAccessPrompt = !usageStats.hasAccess(),
            workspaceError = recoveryRequired?.problem?.toString(),
            onboardingCompleted = preferencesStore.onboardingCompleted
        )
    )
    val state: StateFlow<HomeState> = _state

    private var dashboardEdit: DashboardEditSession? = null
    private var refreshJob: Job? = null
    private var refreshRequested = false

    init {
        restoreDashboard(preferencesStore.gridColumns)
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

    internal fun onAppPinned(appId: AppId): DashboardEditStatus =
        editDashboard(dashboard(_state.value.columns).pin(workspace.dashboardItems, appId))

    internal fun onWidgetPlaced(id: Int, provider: String, span: GridSpan): DashboardEditStatus {
        if (workspace.dashboardItems.filterIsInstance<DashboardItem.Widget>().any { it.appWidgetId == id }) {
            return DashboardEditStatus.SAVED
        }
        return editDashboard(
            dashboard(_state.value.columns).addWidget(workspace.dashboardItems, id, provider, span)
        )
    }

    internal fun onDashboardItemRemoved(id: String): DashboardEditStatus =
        editDashboard(dashboard(_state.value.columns).remove(workspace.dashboardItems, id))

    internal fun startDashboardEdit() {
        if (dashboardEdit != null || _state.value.dashboardItems.isEmpty()) return
        val editor = dashboard(_state.value.columns)
        dashboardEdit = DashboardEditSession(editor, workspace.dashboardItems)
        _state.update { it.copy(dashboardDraft = it.dashboardItems) }
    }

    internal fun canStageDashboardEdit(id: String, edit: DashboardEdit): Boolean =
        dashboardEdit?.preview(id, edit) is DashboardChange.Success

    internal fun stageDashboardEdit(id: String, edit: DashboardEdit): Boolean {
        val session = dashboardEdit ?: return false
        if (!session.stage(id, edit)) return false
        _state.update { it.copy(dashboardDraft = session.visibleItems()) }
        return true
    }

    internal fun cancelDashboardEdit() {
        dashboardEdit = null
        _state.update { it.copy(dashboardDraft = null) }
    }

    internal fun finishDashboardEdit(): DashboardEditStatus {
        val session = dashboardEdit ?: return DashboardEditStatus.FAILED
        val saved = session.commit(workspace.dashboardItems, ::saveDashboard)
        dashboardEdit = null
        showDashboard(_state.value.columns)
        return if (saved) DashboardEditStatus.SAVED else DashboardEditStatus.FAILED
    }

    fun onDrawerToggle(open: Boolean) {
        if (open && dashboardEdit != null) return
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
        if (page != 0 && dashboardEdit != null) cancelDashboardEdit()
        _state.update { it.copy(currentPage = page) }
    }

    fun onPreferencesChanged() {
        val columns = preferencesStore.gridColumns
        if (columns != _state.value.columns) {
            cancelDashboardEdit()
            restoreDashboard(columns)
        }
        _state.update { it.copy(activePages = buildPages(it.categorizedApps)) }
    }

    fun completeOnboarding() {
        preferencesStore.onboardingCompleted = true
        _state.update { it.copy(onboardingCompleted = true) }
    }

    private fun dashboard(columns: Int) = DashboardWorkspace(GridSize(columns, DASHBOARD_ROWS))

    private fun restoreDashboard(columns: Int) {
        if (recoveryRequired == null) {
            val repaired = dashboard(columns).repair(workspace.dashboardItems)
            if (repaired != workspace.dashboardItems) {
                saveDashboard(repaired)
            }
        }
        showDashboard(columns)
    }

    private fun editDashboard(change: DashboardChange): DashboardEditStatus = when (change) {
        is DashboardChange.Success -> {
            if (saveDashboard(change.items)) {
                dashboardEdit = null
                showDashboard(_state.value.columns)
                DashboardEditStatus.SAVED
            } else {
                DashboardEditStatus.FAILED
            }
        }
        is DashboardChange.Rejected -> when (change.reason) {
            PlacementFailure.NO_SPACE -> DashboardEditStatus.FULL
            else -> DashboardEditStatus.FAILED
        }
    }

    private fun saveDashboard(items: List<DashboardItem>): Boolean {
        if (recoveryRequired != null) return false
        val candidate = workspace.copy(dashboardItems = items)
        return when (val result = workspaceStore.saveWorkspace(candidate)) {
            WorkspaceSaveResult.Saved -> {
                workspace = candidate
                _state.update { it.copy(workspaceError = null) }
                true
            }
            is WorkspaceSaveResult.Failed -> {
                _state.update { it.copy(workspaceError = result.problem.toString()) }
                false
            }
        }
    }

    private fun showDashboard(columns: Int) {
        val (placed, unplaced) = dashboard(columns).displayItems(workspace.dashboardItems)
        _state.update {
            it.copy(
                columns = columns,
                dashboardItems = placed,
                dashboardDraft = null,
                unplacedDashboardItems = unplaced,
            )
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
                appId = app.id,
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
        _state.update { current ->
            current.copy(
                apps = apps,
                categorizedApps = categorized,
                appsById = tiles.mapKeys { it.key.toStoredAppId() },
                activePages = buildPages(categorized),
                showUsageAccessPrompt = !hasUsageAccess,
                loading = false,
                loadError = null
            )
        }
    }

    private fun buildPages(
        categorizedApps: Map<CategoryId, List<AppTile>>
    ): List<PageInfo> {
        val pages = mutableListOf(dashboardPage)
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
