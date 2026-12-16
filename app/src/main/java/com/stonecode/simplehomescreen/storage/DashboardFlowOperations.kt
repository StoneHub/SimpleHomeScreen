package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId

/**
 * Dynamic flow mutations for dashboard items.
 *
 * Unlike the rigid cell grid, adding a widget or pinning an app never fails with NO_SPACE:
 * items are ordered per dashboard page and reflow automatically around widgets of fixed
 * [WidgetSize] tiers.
 */
internal object DashboardFlowOperations {

    fun canonicalSpan(size: WidgetSize): GridSpan = when (size) {
        WidgetSize.SMALL -> GridSpan(2, 2)
        WidgetSize.MEDIUM -> GridSpan(4, 2)
        WidgetSize.LARGE -> GridSpan(4, 4)
    }

    fun pinApp(items: List<DashboardItem>, page: Int, appId: AppId): List<DashboardItem>? {
        val targetPage = page.coerceIn(0, MAX_DASHBOARD_PAGES - 1)
        val storedId = appId.toStoredAppId()
        if (items.filterIsInstance<DashboardItem.AppShortcut>().any { it.appId == storedId }) {
            return null
        }
        val nextRow = (items.filter { it.position.page == targetPage }.maxOfOrNull { it.position.row } ?: -1) + 1
        val item = DashboardItem.AppShortcut(
            id = "app:${appId.userSerial}:${appId.componentName}",
            appId = storedId,
            position = GridPosition(targetPage, 0, nextRow),
            span = GridSpan(1, 1),
            unplaced = false,
        )
        return items + item
    }

    fun addWidget(
        items: List<DashboardItem>,
        page: Int,
        appWidgetId: Int,
        provider: String?,
        size: WidgetSize,
    ): List<DashboardItem> {
        val targetPage = page.coerceIn(0, MAX_DASHBOARD_PAGES - 1)
        if (items.filterIsInstance<DashboardItem.Widget>().any { it.appWidgetId == appWidgetId }) {
            return items
        }
        val nextRow = (items.filter { it.position.page == targetPage }.maxOfOrNull { it.position.row } ?: -1) + 1
        val widget = DashboardItem.Widget(
            id = "widget:$appWidgetId",
            appWidgetId = appWidgetId,
            provider = provider,
            position = GridPosition(targetPage, 0, nextRow),
            span = canonicalSpan(size),
            unplaced = false,
            widgetSize = size,
        )
        return items + widget
    }

    fun removeItem(items: List<DashboardItem>, id: String): List<DashboardItem>? {
        if (items.none { it.id == id }) return null
        return items.filterNot { it.id == id }
    }

    fun setWidgetSize(items: List<DashboardItem>, id: String, size: WidgetSize): List<DashboardItem>? {
        val target = items.firstOrNull { it.id == id } as? DashboardItem.Widget ?: return null
        if (target.widgetSize == size) return items
        return items.map { item ->
            if (item.id == id && item is DashboardItem.Widget) {
                item.copy(widgetSize = size, span = canonicalSpan(size), unplaced = false)
            } else {
                item
            }
        }
    }

    /** Moves [id] earlier (`delta < 0`) or later (`delta > 0`) among items of the same kind on its page. */
    fun reorderItem(items: List<DashboardItem>, id: String, delta: Int): List<DashboardItem>? {
        if (delta == 0) return items
        val target = items.firstOrNull { it.id == id } ?: return null
        val page = target.position.page
        val isWidget = target is DashboardItem.Widget
        val peerIndices = items.indices.filter { index ->
            val candidate = items[index]
            candidate.position.page == page && (candidate is DashboardItem.Widget) == isWidget
        }
        val currentPeerSlot = peerIndices.indexOfFirst { items[it].id == id }
        val newPeerSlot = (currentPeerSlot + delta).coerceIn(0, peerIndices.lastIndex)
        if (currentPeerSlot == -1 || newPeerSlot == currentPeerSlot) return null

        val result = items.toMutableList()
        val reorderedPeers = peerIndices.map { items[it] }.toMutableList()
        val moved = reorderedPeers.removeAt(currentPeerSlot)
        reorderedPeers.add(newPeerSlot, moved)
        peerIndices.forEachIndexed { slot, listIndex ->
            result[listIndex] = reorderedPeers[slot]
        }
        return normalizePagePositions(result, page)
    }

    /** Moves an app or widget to [targetPage], appending it at the end of that page's items. */
    fun moveToPage(items: List<DashboardItem>, id: String, targetPage: Int): List<DashboardItem>? {
        if (targetPage !in 0 until MAX_DASHBOARD_PAGES) return null
        val target = items.firstOrNull { it.id == id } ?: return null
        if (target.position.page == targetPage) return null
        val updated = items.filterNot { it.id == id } + when (target) {
            is DashboardItem.AppShortcut -> target.copy(position = GridPosition(targetPage, 0, 0), unplaced = false)
            is DashboardItem.Widget -> target.copy(position = GridPosition(targetPage, 0, 0), unplaced = false)
        }
        return normalizePagePositions(updated, targetPage)
    }

    /** Reorders the pinned apps on [page] according to [orderedIds], leaving widgets untouched. */
    fun sortAppsOnPage(items: List<DashboardItem>, page: Int, orderedIds: List<String>): List<DashboardItem> {
        val appIndices = items.indices.filter { index ->
            val item = items[index]
            item.position.page == page && item is DashboardItem.AppShortcut
        }
        if (appIndices.size <= 1) return items
        val rank = orderedIds.withIndex().associate { it.value to it.index }
        val sortedApps = appIndices.map { items[it] }.sortedWith(
            compareBy<DashboardItem> { rank[it.id] ?: Int.MAX_VALUE }
                .thenBy { it.position.row }
                .thenBy { it.position.column },
        )
        val result = items.toMutableList()
        appIndices.forEachIndexed { slot, listIndex ->
            result[listIndex] = sortedApps[slot]
        }
        return normalizePagePositions(result, page)
    }

    private fun normalizePagePositions(items: List<DashboardItem>, page: Int): List<DashboardItem> {
        var row = 0
        return items.map { item ->
            if (item.position.page != page) {
                item
            } else {
                val pos = GridPosition(page, 0, row++)
                when (item) {
                    is DashboardItem.AppShortcut -> item.copy(position = pos, unplaced = false)
                    is DashboardItem.Widget -> item.copy(position = pos, unplaced = false)
                }
            }
        }
    }
}
