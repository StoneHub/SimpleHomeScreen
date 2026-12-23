package com.stonecode.simplehomescreen.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.stonecode.simplehomescreen.ui.theme.SimpleHomeTheme
import com.stonecode.simplehomescreen.widgets.WidgetController
import com.stonecode.simplehomescreen.widgets.WidgetHost
import kotlinx.coroutines.flow.MutableSharedFlow

class HomeActivity : ComponentActivity() {
    private val defaultLauncher = DefaultLauncherRequest(this)
    private val viewModel: HomeViewModel by viewModels()
    private lateinit var widgetHost: WidgetHost
    private val homePresses = MutableSharedFlow<HomePress>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        val widgets = WidgetController(this, AppWidgetManager.getInstance(this), widgetHost)

        // There is nothing behind the home screen to go back to.
        onBackPressedDispatcher.addCallback(this) {}

        enableEdgeToEdge()
        setContent {
            SimpleHomeTheme {
                HomeScreen(
                    viewModel = viewModel,
                    widgets = widgets,
                    homePresses = homePresses,
                    onRequestHomeRole = { if (!defaultLauncher.isDefault()) defaultLauncher.request() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHost.start()
        viewModel.onShown()
    }

    override fun onStop() {
        super.onStop()
        widgetHost.stop()
        if (!isChangingConfigurations) viewModel.onHidden()
    }

    /** Android sends the Home intent for every press of Home, also when it only leads back here from another app. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val cameToFront = intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0
        homePresses.tryEmit(HomePress(alreadyThere = hasWindowFocus() && !cameToFront))
    }
}
