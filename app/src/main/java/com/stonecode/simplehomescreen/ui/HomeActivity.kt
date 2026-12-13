package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import com.stonecode.simplehomescreen.ui.theme.SimpleHomeTheme
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.stonecode.simplehomescreen.core.AndroidUsageStats
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetHost

class HomeActivity : ComponentActivity() {
    private val defaultLauncher = DefaultLauncherRequest(this)

    private val viewModel: HomeViewModel by viewModels()

    private lateinit var widgetHost: WidgetHost
    private lateinit var widgetController: WidgetController
    private lateinit var usageStats: AndroidUsageStats

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        widgetController = WidgetController(
            context = this,
            manager = AppWidgetManager.getInstance(this),
            host = widgetHost
        )
        usageStats = AndroidUsageStats(this)

        // Disable back gesture - home screen should not respond to back
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Do nothing - home screen is the bottom of the navigation stack
            }
        })

        // v0.3.0: removed the leftover global FLAG_BLUR_BEHIND window blur. The
        // PolarizedAcrylicBackdrop already provides soft scrims and keeps the live
        // wallpaper clear; the window-wide blur smeared it into grey fog.
        enableEdgeToEdge()
        setContent {
            SimpleHomeTheme {
                HomeScreen(
                    widgetController = widgetController,
                    onRequestUsageAccess = { usageStats.openUsageAccessSettings() },
                    onRequestHomeRole = { requestHomeRole() },
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHost.start()
    }

    override fun onStop() {
        super.onStop()
        widgetHost.stop()
    }

    override fun onResume() {
        super.onResume()
        // v0.3.0: a lightweight usage-only refresh on resume instead of a full
        // package + 30-day rescan. Rankings/suggestions stay fresh without the
        // cold-start cost; the full refresh is driven by cold start + package changes.
        viewModel.onUsageAccessChanged(usageOnly = true)
        viewModel.onPreferencesChanged()
    }

    override fun onDestroy() {
        super.onDestroy()
        widgetHost.stop()
    }

    private fun requestHomeRole() {
        if (!defaultLauncher.isDefault()) defaultLauncher.request()
    }
}
