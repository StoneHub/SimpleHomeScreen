package com.stonecode.simplehomescreen.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.ui.theme.SimpleHomeTheme
import org.junit.Rule

/**
 * Shared setup for Compose UI instrumentation tests. They run the launcher's real composables
 * on a device, which is the layer that can check gestures and layout; [HomeViewModel] needs
 * LauncherApps and the widget host, so it cannot run in a JVM unit test.
 *
 * Run with `./gradlew connectedDebugAndroidTest`. Set `ANDROID_SERIAL` to the emulator when a
 * phone is also connected, or Gradle installs the debug build on every device it can see.
 */
abstract class ComposeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    protected fun string(@StringRes id: Int): String = targetString(id)

    /** Set content inside the app theme, matching how HomeActivity renders. */
    protected fun setContentThemed(content: @Composable () -> Unit) {
        composeRule.setContent {
            SimpleHomeTheme(darkTheme = false, dynamicColor = false) {
                content()
            }
        }
    }

    /** Pixels per dp in the last [setContentAtWidth]. */
    private var density = 1f

    protected fun Dp.toPx(): Float = value * density

    /**
     * Lays the content out as if the screen were [widthDp] wide, and [heightDp] high if that
     * matters, whatever device the test runs on, by scaling the density. Lets one emulator cover
     * a Fold's cover and inner screens, and a phone on its side.
     */
    protected fun setContentAtWidth(widthDp: Int, heightDp: Int? = null, content: @Composable () -> Unit) {
        setContentThemed {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val byWidth = constraints.maxWidth / widthDp.toFloat()
                density = if (heightDp == null) byWidth else minOf(byWidth, constraints.maxHeight / heightDp.toFloat())
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
                    Box(if (heightDp == null) Modifier else Modifier.size(widthDp.dp, heightDp.dp)) { content() }
                }
            }
        }
    }
}

internal fun targetString(@StringRes id: Int): String =
    InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

internal fun testTile(label: String, launch: () -> Unit = {}) =
    AppTile(AppId("example.${label.filter(Char::isLetterOrDigit)}/.Main", 0), label, ImageBitmap(1, 1), launch)

/** Left edge in root pixels, not clipped to what is on screen. */
internal fun SemanticsNodeInteraction.leftPx(): Float = fetchSemanticsNode().positionInRoot.x

/** Right edge in root pixels, not clipped to what is on screen. */
internal fun SemanticsNodeInteraction.rightPx(): Float =
    fetchSemanticsNode().let { it.positionInRoot.x + it.size.width }

internal fun SemanticsNodeInteraction.widthPx(): Int = fetchSemanticsNode().size.width

/** A finger-speed swipe straight up from the middle of the node. It may end outside the node. */
internal fun SemanticsNodeInteraction.swipeUpFromCenter(distance: Dp = 200.dp) {
    performTouchInput {
        swipe(start = center, end = center - Offset(0f, distance.toPx()), durationMillis = 200)
    }
}

internal fun SemanticsNodeInteraction.swipeDownFromCenter(distance: Dp = 200.dp) {
    performTouchInput {
        swipe(start = center, end = center + Offset(0f, distance.toPx()), durationMillis = 200)
    }
}
