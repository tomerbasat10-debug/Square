package dev.lelonio.square.ui.tv

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

/**
 * Stories under the remote: left and right turn them, from anywhere on them, as
 * a tap on that side does. Right is on in English and left in Hebrew, the way
 * their bars fill.
 */
@Composable
fun Modifier.tvStories(onStep: (Int) -> Unit): Modifier {
    if (!Tv.active) return this
    val step by rememberUpdatedState(onStep)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return onPreviewKeyEvent { event ->
        val on = when (event.key) {
            Key.DirectionRight -> !rtl
            Key.DirectionLeft -> rtl
            else -> return@onPreviewKeyEvent false
        }
        // A press a story: held down, the year went by unread.
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) step(if (on) 1 else -1)
        true
    }
}

/**
 * The story itself: OK is [onOk], and up and down read a long one through
 * before they go on to what is above and below it.
 */
@Composable
fun Modifier.tvStory(
    here: FocusRequester,
    scroll: () -> ScrollState,
    onOk: () -> Unit,
    onAway: (Boolean) -> Unit,
): Modifier {
    if (!Tv.active) return this
    val scope = rememberCoroutineScope()
    val ok by rememberUpdatedState(onOk)
    val away by rememberUpdatedState(onAway)
    return this
        .onFocusChanged { away(!it.isFocused) }
        .onKeyEvent { event ->
            val down = event.type == KeyEventType.KeyDown
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    if (down && event.nativeKeyEvent.repeatCount == 0) ok()
                    true
                }
                Key.DirectionUp, Key.DirectionDown -> {
                    val by = if (event.key == Key.DirectionDown) 1 else -1
                    val at = scroll()
                    val more = if (by > 0) at.canScrollForward else at.canScrollBackward
                    if (more && down) scope.launch { at.animateScrollBy(by * at.viewportSize * 0.5f) }
                    more
                }
                else -> false
            }
        }
        .focusRequester(here)
        .focusable()
}
