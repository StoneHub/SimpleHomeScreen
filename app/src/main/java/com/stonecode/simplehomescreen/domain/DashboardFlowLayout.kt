package com.stonecode.simplehomescreen.domain

import com.stonecode.simplehomescreen.storage.WidgetSize

/** Fixed physical widget heights (dp). Widgets keep these dimensions when the icon grid zooms. */
internal const val WIDGET_SMALL_HEIGHT_DP = 172
internal const val WIDGET_MEDIUM_HEIGHT_DP = 172
internal const val WIDGET_LARGE_HEIGHT_DP = 320

/**
 * One horizontal band in a dashboard page's dynamic flow layout.
 *
 * Widgets always keep their [WidgetSize] physical footprint, while pinned app icons wrap
 * dynamically into the space beside [WidgetSize.SMALL] widgets and into full-width rows below.
 */
internal sealed interface FlowBand<out W, out A> {
    data class FullWidget<W>(
        val widget: W,
        val heightDp: Int,
    ) : FlowBand<W, Nothing>

    data class WidgetPair<W>(
        val left: W,
        val right: W,
        val heightDp: Int,
    ) : FlowBand<W, Nothing>

    data class SmallWidgetWithApps<W, A>(
        val widget: W,
        val sideApps: List<A>,
        val sideColumns: Int,
        val sideRows: Int,
        val heightDp: Int,
    ) : FlowBand<W, A>

    data class AppRow<A>(
        val apps: List<A>,
        val columns: Int,
    ) : FlowBand<Nothing, A>
}

/**
 * Arranges [widgets] and [apps] into vertical [FlowBand]s for an icon grid of [columns] columns
 * and [appRowHeightDp] row height.
 *
 * - [WidgetSize.MEDIUM] and [WidgetSize.LARGE] widgets span the full width at fixed height.
 * - Two consecutive [WidgetSize.SMALL] widgets pair side-by-side in one band.
 * - A standalone [WidgetSize.SMALL] widget takes the leading half of the band while pinned [apps]
 *   flow dynamically into the trailing half (`sideColumns x sideRows`).
 * - Any remaining pinned [apps] flow into full-width rows of [columns] below.
 */
internal fun <W, A> buildDashboardFlowBands(
    widgets: List<W>,
    widgetSize: (W) -> WidgetSize,
    apps: List<A>,
    columns: Int,
    appRowHeightDp: Float,
): List<FlowBand<W, A>> {
    val safeColumns = columns.coerceAtLeast(1)
    val sideColumns = (safeColumns / 2).coerceAtLeast(1)
    val sideRows = (WIDGET_SMALL_HEIGHT_DP / appRowHeightDp.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
    val sideCapacity = sideColumns * sideRows

    val bands = mutableListOf<FlowBand<W, A>>()
    var appIndex = 0
    var widgetIndex = 0

    while (widgetIndex < widgets.size) {
        val current = widgets[widgetIndex]
        when (widgetSize(current)) {
            WidgetSize.MEDIUM -> {
                bands += FlowBand.FullWidget(current, WIDGET_MEDIUM_HEIGHT_DP)
                widgetIndex++
            }
            WidgetSize.LARGE -> {
                bands += FlowBand.FullWidget(current, WIDGET_LARGE_HEIGHT_DP)
                widgetIndex++
            }
            WidgetSize.SMALL -> {
                val next = widgets.getOrNull(widgetIndex + 1)
                if (next != null && widgetSize(next) == WidgetSize.SMALL) {
                    bands += FlowBand.WidgetPair(current, next, WIDGET_SMALL_HEIGHT_DP)
                    widgetIndex += 2
                } else {
                    val end = (appIndex + sideCapacity).coerceAtMost(apps.size)
                    val sideApps = if (appIndex < end) apps.subList(appIndex, end) else emptyList()
                    appIndex = end
                    bands += FlowBand.SmallWidgetWithApps(
                        widget = current,
                        sideApps = sideApps,
                        sideColumns = sideColumns,
                        sideRows = sideRows,
                        heightDp = WIDGET_SMALL_HEIGHT_DP,
                    )
                    widgetIndex++
                }
            }
        }
    }

    while (appIndex < apps.size) {
        val end = (appIndex + safeColumns).coerceAtMost(apps.size)
        bands += FlowBand.AppRow(apps.subList(appIndex, end), safeColumns)
        appIndex = end
    }

    return bands
}

/** Picks an initial [WidgetSize] tier from an Android widget provider's advertised dimensions. */
internal fun inferWidgetSize(
    minWidthDp: Int,
    minHeightDp: Int,
    targetCellWidth: Int = 0,
    targetCellHeight: Int = 0,
): WidgetSize {
    if (targetCellWidth > 0 || targetCellHeight > 0) {
        return when {
            targetCellHeight >= 3 -> WidgetSize.LARGE
            targetCellWidth >= 3 -> WidgetSize.MEDIUM
            else -> WidgetSize.SMALL
        }
    }
    return when {
        minHeightDp >= 220 -> WidgetSize.LARGE
        minWidthDp >= 210 -> WidgetSize.MEDIUM
        else -> WidgetSize.SMALL
    }
}
