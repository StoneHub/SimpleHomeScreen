package com.stonecode.simplehomescreen.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.core.openUsageAccessSettings
import com.stonecode.simplehomescreen.domain.AppSortMode
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.dashboardPageCount
import com.stonecode.simplehomescreen.storage.toAppId
import com.stonecode.simplehomescreen.widgets.WidgetController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** The user pressed Home, either to come back to the home screen or when [alreadyThere]. */
internal class HomePress(val alreadyThere: Boolean)

/**
 * The whole launcher: pages side by side, first the dashboard and then one per category, the bar
 * at the bottom that stays put, and the app drawer that slides up over all of it.
 */
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    widgets: WidgetController,
    homePresses: Flow<HomePress>,
    onRequestHomeRole: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    val preferences by viewModel.preferencesStore.preferences.collectAsState()
    val workspace = state.workspace

    val drawer = rememberSaveable(saver = DrawerState.Saver) { DrawerState() }
    var dialog by remember { mutableStateOf<HomeDialog?>(null) }

    val categories = remember(workspace.customCategories, state.appsByCategory, preferences.hiddenCategoryIds) {
        workspace.categories().filter { it.id in state.appsByCategory && preferences.isCategoryVisible(it.id) }
    }
    // Moving an item to a new page while editing makes that page, so the draft can have more.
    val savedPages = dashboardPageCount(workspace.dashboardItems)
    val dashboardPages = maxOf(savedPages, dashboardPageCount(state.dashboardDraft.orEmpty()))
    val pageCount = dashboardPages + categories.size
    val pager = rememberPagerState { pageCount }
    // The pager finds out about a page that is gone only when it is laid out again.
    val currentPage = pager.currentPage.coerceAtMost(pageCount - 1)
    fun dashboardPageInView(): Int = pager.currentPage.takeIf { it < dashboardPages } ?: 0

    val addWidget = rememberWidgetPicker(viewModel, widgets)
    val menus = remember(viewModel, widgets) {
        HomeMenus(context, viewModel, widgets, addWidget, showDialog = { dialog = it })
    }
    val appMenu = { app: AppTile -> menus.forApp(app, dashboardPageInView()) }

    var selectedId by remember(state.editing) { mutableStateOf<String?>(null) }
    val editor = if (state.editing) {
        DashboardEditor(
            selectedId = selectedId,
            onSelect = { selectedId = if (it == selectedId) null else it },
            onWidgetSize = viewModel::draftWidgetSize,
            onReorder = viewModel::draftReorder,
            onRemove = viewModel::draftRemoval,
        )
    } else {
        null
    }

    fun stopEditing(lastPage: Int) {
        viewModel.cancelDashboardEdit()
        if (currentPage > lastPage) pager.requestScrollToPage(lastPage)
    }

    BackHandler(enabled = state.editing) { stopEditing(lastPage = savedPages - 1) }

    LaunchedEffect(homePresses) {
        homePresses.collect { press ->
            if (drawer.isOpen) {
                drawer.close()
            } else if (press.alreadyThere && !viewModel.state.value.editing) {
                launch { pager.animateScrollToPage(0) }
            }
        }
    }

    PolarizedAcrylicBackdrop {
        val drawerSwipe = rememberDrawerSwipe(onOpen = { drawer.open(DrawerMode.SEARCH) })
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Before the padding, so that a swipe can start at the very bottom of the screen.
                .drawerSwipe(drawerSwipe, enabled = !state.editing)
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                // Keeps screen readers out of what the drawer covers.
                .then(if (drawer.isOpen) Modifier.clearAndSetSemantics {} else Modifier),
        ) {
            HomeNotices(state.loadError, state.workspaceError)

            HorizontalPager(
                state = pager,
                userScrollEnabled = !state.editing,
                key = { page -> categories.getOrNull(page - dashboardPages)?.id?.value ?: page },
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) { page ->
                val category = categories.getOrNull(page - dashboardPages)
                val pageKey = if (category == null) dashboardPageKey(page) else categoryPageKey(category.id.value)
                val iconSize = preferences.pageIconSizes[pageKey] ?: IconSize.MEDIUM
                val onIconSize = { size: IconSize -> viewModel.preferencesStore.setPageIconSize(pageKey, size) }
                if (category == null) {
                    DashboardPage(
                        state = state,
                        page = page,
                        title = workspace.dashboardPageNames[page]
                            ?: stringResource(R.string.dashboard_page_number, page + 1).takeIf { dashboardPages > 1 },
                        columns = preferences.gridColumns,
                        iconSize = iconSize,
                        onIconSize = onIconSize,
                        editor = editor,
                        widgets = widgets,
                        appMenu = appMenu,
                        pageMenu = { menus.forDashboardPage(page) },
                        onAllowUsageAccess = context::openUsageAccessSettings,
                    )
                } else {
                    CategoryPage(
                        title = category.displayName,
                        apps = state.appsByCategory[category.id].orEmpty(),
                        widgets = workspace.categoryWidgets.filter { it.categoryId == category.id.value },
                        columns = preferences.gridColumns,
                        iconSize = iconSize,
                        onIconSize = onIconSize,
                        controller = widgets,
                        appMenu = appMenu,
                        pageMenu = { menus.forCategoryPage(category) },
                    )
                }
            }

            if (state.editing) {
                val pageItems = state.dashboardDraft.orEmpty().filter { it.position.page == currentPage }
                DashboardEditBar(
                    selected = pageItems.firstOrNull { it.id == selectedId },
                    page = currentPage,
                    pageCount = dashboardPages,
                    canSort = pageItems.count { it is DashboardItem.AppShortcut } > 1,
                    onReorder = { places -> selectedId?.let { viewModel.draftReorder(it, places) } },
                    onMoveToPage = { target ->
                        selectedId?.let { if (viewModel.draftMoveToPage(it, target)) pager.requestScrollToPage(target) }
                    },
                    onRemove = { selectedId?.let(viewModel::draftRemoval) },
                    onShowPage = pager::requestScrollToPage,
                    onSort = { mode ->
                        val needsUsage = mode != AppSortMode.ALPHABETICAL && mode != AppSortMode.ICON_COLOR
                        if (needsUsage && state.needsUsageAccess) context.showMessage(R.string.sort_needs_usage_access)
                        viewModel.draftSort(currentPage, mode)
                    },
                    onSwapPins = {
                        val atBottom = currentPage in workspace.dashboardPinnedBottomPages
                        context.report(viewModel.setPinnedAtBottom(currentPage, !atBottom))
                    },
                    onRename = { dialog = HomeDialog.RenamePage(currentPage) },
                    onCancel = { stopEditing(lastPage = savedPages - 1) },
                    onDone = {
                        val removedWidgets = viewModel.finishDashboardEdit()
                        removedWidgets?.forEach(widgets::deleteId)
                        context.report(if (removedWidgets == null) EditResult.FAILED else EditResult.SAVED)
                        stopEditing(lastPage = dashboardPageCount(viewModel.state.value.workspace.dashboardItems) - 1)
                    },
                )
            }

            HomeBottomBar(
                dockApps = remember(workspace.dockApps, state.apps) {
                    workspace.dockApps.sortedBy { it.order }.mapNotNull { state.apps[it.appId.toAppId()] }
                },
                appMenu = appMenu,
                dashboardPages = dashboardPages,
                categories = categories,
                currentPage = currentPage,
                onShowPage = { page -> scope.launch { pager.animateScrollToPage(page) } },
                onShowAllApps = { drawer.open(DrawerMode.BROWSE) },
                layout = preferences.navigationLayout,
                visibleTabs = preferences.stripVisibleTabs,
                editing = state.editing,
            )
        }

        AppDrawer(
            state = drawer,
            apps = remember(state.apps) { state.apps.values.toList() },
            suggestions = state.homeList.more,
            timesOpened = { viewModel.timesOpened(it.appId) },
            appMenu = appMenu,
            moreMenu = {
                listOf(
                    MenuAction(R.string.dashboard_edit, enabled = workspace.dashboardItems.isNotEmpty()) {
                        drawer.close()
                        pager.requestScrollToPage(dashboardPageInView())
                        viewModel.startDashboardEdit()
                    },
                    MenuAction(R.string.home_add_widget) {
                        drawer.close()
                        addWidget(null, dashboardPageInView())
                    },
                )
            },
            onOpenSettings = { context.startActivity(Intent(context, SettingsActivity::class.java)) },
        )
    }

    HomeDialogs(dialog, viewModel, widgets, onClose = { dialog = null })

    if (!preferences.onboardingCompleted && !state.loading) {
        fun complete() {
            viewModel.preferencesStore.onboardingCompleted = true
        }
        OnboardingDialog(
            onUseAsHome = {
                complete()
                onRequestHomeRole()
            },
            onKeepPreviewing = ::complete,
        )
    }
}
