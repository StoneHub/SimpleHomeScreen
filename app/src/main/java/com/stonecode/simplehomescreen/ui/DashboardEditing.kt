package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppSortMode
import com.stonecode.simplehomescreen.storage.DashboardItem
import com.stonecode.simplehomescreen.storage.MAX_DASHBOARD_PAGES
import com.stonecode.simplehomescreen.storage.WidgetSize

/** What the user can do to the items on the dashboard while editing it. */
internal class DashboardEditor(
    val selectedId: String?,
    val onSelect: (String) -> Unit,
    val onWidgetSize: (String, WidgetSize) -> Unit,
    /** Moves an item this many places later, or earlier when negative. */
    val onReorder: (String, Int) -> Unit,
    val onRemove: (String) -> Unit,
)

/**
 * Covers an item in edit mode. A tap selects the item instead of opening it, and nothing below
 * the cover gets the touch: a widget would otherwise take it before anything drawn around it.
 */
@Composable
internal fun EditCover(
    item: DashboardItem,
    name: String,
    editor: DashboardEditor,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val isSelected = editor.selectedId == item.id
    // On the wallpaper only the content color is sure to stand out.
    val frame = if (isSelected) LocalContentColor.current else MaterialTheme.colorScheme.outline
    val earlier = stringResource(R.string.move_earlier)
    val later = stringResource(R.string.move_later)
    Box(
        modifier
            .border(if (isSelected) 3.dp else 1.dp, frame, shape)
            .clip(shape)
            .clickable { editor.onSelect(item.id) }
            .semantics {
                contentDescription = name
                selected = isSelected
                customActions = listOf(
                    CustomAccessibilityAction(earlier) { editor.onReorder(item.id, -1); true },
                    CustomAccessibilityAction(later) { editor.onReorder(item.id, 1); true },
                )
            },
    )
}

/** The size choices and the remove button on top of a widget in edit mode. */
@Composable
internal fun WidgetEditControls(item: DashboardItem.Widget, editor: DashboardEditor, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    Row(
        modifier = modifier.fillMaxWidth().padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(background).padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            WidgetSize.entries.forEach { size ->
                WidgetSizeChip(size, active = size == item.widgetSize) { editor.onWidgetSize(item.id, size) }
            }
        }
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(background)
                .clickable { editor.onRemove(item.id) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Close, stringResource(R.string.remove_widget), Modifier.size(16.dp))
        }
    }
}

@Composable
private fun WidgetSizeChip(size: WidgetSize, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (label, name) = when (size) {
        WidgetSize.SMALL -> R.string.widget_size_small to R.string.widget_size_small_desc
        WidgetSize.MEDIUM -> R.string.widget_size_medium to R.string.widget_size_medium_desc
        WidgetSize.LARGE -> R.string.widget_size_large to R.string.widget_size_large_desc
    }
    val description = stringResource(name)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier = Modifier.size(28.dp).clearAndSetSemantics {
            contentDescription = description
            selected = active
            onClick { onClick(); true }
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

/** The buttons of edit mode. With an item selected they act on that item, otherwise on the page. */
@Composable
internal fun DashboardEditBar(
    selected: DashboardItem?,
    page: Int,
    pageCount: Int,
    canSort: Boolean,
    onReorder: (Int) -> Unit,
    onMoveToPage: (Int) -> Unit,
    onRemove: () -> Unit,
    onShowPage: (Int) -> Unit,
    onSort: (AppSortMode) -> Unit,
    onSwapPins: () -> Unit,
    onRename: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Scrolls, because a narrow screen has no room for every button next to Cancel and Done.
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            if (selected != null) {
                EditButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, R.string.move_earlier) { onReorder(-1) }
                EditButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, R.string.move_later) { onReorder(1) }
                if (page > 0) {
                    MoveToPageButton(page - 1, R.string.dashboard_move_to_previous_page, onMoveToPage)
                }
                if (page + 1 < MAX_DASHBOARD_PAGES) {
                    MoveToPageButton(page + 1, R.string.dashboard_move_to_next_page, onMoveToPage)
                }
                EditButton(Icons.Rounded.DeleteOutline, R.string.delete, onClick = onRemove)
            } else {
                if (pageCount > 1) {
                    EditButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        description = R.string.dashboard_previous_page,
                        enabled = page > 0,
                    ) { onShowPage(page - 1) }
                    EditButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        description = R.string.dashboard_next_page,
                        enabled = page + 1 < pageCount,
                    ) { onShowPage(page + 1) }
                }
                EditButton(Icons.Rounded.SwapVert, R.string.dashboard_swap_pins, onClick = onSwapPins)
                EditButton(Icons.Rounded.Edit, R.string.dashboard_rename_page, onClick = onRename)
                SortButton(canSort, onSort)
            }
        }
        val colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
        TextButton(onClick = onCancel, colors = colors) { Text(stringResource(android.R.string.cancel)) }
        TextButton(onClick = onDone, colors = colors) { Text(stringResource(R.string.dashboard_done)) }
    }
}

@Composable
private fun SortButton(enabled: Boolean, onSort: (AppSortMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        EditButton(Icons.AutoMirrored.Rounded.Sort, R.string.dashboard_auto_sort, enabled) { open = true }
        ActionMenu(
            expanded = open,
            actions = { AppSortMode.entries.map { mode -> MenuAction(mode.label) { onSort(mode) } } },
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun EditButton(icon: ImageVector, description: Int, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, stringResource(description)) }
}

@Composable
private fun MoveToPageButton(page: Int, description: Int, onMoveToPage: (Int) -> Unit) {
    val name = stringResource(description)
    IconButton(onClick = { onMoveToPage(page) }) {
        Text("P${page + 1}", Modifier.semantics { contentDescription = name })
    }
}

private val AppSortMode.label: Int
    get() = when (this) {
        AppSortMode.SMART -> R.string.sort_smart
        AppSortMode.MOST_USED -> R.string.sort_most_used
        AppSortMode.LAST_USED -> R.string.sort_last_used
        AppSortMode.ALPHABETICAL -> R.string.sort_alphabetical
        AppSortMode.ICON_COLOR -> R.string.sort_icon_color
    }
