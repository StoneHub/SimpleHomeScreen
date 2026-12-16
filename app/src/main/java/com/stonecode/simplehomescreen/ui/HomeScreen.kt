package com.stonecode.simplehomescreen.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.stonecode.simplehomescreen.storage.IconSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.stonecode.simplehomescreen.storage.NavigationLayout
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.inferWidgetSize
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.dashboardPageCount
import com.stonecode.simplehomescreen.storage.encodeHiddenAppKey
import com.stonecode.simplehomescreen.storage.toStoredAppId
import com.stonecode.simplehomescreen.widgets.WidgetController
import kotlinx.coroutines.launch
import androidx.compose.animation.Crossfade
import com.stonecode.simplehomescreen.domain.AppSortMode
import kotlin.math.roundToInt
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.storage.CUSTOM_CATEGORY_PREFIX

private const val MIN_CATEGORY_WIDGET_DP = 72
private const val MAX_CATEGORY_WIDGET_DP = 420

@Composable
fun HomeScreen(
    widgetController: WidgetController,
    onRequestUsageAccess: () -> Unit,
    onRequestHomeRole: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val preferences by viewModel.preferencesStore.preferences.collectAsState()
    val context = LocalContext.current
    val editingDashboard = state.dashboardDraft != null

    if (!state.onboardingCompleted && !state.loading && state.apps.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.onboarding_title)) },
            text = { Text(stringResource(R.string.onboarding_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.completeOnboarding()
                    onRequestHomeRole()
                }) {
                    Text(stringResource(R.string.onboarding_use_launcher))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::completeOnboarding) {
                    Text(stringResource(R.string.onboarding_preview))
                }
            }
        )
    }

    val density = LocalDensity.current

    fun showMessage(message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun reportEdit(status: DashboardEditStatus) {
        when (status) {
            DashboardEditStatus.SAVED -> Unit
            DashboardEditStatus.FULL -> showMessage(R.string.dashboard_full)
            DashboardEditStatus.DOCK_FULL -> showMessage(R.string.dock_full)
            DashboardEditStatus.FAILED -> showMessage(R.string.workspace_recovery_required)
        }
    }

    val pinnedApps = remember(state.dashboardItems, state.unplacedDashboardItems) {
        (state.dashboardItems + state.unplacedDashboardItems)
            .filterIsInstance<DashboardItem.AppShortcut>()
            .associateBy { it.appId }
    }
    val dockedAppIds = remember(state.dockApps) {
        state.dockApps.mapNotNull { it.appId }.map { it.toStoredAppId() }.toSet()
    }

    fun dashboardAction(app: AppTile, targetDashboardPage: Int = 0): DashboardMenuAction? {
        val id = app.appId ?: return null
        val storedId = id.toStoredAppId()
        // A hidden app cannot be pinned to the dashboard; hideAction already offers "Show on dashboard".
        if (encodeHiddenAppKey(storedId) in state.hiddenAppIds) return null
        val shortcut = pinnedApps[storedId]
        return if (shortcut == null) {
            DashboardMenuAction(R.string.dashboard_add_app) { reportEdit(viewModel.onAppPinned(id, targetDashboardPage)) }
        } else {
            DashboardMenuAction(R.string.dashboard_remove_app) {
                reportEdit(viewModel.onDashboardItemRemoved(shortcut.id))
            }
        }
    }

    fun dockAction(app: AppTile): DashboardMenuAction? {
        val id = app.appId ?: return null
        val storedId = id.toStoredAppId()
        val docked = storedId in dockedAppIds
        // Do not offer to dock a hidden app (and don't duplicate hideAction's "Show on dashboard");
        // still allow removing an app that was already docked before it was hidden.
        if (encodeHiddenAppKey(storedId) in state.hiddenAppIds && !docked) return null
        return if (!docked) {
            DashboardMenuAction(R.string.dock_add) { reportEdit(viewModel.toggleDockApp(id)) }
        } else {
            DashboardMenuAction(R.string.dock_remove) { reportEdit(viewModel.toggleDockApp(id)) }
        }
    }

    fun hideAction(app: AppTile): DashboardMenuAction? {
        val id = app.appId ?: return null
        return if (encodeHiddenAppKey(id.toStoredAppId()) !in state.hiddenAppIds) {
            DashboardMenuAction(R.string.hide_app) { reportEdit(viewModel.toggleAppHidden(id)) }
        } else {
            DashboardMenuAction(R.string.unhide_app) { reportEdit(viewModel.toggleAppHidden(id)) }
        }
    }

    fun removeDashboardItem(item: DashboardItem) {
        if (editingDashboard) {
            if (!viewModel.stageItemRemoval(item.id)) {
                showMessage(R.string.dashboard_invalid_drop)
            }
            return
        }
        val status = viewModel.onDashboardItemRemoved(item.id)
        if (status == DashboardEditStatus.SAVED && item is DashboardItem.Widget) {
            widgetController.deleteId(item.appWidgetId)
        }
        reportEdit(status)
    }

    val pendingWidgetId = rememberSaveable { mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID) }
    // Null places the pending widget on a dashboard page; otherwise on that category page.
    var pendingWidgetCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingWidgetDashboardPage by rememberSaveable { mutableIntStateOf(0) }

    fun finishPending(keepWidget: Boolean = false) {
        val id = pendingWidgetId.intValue
        pendingWidgetId.intValue = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetCategory = null
        pendingWidgetDashboardPage = 0
        if (!keepWidget && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            widgetController.deleteId(id)
        }
    }

    fun launchWidgetActivity(launch: () -> Unit) {
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            finishPending()
            showMessage(R.string.widget_add_failed)
        } catch (_: SecurityException) {
            finishPending()
            showMessage(R.string.widget_add_failed)
        }
    }

    fun placeWidget(id: Int) {
        val info = widgetController.getAppWidgetInfo(id)
        if (info == null) {
            finishPending()
            showMessage(R.string.widget_add_failed)
            return
        }
        pendingWidgetCategory?.let { category ->
            // Provider XML uses dp; AppWidgetManager returns the resolved pixel dimensions.
            val heightDp = with(density) { info.minHeight.toDp().value.roundToInt() }
                .coerceIn(MIN_CATEGORY_WIDGET_DP, MAX_CATEGORY_WIDGET_DP)
            val status = viewModel.onCategoryWidgetPlaced(
                CategoryId(category), id, info.provider.flattenToString(), heightDp,
            )
            finishPending(keepWidget = status == DashboardEditStatus.SAVED)
            reportEdit(status)
            return
        }
        val size = with(density) {
            inferWidgetSize(
                minWidthDp = info.minWidth.toDp().value.roundToInt(),
                minHeightDp = info.minHeight.toDp().value.roundToInt(),
                targetCellWidth = info.targetCellWidth,
                targetCellHeight = info.targetCellHeight,
            )
        }
        val status = viewModel.onWidgetPlaced(
            id = id,
            provider = info.provider.flattenToString(),
            size = size,
            page = pendingWidgetDashboardPage,
        )
        finishPending(keepWidget = status == DashboardEditStatus.SAVED)
        reportEdit(status)
    }

    val configureLauncher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val id = pendingWidgetId.intValue
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) placeWidget(id) else finishPending()
    }

    fun configureOrPlaceWidget(id: Int) {
        val configureComponent = widgetController.getAppWidgetInfo(id)?.configure
        if (configureComponent == null) {
            placeWidget(id)
            return
        }
        launchWidgetActivity {
            configureLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = configureComponent
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                }
            )
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val id = pendingWidgetId.intValue
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) configureOrPlaceWidget(id) else finishPending()
    }

    val pickLauncher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        handlePickResult(
            result = result,
            id = pendingWidgetId.intValue,
            widgetController = widgetController,
            onWidgetReady = { id -> configureOrPlaceWidget(id) },
            onBindRequired = { id, provider, options ->
                launchWidgetActivity {
                    bindLauncher.launch(widgetController.requestBindIntent(id, provider, options))
                }
            },
            onFailure = { finishPending() }
        )
    }

    fun startWidgetPicker(category: CategoryId? = null, dashboardPage: Int = 0) {
        if (pendingWidgetId.intValue != AppWidgetManager.INVALID_APPWIDGET_ID) return
        val id = widgetController.allocateId()
        pendingWidgetId.intValue = id
        pendingWidgetCategory = category?.value
        pendingWidgetDashboardPage = dashboardPage
        launchWidgetActivity {
            pickLauncher.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            })
        }
    }

    val savedPageCount = dashboardPageCount(state.dashboardItems)
    val dashboardPages = maxOf(savedPageCount, dashboardPageCount(state.dashboardDraft.orEmpty()))
    val categories = state.categoryPages
    val pageCount = dashboardPages + categories.size
    val pagerState = rememberPagerState(
        initialPage = state.currentPage.coerceIn(0, pageCount - 1),
        pageCount = { pageCount },
    )
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage.coerceIn(0, pageCount - 1)
    val categoryIndex = currentPage - dashboardPages

    @Composable
    fun dashboardTitle(page: Int): String = state.dashboardPageNames[page]
        ?: if (dashboardPages > 1) {
            stringResource(R.string.dashboard_page_number, page + 1)
        } else {
            stringResource(R.string.dashboard)
        }

    fun cancelEdit() {
        pagerState.requestScrollToPage(currentPage.coerceAtMost(savedPageCount - 1))
        viewModel.cancelDashboardEdit()
    }

    BackHandler(enabled = state.drawerOpen || editingDashboard) {
        if (state.drawerOpen) viewModel.onDrawerToggle(false) else cancelEdit()
    }

    fun openSettings() {
        context.startActivity(Intent(context, SettingsActivity::class.java))
    }

    var movingApp by remember { mutableStateOf<AppId?>(null) }
    var renamingCategory by remember { mutableStateOf<AppCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<AppCategory?>(null) }

    val drawerSwipe = rememberDrawerSwipe(onOpen = { viewModel.onDrawerToggle(true) })

    CompositionLocalProvider(LocalMoveToCategory provides { appId -> movingApp = appId }) {
    PolarizedAcrylicBackdrop(modifier = modifier) {
        Scaffold(containerColor = Color.Transparent) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Before the inset padding, so the strip under the navigation bar counts too.
                    .drawerSwipe(drawerSwipe, enabled = !editingDashboard)
                    .padding(padding)
            ) {
                if (state.loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.loadError?.let { message ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.apps_load_failed), style = MaterialTheme.typography.titleMedium)
                            Text(message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                state.workspaceError?.let { message ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.workspace_recovery_required), style = MaterialTheme.typography.titleMedium)
                            Text(message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // Usage access prompt
                if (state.showUsageAccessPrompt) {
                    UsageAccessCallout(
                        onOpenSettings = {
                            onRequestUsageAccess()
                            viewModel.onUsageAccessChanged()
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                }

                // Sync pager -> viewModel
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage }.collect { page ->
                        viewModel.onPageChanged(page)
                    }
                }

                // Every page shows its title: a dashboard page's saved name, or its category.
                Crossfade(
                    targetState = if (categoryIndex >= 0) categories[categoryIndex].title else dashboardTitle(currentPage),
                    label = "pageTitle",
                ) { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            shadow = LocalWallpaperShadow.current,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }

                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !editingDashboard,
                    key = { page -> categories.getOrNull(page - dashboardPages)?.category?.value ?: page },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    val pageKey = if (page < dashboardPages) {
                        dashboardPageKey(page)
                    } else {
                        categoryPageKey(categories.getOrNull(page - dashboardPages)?.category?.value.orEmpty())
                    }
                    val pageIconSize = state.pageIconSizes[pageKey] ?: IconSize.MEDIUM
                    CompositionLocalProvider(LocalIconSize provides pageIconSize) {
                    if (page < dashboardPages) {
                        DashboardPage(
                            state = state,
                            page = page,
                            pageCount = dashboardPages,
                            onPageSelected = { pagerState.requestScrollToPage(it) },
                            controller = widgetController,
                            suggestionAction = { app -> dashboardAction(app, targetDashboardPage = page) },
                            dockAction = ::dockAction,
                            hideAction = ::hideAction,
                            onRemove = ::removeDashboardItem,
                            onAddWidget = { startWidgetPicker(dashboardPage = page) },
                            onEdit = viewModel::startDashboardEdit,
                            onDone = {
                                val before = state.dashboardItems.filterIsInstance<DashboardItem.Widget>()
                                val status = viewModel.finishDashboardEdit()
                                if (status == DashboardEditStatus.SAVED) {
                                    val savedState = viewModel.state.value
                                    val retained = (savedState.dashboardItems + savedState.unplacedDashboardItems)
                                        .map { it.id }.toSet()
                                    before.filterNot { it.id in retained }.forEach {
                                        widgetController.deleteId(it.appWidgetId)
                                    }
                                }
                                val lastPage = dashboardPageCount(viewModel.state.value.dashboardItems) - 1
                                if (currentPage > lastPage) pagerState.requestScrollToPage(lastPage)
                                reportEdit(status)
                            },
                            onCancel = ::cancelEdit,
                            onWidgetSize = { id, size -> viewModel.stageWidgetSize(id, size) },
                            onReorderItem = { id, delta -> viewModel.stageReorderDashboardItem(id, delta) },
                            onMoveItemToPage = { id, targetPage ->
                                if (viewModel.stageMoveDashboardItemToPage(id, targetPage)) {
                                    pagerState.requestScrollToPage(targetPage)
                                }
                            },
                            pageName = state.dashboardPageNames[page].orEmpty(),
                            onRename = { name -> reportEdit(viewModel.renameDashboardPage(page, name)) },
                            pinnedAtBottom = page in state.dashboardPinnedBottomPages,
                            onTogglePinnedPosition = {
                                reportEdit(
                                    viewModel.setDashboardPinnedBottom(
                                        page = page,
                                        pinnedAtBottom = page !in state.dashboardPinnedBottomPages,
                                    ),
                                )
                            },
                            iconSize = pageIconSize,
                            onIconSize = { viewModel.setPageIconSize(pageKey, it) },
                            onAutoSort = { mode ->
                                val usageBased = mode != AppSortMode.ALPHABETICAL && mode != AppSortMode.ICON_COLOR
                                if (usageBased && state.showUsageAccessPrompt) {
                                    showMessage(R.string.sort_needs_usage_access)
                                }
                                if (!viewModel.autoSortDashboardPage(page, mode)) {
                                    showMessage(R.string.dashboard_invalid_drop)
                                }
                            },
                        )
                    } else {
                        val category = categories.getOrNull(page - dashboardPages)?.category
                        CategoryPage(
                            apps = category?.let(state.categorizedApps::get).orEmpty(),
                            widgets = category?.let(state.categoryWidgets::get).orEmpty(),
                            columns = state.columns,
                            controller = widgetController,
                            dashboardAction = { app -> dashboardAction(app, targetDashboardPage = 0) },
                            dockAction = ::dockAction,
                            hideAction = ::hideAction,
                            onAddWidget = { startWidgetPicker(category) },
                            onRemoveWidget = { widget ->
                                val status = viewModel.onCategoryWidgetRemoved(widget.id)
                                if (status == DashboardEditStatus.SAVED) widgetController.deleteId(widget.appWidgetId)
                                reportEdit(status)
                            },
                            iconSize = pageIconSize,
                            onIconSize = { viewModel.setPageIconSize(pageKey, it) },
                            customCategory = state.categories.firstOrNull {
                                it.id == category && it.id.value.startsWith(CUSTOM_CATEGORY_PREFIX)
                            },
                            onRenameCategory = { renamingCategory = it },
                            onDeleteCategory = { deletingCategory = it },
                        )
                    }
                    }
                }

                // Persistent bottom dock: must-have apps, on every page, outside edit mode.
                if (!editingDashboard) {
                    if (state.dockApps.isNotEmpty()) {
                        BottomDock(
                            apps = state.dockApps,
                            onRemove = { tile ->
                                tile.appId?.let { reportEdit(viewModel.toggleDockApp(it)) }
                            },
                        )
                    }

                    if (preferences.navigationLayout == NavigationLayout.MINIMAL) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AllAppsStripButton(
                                enabled = true,
                                compact = true,
                                onClick = { viewModel.onDrawerToggle(true) },
                            )
                            PageIndicator(
                                pageCount = pageCount,
                                currentPage = currentPage,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(40.dp))
                        }
                    }
                }

                if (preferences.navigationLayout == NavigationLayout.CATEGORY_STRIP) {
                    val selected = (categoryIndex + 1).coerceAtLeast(0)
                    val dashboardLabel = stringResource(R.string.dashboard)
                    val entries = remember(categories, dashboardLabel) {
                        listOf(StripEntry(dashboardLabel, DashboardStripIcon)) +
                            categories.map { StripEntry(it.title, categoryIcon(it.category)) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AllAppsStripButton(
                            enabled = !editingDashboard,
                            compact = false,
                            onClick = { viewModel.onDrawerToggle(true) },
                        )
                        CategoryStrip(
                            entries = entries,
                            selected = selected,
                            enabled = !editingDashboard,
                            visibleTabs = preferences.stripVisibleTabs,
                            outerPadding = PaddingValues(0.dp),
                            onSelect = { index ->
                                val target = if (index == 0) 0 else dashboardPages + index - 1
                                scope.launch { pagerState.animateScrollToPage(target) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // App Drawer
        AppDrawer(
            visible = state.drawerOpen,
            apps = state.apps,
            suggestions = state.frequencyApps.take(state.columns * 2),
            searchQuery = state.searchQuery,
            searchResults = state.searchResults,
            onDismiss = { viewModel.onDrawerToggle(false) },
            onSearchQueryChange = { query -> viewModel.onSearchQueryChange(query) },
            onOpenSettings = ::openSettings,
            onEditDashboard = if (state.dashboardItems.isEmpty()) null else ({
                scope.launch {
                    if (categoryIndex >= 0) pagerState.scrollToPage(0)
                    viewModel.startDashboardEdit()
                }
            }),
            onAddWidget = {
                val targetPage = if (categoryIndex < 0) currentPage else 0
                startWidgetPicker(dashboardPage = targetPage)
            },
            dashboardAction = { app ->
                val targetPage = if (categoryIndex < 0) currentPage else 0
                dashboardAction(app, targetDashboardPage = targetPage)
            },
            dockAction = ::dockAction,
            hideAction = ::hideAction
        )
    }
    }

    movingApp?.let { appId ->
        // An app uninstalled while its menu was open has nothing left to move.
        val choice = viewModel.categoryChoice(appId) ?: return@let
        val label = state.apps.firstOrNull { it.appId == appId }?.label ?: appId.componentName.substringBefore('/')
        MoveToCategoryDialog(
            appLabel = label,
            categories = state.categories,
            choice = choice,
            onPick = { category ->
                movingApp = null
                reportEdit(viewModel.moveAppToCategory(appId, category))
            },
            onCreate = { name ->
                movingApp = null
                val created = viewModel.createCategory(name)
                reportEdit(
                    if (created == null) DashboardEditStatus.FAILED else viewModel.moveAppToCategory(appId, created),
                )
            },
            onDismiss = { movingApp = null },
        )
    }
    renamingCategory?.let { category ->
        CategoryNameDialog(
            title = stringResource(R.string.category_rename),
            initial = category.displayName,
            confirmLabel = stringResource(R.string.save),
            onDismiss = { renamingCategory = null },
            onSave = { name ->
                renamingCategory = null
                reportEdit(viewModel.renameCategory(category.id, name))
            },
        )
    }
    deletingCategory?.let { category ->
        DeleteCategoryDialog(
            name = category.displayName,
            hasWidgets = !state.categoryWidgets[category.id].isNullOrEmpty(),
            onDismiss = { deletingCategory = null },
            onDelete = {
                deletingCategory = null
                val widgetIds = viewModel.deleteCategory(category.id)
                widgetIds?.forEach(widgetController::deleteId)
                reportEdit(if (widgetIds == null) DashboardEditStatus.FAILED else DashboardEditStatus.SAVED)
            },
        )
    }
}

private fun handlePickResult(
    result: ActivityResult,
    id: Int,
    widgetController: WidgetController,
    onWidgetReady: (Int) -> Unit,
    onBindRequired: (Int, ComponentName, android.os.Bundle?) -> Unit,
    onFailure: () -> Unit
) {
    val data = result.data
    if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
    val returnedId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id) ?: id
    if (result.resultCode != Activity.RESULT_OK || returnedId != id) {
        onFailure()
        return
    }
    if (widgetController.getAppWidgetInfo(id) != null) {
        onWidgetReady(id)
        return
    }
    val provider = data?.getParcelableExtra(
        AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
        ComponentName::class.java
    )
    if (provider == null) {
        onFailure()
        return
    }

    val options = data.getParcelableExtra(
        AppWidgetManager.EXTRA_APPWIDGET_OPTIONS,
        android.os.Bundle::class.java
    )
    if (widgetController.bindIfAllowed(id, provider, options)) {
        onWidgetReady(id)
    } else {
        onBindRequired(id, provider, options)
    }
}

@Composable
private fun UsageAccessCallout(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.usage_access_prompt_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(id = R.string.usage_access_prompt_message),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onOpenSettings) {
                Text(text = stringResource(id = R.string.usage_access_open_settings))
            }
        }
    }
}

/**
 * Compact glass All Apps icon button placed directly to the left of the bottom navigation bar.
 * Swipe up anywhere on the home screen also opens the drawer.
 */
@Composable
private fun AllAppsStripButton(
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(32.dp)
    val sizeModifier = if (compact) {
        Modifier.size(40.dp)
    } else {
        Modifier.size(64.dp)
    }
    Box(
        modifier = sizeModifier
            .glass(shape)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = stringResource(R.string.drawer_all_apps),
            tint = if (enabled) colors.onSurface.copy(alpha = 0.86f) else colors.onSurfaceVariant.copy(alpha = 0.38f),
            modifier = Modifier.size(if (compact) 20.dp else 22.dp),
        )
    }
}
