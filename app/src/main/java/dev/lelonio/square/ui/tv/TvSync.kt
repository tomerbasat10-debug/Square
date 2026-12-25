package dev.lelonio.square.ui.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.fill.Metronome
import com.adamglin.phosphoricons.regular.Metronome
import dev.lelonio.square.R
import dev.lelonio.square.ui.glass.LocalGlassEffectConfig
import dev.lelonio.square.ui.glass.backdrop.Backdrop
import dev.lelonio.square.ui.glass.liquidGlass
import dev.lelonio.square.ui.glass.shapes.ContinuousCapsule
import dev.lelonio.square.ui.player.BarHighlightAlpha

/** What the remote is doing with [TvSyncDial], for the hint under the words. */
object TvSync {
    var reached by mutableStateOf(false)
        internal set
    var held by mutableStateOf(false)
        internal set

    /** A press's worth: less is not seen, more is stepped over. */
    const val STEP_MS = 50

    /** As far as the slider for it goes, either way. */
    const val MOST_MS = 1_000
}

/**
 * How much later than the player has it the sound is heard, or, below nothing,
 * how much later than the sound the picture is: OK takes hold of it, up and
 * down then move the words while they are sung, and OK or back lets go.
 */
@Composable
fun TvSyncDial(ms: Int, onChange: (Int) -> Unit, backdrop: Backdrop, modifier: Modifier = Modifier) {
    val now by rememberUpdatedState(ms)
    val change by rememberUpdatedState(onChange)
    DisposableEffect(Unit) {
        onDispose {
            TvSync.reached = false
            TvSync.held = false
        }
    }
    Box(
        modifier
            .size(44.dp)
            .onFocusChanged { TvSync.reached = it.hasFocus }
            .tvDial(
                onStep = { up -> change((now + up * TvSync.STEP_MS).coerceIn(-TvSync.MOST_MS, TvSync.MOST_MS)) },
                onHold = { TvSync.held = it },
                shape = ContinuousCapsule(),
            )
            .clip(ContinuousCapsule())
            .liquidGlass(
                config = LocalGlassEffectConfig.current,
                shape = ContinuousCapsule(),
                ownBackdrop = backdrop,
                highlightAlpha = BarHighlightAlpha,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (ms != 0) PhosphorIcons.Fill.Metronome else PhosphorIcons.Regular.Metronome,
            contentDescription = stringResource(R.string.tv_sync),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** What the buttons do on [TvSyncDial], and how far the words are moved. */
@Composable
fun BoxScope.TvSyncHint(ms: Int) {
    if (!Tv.active) return
    val words = stringResource(if (TvSync.held) R.string.tv_sync_move else R.string.tv_sync_take)
    val much = if (ms == 0) "0" else "%+.2f".format(ms / 1000f)
    // Set apart, or an app laid out from the right puts the sign after the number.
    TvHint(visible = TvSync.reached, text = "$words  ·  \u2066$much s\u2069")
}
