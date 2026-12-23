package com.stonecode.simplehomescreen.ui

import androidx.compose.runtime.Immutable
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.HomeList
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.Workspace

/** Everything the home screen shows, apart from the user's settings. */
@Immutable
internal data class HomeState(
    /** What the user arranged, as it is saved on disk: pins, widgets, dock and categories. */
    val workspace: Workspace = Workspace(),
    /** The dashboard as it is being edited; null outside edit mode. */
    val dashboardDraft: List<DashboardItem>? = null,
    /** Every installed app, A to Z. */
    val apps: Map<AppId, AppTile> = emptyMap(),
    /** True until [apps] has been filled for the first time. */
    val loading: Boolean = true,
    /** The self-organizing list. */
    val homeList: HomeList<AppTile> = HomeList(),
    /** Every installed app by category, best first. */
    val appsByCategory: Map<CategoryId, List<AppTile>> = emptyMap(),
    /** True while Android does not let this app see which apps are used. */
    val needsUsageAccess: Boolean = false,
    val loadError: String? = null,
    val workspaceError: String? = null,
) {
    val editing: Boolean get() = dashboardDraft != null
}

/** What came of a change the user made. */
internal enum class EditResult { SAVED, DOCK_FULL, FAILED }

/** Where an app is filed, for the dialog that moves it. */
internal data class CategoryChoice(
    val current: CategoryId,
    /** Where the rules would put it. */
    val automatic: CategoryId,
    /** True when the user picked [current] rather than the rules. */
    val chosen: Boolean,
)
