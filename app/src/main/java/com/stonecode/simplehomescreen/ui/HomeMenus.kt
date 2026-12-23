package com.stonecode.simplehomescreen.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.UserHandle
import android.os.UserManager
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.storage.CUSTOM_CATEGORY_PREFIX
import com.stonecode.simplehomescreen.storage.CategoryWidget
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.IconSize
import com.stonecode.simplehomescreen.storage.Workspace
import com.stonecode.simplehomescreen.storage.toStoredAppId
import com.stonecode.simplehomescreen.widgets.WidgetController

/** What the long-press menus of the home screen offer. Each menu is made when it opens, from the state at that moment. */
internal class HomeMenus(
    private val context: Context,
    private val viewModel: HomeViewModel,
    private val widgets: WidgetController,
    /** Takes a category page, or null and the number of a dashboard page. */
    private val addWidget: (CategoryId?, Int) -> Unit,
    private val showDialog: (HomeDialog) -> Unit,
) {
    private val workspace: Workspace get() = viewModel.state.value.workspace

    /** [dashboardPage] is where the app goes when the user pins it. */
    fun forApp(app: AppTile, dashboardPage: Int): List<MenuAction> = buildList {
        val appId = app.appId
        val storedId = appId.toStoredAppId()
        val hidden = viewModel.preferencesStore.isAppHidden(storedId)
        val pin = workspace.dashboardItems.firstOrNull { it is DashboardItem.AppShortcut && it.appId == storedId }
        val docked = workspace.dockApps.any { it.appId == storedId }
        val installed = appId in viewModel.state.value.apps

        // A hidden app stays off the home screen until the user shows it again.
        if (pin != null) {
            add(MenuAction(R.string.dashboard_remove_app) { context.report(viewModel.removeDashboardItem(pin.id)) })
        } else if (!hidden) {
            add(MenuAction(R.string.dashboard_add_app) { context.report(viewModel.pinApp(appId, dashboardPage)) })
        }
        if (docked) {
            add(MenuAction(R.string.dock_remove) { context.report(viewModel.toggleDockApp(appId)) })
        } else if (!hidden && installed) {
            add(MenuAction(R.string.dock_add) { context.report(viewModel.toggleDockApp(appId)) })
        }
        // The pin of an app that was uninstalled can only be removed.
        if (!installed) return@buildList

        val hideOrShow = if (hidden) R.string.unhide_app else R.string.hide_app
        add(MenuAction(hideOrShow) { context.report(viewModel.toggleAppHidden(appId)) })
        add(MenuAction(R.string.move_to_category) { showDialog(HomeDialog.MoveApp(app)) })
        add(MenuAction(R.string.app_info) { openAppInfo(appId) })
        add(MenuAction(R.string.uninstall) { uninstall(appId) })
    }

    fun forDashboardPage(page: Int): List<MenuAction> = buildList {
        val pinsAtBottom = page in workspace.dashboardPinnedBottomPages
        add(MenuAction(R.string.home_add_widget) { addWidget(null, page) })
        add(
            MenuAction(
                label = R.string.dashboard_edit,
                enabled = workspace.dashboardItems.isNotEmpty(),
                onClick = viewModel::startDashboardEdit,
            ),
        )
        val swap = if (pinsAtBottom) R.string.dashboard_pins_to_top else R.string.dashboard_pins_to_bottom
        add(MenuAction(swap) { context.report(viewModel.setPinnedAtBottom(page, !pinsAtBottom)) })
        add(MenuAction(R.string.dashboard_rename_page) { showDialog(HomeDialog.RenamePage(page)) })
        addAll(iconSizes(dashboardPageKey(page)))
    }

    fun forCategoryPage(category: AppCategory): List<MenuAction> = buildList {
        add(MenuAction(R.string.home_add_widget) { addWidget(category.id, 0) })
        workspace.categoryWidgets.filter { it.categoryId == category.id.value }.forEach { widget ->
            val name = widgets.nameOf(widget.appWidgetId, widget.provider)
            add(MenuAction(R.string.category_remove_widget, labelArgument = name) { removeWidget(widget) })
        }
        if (category.id.value.startsWith(CUSTOM_CATEGORY_PREFIX)) {
            add(MenuAction(R.string.category_rename) { showDialog(HomeDialog.RenameCategory(category)) })
            add(MenuAction(R.string.category_delete) { showDialog(HomeDialog.DeleteCategory(category)) })
        }
        addAll(iconSizes(categoryPageKey(category.id.value)))
    }

    private fun removeWidget(widget: CategoryWidget) {
        val result = viewModel.removeCategoryWidget(widget.id)
        if (result == EditResult.SAVED) widgets.deleteId(widget.appWidgetId)
        context.report(result)
    }

    private fun iconSizes(pageKey: String): List<MenuAction> {
        val preferences = viewModel.preferencesStore
        return iconSizeActions(
            current = preferences.preferences.value.pageIconSizes[pageKey] ?: IconSize.MEDIUM,
            onSelect = { preferences.setPageIconSize(pageKey, it) },
        )
    }

    /** Does nothing when the profile of the app is gone or locked, like a failed launch. It never falls back to the personal app. */
    private fun openAppInfo(appId: AppId) {
        val user = userOf(appId) ?: return
        val component = ComponentName.unflattenFromString(appId.componentName) ?: return
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        runCatching { launcherApps.startAppDetailsActivity(component, user, null, null) }
    }

    private fun uninstall(appId: AppId) {
        val user = userOf(appId) ?: return
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", appId.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun userOf(appId: AppId): UserHandle? =
        context.getSystemService(UserManager::class.java).getUserForSerialNumber(appId.userSerial)
}
