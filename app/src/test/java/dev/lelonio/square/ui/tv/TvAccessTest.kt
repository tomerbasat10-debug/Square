package dev.lelonio.square.ui.tv

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only a page nobody reads is described less often. */
class TvAccessTest {
    private val window = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

    @Test fun `a launcher and a key helper only watch windows`() = assertTrue(onlyWatchWindows(listOf(window, window)))

    @Test fun `a screen reader beside them is served as always`() {
        assertFalse(onlyWatchWindows(listOf(window, AccessibilityEvent.TYPES_ALL_MASK)))
        assertFalse(onlyWatchWindows(listOf(window or AccessibilityEvent.TYPE_VIEW_FOCUSED)))
    }
}
