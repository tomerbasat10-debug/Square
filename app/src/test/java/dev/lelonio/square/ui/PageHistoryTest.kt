package dev.lelonio.square.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterisation tests: they record how the detail page history behaves
 * today (moved unchanged out of MainViewModel), so the navigation rebuild can
 * be checked against it. A failure here means behaviour changed, which may be
 * intended; update the test in the same change that means it.
 */
class PageHistoryTest {
    private data class Page(val uri: String?)

    private fun history(limit: Int = 12) = PageHistory<Page>(limit) { it.uri }

    /** Opens [uri] from [current], with the screen coming up as the app does. */
    private fun PageHistory<Page>.open(current: Page, uri: String) {
        opening(current, uri)
        if (!pageOnScreen) shown()
    }

    @Test fun openingFromATabLeavesNothingBehind() {
        val h = history()
        h.opening(Page("spotify:playlist:old"), "spotify:album:a")
        assertFalse(h.hasPrevious.value)
        assertEquals(0, h.depth.value)
        assertTrue(h.pages.isEmpty())
    }

    @Test fun openingFromAPageOnScreenPushesIt() {
        val h = history()
        h.open(Page(null), "spotify:artist:x")
        h.opening(Page("spotify:artist:x"), "spotify:album:a")
        assertTrue(h.hasPrevious.value)
        assertEquals(1, h.depth.value)
        assertEquals(listOf(Page("spotify:artist:x")), h.pages)
    }

    @Test fun reopeningTheSamePagePushesNothing() {
        val h = history()
        h.open(Page(null), "spotify:artist:x")
        h.opening(Page("spotify:artist:x"), "spotify:artist:x")
        assertFalse(h.hasPrevious.value)
        assertTrue(h.pages.isEmpty())
    }

    @Test fun aPageWithoutUriIsNotPushed() {
        val h = history()
        h.shown()
        h.opening(Page(null), "spotify:album:a")
        assertTrue(h.pages.isEmpty())
    }

    @Test fun theSamePageIsNotPushedTwiceInARow() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        h.opening(Page("a"), "c")
        assertEquals(listOf(Page("a")), h.pages)
        assertEquals(1, h.depth.value)
    }

    @Test fun historyKeepsOnlyTheNewestPagesUpToTheLimit() {
        val h = history(limit = 3)
        h.shown()
        listOf("a", "b", "c", "d", "e").zipWithNext().forEach { (from, to) -> h.opening(Page(from), to) }
        assertEquals(listOf("b", "c", "d").map(::Page), h.pages)
        assertEquals(3, h.depth.value)
    }

    @Test fun popReturnsThePreviousPageAndUpdatesDepth() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        h.opening(Page("b"), "c")
        assertEquals(Page("b"), h.pop("c"))
        assertEquals(1, h.depth.value)
        assertTrue(h.hasPrevious.value)
        assertEquals(Page("a"), h.pop("b"))
        assertEquals(0, h.depth.value)
        assertFalse(h.hasPrevious.value)
        assertNull(h.pop("a"))
    }

    @Test fun popSkipsEntriesForThePageAlreadyOnScreen() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        h.opening(Page("b"), "a")
        // Stack is [a, b]; showing "b" again (e.g. after popping to it) skips it.
        assertEquals(Page("a"), h.pop("b"))
    }

    /** Recorded quirk: when only entries for the current page remain, they are
     *  dropped but the watched values are not updated. */
    @Test fun popWithOnlyTheCurrentPageLeftKeepsStaleWatchedValues() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        assertNull(h.pop("a"))
        assertTrue(h.pages.isEmpty())
        assertTrue(h.hasPrevious.value)
        assertEquals(1, h.depth.value)
    }

    @Test fun clearEmptiesEverything() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        h.clear()
        assertTrue(h.pages.isEmpty())
        assertFalse(h.hasPrevious.value)
        assertEquals(0, h.depth.value)
    }

    @Test fun leftStopsPushingButKeepsHistory() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        h.left()
        assertFalse(h.pageOnScreen)
        // Opening now counts as from outside any page: history is cleared.
        h.opening(Page("b"), "c")
        assertTrue(h.pages.isEmpty())
    }

    @Test fun closingTheLastScreenClearsAndAsksTheCallerToResetThePage() {
        val h = history()
        h.shown()
        h.opening(Page("a"), "b")
        assertTrue(h.closed())
        assertFalse(h.pageOnScreen)
        assertTrue(h.pages.isEmpty())
    }

    @Test fun closingWhileAnotherScreenIsComposedKeepsThePage() {
        val h = history()
        h.shown()
        h.shown() // the next page's screen came up while this one animates out
        h.opening(Page("a"), "b")
        assertFalse(h.closed())
        assertTrue(h.pageOnScreen)
        assertEquals(listOf(Page("a")), h.pages)
    }

    @Test fun closingWhileAPageIsAwaitedKeepsThePage() {
        val h = history()
        h.shown()
        h.left()
        h.opening(Page("a"), "b") // from outside a page: its screen is awaited
        assertFalse(h.closed())
        h.shown()
        assertTrue(h.closed())
    }

    @Test fun closedNeverGoesBelowZeroScreens() {
        val h = history()
        assertTrue(h.closed())
        assertTrue(h.closed())
        h.shown()
        assertTrue(h.closed())
    }
}
