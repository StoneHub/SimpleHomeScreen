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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.toStoredAppId
import com.stonecode.simplehomescreen.widgets.WidgetController
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    widgetController: WidgetController,
    onRequestUsageAccess: () -> Unit,
    onRequestHomeRole: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val editingDashboard = state.dashboardDraft != null

    BackHandler(enabled = state.drawerOpen || editingDashboard) {
        if (state.drawerOpen) viewModel.onDrawerToggle(false) else viewModel.cancelDashboardEdit()
    }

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
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val drawerDragThresholdPx = with(density) { 56.dp.toPx() }
    var pagerSize by remember { mutableStateOf(IntSize.Zero) }

    fun showMessage(message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun reportEdit(status: DashboardEditStatus) {
        when (status) {
            DashboardEditStatus.SAVED -> Unit
            DashboardEditStatus.FULL -> showMessage(R.string.dashboard_full)
            DashboardEditStatus.FAILED -> showMessage(R.string.workspace_recovery_required)
        }
    }

    val pinnedApps = remember(state.dashboardItems, state.unplacedDashboardItems) {
        (state.dashboardItems + state.unplacedDashboardItems)
            .filterIsInstance<DashboardItem.AppShortcut>()
            .associateBy { it.appId }
    }

    fun dashboardAction(app: AppTile): DashboardMenuAction? {
        val id = app.appId ?: return null
        val shortcut = pinnedApps[id.toStoredAppId()]
        return if (shortcut == null) {
            DashboardMenuAction(R.string.dashboard_add_app) { reportEdit(viewModel.onAppPinned(id)) }
        } else {
            DashboardMenuAction(R.string.dashboard_remove_app) {
                reportEdit(viewModel.onDashboardItemRemoved(shortcut.id))
            }
        }
    }

    fun removeDashboardItem(item: DashboardItem) {
        val status = viewModel.onDashboardItemRemoved(item.id)
        if (status == DashboardEditStatus.SAVED && item is DashboardItem.Widget) {
            widgetController.deleteId(item.appWidgetId)
        }
        reportEdit(status)
    }

    val pendingWidgetId = rememberSaveable { mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID) }

    fun finishPending(keepWidget: Boolean = false) {
        val id = pendingWidgetId.intValue
        pendingWidgetId.intValue = AppWidgetManager.INVALID_APPWIDGET_ID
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
        val columns = viewModel.state.value.columns
        val span = with(density) {
            // An activity recreated during widget setup can get the result before its first layout.
            val width = if (pagerSize.width > 0) pagerSize.width.toDp() else screenWidth
            val cell = dashboardCellSize(width, pagerSize.height.toDp(), columns)
            // Provider XML uses dp; AppWidgetManager returns the resolved pixel dimensions.
            widgetSpan(info.minWidth.toDp(), info.minHeight.toDp(), cell, columns)
        }
        val status = viewModel.onWidgetPlaced(id, info.provider.flattenToString(), span)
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

    fun startWidgetPicker() {
        if (pendingWidgetId.intValue != AppWidgetManager.INVALID_APPWIDGET_ID) return
        val id = widgetController.allocateId()
        pendingWidgetId.intValue = id
        launchWidgetActivity {
            pickLauncher.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            })
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            floatingActionButton = {
                if (!editingDashboard) Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Settings FAB
                    FloatingActionButton(
                        onClick = {
                            val intent = Intent(context, SettingsActivity::class.java)
                            context.startActivity(intent)
                        }
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                    // Widget FAB
                    FloatingActionButton(onClick = { startWidgetPicker() }) {
                        Icon(Icons.Default.Widgets, contentDescription = stringResource(R.string.home_add_widget))
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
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

                val pagerState = rememberPagerState(
                    initialPage = state.currentPage.coerceIn(state.activePages.indices),
                    pageCount = { state.activePages.size }
                )
                val scope = rememberCoroutineScope()

                // Sync pager -> viewModel
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage }.collect { page ->
                        viewModel.onPageChanged(page)
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage.coerceIn(state.activePages.indices),
                    modifier = Modifier.fillMaxWidth(),
                    edgePadding = 16.dp
                ) {
                    state.activePages.forEachIndexed { index, pageInfo ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            enabled = !editingDashboard,
                            text = { Text(pageInfo.title) }
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !editingDashboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onSizeChanged { pagerSize = it }
                ) { page ->
                    if (page == 0) {
                        DashboardPage(
                            state = state,
                            controller = widgetController,
                            onRemove = ::removeDashboardItem,
                            onEdit = viewModel::startDashboardEdit,
                            onDone = { reportEdit(viewModel.finishDashboardEdit()) },
                            onCancel = viewModel::cancelDashboardEdit,
                            canStage = viewModel::canStageDashboardEdit,
                            onStage = viewModel::stageDashboardEdit,
                            onRejected = { showMessage(R.string.dashboard_invalid_drop) },
                        )
                    } else {
                        val category = state.activePages.getOrNull(page)?.category
                        val appsForPage = category?.let(state.categorizedApps::get).orEmpty()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(state.columns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(appsForPage, key = { it.key }) { app ->
                                AppCell(app, dashboardAction = dashboardAction(app))
                            }
                        }
                    }
                }

                PageIndicator(
                    pageCount = state.activePages.size,
                    currentPage = pagerState.currentPage.coerceIn(state.activePages.indices),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }

        if (!editingDashboard) {
            var drawerDragDistance by remember { mutableStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // Sit above the system gesture area, which never delivers its swipes to the app.
                    .windowInsetsPadding(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom))
                    .height(32.dp)
                    .pointerInput(drawerDragThresholdPx) {
                        detectVerticalDragGestures(
                            onDragStart = { drawerDragDistance = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount < 0) drawerDragDistance -= dragAmount
                            },
                            onDragEnd = {
                                if (drawerDragDistance >= drawerDragThresholdPx) {
                                    viewModel.onDrawerToggle(true)
                                }
                                drawerDragDistance = 0f
                            },
                            onDragCancel = { drawerDragDistance = 0f }
                        )
                    }
            )
        }

        // App Drawer
        AppDrawer(
            visible = state.drawerOpen,
            apps = state.apps,
            searchQuery = state.searchQuery,
            searchResults = state.searchResults,
            onDismiss = { viewModel.onDrawerToggle(false) },
            onSearchQueryChange = { query -> viewModel.onSearchQueryChange(query) },
            dashboardAction = ::dashboardAction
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
