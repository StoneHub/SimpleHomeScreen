package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.DASHBOARD_ROWS
import com.stonecode.simplehomescreen.storage.DashboardEdit
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.GridSpan
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetTile
import kotlin.math.ceil

private val SidePadding = 12.dp
private val TopPadding = 12.dp
private val EditBarHeight = 48.dp
private val BottomPadding = 136.dp // Keep the bottom row clear of the existing floating buttons.
private val MinRowHeight = 68.dp
internal val DashboardCellPadding = 4.dp

internal fun dashboardCellSize(width: Dp, height: Dp, columns: Int) = DpSize(
    width = ((width - SidePadding * 2) / columns).coerceAtLeast(1.dp),
    height = ((height - TopPadding - BottomPadding - EditBarHeight) / DASHBOARD_ROWS).coerceAtLeast(MinRowHeight),
)

internal fun widgetSpan(minWidth: Dp, minHeight: Dp, cell: DpSize, columns: Int) = GridSpan(
    columns = ceil((minWidth + DashboardCellPadding * 2) / cell.width).toInt().coerceIn(1, columns),
    rows = ceil((minHeight + DashboardCellPadding * 2) / cell.height).toInt().coerceIn(1, DASHBOARD_ROWS),
)

@Composable
internal fun DashboardPage(
    state: HomeState,
    controller: WidgetController,
    onRemove: (DashboardItem) -> Unit,
    onEdit: () -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    canStage: (String, DashboardEdit) -> Boolean,
    onStage: (String, DashboardEdit) -> Boolean,
    onRejected: () -> Unit,
) {
    val editing = state.dashboardDraft != null
    val items = state.dashboardDraft ?: state.dashboardItems
    val density = LocalDensity.current
    val packages = LocalContext.current.packageManager
    var showUnplaced by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = dashboardCellSize(maxWidth, maxHeight, state.columns)
        var drop by remember(editing, cell, items) { mutableStateOf<DashboardDrop?>(null) }
        Column(Modifier.fillMaxSize().padding(horizontal = SidePadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(EditBarHeight),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editing) {
                    TextButton(onClick = onCancel) { Text(stringResource(android.R.string.cancel)) }
                    TextButton(onClick = onDone) { Text(stringResource(R.string.dashboard_done)) }
                } else {
                    TextButton(onClick = onEdit, enabled = items.isNotEmpty()) {
                        Text(stringResource(R.string.dashboard_edit))
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = TopPadding, bottom = if (editing) TopPadding else BottomPadding),
            ) {
                Box(Modifier.fillMaxWidth().height(cell.height * DASHBOARD_ROWS).clipToBounds()) {
                    for (item in items) {
                        key(item.id) {
                            Box(
                                modifier = Modifier
                                    .offset(cell.width * item.position.column, cell.height * item.position.row)
                                    .size(cell.width * item.span.columns, cell.height * item.span.rows)
                                    .padding(DashboardCellPadding)
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val info = (item as? DashboardItem.Widget)?.let {
                                    controller.getAppWidgetInfo(it.appWidgetId)
                                }
                                when (item) {
                                    is DashboardItem.AppShortcut -> DashboardApp(item, state, onRemove, editing)
                                    is DashboardItem.Widget -> DashboardWidget(
                                        item,
                                        controller,
                                        info,
                                        committedSize = if (editing) null else widgetCellSize(cell, item.span),
                                        editing = editing,
                                        onRemove = { onRemove(item) },
                                    )
                                }
                                if (editing) {
                                    val label = when (item) {
                                        is DashboardItem.AppShortcut ->
                                            state.appsById[item.appId]?.label ?: item.appId.componentName.substringBefore('/')
                                        is DashboardItem.Widget ->
                                            info?.loadLabel(packages) ?: stringResource(R.string.dashboard_widget)
                                    }
                                    val resizeLimits = if (info != null) {
                                        with(density) { widgetResizeLimits(info, cell, state.columns) }
                                    } else null
                                    DashboardEditHandles(
                                        item = item,
                                        label = label,
                                        cell = cell,
                                        resizeLimits = resizeLimits,
                                        onPreview = { edit ->
                                            drop = edit?.let {
                                                val valid = resizeLimits.allow(item, it) && canStage(item.id, it)
                                                DashboardDrop(item, it, valid)
                                            }
                                        },
                                        onDrop = { edit ->
                                            if (!resizeLimits.allow(item, edit) || !onStage(item.id, edit)) {
                                                onRejected()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (editing) DashboardEditGrid(state.columns) { drop }
                }
                if (!editing && state.unplacedDashboardItems.isNotEmpty()) {
                    TextButton(onClick = { showUnplaced = true }) {
                        Text(stringResource(R.string.dashboard_unplaced))
                    }
                }
            }
        }
    }

    if (!editing && showUnplaced && state.unplacedDashboardItems.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showUnplaced = false },
            title = { Text(stringResource(R.string.dashboard_unplaced)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(state.unplacedDashboardItems) { item ->
                        when (item) {
                            is DashboardItem.AppShortcut -> DashboardApp(item, state, onRemove)
                            is DashboardItem.Widget -> Box(Modifier.fillMaxWidth().height(120.dp)) {
                                DashboardWidget(item, controller, controller.getAppWidgetInfo(item.appWidgetId)) {
                                    onRemove(item)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUnplaced = false }) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
}

@Composable
private fun DashboardApp(
    item: DashboardItem.AppShortcut,
    state: HomeState,
    onRemove: (DashboardItem) -> Unit,
    editing: Boolean = false,
) {
    AppCell(
        app = state.appsById[item.appId],
        fallbackLabel = item.appId.componentName.substringBefore('/'),
        dashboardAction = DashboardMenuAction(R.string.dashboard_remove_app) { onRemove(item) },
        modifier = if (editing) Modifier.clearAndSetSemantics {} else Modifier,
        interactive = !editing,
    )
}

@Composable
private fun DashboardWidget(
    item: DashboardItem.Widget,
    controller: WidgetController,
    info: AppWidgetProviderInfo?,
    committedSize: DpSize? = null,
    editing: Boolean = false,
    onRemove: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (info != null) {
            WidgetTile(controller, item.appWidgetId, Modifier.fillMaxSize(), committedSize, interactive = !editing)
        } else {
            Text(
                text = item.provider?.substringBefore('/') ?: stringResource(R.string.dashboard_widget),
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
        if (editing) return@Box

        // A plain Box: IconButton reserves a 48dp touch target that the cell would clip.
        Box(
            modifier = Modifier.align(Alignment.TopEnd).size(32.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.remove_widget),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun widgetCellSize(cell: DpSize, span: GridSpan) = DpSize(
    (cell.width * span.columns - DashboardCellPadding * 2).coerceAtLeast(1.dp),
    (cell.height * span.rows - DashboardCellPadding * 2).coerceAtLeast(1.dp),
)
