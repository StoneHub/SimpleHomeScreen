package com.stonecode.simplehomescreen.ui

import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.stonecode.simplehomescreen.core.AndroidUsageStats
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetHost

class HomeActivity : ComponentActivity() {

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

        enableEdgeToEdge()
        setContent {
            HomeScreen(
                widgetController = widgetController,
                onRequestUsageAccess = { usageStats.openUsageAccessSettings() },
                onRequestHomeRole = { requestHomeRole() },
                viewModel = viewModel
            )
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
        val roleManager = getSystemService(RoleManager::class.java) ?: return
        if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
            !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        ) {
            startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        }
    }
}
