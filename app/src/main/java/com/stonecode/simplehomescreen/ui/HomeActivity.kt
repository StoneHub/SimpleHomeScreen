package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.WindowManager
import kotlin.math.roundToInt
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

        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply {
            blurBehindRadius = (24 * resources.displayMetrics.density).roundToInt()
        }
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
        viewModel.onUsageAccessChanged()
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
