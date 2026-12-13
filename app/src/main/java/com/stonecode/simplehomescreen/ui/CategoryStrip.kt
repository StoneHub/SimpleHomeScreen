package com.stonecode.simplehomescreen.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.domain.CategoryId
import kotlinx.coroutines.launch

internal data class StripEntry(val title: String, val icon: ImageVector)

internal fun categoryIcon(id: CategoryId): ImageVector = when (id.value) {
    "games" -> Icons.Rounded.SportsEsports
    "work_finance" -> Icons.Rounded.Work
    "finance" -> Icons.Rounded.AttachMoney
    "communication" -> Icons.AutoMirrored.Rounded.Chat
    "media" -> Icons.Rounded.PlayCircle
    "shopping_food" -> Icons.Rounded.ShoppingBasket
    "smart_home" -> Icons.Rounded.Devices
    "ai" -> Icons.Rounded.AutoAwesome
    "health" -> Icons.Rounded.MonitorHeart
    "tools" -> Icons.Rounded.Build
    "personal_apps" -> Icons.Rounded.Person
    "other" -> Icons.Rounded.Category
    else -> Icons.Rounded.Category
}

internal val DashboardStripIcon: ImageVector get() = Icons.Rounded.SpaceDashboard

/**
 * Floating pill bar with one shortcut per page group. The selected entry expands
 * into a tinted capsule showing its label; the rest stay compact icons with labels.
 */
@Composable
internal fun CategoryStrip(
    entries: List<StripEntry>,
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // A tab that is scrolled out of the strip is not composed, so bring it in by index.
    LaunchedEffect(selected) {
        if (selected in entries.indices) {
            val visible = listState.layoutInfo.visibleItemsInfo
            val fullyVisible = visible.any {
                it.index == selected &&
                    it.offset >= listState.layoutInfo.viewportStartOffset &&
                    it.offset + it.size <= listState.layoutInfo.viewportEndOffset
            }
            if (!fullyVisible) listState.animateScrollToItem((selected - 1).coerceAtLeast(0))
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glass(RoundedCornerShape(32.dp)),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(entries, key = { index, entry -> "$index:${entry.title}" }) { index, entry ->
                StripItem(
                    entry = entry,
                    selected = index == selected,
                    enabled = enabled,
                    // The tab reaches its full width only once its label has expanded. A tab
                    // near the edge of the strip can end up partly outside it by then.
                    onLabelShown = { scope.launch { listState.reveal(index) } },
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

/** Scrolls just far enough that the whole of item [index] sits inside the content padding. */
private suspend fun LazyListState.reveal(index: Int) {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val overflow = item.offset + item.size - (info.viewportEndOffset - info.afterContentPadding)
    when {
        item.offset < 0 -> animateScrollBy(item.offset.toFloat())
        // Never scroll the start of the tab out to show its end.
        overflow > 0 -> animateScrollBy(minOf(overflow, item.offset).toFloat())
    }
}

@Composable
private fun StripItem(
    entry: StripEntry,
    selected: Boolean,
    enabled: Boolean,
    onLabelShown: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val highlight = Glass.highlight()
    val container by animateColorAsState(
        if (selected) highlight else highlight.copy(alpha = 0f),
        tween(220),
        label = "stripContainer",
    )
    val content by animateColorAsState(
        when {
            selected -> colors.onSurface
            enabled -> colors.onSurface.copy(alpha = 0.78f)
            else -> colors.onSurfaceVariant.copy(alpha = 0.38f)
        },
        tween(220),
        label = "stripContent",
    )
    val label = remember { MutableTransitionState(selected) }
    label.targetState = selected
    val labelShown by rememberUpdatedState(onLabelShown)
    LaunchedEffect(label.isIdle, label.currentState) {
        if (label.isIdle && label.currentState) labelShown()
    }
    // v0.3.0: unselected tabs are compact icon-only capsules; only the active tab
    // expands to show its label, so 6-7 categories stay visible without scrolling.
    // The label's own expand and shrink is the only size animation: the capsule follows it.
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(container)
            .selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = if (selected) 14.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            entry.icon,
            contentDescription = if (selected) null else entry.title,
            tint = content,
            modifier = Modifier.size(20.dp),
        )
        AnimatedVisibility(
            visibleState = label,
            enter = expandHorizontally(tween(220)),
            exit = shrinkHorizontally(tween(180)),
        ) {
            Row {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.title,
                    color = content,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
