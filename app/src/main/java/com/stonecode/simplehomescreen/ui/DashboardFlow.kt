package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.domain.FlowBand
import com.stonecode.simplehomescreen.domain.buildDashboardFlowBands
import com.stonecode.simplehomescreen.storage.DashboardItem

private val BandSpacing = 10.dp
private val WidgetSpacing = 10.dp
private val AppSpacing = 6.dp

/** The pins of one dashboard page: widgets, with the apps flowing around them. */
@Composable
internal fun DashboardFlow(
    items: List<DashboardItem>,
    width: Dp,
    columns: Int,
    iconSize: Dp,
    widget: @Composable (DashboardItem.Widget, DpSize) -> Unit,
    app: @Composable (DashboardItem.AppShortcut) -> Unit,
) {
    val appRowHeight = iconSize + AppCellVerticalChrome + with(LocalDensity.current) { AppLabelLineHeight.toDp() }
    val bands = remember(items, columns, appRowHeight) {
        buildDashboardFlowBands(
            widgets = items.filterIsInstance<DashboardItem.Widget>(),
            widgetSize = { it.widgetSize },
            apps = items.filterIsInstance<DashboardItem.AppShortcut>(),
            columns = columns,
            appRowHeightDp = appRowHeight.value,
        )
    }
    val halfWidth = (width - WidgetSpacing) / 2

    // Keyed by widget, so that moving a widget moves its view rather than handing it another widget's.
    @Composable
    fun Widget(item: DashboardItem.Widget, width: Dp, heightDp: Int) =
        key(item.id) { widget(item, DpSize(width, heightDp.dp)) }

    Column(verticalArrangement = Arrangement.spacedBy(BandSpacing)) {
        bands.forEach { band ->
            when (band) {
                is FlowBand.FullWidget -> Widget(band.widget, width, band.heightDp)

                is FlowBand.WidgetPair -> Row(horizontalArrangement = Arrangement.spacedBy(WidgetSpacing)) {
                    Widget(band.left, halfWidth, band.heightDp)
                    Widget(band.right, halfWidth, band.heightDp)
                }

                is FlowBand.SmallWidgetWithApps -> Row(horizontalArrangement = Arrangement.spacedBy(WidgetSpacing)) {
                    Widget(band.widget, halfWidth, band.heightDp)
                    Column(
                        modifier = Modifier.weight(1f).height(band.heightDp.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        band.sideApps.chunked(band.sideColumns).forEach { AppRow(it, band.sideColumns, app) }
                    }
                }

                is FlowBand.AppRow -> AppRow(band.apps, band.columns, app)
            }
        }
    }
}

@Composable
private fun AppRow(
    apps: List<DashboardItem.AppShortcut>,
    columns: Int,
    app: @Composable (DashboardItem.AppShortcut) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing)) {
        repeat(columns) { column ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                apps.getOrNull(column)?.let { app(it) }
            }
        }
    }
}
