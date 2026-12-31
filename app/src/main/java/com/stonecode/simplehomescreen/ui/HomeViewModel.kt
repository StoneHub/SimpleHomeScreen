package com.stonecode.simplehomescreen.ui

import android.app.Application
import android.content.pm.LauncherApps
import android.os.LocaleList
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stonecode.simplehomescreen.core.AndroidUsageStats
import com.stonecode.simplehomescreen.core.IconCache
import com.stonecode.simplehomescreen.core.Launchable
import com.stonecode.simplehomescreen.core.LauncherAppSource
import com.stonecode.simplehomescreen.core.dominantColor
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.AppSortMode
import com.stonecode.simplehomescreen.domain.AppSortOrder
import com.stonecode.simplehomescreen.domain.AppUsage
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.CategoryRuleEngine
import com.stonecode.simplehomescreen.domain.LaunchLog
import com.stonecode.simplehomescreen.domain.SortableApp
import com.stonecode.simplehomescreen.domain.UsageRanking
import com.stonecode.simplehomescreen.domain.buildHomeList
import com.stonecode.simplehomescreen.domain.launcherCategoryRules
import com.stonecode.simplehomescreen.storage.CUSTOM_CATEGORY_PREFIX
import com.stonecode.simplehomescreen.storage.CategoryWidget
import com.stonecode.simplehomescreen.storage.CustomCategory
import com.stonecode.simplehomescreen.storage.DashboardFlowOperations
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.DockShortcut
import com.stonecode.simplehomescreen.storage.HiddenAppCoordinator
import com.stonecode.simplehomescreen.storage.PreferencesStore
import com.stonecode.simplehomescreen.storage.WidgetSize
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.storage.WorkspaceLoadResult
import com.stonecode.simplehomescreen.storage.WorkspaceSaveResult
import com.stonecode.simplehomescreen.storage.WorkspaceStore
import com.stonecode.simplehomescreen.storage.encodeHiddenAppKey
import com.stonecode.simplehomescreen.storage.toAppId
import com.stonecode.simplehomescreen.storage.toDockId
import com.stonecode.simplehomescreen.storage.toStoredAppId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val MAX_NAME_LENGTH = 40

/** Category pages keep their order for this long, so they don't reshuffle on every return. */
private const val CATEGORY_RANKING_MS = 2 * 60 * 1000L

/** Bounded concurrency for background icon decoding so first paint stays snappy without thrashing. */
private const val ICON_DECODE_CONCURRENCY = 4
private const val ICON_BATCH_SIZE = 24

/**
 * The most apps the dock holds. It is one row that does not scroll, so with more than this the
 * icons would get too small to tap.
 */
private const val MAX_DOCK_APPS = 6

/**
 * Loads what the home screen shows and saves what the user changes.
 *
 * Installed apps are loaded again when they, the language or the profiles change. How apps are used
 * is read again on every return to the home screen.
 */
internal class HomeViewModel(application: Application) : AndroidViewModel(application) {

    val preferencesStore = PreferencesStore(application)

    private val launcherApps = checkNotNull(application.getSystemService(LauncherApps::class.java))
    private val appSource = LauncherAppSource(application, launcherApps)
    private val iconCache = IconCache(application)
    private val usageStats = AndroidUsageStats(application)
    private val categoryRules = CategoryRuleEngine(launcherCategoryRules)

    private val workspaceStore = WorkspaceStore(application)
    private val loadedWorkspace = workspaceStore.loadWorkspace()

    private val _state = MutableStateFlow(
        HomeState(
            workspace = (loadedWorkspace as? WorkspaceLoadResult.Loaded)?.workspace ?: Workspace(),
            workspaceError = (loadedWorkspace as? WorkspaceLoadResult.RecoveryRequired)?.problem?.toString(),
        ),
    )
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private val workspace: Workspace get() = _state.value.workspace

    /** What Android knows about each app in [HomeState.apps]. */
    private var installed: Map<AppId, Launchable> = emptyMap()
    private var visitsByPackage: Map<String, List<Long>> = emptyMap()
    private val launchLog = LaunchLog()

    private var refreshJob: Job? = null
    private var iconLoadJob: Job? = null
    private var refreshAgain = false
    private var appsStale = true
    private var appsLoadedFor: Pair<LocaleList, List<UserHandle>>? = null
    private var categoriesRankedAt = 0L

    init {
        appSource.registerCallbacks { event ->
            iconLoadJob?.cancel()
            iconCache.evictPackage(event.pkg, appSource.userSerialFor(event.user))
            appsStale = true
            refresh()
        }
    }

    override fun onCleared() {
        preferencesStore.close()
        appSource.unregisterCallbacks()
        iconCache.clear()
    }

    /** The home screen is about to be seen: catch up on installed apps and usage in one pass. */
    fun onShown() {
        if (languageAndProfiles() != appsLoadedFor) appsStale = true
        refresh()
    }

    /** Another app covers the home screen. Updating the list now means nobody sees its icons move. */
    fun onHidden() = updateHomeList()

    private fun refresh() {
        refreshAgain = true
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            while (refreshAgain) {
                refreshAgain = false
                refreshOnce()
            }
        }
    }

    private suspend fun refreshOnce() = coroutineScope {
        val now = System.currentTimeMillis()
        val usage = async { usageStats.readSnapshot(now) }
        val loadedApps = if (appsStale) loadApps() else null
        val appsChanged = loadedApps != null
        val snapshot = usage.await()
        val needsUsageAccess = !snapshot.hasAccess
        if (needsUsageAccess != _state.value.needsUsageAccess) {
            categoriesRankedAt = 0L
            _state.update { it.copy(needsUsageAccess = needsUsageAccess) }
        }
        visitsByPackage = snapshot.visitsByPackage
        updateHomeList()
        if (appsChanged || categoriesRankedAt == 0L || now - categoriesRankedAt >= CATEGORY_RANKING_MS) {
            rankCategories()
        }
        if (loadedApps != null) {
            hydrateIcons(loadedApps)
        }
    }

    /** The names and the list of apps depend on these, and no callback tells when they change. */
    private fun languageAndProfiles(): Pair<LocaleList, List<UserHandle>> =
        getApplication<Application>().resources.configuration.locales to launcherApps.profiles

    private suspend fun loadApps(): List<Launchable>? {
        appsStale = false
        appsLoadedFor = languageAndProfiles()
        val launchables = try {
            appSource.loadLaunchables()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // Tried again on the next return to the home screen.
            appsStale = true
            _state.update { it.copy(loading = false, loadError = failure.toString()) }
            return null
        }
        val ownPackage = getApplication<Application>().packageName
        val others = launchables.filterNot { it.id.packageName == ownPackage }
        iconCache.ensureCapacity(others.size + 32)
        val previousTiles = _state.value.apps
        // Publish immediately using memory-cached icons, keeping any prior rendered icon during reloads
        // instead of blinking back to a blank placeholder.
        val tiles = others.associate { app ->
            val previousIcon = previousTiles[app.id]?.icon?.takeIf { it !== iconCache.placeholder }
            val cached = iconCache.peek(app.component, app.id.userSerial) ?: previousIcon ?: iconCache.placeholder
            app.id to AppTile(app.id, app.label, cached) { launch(app) }
        }
        installed = others.associateBy { it.id }
        _state.update { it.copy(apps = tiles, loading = false, loadError = null) }
        return others
    }

    private fun hydrateIcons(apps: List<Launchable>) {
        iconLoadJob?.cancel()
        val currentState = _state.value
        val needsHydration = apps.filter { app ->
            iconCache.peek(app.component, app.id.userSerial) == null ||
                currentState.apps[app.id]?.icon === iconCache.placeholder
        }
        if (needsHydration.isEmpty()) return
        val priorityIds = buildSet {
            currentState.workspace.dockApps.forEach { add(it.appId.toAppId()) }
            currentState.workspace.dashboardItems
                .filterIsInstance<DashboardItem.AppShortcut>()
                .forEach { add(it.appId.toAppId()) }
            currentState.homeList.likely.forEach { add(it.appId) }
            currentState.homeList.recent.forEach { add(it.appId) }
        }
        val (priority, rest) = needsHydration.partition { it.id in priorityIds }
        iconLoadJob = viewModelScope.launch {
            val permits = Semaphore(ICON_DECODE_CONCURRENCY)
            if (priority.isNotEmpty()) {
                applyIcons(decodeIconBatch(priority, permits))
            }
            for (chunk in rest.chunked(ICON_BATCH_SIZE)) {
                applyIcons(decodeIconBatch(chunk, permits))
            }
        }
    }

    private suspend fun decodeIconBatch(
        batch: List<Launchable>,
        permits: Semaphore,
    ): Map<AppId, ImageBitmap> = coroutineScope {
        batch.map { app ->
            async {
                permits.withPermit {
                    app.id to iconCache.get(app.component, app.userHandle, app.id.userSerial, app.iconLoader)
                }
            }
        }.awaitAll().toMap()
    }

    private fun applyIcons(decoded: Map<AppId, ImageBitmap>) {
        if (decoded.isEmpty()) return
        _state.update { state ->
            var anyChanged = false
            val updatedApps = state.apps.mapValues { (id, tile) ->
                val icon = decoded[id]
                if (icon != null && tile.icon !== icon) {
                    anyChanged = true
                    tile.copy(icon = icon)
                } else tile
            }
            if (!anyChanged) return@update state
            state.copy(
                apps = updatedApps,
                homeList = state.homeList.mapNotNull { updatedApps[it.appId] ?: it },
                appsByCategory = state.appsByCategory.mapValues { (_, list) ->
                    list.map { updatedApps[it.appId] ?: it }
                },
            )
        }
    }

    private fun launch(app: Launchable) {
        val started = runCatching { launcherApps.startMainActivity(app.component, app.userHandle, null, null) }
        if (started.isSuccess) launchLog.record(app.id, System.currentTimeMillis())
    }

    /** How often [appId] was opened, as far back as Android remembers. */
    fun timesOpened(appId: AppId): Int = installed[appId]?.let(::usageOf)?.launchCount ?: 0

    private fun usageOf(app: Launchable): AppUsage {
        // Android reports usage for this process's own user. For other profiles there is only the log.
        val reported = visitsByPackage[app.id.packageName]?.takeIf { app.userHandle == Process.myUserHandle() }
        return AppUsage(app.id, app.label, launchLog.addTo(app.id, reported.orEmpty()))
    }

    private fun updateHomeList() {
        val preferences = preferencesStore.preferences.value
        val elsewhere = workspace.dockApps.map { it.appId } +
            workspace.dashboardItems.filterIsInstance<DashboardItem.AppShortcut>().map { it.appId }
        val list = buildHomeList(
            usage = installed.values.filterNot { preferences.isAppHidden(it.id.toStoredAppId()) }.map(::usageOf),
            elsewhere = elsewhere.map { it.toAppId() },
            nowMillis = System.currentTimeMillis(),
            previousLikely = _state.value.homeList.likely.map { it.appId },
        )
        _state.update { state -> state.copy(homeList = list.mapNotNull(state.apps::get)) }
    }

    private fun rankCategories() {
        val now = System.currentTimeMillis()
        val ranked = UsageRanking.rank(installed.values.map(::usageOf), now, enabled = !_state.value.needsUsageAccess)
            .map { it.app.appId }
        _state.update { state ->
            state.copy(
                appsByCategory = ranked.groupBy(
                    keySelector = { categoryOf(installed.getValue(it), state.workspace.categoryOverrideFor(it)) },
                    valueTransform = state.apps::getValue,
                ),
            )
        }
        categoriesRankedAt = now
    }

    private fun categoryOf(app: Launchable, override: CategoryId?): CategoryId = categoryRules.categorize(
        packageName = app.id.packageName,
        metadataCategory = app.metadataCategory,
        isSystemApp = app.isSystemApp,
        override = override,
        label = app.label,
    ).categoryId

    // The dashboard, the dock and hidden apps.

    fun pinApp(appId: AppId, page: Int): EditResult {
        if (preferencesStore.isAppHidden(appId.toStoredAppId())) return EditResult.FAILED
        return saveDashboard(DashboardFlowOperations.pinApp(workspace.dashboardItems, page, appId))
    }

    fun placeWidget(id: Int, provider: String, size: WidgetSize, page: Int): EditResult =
        saveDashboard(DashboardFlowOperations.addWidget(workspace.dashboardItems, page, id, provider, size))

    fun removeDashboardItem(id: String): EditResult =
        saveDashboard(DashboardFlowOperations.removeItem(workspace.dashboardItems, id))

    private fun saveDashboard(items: List<DashboardItem>?, onDurable: (() -> Unit)? = null): EditResult {
        if (items == null) return EditResult.FAILED
        val result = save(workspace.copy(dashboardItems = items), onDurable = onDurable)
        if (result == EditResult.SAVED) updateHomeList()
        return result
    }

    fun renameDashboardPage(page: Int, name: String): EditResult {
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        val names = workspace.dashboardPageNames - page
        return save(workspace.copy(dashboardPageNames = if (trimmed.isEmpty()) names else names + (page to trimmed)))
    }

    /** Puts a page's pins and widgets below the app list, or back above it. */
    fun setPinnedAtBottom(page: Int, atBottom: Boolean): EditResult {
        val pages = workspace.dashboardPinnedBottomPages
        return save(workspace.copy(dashboardPinnedBottomPages = if (atBottom) pages + page else pages - page))
    }

    /** Adds an app to the end of the dock, or takes it out when it is there. */
    fun toggleDockApp(appId: AppId): EditResult {
        val storedId = appId.toStoredAppId()
        val dock = workspace.dockApps
        val updated = when {
            dock.any { it.appId == storedId } -> dock.filterNot { it.appId == storedId }
            // An app that was uninstalled stays in the list in case it comes back, but takes no room.
            dock.count { it.appId.toAppId() in installed } >= MAX_DOCK_APPS -> return EditResult.DOCK_FULL
            else -> dock + DockShortcut(storedId.toDockId(), storedId, order = (dock.maxOfOrNull { it.order } ?: -1) + 1)
        }
        val result = save(workspace.copy(dockApps = updated))
        if (result == EditResult.SAVED) updateHomeList()
        return result
    }

    /**
     * Hides an app from the home screen, or shows it again. Hiding also removes its dashboard pin,
     * persisting the hide flag only after the pin removal lands on disk so the two stores cannot drift.
     * The app stays in the app drawer and on its category page.
     */
    fun toggleAppHidden(appId: AppId): EditResult {
        val storedId = appId.toStoredAppId()
        val key = encodeHiddenAppKey(storedId)
        val currentlyHidden = key in preferencesStore.preferences.value.hiddenAppIds
        if (!currentlyHidden) {
            val pin = workspace.dashboardItems.firstOrNull {
                it is DashboardItem.AppShortcut && encodeHiddenAppKey(it.appId) == key
            }
            if (pin != null) {
                val updatedItems = DashboardFlowOperations.removeItem(workspace.dashboardItems, pin.id)
                    ?: return EditResult.FAILED
                return saveDashboard(
                    items = updatedItems,
                    onDurable = {
                        preferencesStore.setAppHidden(storedId, true)
                        updateHomeList()
                    },
                )
            }
        }
        val result = HiddenAppCoordinator(
            isHidden = { it in preferencesStore.preferences.value.hiddenAppIds },
            setHidden = preferencesStore::setAppHidden,
            findPin = { null },
            removePin = { true },
        ).toggle(appId, key)
        updateHomeList()
        return if (result == HiddenAppCoordinator.Result.TOGGLED) EditResult.SAVED else EditResult.FAILED
    }

    /**
     * Shows [candidate] immediately and persists it durably off the main thread in order.
     * [onDurable] runs on the main thread only after a write covering [candidate] succeeds on disk.
     * If persistence fails, state rolls back to the last durable workspace and reports `workspaceError`.
     */
    private fun save(candidate: Workspace, onDurable: (() -> Unit)? = null): EditResult {
        // The saved file could not be read. Leave it as it is, so it can still be rescued.
        if (loadedWorkspace is WorkspaceLoadResult.RecoveryRequired) return EditResult.FAILED
        val scheduled = workspaceStore.saveWorkspaceAsync(candidate) { result, effective ->
            viewModelScope.launch {
                when (result) {
                    WorkspaceSaveResult.Saved -> {
                        _state.update { if (it.workspaceError == null) it else it.copy(workspaceError = null) }
                        onDurable?.invoke()
                    }
                    is WorkspaceSaveResult.Failed -> {
                        _state.update {
                            it.copy(
                                workspace = effective,
                                workspaceError = result.problem.toString(),
                            )
                        }
                        updateHomeList()
                        rankCategories()
                    }
                }
            }
        }
        if (!scheduled) return EditResult.FAILED
        _state.update { it.copy(workspace = candidate, workspaceError = null) }
        return EditResult.SAVED
    }

    // Edit mode. Changes collect in a draft, which is saved or dropped as a whole.

    fun startDashboardEdit() {
        if (workspace.dashboardItems.isEmpty()) return
        _state.update { it.copy(dashboardDraft = it.dashboardDraft ?: it.workspace.dashboardItems) }
    }

    fun cancelDashboardEdit() = _state.update { it.copy(dashboardDraft = null) }

    /**
     * Schedules saving the draft and leaves edit mode. Calls [onWidgetsRemoved] with the ids of
     * removed widgets only after the updated workspace is durably written to disk.
     */
    fun finishDashboardEdit(onWidgetsRemoved: (List<Int>) -> Unit = {}): EditResult {
        val draft = _state.value.dashboardDraft ?: return EditResult.FAILED
        val before = workspace.dashboardItems
        val removed = before.widgetIds() - draft.widgetIds().toSet()
        val result = if (draft == before) {
            if (removed.isNotEmpty()) onWidgetsRemoved(removed)
            EditResult.SAVED
        } else {
            saveDashboard(
                items = draft,
                onDurable = { if (removed.isNotEmpty()) onWidgetsRemoved(removed) },
            )
        }
        cancelDashboardEdit()
        return result
    }

    fun draftWidgetSize(id: String, size: WidgetSize) {
        draft { DashboardFlowOperations.setWidgetSize(it, id, size) }
    }

    fun draftReorder(id: String, delta: Int) {
        draft { DashboardFlowOperations.reorderItem(it, id, delta) }
    }

    fun draftMoveToPage(id: String, page: Int): Boolean =
        draft { DashboardFlowOperations.moveToPage(it, id, page) }

    fun draftRemoval(id: String) {
        draft { DashboardFlowOperations.removeItem(it, id) }
    }

    fun draftSort(page: Int, mode: AppSortMode) {
        draft { items ->
            val state = _state.value
            val apps = items.filterIsInstance<DashboardItem.AppShortcut>().filter { it.position.page == page }.map { item ->
                val appId = item.appId.toAppId()
                SortableApp(
                    id = item.id,
                    label = state.apps[appId]?.label ?: appId.componentName,
                    usage = installed[appId]?.let(::usageOf),
                    // Reading the color of an icon takes a while, so only when it is needed.
                    color = state.apps[appId]?.takeIf { mode == AppSortMode.ICON_COLOR }?.icon?.dominantColor(),
                )
            }
            val order = AppSortOrder.sort(apps, mode, System.currentTimeMillis()).map { it.id }
            DashboardFlowOperations.sortAppsOnPage(items, page, order)
        }
    }

    /** Applies [change] to the draft. False when it changed nothing. */
    private fun draft(change: (List<DashboardItem>) -> List<DashboardItem>?): Boolean {
        val changed = _state.value.dashboardDraft?.let(change) ?: return false
        _state.update { it.copy(dashboardDraft = changed) }
        return true
    }

    // Categories.

    fun placeCategoryWidget(category: CategoryId, id: Int, provider: String, heightDp: Int): EditResult {
        val widget = CategoryWidget("category-widget:$id", id, provider, category.value, heightDp)
        return save(workspace.copy(categoryWidgets = workspace.categoryWidgets.filterNot { it.id == widget.id } + widget))
    }

    fun removeCategoryWidget(id: String, onDurable: (() -> Unit)? = null): EditResult =
        save(workspace.copy(categoryWidgets = workspace.categoryWidgets.filterNot { it.id == id }), onDurable = onDurable)

    /** Null when the app is no longer installed. */
    fun categoryChoice(appId: AppId): CategoryChoice? {
        val app = installed[appId] ?: return null
        val override = workspace.categoryOverrideFor(appId)
        return CategoryChoice(
            current = categoryOf(app, override),
            automatic = categoryOf(app, override = null),
            chosen = override != null,
        )
    }

    /** Puts an app in [category], or back where the rules put it when null. */
    fun moveAppToCategory(appId: AppId, category: CategoryId?): EditResult {
        val key = appId.toStoredAppId()
        val overrides = workspace.categoryOverrides
        return saveCategories(
            workspace.copy(categoryOverrides = if (category == null) overrides - key else overrides + (key to category.value)),
        )
    }

    /** Adds a category of the user's own and returns it, or null if it could not be saved. */
    fun createCategory(name: String): CategoryId? {
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return null
        val existing = workspace.categories().firstOrNull { it.displayName.equals(trimmed, ignoreCase = true) }
        if (existing != null) return existing.id
        val id = generateSequence(1) { it + 1 }
            .map { "$CUSTOM_CATEGORY_PREFIX${trimmed.toCategorySlug()}" + if (it == 1) "" else "-$it" }
            .first { candidate -> workspace.customCategories.none { it.id == candidate } }
        val saved = save(workspace.copy(customCategories = workspace.customCategories + CustomCategory(id, trimmed)))
        return if (saved == EditResult.SAVED) CategoryId(id) else null
    }

    fun renameCategory(category: CategoryId, name: String): EditResult {
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return EditResult.FAILED
        return save(
            workspace.copy(
                customCategories = workspace.customCategories.map {
                    if (it.id == category.value) it.copy(name = trimmed) else it
                },
            ),
        )
    }

    /**
     * Deletes a category of the user's own. Its apps go back to where the rules put them. Invokes
     * [onWidgetsRemoved] with the deleted widget ids only after the change lands on disk.
     */
    fun deleteCategory(category: CategoryId, onWidgetsRemoved: (List<Int>) -> Unit = {}): EditResult {
        val (removed, kept) = workspace.categoryWidgets.partition { it.categoryId == category.value }
        val removedIds = removed.map { it.appWidgetId }
        return saveCategories(
            candidate = workspace.copy(
                customCategories = workspace.customCategories.filterNot { it.id == category.value },
                categoryOverrides = workspace.categoryOverrides.filterValues { it != category.value },
                categoryWidgets = kept,
            ),
            onDurable = { if (removedIds.isNotEmpty()) onWidgetsRemoved(removedIds) },
        )
    }

    private fun saveCategories(candidate: Workspace, onDurable: (() -> Unit)? = null): EditResult {
        val result = save(candidate, onDurable = onDurable)
        if (result == EditResult.SAVED) rankCategories()
        return result
    }
}

private fun List<DashboardItem>.widgetIds(): List<Int> =
    filterIsInstance<DashboardItem.Widget>().map { it.appWidgetId }

/** "Farm Tools" -> "farm-tools", for a readable custom category id. */
private fun String.toCategorySlug(): String =
    lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "category" }.take(32)
