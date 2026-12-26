package dev.lelonio.square.ui.tv

import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The player left to itself while the music plays: the buttons go, the sleeve
 * grows, the words stay, and the room behind them drifts. The same player, not
 * another screen over it, so that coming back is only its buttons returning.
 */
object TvAmbient {
    /** On, or on its way in. */
    var shown by mutableStateOf(false)
        internal set

    /** When the remote was last used, the keys that only play the music aside. */
    var pressedAt by mutableLongStateOf(SystemClock.uptimeMillis())
        private set

    /** The key that ended it, kept from the app until it is let go. */
    private var swallowed = 0

    /** The remote used: everything back. */
    fun wake() {
        pressedAt = SystemClock.uptimeMillis()
        shown = false
    }

    /**
     * Every key, before the app has it. True for the one that ends this, which
     * does nothing else: whoever pressed it could not see what it was on.
     */
    fun onKey(event: KeyEvent): Boolean {
        if (event.keyCode in Playing) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            swallowed = if (shown) event.keyCode else 0
            wake()
        }
        val ours = swallowed != 0 && event.keyCode == swallowed
        if (ours && event.action == KeyEvent.ACTION_UP) swallowed = 0
        return ours
    }

    /** How long the player is left alone for it. */
    const val AFTER_MS = 30_000L

    /** How long any other page is, with music playing, before the player opens for it. */
    const val ELSEWHERE_MS = 180_000L

    /** At the least, for a player that only now opened. */
    private const val SETTLE_MS = 2_500L

    /** What is left of [wait] since the remote was last used. */
    internal fun left(wait: Long): Long =
        (pressedAt + wait - SystemClock.uptimeMillis()).coerceAtLeast(SETTLE_MS)

    /** The keys that are for the music or its loudness, not for the screen. */
    private val Playing = setOf(
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_MUTE,
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_MEDIA_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_MEDIA_REWIND,
        // The next song and the one before; see MainActivity.dispatchKeyEvent.
        KeyEvent.KEYCODE_CHANNEL_UP,
        KeyEvent.KEYCODE_CHANNEL_DOWN,
    )
}

/**
 * Starts and ends it for the player it is called in, and says how far in it
 * is, 0 to 1, to be read while drawing. Only while [ready]: music playing, and
 * nothing open over the player.
 */
@Composable
fun rememberTvAmbient(ready: Boolean): State<Float> {
    val able = Tv.active && ready
    LaunchedEffect(able, TvAmbient.pressedAt) {
        if (!able) {
            TvAmbient.shown = false
            return@LaunchedEffect
        }
        delay(TvAmbient.left(TvAmbient.AFTER_MS))
        TvAmbient.shown = true
    }
    DisposableEffect(Unit) { onDispose { TvAmbient.shown = false } }
    // Back is not among the keys; see tvDial.
    if (TvAmbient.shown) BackHandler { TvAmbient.wake() }
    return animateFloatAsState(
        targetValue = if (TvAmbient.shown) 1f else 0f,
        animationSpec = tween(if (TvAmbient.shown) 1_600 else 380, easing = FastOutSlowInEasing),
        label = "tvAmbient",
    )
}

/** Music playing on another page, and nobody there: [open]s the player, which does the rest. */
@Composable
fun TvAmbientFrom(waiting: Boolean, open: suspend () -> Unit) {
    if (!Tv.active) return
    LaunchedEffect(waiting, TvAmbient.pressedAt) {
        if (!waiting) return@LaunchedEffect
        delay(TvAmbient.left(TvAmbient.ELSEWHERE_MS))
        open()
    }
}

/**
 * Seconds since [on], every [stepMs] while it is; still otherwise. Not every
 * frame: what moves by it goes so slowly that a step is about a pixel, and the
 * box needs its time for the words.
 */
@Composable
private fun rememberSeconds(on: Boolean, stepMs: Long): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        var last = SystemClock.uptimeMillis()
        while (true) {
            delay(stepMs)
            val now = SystemClock.uptimeMillis()
            seconds.floatValue += (now - last) / 1000f
            last = now
        }
    }
    return seconds
}

/** One turn every [period] seconds. */
private fun turn(seconds: Float, period: Float) = (seconds / period * 2 * PI).toFloat()

/**
 * The room behind the player, drifting while [amount] is above nothing: larger
 * than the screen, and never far enough to show its edge.
 */
@Composable
fun Modifier.tvDrift(amount: State<Float>): Modifier {
    if (!Tv.active) return this
    val seconds = rememberSeconds(TvAmbient.shown || amount.value > 0f, stepMs = 66)
    return graphicsLayer {
        val a = amount.value
        if (a <= 0f) return@graphicsLayer
        val t = seconds.value
        val grown = 1f + a * (0.34f + 0.08f * sin(turn(t, 47f)))
        scaleX = grown
        scaleY = grown
        translationX = a * size.width * 0.11f * sin(turn(t, 61f))
        translationY = a * size.height * 0.11f * cos(turn(t, 43f))
    }
}

/**
 * What stays on the screen for hours, never quite in one place: a television's
 * panel remembers what is left standing on it.
 */
@Composable
fun Modifier.tvWander(amount: State<Float>): Modifier {
    if (!Tv.active) return this
    val seconds = rememberSeconds(TvAmbient.shown || amount.value > 0f, stepMs = 400)
    return graphicsLayer {
        val a = amount.value
        if (a <= 0f) return@graphicsLayer
        val t = seconds.value
        translationX = a * 9.dp.toPx() * sin(turn(t, 240f))
        translationY = a * 6.dp.toPx() * sin(turn(t, 170f))
    }
}

/**
 * Gone as [amount] comes. Not drawn at all once it is: with nothing but the
 * alpha at zero, every pane of glass in it was still blurred and bent again
 * each time the room behind it drifted, for nobody to see.
 */
@Composable
fun Modifier.tvLeaves(amount: State<Float>): Modifier {
    if (!Tv.active) return this
    val gone by remember(amount) { derivedStateOf { amount.value >= 1f } }
    return graphicsLayer { alpha = 1f - amount.value }
        .drawWithContent { if (!gone) drawContent() }
}

