package com.stonecode.simplehomescreen.widgets

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.stonecode.simplehomescreen.R

class WidgetController(
    private val context: Context,
    private val manager: AppWidgetManager,
    private val host: WidgetHost
) {

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(id: Int) {
        host.deleteAppWidgetId(id)
    }

    fun createHostView(id: Int): AppWidgetHostView {
        val info = manager.getAppWidgetInfo(id)
        return host.createView(context, id, info)
    }

    fun bindIfAllowed(id: Int, provider: ComponentName, options: Bundle? = null): Boolean {
        return manager.bindAppWidgetIdIfAllowed(id, provider, options)
    }

    fun requestBindIntent(id: Int, provider: ComponentName, options: Bundle? = null) =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            options?.let { putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, it) }
        }

    fun getAppWidgetInfo(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** What a widget calls itself, or the package of its [provider] when that app is gone. */
    fun nameOf(id: Int, provider: String?): String = getAppWidgetInfo(id)?.loadLabel(context.packageManager)
        ?: provider?.substringBefore('/')
        ?: context.getString(R.string.dashboard_widget)
}
