package dev.lelonio.square.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.lelonio.square.R
import dev.lelonio.square.ui.theme.LocalLightTheme

/**
 * The words of a song under the remote.
 *
 * One stop for all of them: a stop for each line put the whole song between the
 * transport and the buttons under the words. OK takes hold of them, up and down
 * then choose a line, OK plays from it, and back lets go.
 */
@Stable
class TvLines {
    /** The remote is on the words. */
    var reached by mutableStateOf(false)
        internal set

    /** The line chosen, while they are held; null while they are not. */
    var at by mutableStateOf<Int?>(null)
        internal set

    /** Whether the ring goes round line [index], when [sung] is the one being sung. */
    fun rings(index: Int, sung: Int): Boolean = reached && !TvAmbient.shown && index == (at ?: sung)
}

/**
 * Where the remote stands for the words: nothing to see or to touch, over the
 * part of the panel the line being sung is in and clear of the buttons below.
 */
@Composable
fun BoxScope.TvLinesStop(
    lines: TvLines,
    count: Int,
    /** The line to start from. */
    now: () -> Int,
    /** Whether a line is one to stop at; an empty one is not. */
    stops: (Int) -> Boolean,
    onPick: (Int) -> Unit,
) {
    if (!Tv.active || count == 0) return
    val start by rememberUpdatedState(now)
    val stop by rememberUpdatedState(stops)
    val pick by rememberUpdatedState(onPick)
    fun move(by: Int) {
        var to = (lines.at ?: return) + by
        while (to in 0 until count && !stop(to)) to += by
        if (to in 0 until count) lines.at = to
    }
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = 64.dp, start = 24.dp, end = 24.dp)
            .fillMaxWidth()
            .fillMaxHeight(0.3f)
            .focusRequester(TvFocus.words)
            .onFocusChanged {
                lines.reached = it.isFocused
                if (!it.isFocused) lines.at = null
            }
            .onKeyEvent { event ->
                val down = event.type == KeyEventType.KeyDown
                val held = lines.at
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (down && event.nativeKeyEvent.repeatCount == 0) {
                            if (held == null) {
                                lines.at = start().coerceIn(0, count - 1)
                            } else {
                                lines.at = null
                                pick(held)
                            }
                        }
                        true
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (held != null && down) move(if (event.key == Key.DirectionUp) -1 else 1)
                        held != null
                    }
                    else -> false
                }
            }
            .focusable(),
    )
    // Held and left, the words go on with the song.
    LaunchedEffect(TvAmbient.shown) { if (TvAmbient.shown) lines.at = null }
    // Asked for only while a line is held, and so before the player: see tvDial.
    if (lines.at != null) androidx.activity.compose.BackHandler { lines.at = null }
}

/** The remote's ring round a line of the words. */
@Composable
fun Modifier.tvLineRing(on: Boolean): Modifier {
    if (!Tv.active) return this
    val strength = animateFloatAsState(if (on) 1f else 0f, label = "lineRing")
    val light = LocalLightTheme.current
    return drawWithContent {
        drawContent()
        drawRing(RoundedCornerShape(18.dp), strength.value, light, inside = true)
    }
}

/** What the buttons of the remote do on the words, said under them while it is there. */
@Composable
fun BoxScope.TvLinesHint(lines: TvLines, synced: Boolean) {
    if (!Tv.active) return
    TvHint(
        visible = lines.reached,
        text = stringResource(
            when {
                lines.at == null -> R.string.tv_lines_take
                synced -> R.string.tv_lines_choose
                else -> R.string.tv_lines_read
            },
        ),
    )
}

/** A line about the buttons of the remote, at the foot of the words. */
@Composable
internal fun BoxScope.TvHint(visible: Boolean, text: String) {
    AnimatedVisibility(
        visible = visible && !TvAmbient.shown,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

/**
 * What stands beside the words: going on from it towards them, the remote is on
 * the words, not on whichever of their buttons is level with it.
 */
@Composable
fun Modifier.tvToWords(): Modifier {
    if (!Tv.active) return this
    val towards = if (LocalLayoutDirection.current == LayoutDirection.Rtl) FocusDirection.Left else FocusDirection.Right
    return focusProperties {
        onExit = { if (requestedFocusDirection == towards) runCatching { TvFocus.words.requestFocus() } }
    }.focusGroup()
}
