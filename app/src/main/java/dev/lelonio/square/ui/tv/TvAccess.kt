package dev.lelonio.square.ui.tv

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Spares a box the work of describing every screen to services that never ask.
 *
 * Launchers and remote-key helpers on a TV are accessibility services too, and
 * they only watch which window is in front. For any service at all Compose goes
 * over the whole page ten times a second while it moves, about nine
 * milliseconds each time on a set-top box, which is most of a frame. With
 * nothing but such watchers on, it does so every two seconds. A screen reader,
 * or anything else that listens to the page itself, is served as always.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvAccess() {
    if (!Tv.active) return
    val root = LocalView.current as? RootForTest ?: return
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java) ?: return
    // Whatever is turned on is turned on in the settings, away from here.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val events = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).map { it.eventTypes }
        root.setAccessibilityEventBatchIntervalMillis(if (onlyWatchWindows(events)) WATCHED_MS else READ_MS)
    }
}

/** Whether services listening to [events] would miss nothing of what is on a page. */
internal fun onlyWatchWindows(events: List<Int>): Boolean =
    events.all { it and (AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED).inv() == 0 }

/** Compose's own pace. */
private const val READ_MS = 100L
private const val WATCHED_MS = 2_000L
