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
import com.stonecode.simplehomescreen.domain.AppSortMode
import com.stonecode.simplehomescreen.domain.AppSortOrder
import com.stonecode.simplehomescreen.domain.IconColor
import com.stonecode.simplehomescreen.domain.SortableApp
import com.stonecode.simplehomescreen.core.dominantColor
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.AppMetadataCategory
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.CategoryRuleEngine
import com.stonecode.simplehomescreen.domain.DefaultCategories
import com.stonecode.simplehomescreen.domain.GridSize
import com.stonecode.simplehomescreen.domain.PlacementFailure
import com.stonecode.simplehomescreen.domain.SUGGESTION_INACTIVITY_MS
import com.stonecode.simplehomescreen.domain.UsageRanking
import com.stonecode.simplehomescreen.domain.arrangeSuggestions
import com.stonecode.simplehomescreen.domain.launcherCategoryRules
import com.stonecode.simplehomescreen.domain.rankFrequencyApps
import com.stonecode.simplehomescreen.storage.CUSTOM_CATEGORY_PREFIX
import com.stonecode.simplehomescreen.storage.CategoryWidget
import com.stonecode.simplehomescreen.storage.CustomCategory
import com.stonecode.simplehomescreen.storage.DashboardFlowOperations
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.DEFAULT_DASHBOARD_ROWS
import com.stonecode.simplehomescreen.storage.MAX_DASHBOARD_ROWS
import com.stonecode.simplehomescreen.storage.DashboardChange
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.DashboardEdit
import com.stonecode.simplehomescreen.storage.DashboardEditSession
import com.stonecode.simplehomescreen.storage.DockShortcut
import com.stonecode.simplehomescreen.storage.DashboardWorkspace
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.storage.HiddenAppCoordinator
import com.stonecode.simplehomescreen.storage.PreferencesStore
import com.stonecode.simplehomescreen.storage.StoredAppId
import com.stonecode.simplehomescreen.storage.WidgetSize
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.storage.WorkspaceLoadResult
import com.stonecode.simplehomescreen.storage.WorkspaceSaveResult
import com.stonecode.simplehomescreen.storage.WorkspaceStore
import com.stonecode.simplehomescreen.storage.encodeHiddenAppKey
import com.stonecode.simplehomescreen.storage.toDockId
import com.stonecode.simplehomescreen.storage.toStoredAppId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PageInfo(
    val title: String,
    val category: CategoryId
)

internal enum class DashboardEditStatus {
    SAVED, FULL, DOCK_FULL, FAILED
}

data class HomeState(
    val apps: List<AppTile> = emptyList(),
    val categorizedApps: Map<CategoryId, List<AppTile>> = emptyMap(),
    val appsById: Map<StoredAppId, AppTile> = emptyMap(),
    val categoryPages: List<PageInfo> = emptyList(),
    val currentPage: Int = 0,
    val dashboardItems: List<DashboardItem> = emptyList(),
    val dashboardDraft: List<DashboardItem>? = null,
    val unplacedDashboardItems: List<DashboardItem> = emptyList(),
    /** One entry per suggestion slot, in reading order; null is a gap left by an app that stopped qualifying. */
    val suggestionSlots: List<AppTile?> = emptyList(),
    /** All non-pinned, non-docked, non-hidden installed apps ranked dynamically by frequency of use. */
    val frequencyApps: List<AppTile> = emptyList(),
    val categoryWidgets: Map<CategoryId, List<CategoryWidget>> = emptyMap(),
    val dashboardPageNames: Map<Int, String> = emptyMap(),
    /** Dashboard pages whose pinned section (widgets + pinned apps) is anchored at the bottom. */
    val dashboardPinnedBottomPages: Set<Int> = emptySet(),
    /** Every category in page order, including the user's own. */
    val categories: List<AppCategory> = DefaultCategories.all,
    val pageIconSizes: Map<String, IconSize> = emptyMap(),
    val columns: Int = PreferencesStore.DEFAULT_GRID_COLUMNS,
    val showUsageAccessPrompt: Boolean = false,
    val drawerOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<AppTile> = emptyList(),
    val loading: Boolean = true,
    val loadError: String? = null,
    val workspaceError: String? = null,
    val onboardingCompleted: Boolean = false,
    /** Apps pinned to the persistent bottom dock, resolved against installed apps and in order. */
    val dockApps: List<AppTile> = emptyList(),
    /**
     * Keys of apps the user hid from the dashboard, in `userSerial:componentName` form. Kept in
     * state so menus can show a hide or show action that tracks the latest choice.
     */
    val hiddenAppIds: Set<String> = emptySet()
)

private const val MAX_PAGE_NAME_LENGTH = 40

/** Minimum spacing between resume-driven usage refreshes (ms). */
private const val USAGE_REFRESH_MIN_INTERVAL_MS = 2 * 60 * 1000L

/**
 * The most apps the bottom dock holds. It renders as one non-scrolling row of equally weighted
 * icons, so past this count each icon shrinks below a comfortable tap target.
 */
const val MAX_DOCK_APPS = 6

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

    private val _state = MutableStateFlow(
        HomeState(
            columns = preferencesStore.gridColumns,
            showUsageAccessPrompt = !usageStats.hasAccess(),
            workspaceError = recoveryRequired?.problem?.toString(),
            onboardingCompleted = preferencesStore.onboardingCompleted,
            pageIconSizes = preferencesStore.pageIconSizes(),
            hiddenAppIds = preferencesStore.preferences.value.hiddenAppIds,
        )
    )
    val state: StateFlow<HomeState> = _state

    private var dashboardEdit: DashboardEditSession? = null
    private var dashboardFlowDraft: List<DashboardItem>? = null
    private var dashboardFlowDraftOriginal: List<DashboardItem>? = null
    private var usageByApp: Map<StoredAppId, AppUsage> = emptyMap()
    private val localLaunchesSinceRefresh = mutableMapOf<StoredAppId, Pair<Int, Long>>()
    private val iconColors = mutableMapOf<String, IconColor?>()
    private var refreshJob: Job? = null
    private var suggestionExpiryJob: Job? = null
    /** v0.3.0: when a refresh was last asked for, whatever asked; debounces the resume refresh. */
    private var lastUsageRefreshAt: Long = 0L
    private var suggestionUsage: List<AppUsage> = emptyList()
    /** Which app is in each suggestion slot, kept across launches so suggestions don't reshuffle. */
    private var suggestionSlots: List<AppId?> = preferencesStore.suggestionSlots.map { slot ->
        slot?.let { AppId(it.componentName, it.userSerial) }
    }
    /** False until usage has been read once, so the saved slots aren't cleared on startup. */
    private var suggestionUsageLoaded = false
    /** What the rules need to place each app, from the last refresh. */
    private var categoryInputs: Map<StoredAppId, CategoryInput> = emptyMap()
    /** Rows the first dashboard page shows on this screen, once it has been measured. */
    private var dashboardFitRows: Int? = null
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
        preferencesStore.close()
        appSource.unregisterCallbacks()
        iconCache.clear()
    }

    fun onUsageAccessChanged(usageOnly: Boolean = false) {
        val hasAccess = usageStats.hasAccess()
        // Coming back from Settings with access just granted: usage has never been read, so
        // this refresh must not wait out the debounce.
        val justGranted = hasAccess && _state.value.showUsageAccessPrompt
        _state.update { it.copy(showUsageAccessPrompt = !hasAccess) }
        if (!hasAccess) {
            suggestionUsage = emptyList()
            suggestionUsageLoaded = true
            updateSuggestions()
            return
        }
        // v0.3.0: a resume-driven refresh only needs fresh usage ranking/suggestions.
        // Debounce it so returning home repeatedly does not trigger a 30-day
        // UsageEvents rescan storm. The full refresh is driven by cold start and
        // LauncherApps package callbacks; resumes only re-rank within this window.
        if (usageOnly && !justGranted) {
            refreshUsageOnly()
        } else {
            enqueueRefresh()
        }
    }

    /**
     * Debounced usage refresh for resume events. Re-runs the (already correct) full
     * refresh at most once per [USAGE_REFRESH_MIN_INTERVAL_MS] so repeatedly returning
     * home does not storm a package rescan + 30-day UsageEvents rebuild. The refresh
     * path is unchanged, so ranking/suggestions stay consistent with cold start.
     */
    private fun refreshUsageOnly() {
        val now = System.currentTimeMillis()
        if (now - lastUsageRefreshAt < USAGE_REFRESH_MIN_INTERVAL_MS) return
        enqueueRefresh()
    }

    internal fun onAppPinned(appId: AppId, page: Int = 0): DashboardEditStatus {
        if (isAppHidden(appId)) return DashboardEditStatus.FAILED
        val updated = DashboardFlowOperations.pinApp(workspace.dashboardItems, page, appId)
            ?: return DashboardEditStatus.FAILED
        return commitFlowDashboard(updated)
    }

    internal fun onWidgetPlaced(
        id: Int,
        provider: String,
        size: WidgetSize,
        page: Int = 0,
    ): DashboardEditStatus {
        val updated = DashboardFlowOperations.addWidget(workspace.dashboardItems, page, id, provider, size)
        if (updated == workspace.dashboardItems) return DashboardEditStatus.SAVED
        return commitFlowDashboard(updated)
    }

    internal fun setDashboardPinnedBottom(page: Int, pinnedAtBottom: Boolean): DashboardEditStatus {
        val updated = if (pinnedAtBottom) {
            workspace.dashboardPinnedBottomPages + page
        } else {
            workspace.dashboardPinnedBottomPages - page
        }
        return if (saveWorkspace(workspace.copy(dashboardPinnedBottomPages = updated))) {
            DashboardEditStatus.SAVED
        } else {
            DashboardEditStatus.FAILED
        }
    }

    private fun commitFlowDashboard(items: List<DashboardItem>): DashboardEditStatus =
        if (saveDashboard(items)) {
            dashboardEdit = null
            dashboardFlowDraft = null
            dashboardFlowDraftOriginal = null
            showDashboard(_state.value.columns)
            DashboardEditStatus.SAVED
        } else {
            DashboardEditStatus.FAILED
        }

    internal fun onCategoryWidgetPlaced(
        category: CategoryId,
        id: Int,
        provider: String,
        heightDp: Int,
    ): DashboardEditStatus {
        if (workspace.categoryWidgets.any { it.appWidgetId == id }) return DashboardEditStatus.SAVED
        val widget = CategoryWidget("category-widget:$id", id, provider, category.value, heightDp)
        return if (saveCategoryWidgets(workspace.categoryWidgets + widget)) {
            DashboardEditStatus.SAVED
        } else {
            DashboardEditStatus.FAILED
        }
    }

    internal fun onCategoryWidgetRemoved(id: String): DashboardEditStatus =
        if (saveCategoryWidgets(workspace.categoryWidgets.filterNot { it.id == id })) {
            DashboardEditStatus.SAVED
        } else {
            DashboardEditStatus.FAILED
        }

    private fun saveCategoryWidgets(widgets: List<CategoryWidget>): Boolean =
        saveWorkspace(workspace.copy(categoryWidgets = widgets))

    /** Resolves the saved dock against installed apps, keeping order and dropping missing apps. */
    private fun resolveDock(): List<AppTile> {
        val state = _state.value
        return workspace.dockApps.sortedBy { it.order }
            .mapNotNull { shortcut -> state.appsById[shortcut.appId] }
            .distinctBy { it.key }
    }

    /** Pins an app to the dock, or unpins it when it is already there. */
    internal fun toggleDockApp(appId: AppId): DashboardEditStatus {
        val storedId = appId.toStoredAppId()
        val existing = workspace.dockApps.firstOrNull { it.appId == storedId }
        val updated = if (existing == null) {
            // The dock is a single non-scrolling row, so cap it to keep every icon a tappable
            // target. Pinning past the cap is refused rather than squeezing the row.
            if (workspace.dockApps.size >= MAX_DOCK_APPS) return DashboardEditStatus.DOCK_FULL
            workspace.dockApps + DockShortcut(
                id = storedId.toDockId(),
                appId = storedId,
                order = (workspace.dockApps.maxOfOrNull { it.order } ?: -1) + 1,
            )
        } else {
            workspace.dockApps.filterNot { it.id == existing.id }
        }
        if (!saveWorkspace(workspace.copy(dockApps = updated))) return DashboardEditStatus.FAILED
        _state.update { it.copy(dockApps = resolveDock()) }
        updateSuggestions()
        return DashboardEditStatus.SAVED
    }

    /** True when [appId] is pinned to the dock. */
    internal fun isDocked(appId: AppId): Boolean =
        workspace.dockApps.any { it.appId == appId.toStoredAppId() }

    /** True when the user hid [appId] from the dashboard. */
    internal fun isAppHidden(appId: AppId): Boolean =
        encodeHiddenAppKey(appId.toStoredAppId()) in _state.value.hiddenAppIds

    /**
     * Hides an app from the dashboard, or shows it again. Hiding also drops any dashboard pin for
     * that app, since a hidden app should not sit on the dashboard. The app stays in the All Apps
     * drawer and its category page either way.
     */
    internal fun toggleAppHidden(appId: AppId): DashboardEditStatus {
        val key = encodeHiddenAppKey(appId.toStoredAppId())
        val coordinator = HiddenAppCoordinator(
            isHidden = { hiddenKey -> hiddenKey in _state.value.hiddenAppIds },
            setHidden = { storedId, hide -> preferencesStore.setAppHidden(storedId, hide) },
            findPin = { _ ->
                workspace.dashboardItems.filterIsInstance<DashboardItem.AppShortcut>()
                    .firstOrNull { encodeHiddenAppKey(it.appId) == key }
            },
            // Remove the pin through the placement engine and only treat it as done once that save
            // succeeds. The pin lives in the workspace file and the hide flag in preferences, so
            // there is no single transaction; bailing on a failed pin removal keeps the two from
            // drifting apart.
            removePin = { pinId ->
                val remaining = DashboardFlowOperations.removeItem(workspace.dashboardItems, pinId)
                remaining != null && commitFlowDashboard(remaining) != DashboardEditStatus.FAILED
            },
        )
        when (coordinator.toggle(appId, key)) {
            HiddenAppCoordinator.Result.PIN_REMOVAL_FAILED -> return DashboardEditStatus.FAILED
            HiddenAppCoordinator.Result.TOGGLED -> Unit
        }
        _state.update { it.copy(hiddenAppIds = preferencesStore.preferences.value.hiddenAppIds) }
        // Re-run suggestions so a shown app can requalify and a hidden one drops out.
        updateSuggestions()
        return DashboardEditStatus.SAVED
    }

    internal fun renameDashboardPage(page: Int, name: String): DashboardEditStatus {
        val trimmed = name.trim().take(MAX_PAGE_NAME_LENGTH)
        val names = if (trimmed.isEmpty()) {
            workspace.dashboardPageNames - page
        } else {
            workspace.dashboardPageNames + (page to trimmed)
        }
        return if (saveWorkspace(workspace.copy(dashboardPageNames = names))) {
            DashboardEditStatus.SAVED
        } else {
            DashboardEditStatus.FAILED
        }
    }

    /** Re-orders the apps on one dashboard page in the open edit session. Done saves it. */
    internal fun autoSortDashboardPage(page: Int, mode: AppSortMode): Boolean {
        val draft = dashboardFlowDraft ?: return false
        val state = _state.value
        val shortcuts = draft
            .filterIsInstance<DashboardItem.AppShortcut>()
            .filter { it.position.page == page }
        if (shortcuts.isEmpty()) return false
        val sortable = shortcuts.map { item ->
            val tile = state.appsById[item.appId]
            SortableApp(
                id = item.id,
                label = tile?.label ?: item.appId.componentName,
                usage = effectiveUsageFor(item.appId),
                color = tile?.let { iconColors.getOrPut(it.key) { it.icon.dominantColor() } },
            )
        }
        val order = AppSortOrder.sort(sortable, mode, System.currentTimeMillis()).map { it.id }
        val sorted = DashboardFlowOperations.sortAppsOnPage(draft, page, order)
        dashboardFlowDraft = sorted
        _state.update { it.copy(dashboardDraft = sorted) }
        return true
    }

    private fun saveWorkspace(candidate: Workspace): Boolean {
        if (recoveryRequired != null) return false
        return when (val result = workspaceStore.saveWorkspace(candidate)) {
            WorkspaceSaveResult.Saved -> {
                workspace = candidate
                _state.update {
                    it.copy(
                        workspaceError = null,
                        categoryWidgets = groupCategoryWidgets(),
                        dashboardPageNames = workspace.dashboardPageNames,
                        dashboardPinnedBottomPages = workspace.dashboardPinnedBottomPages,
                        categories = workspace.categories(),
                    )
                }
                true
            }
            is WorkspaceSaveResult.Failed -> {
                _state.update { it.copy(workspaceError = result.problem.toString()) }
                false
            }
        }
    }

    private fun groupCategoryWidgets(): Map<CategoryId, List<CategoryWidget>> =
        workspace.categoryWidgets.groupBy { CategoryId(it.categoryId) }

    internal fun onDashboardItemRemoved(id: String): DashboardEditStatus {
        val updated = DashboardFlowOperations.removeItem(workspace.dashboardItems, id)
            ?: return DashboardEditStatus.FAILED
        return commitFlowDashboard(updated)
    }

    internal fun startDashboardEdit() {
        if (dashboardFlowDraft != null || _state.value.dashboardItems.isEmpty()) return
        dashboardFlowDraftOriginal = workspace.dashboardItems
        dashboardFlowDraft = workspace.dashboardItems
        _state.update { it.copy(dashboardDraft = workspace.dashboardItems) }
    }

    internal fun stageWidgetSize(id: String, size: WidgetSize): Boolean {
        val draft = dashboardFlowDraft ?: return false
        val updated = DashboardFlowOperations.setWidgetSize(draft, id, size) ?: return false
        dashboardFlowDraft = updated
        _state.update { it.copy(dashboardDraft = updated) }
        return true
    }

    internal fun stageReorderDashboardItem(id: String, delta: Int): Boolean {
        val draft = dashboardFlowDraft ?: return false
        val updated = DashboardFlowOperations.reorderItem(draft, id, delta) ?: return false
        dashboardFlowDraft = updated
        _state.update { it.copy(dashboardDraft = updated) }
        return true
    }

    internal fun stageMoveDashboardItemToPage(id: String, targetPage: Int): Boolean {
        val draft = dashboardFlowDraft ?: return false
        val updated = DashboardFlowOperations.moveToPage(draft, id, targetPage) ?: return false
        dashboardFlowDraft = updated
        _state.update { it.copy(dashboardDraft = updated) }
        return true
    }

    internal fun stageItemRemoval(id: String): Boolean {
        val draft = dashboardFlowDraft ?: return false
        val updated = DashboardFlowOperations.removeItem(draft, id) ?: return false
        dashboardFlowDraft = updated
        _state.update { it.copy(dashboardDraft = updated) }
        return true
    }

    internal fun stageWidgetRemoval(id: String): Boolean = stageItemRemoval(id)

    internal fun cancelDashboardEdit() {
        dashboardEdit = null
        dashboardFlowDraft = null
        dashboardFlowDraftOriginal = null
        _state.update { it.copy(dashboardDraft = null) }
    }

    internal fun finishDashboardEdit(): DashboardEditStatus {
        val draft = dashboardFlowDraft ?: return DashboardEditStatus.FAILED
        val original = dashboardFlowDraftOriginal
        val saved = original == workspace.dashboardItems && (draft == original || saveDashboard(draft))
        dashboardEdit = null
        dashboardFlowDraft = null
        dashboardFlowDraftOriginal = null
        showDashboard(_state.value.columns)
        return if (saved) DashboardEditStatus.SAVED else DashboardEditStatus.FAILED
    }

    fun onDrawerToggle(open: Boolean) {
        if (open && dashboardFlowDraft != null) return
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
        val columns = preferencesStore.gridColumns
        if (columns != _state.value.columns) {
            cancelDashboardEdit()
            restoreDashboard(columns)
        }
        _state.update { it.copy(categoryPages = buildCategoryPages(it.categorizedApps)) }
    }

    fun setPageIconSize(pageKey: String, size: IconSize) {
        preferencesStore.setPageIconSize(pageKey, size)
        _state.update { it.copy(pageIconSizes = preferencesStore.pageIconSizes()) }
    }

    fun completeOnboarding() {
        preferencesStore.onboardingCompleted = true
        _state.update { it.copy(onboardingCompleted = true) }
    }

    private fun dashboard(columns: Int) = DashboardWorkspace(
        GridSize(columns, MAX_DASHBOARD_ROWS),
        fillRows = dashboardFitRows ?: DEFAULT_DASHBOARD_ROWS,
    )

    /** The first dashboard page reports how many rows fit, so new apps land where they show. */
    fun onDashboardFitRows(rows: Int) {
        dashboardFitRows = rows
    }

    private fun restoreDashboard(columns: Int) {
        // Dynamic flow mode renders all saved items without dropping items to unplaced.
        showDashboard(columns)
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
        _state.update {
            it.copy(
                columns = columns,
                dashboardItems = workspace.dashboardItems,
                dashboardDraft = null,
                unplacedDashboardItems = emptyList(),
                categoryWidgets = groupCategoryWidgets(),
                dashboardPageNames = workspace.dashboardPageNames,
                dashboardPinnedBottomPages = workspace.dashboardPinnedBottomPages,
                categories = workspace.categories(),
            )
        }
        updateSuggestions()
    }

    private fun effectiveUsageFor(storedId: StoredAppId): AppUsage? {
        val base = usageByApp[storedId] ?: return null
        val local = localLaunchesSinceRefresh[storedId] ?: return base
        val (extraCount, lastLocalAt) = local
        return base.copy(
            launchCount = base.launchCount + extraCount,
            lastUsedAtMillis = maxOf(base.lastUsedAtMillis ?: 0L, lastLocalAt),
        )
    }

    private fun recordLocalLaunch(appId: AppId) {
        val storedId = appId.toStoredAppId()
        val now = System.currentTimeMillis()
        val prev = localLaunchesSinceRefresh[storedId]
        localLaunchesSinceRefresh[storedId] = ((prev?.first ?: 0) + 1) to now
        updateSuggestions()
    }

    private fun updateSuggestions() {
        suggestionExpiryJob?.cancel()
        suggestionExpiryJob = null
        val nowMillis = System.currentTimeMillis()
        val current = _state.value
        val pinned = workspace.dashboardItems.filterIsInstance<DashboardItem.AppShortcut>()
            .map { AppId(it.appId.componentName, it.appId.userSerial) }
        // Dock apps are already one tap away on every page, so they never duplicate here.
        val docked = workspace.dockApps.map { AppId(it.appId.componentName, it.appId.userSerial) }
        val excluded = pinned + docked
        val hidden = current.hiddenAppIds
        val hasUsage = !current.showUsageAccessPrompt || localLaunchesSinceRefresh.isNotEmpty()
        val allVisibleUsage = usageByApp.entries
            .filterNot { (storedId, _) -> encodeHiddenAppKey(storedId) in hidden }
            .mapNotNull { (storedId, _) -> effectiveUsageFor(storedId) }
        val rankedFrequency = rankFrequencyApps(
            apps = allVisibleUsage,
            excluded = excluded,
            nowMillis = nowMillis,
            usageEnabled = hasUsage,
        ).mapNotNull { current.appsById[it.appId.toStoredAppId()] }

        if (!suggestionUsageLoaded) {
            _state.update { it.copy(frequencyApps = rankedFrequency) }
            return
        }
        val visibleUsage = suggestionUsage.filterNot { encodeHiddenAppKey(it.appId.toStoredAppId()) in hidden }
        val slots = arrangeSuggestions(suggestionSlots, visibleUsage, excluded, nowMillis, current.columns)
        val slotIds = slots.map { it?.appId }
        if (slotIds != suggestionSlots) {
            suggestionSlots = slotIds
            preferencesStore.suggestionSlots = slotIds.map { it?.toStoredAppId() }
        }
        _state.update {
            it.copy(
                frequencyApps = rankedFrequency,
                suggestionSlots = slots.map { app -> app?.let { current.appsById[app.appId.toStoredAppId()] } },
            )
        }
        val nextExpiry = slots.filterNotNull().minOfOrNull { checkNotNull(it.lastUsedAtMillis) + SUGGESTION_INACTIVITY_MS }
        if (nextExpiry != null) {
            suggestionExpiryJob = viewModelScope.launch {
                delay(nextExpiry - nowMillis)
                suggestionExpiryJob = null
                updateSuggestions()
            }
        }
    }

    private fun enqueueRefresh() {
        // Every refresh reads usage, so each one restarts the resume debounce. Without this the
        // first onResume after a cold start ran a second full refresh behind the one from init.
        lastUsageRefreshAt = System.currentTimeMillis()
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

        val nowMillis = System.currentTimeMillis()
        val usageByPackage = if (usageStats.hasAccess()) usageStats.readCurrentUser(nowMillis) else emptyMap()
        val hasUsageAccess = usageStats.hasAccess()
        val currentUser = Process.myUserHandle()
        val tiles = launchables.associate { app ->
            app.id to AppTile(
                key = "${app.id.componentName}@${app.id.userSerial}",
                label = app.label,
                icon = iconCache.get(app.component, app.userHandle),
                packageName = app.component.packageName,
                appId = app.id,
                launch = {
                    recordLocalLaunch(app.id)
                    runCatching {
                        launcherApps.startMainActivity(app.component, app.userHandle, null, null)
                    }
                }
            )
        }

        val usageByApp = launchables.associate { app ->
            // Usage events only cover this process's user, so other profiles rank by label.
            val usage = usageByPackage[app.component.packageName]
                ?.takeIf { hasUsageAccess && app.userHandle == currentUser }
            app.id to AppUsage(app.id, app.label, usage?.lastUsedAtMillis, usage?.foregroundVisits ?: usage?.launchCount ?: 0)
        }
        this.usageByApp = usageByApp.mapKeys { it.key.toStoredAppId() }
        if (hasUsageAccess) localLaunchesSinceRefresh.clear()
        iconColors.clear()
        fun ranked(apps: List<AppUsage>) =
            UsageRanking.rank(apps, nowMillis, enabled = hasUsageAccess)
                .map { tiles.getValue(it.app.appId) }

        categoryInputs = launchables.associate { app ->
            app.id.toStoredAppId() to CategoryInput(
                app.id, app.component.packageName, app.label, app.metadataCategory, app.isSystemApp,
            )
        }
        val categorized = launchables.groupBy { app ->
            categoryFor(categoryInputs.getValue(app.id.toStoredAppId()))
        }.mapValues { (_, categoryApps) -> ranked(categoryApps.map { usageByApp.getValue(it.id) }) }

        suggestionUsage = launchables.mapNotNull { app ->
            if (!hasUsageAccess || app.userHandle != currentUser) return@mapNotNull null
            val usage = usageByPackage[app.component.packageName] ?: return@mapNotNull null
            usageByApp.getValue(app.id).copy(launchCount = usage.foregroundVisits)
        }
        suggestionUsageLoaded = true

        val apps = tiles.values.toList()
        _state.update { current ->
            current.copy(
                apps = apps,
                categorizedApps = categorized,
                appsById = tiles.mapKeys { it.key.toStoredAppId() },
                categoryPages = buildCategoryPages(categorized),
                showUsageAccessPrompt = !hasUsageAccess,
                loading = false,
                loadError = null
            )
        }
        updateSuggestions()
        _state.update { it.copy(dockApps = resolveDock()) }
    }

    private fun categoryFor(input: CategoryInput, useOverride: Boolean = true): CategoryId =
        categoryRules.categorize(
            packageName = input.packageName,
            metadataCategory = input.metadataCategory,
            isSystemApp = input.isSystemApp,
            override = if (useOverride) workspace.categoryOverrideFor(input.appId) else null,
            label = input.label,
        ).categoryId

    /** The category an app is in now, the one the rules would pick, and whether the user chose it. */
    internal fun categoryChoice(appId: AppId): CategoryChoice? {
        val input = categoryInputs[appId.toStoredAppId()] ?: return null
        return CategoryChoice(
            current = categoryFor(input),
            automatic = categoryFor(input, useOverride = false),
            chosen = workspace.categoryOverrideFor(appId) != null,
        )
    }

    /** Puts an app in [category], or back where the rules put it when null. */
    internal fun moveAppToCategory(appId: AppId, category: CategoryId?): DashboardEditStatus {
        val key = appId.toStoredAppId()
        val overrides = if (category == null) {
            workspace.categoryOverrides - key
        } else {
            workspace.categoryOverrides + (key to category.value)
        }
        if (!saveWorkspace(workspace.copy(categoryOverrides = overrides))) return DashboardEditStatus.FAILED
        recategorize()
        return DashboardEditStatus.SAVED
    }

    /** Adds a category of the user's own and returns it, or null if it could not be saved. */
    internal fun createCategory(name: String): CategoryId? {
        val trimmed = name.trim().take(MAX_PAGE_NAME_LENGTH)
        if (trimmed.isEmpty()) return null
        val existing = workspace.categories().firstOrNull { it.displayName.equals(trimmed, ignoreCase = true) }
        if (existing != null) return existing.id
        val id = generateSequence(1) { it + 1 }
            .map { "$CUSTOM_CATEGORY_PREFIX${trimmed.toCategorySlug()}" + if (it == 1) "" else "-$it" }
            .first { candidate -> workspace.customCategories.none { it.id == candidate } }
        val saved = saveWorkspace(workspace.copy(customCategories = workspace.customCategories + CustomCategory(id, trimmed)))
        return if (saved) CategoryId(id) else null
    }

    internal fun renameCategory(category: CategoryId, name: String): DashboardEditStatus {
        val trimmed = name.trim().take(MAX_PAGE_NAME_LENGTH)
        if (trimmed.isEmpty() || workspace.customCategories.none { it.id == category.value }) {
            return DashboardEditStatus.FAILED
        }
        val renamed = workspace.customCategories.map { if (it.id == category.value) it.copy(name = trimmed) else it }
        if (!saveWorkspace(workspace.copy(customCategories = renamed))) return DashboardEditStatus.FAILED
        recategorize()
        return DashboardEditStatus.SAVED
    }

    /**
     * Deletes a category of the user's own. Its apps go back to where the rules put them. Returns
     * the widget ids that were on its page, for the caller to release, or null if nothing changed.
     */
    internal fun deleteCategory(category: CategoryId): List<Int>? {
        if (workspace.customCategories.none { it.id == category.value }) return null
        val widgets = workspace.categoryWidgets.filter { it.categoryId == category.value }
        val candidate = workspace.copy(
            customCategories = workspace.customCategories.filterNot { it.id == category.value },
            categoryOverrides = workspace.categoryOverrides.filterValues { it != category.value },
            categoryWidgets = workspace.categoryWidgets - widgets.toSet(),
        )
        if (!saveWorkspace(candidate)) return null
        recategorize()
        return widgets.map { it.appWidgetId }
    }

    /** Re-sorts the loaded apps into categories after a category or override change. */
    private fun recategorize() {
        _state.update { current ->
            val categorized = current.apps.groupBy { tile ->
                tile.appId?.let { categoryInputs[it.toStoredAppId()] }?.let(::categoryFor)
                    ?: DefaultCategories.Other.id
            }
            // Keep each category's existing ranking order.
            val order = current.categorizedApps.values.flatten().withIndex().associate { it.value.key to it.index }
            val sorted = categorized.mapValues { (_, apps) -> apps.sortedBy { order[it.key] ?: Int.MAX_VALUE } }
            current.copy(categorizedApps = sorted, categoryPages = buildCategoryPages(sorted))
        }
    }

    private fun buildCategoryPages(
        categorizedApps: Map<CategoryId, List<AppTile>>
    ): List<PageInfo> {
        val pages = mutableListOf<PageInfo>()
        for (category in workspace.categories()) {
            if (!categorizedApps[category.id].isNullOrEmpty() &&
                preferencesStore.isCategoryVisible(category.id)
            ) {
                pages.add(PageInfo(title = category.displayName, category = category.id))
            }
        }
        return pages
    }
}

/** What the category rules read about one app. */
internal data class CategoryInput(
    val appId: AppId,
    val packageName: String,
    val label: String,
    val metadataCategory: AppMetadataCategory,
    val isSystemApp: Boolean,
)

internal data class CategoryChoice(
    val current: CategoryId,
    val automatic: CategoryId,
    /** True when the user picked [current] rather than the rules. */
    val chosen: Boolean,
)

/** "Farm Tools" -> "farm-tools", for a readable custom category id. */
private fun String.toCategorySlug(): String =
    lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "category" }.take(32)
