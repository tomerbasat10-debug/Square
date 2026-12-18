package dev.lelonio.square.ui

import dev.lelonio.square.data.CatalogTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterisation tests for what a tap on a list plays (MainActivity.play(),
 * its rules moved unchanged into PlaySelection). They record today's
 * behaviour; a failure means it changed.
 *
 * Robolectric only because LocalLibrary reads Build.VERSION when it loads.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaySelectionTest {
    private fun t(uri: String, name: String = uri.substringAfterLast(':'), localFile: String? = null) =
        CatalogTrack(uri = uri, name = name, artist = "artist", localFile = localFile)

    private fun spotify(id: String) = t("spotify:track:$id")
    private fun episode(id: String) = t("spotify:episode:$id")
    private fun phoneFile(id: String) = t("local:track:$id", localFile = "/music/$id.mp3")
    private fun spotifyLocal(id: String, file: String? = null) = t("spotify:local:artist:album:$id:180", name = id, localFile = file)

    private fun List<CatalogTrack>.names() = map { it.name }

    @Test fun onlineEverySpotifyTrackPlaysFromTheTappedOne() {
        val tracks = listOf(spotify("a"), spotify("b"), spotify("c"))
        val s = PlaySelection.select(tracks, 1, offline = false, downloaded = emptySet())!!
        assertEquals(listOf("a", "b", "c"), s.playable.names())
        assertEquals(1, s.start)
        assertFalse(s.tappedLocal)
    }

    @Test fun offlineKeepsOnlyDownloadsAndFiles() {
        val tracks = listOf(spotify("a"), spotify("b"), spotifyLocal("m", "/x.mp3"), spotify("c"))
        val s = PlaySelection.select(tracks, 3, offline = true, downloaded = setOf("spotify:track:c"))!!
        assertEquals(listOf("m", "c"), s.playable.names())
        assertEquals(1, s.start)
    }

    @Test fun offlineWithNothingPlayableReturnsNull() {
        val tracks = listOf(spotify("a"), spotify("b"))
        assertNull(PlaySelection.select(tracks, 0, offline = true, downloaded = emptySet()))
    }

    @Test fun tappingASpotifyTrackLeavesThePhonesOwnFilesOut() {
        val tracks = listOf(phoneFile("p1"), spotify("a"), phoneFile("p2"), spotify("b"))
        val s = PlaySelection.select(tracks, 3, offline = false, downloaded = emptySet())!!
        assertEquals(listOf("a", "b"), s.playable.names())
        assertEquals(1, s.start)
    }

    @Test fun tappingAPhoneFilePlaysOnlyPhoneFiles() {
        val tracks = listOf(phoneFile("p1"), spotify("a"), phoneFile("p2"))
        val s = PlaySelection.select(tracks, 2, offline = false, downloaded = emptySet())!!
        assertEquals(listOf("p1", "p2"), s.playable.names())
        assertEquals(1, s.start)
        assertTrue(s.tappedLocal)
    }

    @Test fun spotifyLocalEntriesWithoutAFileHereAreLeftOut() {
        val tracks = listOf(spotify("a"), spotifyLocal("gone"), spotifyLocal("here", "/h.mp3"))
        val s = PlaySelection.select(tracks, 0, offline = false, downloaded = emptySet())!!
        assertEquals(listOf("a", "here"), s.playable.names())
    }

    @Test fun aTappedTrackThatWasFilteredOutFallsBackToTheTop() {
        val tracks = listOf(spotify("a"), spotifyLocal("gone"), spotify("b"))
        val s = PlaySelection.select(tracks, 1, offline = false, downloaded = emptySet())!!
        assertEquals(listOf("a", "b"), s.playable.names())
        assertEquals(0, s.start)
    }

    @Test fun anIndexOutOfRangeStartsAtTheTop() {
        val tracks = listOf(spotify("a"), spotify("b"))
        val s = PlaySelection.select(tracks, 7, offline = false, downloaded = emptySet())!!
        assertEquals(0, s.start)
        assertFalse(s.tappedLocal)
    }

    @Test fun duplicatesStartAtTheFirstCopy() {
        val tracks = listOf(spotify("a"), spotify("b"), spotify("a"))
        val s = PlaySelection.select(tracks, 2, offline = false, downloaded = emptySet())!!
        assertEquals(0, s.start)
    }

    @Test fun emptyListPlaysNothing() {
        assertNull(PlaySelection.select(emptyList(), 0, offline = false, downloaded = emptySet()))
    }

    @Test fun streamableIsSpotifyTracksAndEpisodesOnly() {
        assertTrue(PlaySelection.streamable(listOf(spotify("a"), episode("e"))))
        assertFalse(PlaySelection.streamable(listOf(spotify("a"), spotifyLocal("m", "/m.mp3"))))
        assertFalse(PlaySelection.streamable(listOf(phoneFile("p"))))
        assertTrue(PlaySelection.streamable(emptyList()))
    }

    @Test fun remoteWindowTakesSongsAroundTheStart() {
        val tracks = (0 until 10).map { spotify("$it") }
        val (window, start) = PlaySelection.remoteWindow(tracks, start = 5, before = 2, after = 3)
        assertEquals((3 until 8).map { "spotify:track:$it" }, window)
        assertEquals(2, start)
    }

    @Test fun remoteWindowIsClampedToTheList() {
        val tracks = (0 until 4).map { spotify("$it") }
        val (window, start) = PlaySelection.remoteWindow(tracks, start = 1, before = 50, after = 300)
        assertEquals(4, window.size)
        assertEquals(1, start)
    }
}
