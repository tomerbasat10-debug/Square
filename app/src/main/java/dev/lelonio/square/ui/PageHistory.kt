package dev.lelonio.square.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Detail pages opened over other detail pages, newest last, and the
 * bookkeeping that decides when a page counts as "the one on screen".
 *
 * Moved out of [MainViewModel] unchanged, so the rules can be pinned down by
 * tests (see PageHistoryTest) before the navigation is rebuilt around real
 * routes. The view model still owns the page itself and its load; this only
 * holds the history and says what to do with it.
 *
 * The navigation graph has one route for all detail pages, so an album opened
 * from an artist is not a second destination: it is the same screen showing
 * something else, and back had nowhere to go but out of the screen entirely.
 * This is that missing history: what the page was before it became this one.
 */
internal class PageHistory<P : Any>(
    /** Deep enough to walk back through a session, short enough not to hold big lists forever. */
    private val limit: Int,
    private val uriOf: (P) -> String?,
) {
    private val stack = ArrayDeque<P>()

    private val _hasPrevious = MutableStateFlow(false)

    /** Whether there is a page behind this one, as something the screen can watch. */
    val hasPrevious: StateFlow<Boolean> = _hasPrevious.asStateFlow()

    private val _depth = MutableStateFlow(0)

    /** How deep into the detail pages the listener has walked; tells a push from a pop. */
    val depth: StateFlow<Int> = _depth.asStateFlow()

    /**
     * Whether the detail screen is the one on screen right now.
     *
     * What decides whether opening a page pushes the last one onto the history.
     * Without it the state left behind by a page that was closed minutes ago
     * still counted as "the page you were on".
     */
    var pageOnScreen = false
        private set

    /** How many detail screens are composed: two while one replaces another. */
    private var detailScreens = 0

    /** A page has been asked for whose screen is not up yet. */
    private var screenAwaited = false

    /** The detail screen has come up. */
    fun shown() {
        detailScreens++
        screenAwaited = false
        pageOnScreen = true
    }

    /** The navigation has moved on, though its page may still be on its way out. */
    fun left() {
        pageOnScreen = false
    }

    /**
     * A detail screen has gone. True when it was the last one and no page is
     * awaited: the caller then clears the page, and the history is already
     * cleared here. False when a page opened while this one was still
     * shrinking away owns what is open now.
     */
    fun closed(): Boolean {
        detailScreens = (detailScreens - 1).coerceAtLeast(0)
        if (detailScreens > 0 || screenAwaited) return false
        pageOnScreen = false
        clear()
        return true
    }

    /**
     * Goes back one page from [currentUri]: the page to show, or null when
     * there is none and the caller should pop the navigation instead.
     *
     * Entries for the page already on screen are skipped. When nothing is left
     * the watched values are left as they were, exactly as before the move.
     */
    fun pop(currentUri: String?): P? {
        while (stack.isNotEmpty() && uriOf(stack.last()) == currentUri) {
            stack.removeLast()
        }
        val previous = stack.removeLastOrNull() ?: return null
        _hasPrevious.value = stack.isNotEmpty()
        _depth.value = stack.size
        return previous
    }

    /** Nothing is behind a page reached from a tab. */
    fun clear() {
        stack.clear()
        _hasPrevious.value = false
        _depth.value = 0
    }

    /**
     * A page with [targetUri] is being opened while [current] is the page state.
     *
     * Opened from outside any page, nothing is behind it and its screen is
     * still to come. Opened from a page on screen that is a different, real
     * page, that page goes onto the history, unless it is already on top.
     */
    fun opening(current: P, targetUri: String?) {
        if (!pageOnScreen) {
            screenAwaited = true
            clear()
        }
        val currentUri = uriOf(current)
        if (pageOnScreen && currentUri != null && currentUri != targetUri) {
            if (stack.lastOrNull()?.let(uriOf) != currentUri) {
                stack.addLast(current)
                while (stack.size > limit) stack.removeFirst()
                _hasPrevious.value = true
                _depth.value = stack.size
            }
        }
    }

    /** The pages behind the current one, oldest first; for tests. */
    val pages: List<P> get() = stack.toList()
}
