package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId

internal const val MAX_DASHBOARD_PAGES = 20

/** How many dashboard pages [items] take up; an empty dashboard still has one. */
internal fun dashboardPageCount(items: List<DashboardItem>): Int = (items.maxOfOrNull { it.position.page } ?: 0) + 1

internal fun AppId.toStoredAppId() = StoredAppId(componentName, userSerial)

internal fun StoredAppId.toAppId() = AppId(componentName, userSerial)

/** Stable identity for a dock entry, distinct from dashboard shortcut ids. */
internal fun StoredAppId.toDockId(): String = "dock:$componentName@$userSerial"
