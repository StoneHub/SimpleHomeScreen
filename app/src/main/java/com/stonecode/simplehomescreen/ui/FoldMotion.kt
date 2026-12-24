package com.stonecode.simplehomescreen.ui

import android.animation.ValueAnimator
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

/** The hinge has come to rest when it has not turned for this long. */
private const val REST_MILLIS = 500L

/** The system can take the home screen out of view for this long while it switches to the other screen. */
private const val SWITCHING_MILLIS = 1_500L

/** Coming from another app, the home screen knows this soon which screen it is on. */
private const val ARRIVING_MILLIS = 300L

/** A phone that has been half open for this long is not being opened any more. */
private const val OPENING_MILLIS = 5_000L

/** A hand holding the phone never keeps the hinge quite still. */
private const val TREMOR_DEGREES = 3f

/** Nothing moves this close to where the phone rests. */
private const val SLACK_DEGREES = 6f

/** How far the hinge turns from closed, and back from flat, until the other screen is about to take over. */
private const val FRONT_TRAVEL_DEGREES = 60f
private const val INNER_TRAVEL_DEGREES = 90f

/** Less than this is too short a way for the home screen to follow the hinge. */
private const val MIN_TRAVEL_DEGREES = 40f

/**
 * A screen stays dark for a moment after the first picture for it is ready, so that picture waits.
 * No app is told when the screen lights up. A Galaxy Z Fold lets it do so after 130 to 170 ms.
 */
private const val LIGHT_UP_MILLIS = 250L

/** How fast the home screen follows a hinge that tells every angle. */
private const val SWAP_SPEED = 14f
private const val TURN_SPEED = 30f

/**
 * Its own pace where the hinge does not. On its way out it is slow enough to still be moving when the
 * other screen takes over, which takes 0.2 seconds or three, depending on the hand.
 */
private const val LEAVING_SPEED = 3f
private const val ARRIVING_SPEED = 8f

/** Null on a phone without a hinge. */
internal val LocalFoldMotion = staticCompositionLocalOf<FoldMotion?> { null }

/**
 * How far a phone that opens like a book is between its two screens.
 *
 * The front screen is at rest while the phone is closed and the inner one while it is flat. From
 * there [swap] follows the hinge until the other screen takes over. That screen starts where the
 * first one left off and comes to rest in turn. A phone left half open counts as at rest too, so
 * the home screen never stays blurred.
 *
 * Samsung's phones only tell an app that they are closed, half open or flat. There is nothing to
 * follow in that, so the home screen moves at its own pace while such a phone is opened. While it
 * is folded, the screen goes dark 0.2 seconds after half open. That is too short for anything but
 * a twitch, so the inner screen stays as it is.
 */
@Stable
internal class FoldMotion {
    private val swapping = Follower()
    private val turning = Follower()

    /** 0 while the home screen is at rest, 1 where one screen takes over from the other. */
    val swap: Float get() = swapping.value

    /** How far the moving half of the phone has turned from where it was at rest, in degrees. */
    val turn: Float get() = turning.value

    /** Whether this is the big screen inside the phone, or null as long as nothing is on a screen. */
    var inner: Boolean? by mutableStateOf(null)
        private set

    /** The size of this screen in pixels. */
    var screen by mutableStateOf(IntSize.Zero)
        private set

    val front = FrontPlaces()

    /** Flat until the sensor says something else. */
    private var hinge = 180f

    /** Whether the hinge only knows 0, 90 and 180 degrees. */
    private var inSteps = false
    private var turnedAt = Long.MIN_VALUE / 2
    private var turnedTo = 0f
    private var restsAt = 0f
    private var swapsAt = 0f
    private var justSwapped = false
    private var litAt = 0L

    /** When the home screen came into view, and when it was last seen: later than now while it is in view. */
    private var cameAt = 0L
    private var seenAt = Long.MIN_VALUE / 2

    /** Not known at first. A phone that folds the other way has no second screen for the home screen. */
    private var opensLikeABook = false
    private var upright = true
    private val wake = Channel<Unit>(Channel.CONFLATED)

    /** How far the hinge is from where the phone is made to rest with this screen on. */
    private val away: Float get() = if (inner == true) 180f - hinge else hinge

    private val swapTarget: Float
        get() {
            if (!opensLikeABook || !upright) return 0f
            val start = restsAt + SLACK_DEGREES
            val end = maxOf(swapsAt, start + MIN_TRAVEL_DEGREES)
            return ((away - start) / (end - start)).coerceIn(0f, 1f)
        }

    private val turnTarget: Float
        get() = if (opensLikeABook && upright) (away - restsAt - SLACK_DEGREES).coerceAtLeast(0f) else 0f

    /** The home screen comes into view. The phone may be at rest at any angle. */
    fun start(angle: Float, now: Long) {
        hinge = angle
        turnedTo = angle
        restsAt = away
        if (now - seenAt >= SWITCHING_MILLIS) cameAt = now
        seenAt = Long.MAX_VALUE
        wake.trySend(Unit)
    }

    fun onHinge(angle: Float, now: Long) {
        inSteps = angle % 90f == 0f && (inSteps || abs(angle - hinge) >= 90f)
        hinge = angle
        // On its way back to flat or closed, the phone can be folded again from any point.
        restsAt = if (inSteps && inner == true) away else minOf(restsAt, away)
        if (abs(angle - turnedTo) < TREMOR_DEGREES) return
        turnedTo = angle
        turnedAt = now
        if (inner == false) front.remember(screen)
        wake.trySend(Unit)
    }

    /** The home screen is about to be laid out on this screen, which is [size] big. */
    fun onScreen(size: IntSize, isInner: Boolean, isUpright: Boolean, now: Long) {
        screen = size
        upright = isUpright
        if (isInner == inner) return
        // Nothing but folding the phone brings a home screen that is in view to the other screen. The
        // hinge may not have reported it yet: Samsung's only does so five times a second.
        val folding = inner != null && isUpright &&
            now - seenAt < SWITCHING_MILLIS && now - cameAt >= ARRIVING_MILLIS
        inner = isInner
        if (isInner) opensLikeABook = true
        restsAt = if (folding) 0f else away
        swapsAt = away
        swapping.jumpTo(if (folding) 1f else 0f)
        turning.jumpTo(turnTarget)
        if (inSteps) restsAt = away
        justSwapped = folding
        wake.trySend(Unit)
    }

    /** Returns false when everything is at rest. */
    fun onFrame(seconds: Float, now: Long): Boolean {
        if (justSwapped) litAt = now + LIGHT_UP_MILLIS
        justSwapped = false
        if (now < litAt) return true

        val opening = inSteps && opensLikeABook && inner == false && hinge > 0f
        val atRest = now - turnedAt >= if (opening) OPENING_MILLIS else REST_MILLIS
        if (atRest) {
            restsAt = away
            swapsAt = if (inner == true) INNER_TRAVEL_DEGREES else FRONT_TRAVEL_DEGREES
            // The front screen of a book. Other folding phones are dark when they are closed.
            if (inner == false && hinge < TREMOR_DEGREES * 3) opensLikeABook = true
        }
        val ownPace = if (swapTarget > swap) LEAVING_SPEED else ARRIVING_SPEED
        swapping.follow(swapTarget, if (inSteps) ownPace else SWAP_SPEED, seconds)
        turning.follow(turnTarget, if (inSteps) ownPace else TURN_SPEED, seconds)
        return !atRest || swap != 0f || turn != 0f
    }

    /** Follows the hinge for as long as the home screen is visible. */
    suspend fun follow(angles: Flow<Float>) = coroutineScope {
        launch {
            angles.withIndex().collect { (index, angle) ->
                val now = SystemClock.uptimeMillis()
                if (index == 0) start(angle, now) else onHinge(angle, now)
            }
        }
        try {
            for (change in wake) {
                var last = withFrameMillis { it }
                do {
                    val moving = withFrameMillis { now -> onFrame((now - last) / 1_000f, now).also { last = now } }
                } while (moving)
                if (inner == false) front.remember(screen)
            }
        } finally {
            stop(SystemClock.uptimeMillis())
        }
    }

    /** Nobody sees the home screen any more. It comes back at rest. */
    fun stop(now: Long) {
        seenAt = now
        swapping.jumpTo(0f)
        turning.jumpTo(0f)
    }
}

/** Follows a target the way a spring does that never overshoots. */
private class Follower {
    var value by mutableFloatStateOf(0f)
        private set
    private var velocity = 0f

    fun jumpTo(target: Float) {
        value = target
        velocity = 0f
    }

    fun follow(target: Float, speed: Float, seconds: Float) {
        val distance = value - target
        val pull = velocity + speed * distance
        val fade = exp(-speed * seconds)
        velocity = (velocity - speed * pull * seconds) * fade
        value = target + (distance + pull * seconds) * fade
        if (abs(value - target) < 0.001f && abs(velocity) < 0.01f) jumpTo(target)
    }
}

/** Null when the phone has no hinge or the user has turned animations off. */
@Composable
internal fun rememberFoldMotion(): FoldMotion? {
    val context = LocalContext.current
    val sensors = remember(context) { context.getSystemService(SensorManager::class.java) }
    val hinge = remember(sensors) { sensors.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) } ?: return null
    val motion = remember { FoldMotion() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(motion, hinge, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (ValueAnimator.areAnimatorsEnabled()) motion.follow(sensors.angles(hinge))
        }
    }
    return motion
}

/** The angle between the two halves in degrees: 0 when the phone is closed, 180 when it is flat. */
private fun SensorManager.angles(hinge: Sensor): Flow<Float> = callbackFlow {
    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            trySend(event.values[0])
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }
    // It only reports changes, so the fastest rate costs nothing while the hinge is still.
    registerListener(listener, hinge, SensorManager.SENSOR_DELAY_FASTEST)
    awaitClose { unregisterListener(listener) }
}
