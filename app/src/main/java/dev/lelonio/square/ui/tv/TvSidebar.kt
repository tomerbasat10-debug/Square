package dev.lelonio.square.ui.tv

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import dev.lelonio.square.R
import dev.lelonio.square.ui.components.AppGlyph
import dev.lelonio.square.ui.components.Artwork
import dev.lelonio.square.ui.components.SquareWordmark
import dev.lelonio.square.ui.glass.GlassEffectConfig
import dev.lelonio.square.ui.glass.backdrop.Backdrop
import dev.lelonio.square.ui.glass.liquidGlass
import dev.lelonio.square.ui.player.PlaybackState
import dev.lelonio.square.ui.theme.Ink
import dev.lelonio.square.ui.theme.pageGround

/** How far from the edge of the picture anything stands: some screens cut it. */
val TvEdge = 20.dp

/** The sidebar folded, and open. */
private val RailWidth = 68.dp
private val OpenWidth = 224.dp

/** What the pages leave free for the folded sidebar. */
val TvRailRoom = TvEdge + RailWidth + 4.dp

private val PaneShape = RoundedCornerShape(26.dp)
private val ItemShape = RoundedCornerShape(16.dp)

/** One place in the sidebar. */
class TvPlace(val key: String, val label: Int, val icon: ImageVector)

/**
 * The places of the app down the left side, in the bar's own glass: what the
 * tab bar and the now-playing pill are to a thumb. Folded to its icons while
 * the remote is in the page, and open, over the page, while the remote is in
 * it, so nothing behind is laid out again.
 */
@Composable
fun TvSidebar(
    places: List<TvPlace>,
    /** The last of all, at the foot. */
    settings: TvPlace,
    current: String,
    playback: PlaybackState,
    backdrop: Backdrop,
    config: GlassEffectConfig,
    onPlace: (String) -> Unit,
    onPlayer: () -> Unit,
    /** On the first page, where back has nowhere else to go. */
    backOpens: Boolean,
    modifier: Modifier = Modifier,
) {
    val ground = pageGround()
    // Over a bright cover its white icons need something to stand on, and open,
    // it lies over the page's own words. Real glass blurs those; the film a
    // weak box gets in its place does not.
    val glass = config.style != dev.lelonio.square.ui.glass.GlassStyle.TRANSPARENT
    val shut = if (glass) 0.22f else 0f
    val wide = if (glass) 0.45f else 0.90f
    var open by remember { mutableStateOf(false) }
    val here = remember { FocusRequester() }
    // Both are asked for while it is laid out and drawn, never while it is
    // composed: they move on every frame the sidebar opens or closes.
    val width = animateDpAsState(
        if (open) OpenWidth else RailWidth,
        spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "sidebar",
    )
    val shown = animateFloatAsState(if (open) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "words")
    val words = remember(shown) { { shown.value } }
    val worded by remember(shown) { derivedStateOf { shown.value > 0.01f } }
    // From the first page, back goes to the places before it leaves the app.
    androidx.activity.compose.BackHandler(enabled = backOpens && !open && !TvFocus.covered) {
        TvFocus.pressedSideways = true
        TvFocus.sidebar.requestFocus()
    }
    Column(
        modifier
            .padding(start = TvEdge, top = TvEdge, bottom = TvEdge)
            .layout { measurable, constraints ->
                val across = constraints.constrainWidth(width.value.roundToPx())
                val placeable = measurable.measure(constraints.copy(minWidth = across, maxWidth = across))
                layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
            }
            .fillMaxHeight()
            .onFocusChanged {
                // Whatever had the focus went away, and the system handed it to
                // the first thing it found: it belongs to the page.
                val strayed = it.hasFocus && !open && !TvFocus.pressedSideways
                open = it.hasFocus && !strayed
                TvFocus.inSidebar = open
                if (strayed) TvFocus.pageAsked++
            }
            .focusRequester(TvFocus.sidebar)
            // Arrived at from the page, it is the place you are in that lights.
            .focusProperties { onEnter = { runCatching { here.requestFocus() } } }
            .focusGroup()
            .liquidGlass(config = config, shape = PaneShape, ownBackdrop = backdrop)
            .clip(PaneShape)
            .drawBehind { drawRect(ground.copy(alpha = shut + words() * (wide - shut))) }
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(36.dp).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppGlyph(28.dp)
            Spacer(Modifier.width(14.dp))
            Box(Modifier.graphicsLayer { alpha = words() }) { if (worded) SquareWordmark(14.dp) }
        }
        Spacer(Modifier.height(10.dp))
        places.forEach { place ->
            Place(place, place.key == current, worded, words, if (place.key == current) here else null) { onPlace(place.key) }
        }
        Spacer(Modifier.weight(1f))
        if (playback.hasItem) NowPlaying(playback, worded, words, onPlayer)
        Place(settings, settings.key == current, worded, words, if (settings.key == current) here else null) { onPlace(settings.key) }
    }
}

@Composable
private fun Place(
    place: TvPlace,
    chosen: Boolean,
    /** Open enough for its name to be there at all, and how far it has come in. */
    worded: Boolean,
    words: () -> Float,
    requester: FocusRequester?,
    onClick: () -> Unit,
) {
    val ink = Ink
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .tvFocus(ItemShape, scale = 1f)
            .clip(ItemShape)
            .background(ink.copy(alpha = if (chosen) 0.14f else 0f))
            .semantics { selected = chosen }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick)
            .padding(start = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = stringResource(place.label)
        val tint = ink.copy(alpha = if (chosen) 1f else 0.72f)
        Icon(place.icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
        if (worded) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 16.dp).graphicsLayer { alpha = words() },
            )
        }
    }
}

/** What is playing, and the way into the player. */
@Composable
private fun NowPlaying(playback: PlaybackState, worded: Boolean, words: () -> Float, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .tvFocus(ItemShape, scale = 1f)
            .clip(ItemShape)
            .clickable(
                remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.now_playing),
                onClick = onClick,
            )
            .padding(start = 5.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            url = playback.artworkUrl,
            title = playback.title,
            modifier = Modifier.size(42.dp),
            corner = 11.dp,
            decodeSize = 42.dp,
        )
        if (worded) {
            Column(Modifier.padding(start = 12.dp).graphicsLayer { alpha = words() }) {
                Text(
                    playback.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    playback.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
