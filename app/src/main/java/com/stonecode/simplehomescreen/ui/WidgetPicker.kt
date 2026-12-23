package com.stonecode.simplehomescreen.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.inferWidgetSize
import com.stonecode.simplehomescreen.widgets.WidgetController
import kotlin.math.roundToInt

/** Widgets on a category page are at least and at most this high, whatever they ask for. */
private val CategoryWidgetHeightsDp = 72..420

/**
 * Lets the user pick a widget and puts it on a page. Up to three screens of other apps are
 * involved: Android's list of widgets, its question whether this app may show the widget, and the
 * widget's own setup.
 *
 * Returns the function that starts all this. It takes the category page to add the widget to, or
 * null and the number of a dashboard page.
 */
@Composable
internal fun rememberWidgetPicker(
    viewModel: HomeViewModel,
    widgets: WidgetController,
): (category: CategoryId?, dashboardPage: Int) -> Unit {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Saved, because the home screen can be recreated while one of those screens is open.
    var pendingId by rememberSaveable { mutableIntStateOf(INVALID_APPWIDGET_ID) }
    var pendingCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPage by rememberSaveable { mutableIntStateOf(0) }

    // Android keeps every id it gave out until it is deleted, so an unused one goes back.
    fun drop() {
        widgets.deleteId(pendingId)
        pendingId = INVALID_APPWIDGET_ID
    }

    fun fail() {
        drop()
        context.showMessage(R.string.widget_add_failed)
    }

    fun ManagedActivityResultLauncher<Intent, ActivityResult>.launchOrDrop(intent: Intent) {
        try {
            launch(intent)
        } catch (_: ActivityNotFoundException) {
            fail()
        } catch (_: SecurityException) {
            fail()
        }
    }

    fun placePending() {
        val info = widgets.getAppWidgetInfo(pendingId) ?: return fail()
        val provider = info.provider.flattenToString()
        // Widgets state their size in dp, but Android hands it over in pixels.
        val minWidthDp = with(density) { info.minWidth.toDp().value.roundToInt() }
        val minHeightDp = with(density) { info.minHeight.toDp().value.roundToInt() }
        val result = pendingCategory?.let { category ->
            viewModel.placeCategoryWidget(
                CategoryId(category), pendingId, provider, minHeightDp.coerceIn(CategoryWidgetHeightsDp),
            )
        } ?: viewModel.placeWidget(
            id = pendingId,
            provider = provider,
            size = inferWidgetSize(minWidthDp, minHeightDp, info.targetCellWidth, info.targetCellHeight),
            page = pendingPage,
        )
        if (result == EditResult.SAVED) pendingId = INVALID_APPWIDGET_ID else drop()
        context.report(result)
    }

    val setup = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        if (pendingId == INVALID_APPWIDGET_ID) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) placePending() else drop()
    }

    fun setUpOrPlace() {
        val setupScreen = widgets.getAppWidgetInfo(pendingId)?.configure
        if (setupScreen == null) {
            placePending()
        } else {
            setup.launchOrDrop(
                Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .setComponent(setupScreen)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId),
            )
        }
    }

    val permission = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        if (pendingId == INVALID_APPWIDGET_ID) return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) setUpOrPlace() else drop()
    }

    val picker = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        if (pendingId == INVALID_APPWIDGET_ID) return@rememberLauncherForActivityResult
        val data = result.data
        val pickedId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId) ?: pendingId
        val provider = data?.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName::class.java)
        val options = data?.getParcelableExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, Bundle::class.java)
        when {
            result.resultCode != Activity.RESULT_OK || pickedId != pendingId -> drop()
            // Android's own list has already tied the widget to the id. Others leave that to us.
            widgets.getAppWidgetInfo(pendingId) != null -> setUpOrPlace()
            provider == null -> drop()
            widgets.bindIfAllowed(pendingId, provider, options) -> setUpOrPlace()
            else -> permission.launchOrDrop(widgets.requestBindIntent(pendingId, provider, options))
        }
    }

    return { category, dashboardPage ->
        if (pendingId == INVALID_APPWIDGET_ID) {
            pendingId = widgets.allocateId()
            pendingCategory = category?.value
            pendingPage = dashboardPage
            picker.launchOrDrop(
                Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId),
            )
        }
    }
}
