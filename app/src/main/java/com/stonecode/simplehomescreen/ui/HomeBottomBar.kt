package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.storage.NavigationLayout

/**
 * The bottom of every page: the dock, and the way to all apps and to the other pages. The pages
 * are [dashboardPages] pages of the dashboard, then one per category.
 */
@Composable
internal fun HomeBottomBar(
    dockApps: List<AppTile>,
    appMenu: (AppTile) -> List<MenuAction>,
    dashboardPages: Int,
    categories: List<AppCategory>,
    currentPage: Int,
    onShowPage: (Int) -> Unit,
    onShowAllApps: () -> Unit,
    layout: NavigationLayout,
    visibleTabs: Int,
    /** While the dashboard is edited, nothing here leads away from it. */
    editing: Boolean,
) {
    Column {
        if (!editing) BottomDock(dockApps, appMenu)
        when (layout) {
            NavigationLayout.MINIMAL -> if (!editing) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AllAppsButton(size = 40.dp, enabled = true, onClick = onShowAllApps)
                    PageIndicator(
                        pageCount = dashboardPages + categories.size,
                        currentPage = currentPage,
                        modifier = Modifier.weight(1f).gliding("dots"),
                    )
                    // As wide as the button, so the dots are in the middle of the screen.
                    Spacer(Modifier.width(40.dp))
                }
            }

            NavigationLayout.CATEGORY_STRIP -> Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AllAppsButton(size = 64.dp, enabled = !editing, onClick = onShowAllApps)
                val dashboard = stringResource(R.string.dashboard)
                CategoryStrip(
                    entries = remember(categories, dashboard) {
                        listOf(StripEntry(dashboard, DashboardStripIcon)) +
                            categories.map { StripEntry(it.displayName, categoryIcon(it.id)) }
                    },
                    selected = (currentPage - dashboardPages + 1).coerceAtLeast(0),
                    enabled = !editing,
                    onSelect = { tab -> onShowPage(if (tab == 0) 0 else dashboardPages + tab - 1) },
                    visibleTabs = visibleTabs,
                    outerPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f).glidingBounds("strip"),
                )
            }
        }
    }
}

@Composable
private fun AllAppsButton(size: Dp, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .gliding("all apps")
            .size(size)
            .glass(RoundedCornerShape(32.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = stringResource(R.string.drawer_all_apps),
            tint = if (enabled) colors.onSurface.copy(alpha = 0.86f) else colors.onSurfaceVariant.copy(alpha = 0.38f),
            modifier = Modifier.size(22.dp),
        )
    }
}
