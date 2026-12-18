package dev.lelonio.square.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterisation tests: today's behaviour of the parts of PlayQueue that
 * PlayQueueTest does not cover (smart shuffle, the context flags, nearest
 * match, edge cases). They pin it down before the queue becomes the single
 * queue for every player; a failure means behaviour changed.
 */
class PlayQueueCharacterisationTest {
    private fun track(id: String, queued: Boolean = false, recommended: Boolean = false) =
        PlayQueue.Track(
            "spotify:track:$id", id, "artist",
            durationMs = 1000, artworkUri = null, queued = queued, recommended = recommended,
        )

    private fun queueOf(count: Int, current: Int = 0) =
        PlayQueue().apply { replace((0 until count).map { track("$it") }, current) }

    private val PlayQueue.titles get() = items.map { it.title }
    private val PlayQueue.playing get() = items[currentIndex].title

    @Test fun replaceClampsTheStartIndex() {
        assertEquals(2, PlayQueue().apply { replace((0 until 3).map { track("$it") }, 9) }.currentIndex)
        assertEquals(0, PlayQueue().apply { replace((0 until 3).map { track("$it") }, -4) }.currentIndex)
        assertEquals(0, PlayQueue().apply { replace(emptyList(), 3) }.currentIndex)
    }

    @Test fun emptyQueueIgnoresShuffleAndRemove() {
        val queue = PlayQueue()
        queue.setShuffled(true)
        assertFalse(queue.isShuffled)
        queue.remove(0, 3)
        assertTrue(queue.items.isEmpty())
        assertEquals(0, queue.nextInsertIndex())
    }

    @Test fun replaceTurnsShuffleAndSmartShuffleOff() {
        val queue = queueOf(5)
        queue.setShuffled(true)
        queue.smartShuffle = true
        queue.replace(listOf(track("x")), 0)
        assertFalse(queue.isShuffled)
        assertFalse(queue.smartShuffle)
    }

    @Test fun insertNextAndMoveMarkTheQueueAsNoLongerTheOrderedContext() {
        val queue = queueOf(4)
        queue.restoreContext("spotify:playlist:p", ordered = true, label = "Playlist · P")
        assertTrue(queue.contextIsOrdered)
        queue.insertNext(listOf(track("x")))
        assertFalse(queue.contextIsOrdered)
        assertEquals("spotify:playlist:p", queue.contextUri)
        assertEquals("Playlist · P", queue.contextLabel)

        queue.restoreContext("spotify:playlist:p", ordered = true, label = "")
        queue.move(0, 1, 2)
        assertFalse(queue.contextIsOrdered)
    }

    @Test fun addAndRemoveKeepTheOrderedContext() {
        val queue = queueOf(4)
        queue.restoreContext("spotify:album:a", ordered = true, label = "")
        queue.add(4, listOf(track("x")))
        queue.remove(0, 1)
        assertTrue(queue.contextIsOrdered)
    }

    @Test fun addClampsItsIndex() {
        val queue = queueOf(2)
        queue.add(99, listOf(track("x")))
        queue.add(-5, listOf(track("y")))
        assertEquals(listOf("y", "0", "1", "x"), queue.titles)
    }

    @Test fun removeAndMoveIgnoreEmptyRanges() {
        val queue = queueOf(3, current = 1)
        queue.restoreContext(null, ordered = true, label = "")
        queue.remove(2, 2)
        queue.move(1, 1, 0)
        assertEquals(listOf("0", "1", "2"), queue.titles)
        assertTrue(queue.contextIsOrdered)
    }

    @Test fun removingTheLastTrackWhilePlayingItClampsToTheNewEnd() {
        val queue = queueOf(3, current = 2)
        queue.remove(2, 3)
        assertEquals(1, queue.currentIndex)
        assertEquals("1", queue.playing)
    }

    @Test fun insertNextWhileShuffledGoesRightAfterThePlayingTrack() {
        val queue = queueOf(8, current = 3)
        queue.setShuffled(true)
        queue.insertNext(listOf(track("x"), track("y")))
        assertEquals(listOf("3", "x", "y"), queue.titles.take(3))
        assertTrue(queue.items[1].queued && queue.items[2].queued)
    }

    @Test fun playingPastQueuedTracksMakesTheNextInsertGoRightAfter() {
        val queue = queueOf(5, current = 0)
        queue.insertNext(listOf(track("x")))
        queue.currentIndex = 1 // the engine moved on to "x"
        assertEquals(2, queue.nextInsertIndex())
        queue.currentIndex = 2
        assertEquals(3, queue.nextInsertIndex())
    }

    @Test fun nearestIndexOfPrefersTheClosestCopy() {
        val queue = PlayQueue()
        queue.replace(listOf("a", "b", "a", "c", "d", "a").map { track(it) }, 0)
        assertEquals(0, queue.nearestIndexOf("spotify:track:a", 0))
        assertEquals(2, queue.nearestIndexOf("spotify:track:a", 3))
        assertEquals(5, queue.nearestIndexOf("spotify:track:a", 5))
        // A tie goes to the earlier one.
        assertEquals(0, queue.nearestIndexOf("spotify:track:a", 1))
        assertEquals(-1, queue.nearestIndexOf("spotify:track:zzz", 2))
    }

    @Test fun smartShuffleAddsRecommendationsEveryThirdSongAndSkipsDuplicates() {
        val queue = queueOf(7, current = 0)
        queue.restoreContext("spotify:playlist:p", ordered = true, label = "")
        queue.enableSmartShuffle(listOf(track("r1"), track("r1"), track("3"), track("r2"), track("r3")))
        assertTrue(queue.smartShuffle)
        assertFalse(queue.contextIsOrdered)
        assertEquals(listOf("0", "1", "2", "r1", "3", "4", "5", "r2", "6"), queue.titles)
        assertTrue(queue.items.filter { it.title.startsWith("r") }.all { it.recommended && !it.queued })
        assertEquals("0", queue.playing)
    }

    @Test fun smartShuffleOnAShortQueueAppendsOneRecommendation() {
        val queue = queueOf(2, current = 0)
        queue.enableSmartShuffle(listOf(track("r1"), track("r2")))
        assertEquals(listOf("0", "1", "r1"), queue.titles)
        assertTrue(queue.smartShuffle)
    }

    @Test fun smartShuffleWithNothingNewStaysOff() {
        val queue = queueOf(4, current = 0)
        queue.restoreContext(null, ordered = true, label = "")
        queue.enableSmartShuffle(listOf(track("1"), track("2")))
        // Every candidate was already in the queue: nothing is added and the
        // mode stays off, leaving the context flag alone.
        assertEquals(listOf("0", "1", "2", "3"), queue.titles)
        assertFalse(queue.smartShuffle)
        assertTrue(queue.contextIsOrdered)
    }

    @Test fun disablingSmartShuffleRemovesRecommendationsButKeepsQueuedOnes() {
        val queue = queueOf(7, current = 0)
        queue.enableSmartShuffle(listOf(track("r1"), track("r2")))
        queue.insertNext(listOf(track("q")))
        queue.disableSmartShuffle()
        assertFalse(queue.smartShuffle)
        assertEquals(listOf("0", "q", "1", "2", "3", "4", "5", "6"), queue.titles)
    }

    @Test fun disablingSmartShuffleWhileARecommendationPlaysKeepsItBeforeItsSuccessor() {
        val queue = queueOf(7, current = 0)
        queue.enableSmartShuffle(listOf(track("r1"), track("r2")))
        queue.currentIndex = queue.titles.indexOf("r1")
        queue.disableSmartShuffle()
        assertEquals(listOf("0", "1", "2", "r1", "3", "4", "5", "6"), queue.titles)
        assertEquals("r1", queue.playing)
    }

    @Test fun shuffleThenUnshuffleWithNoEditsRestoresTheOriginal() {
        val queue = queueOf(30, current = 12)
        queue.setShuffled(true)
        assertEquals("12", queue.playing)
        assertEquals(30, queue.titles.toSet().size)
        queue.setShuffled(false)
        assertEquals((0 until 30).map { "$it" }, queue.titles)
        assertEquals(12, queue.currentIndex)
    }

    @Test fun applyShuffleOrderIgnoresAnOrderThatDoesNotFit() {
        val queue = queueOf(4)
        queue.applyShuffleOrder(listOf(0, 1, 2))
        queue.applyShuffleOrder(listOf(0, 1, 1, 2))
        assertFalse(queue.isShuffled)
        assertEquals(listOf("0", "1", "2", "3"), queue.titles)
    }
}
