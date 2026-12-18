package dev.lelonio.square.ui

import dev.lelonio.square.data.CatalogTrack
import dev.lelonio.square.data.LocalLibrary

/**
 * What a tap on a list actually plays: the rules MainActivity.play() applies
 * before anything reaches the player.
 *
 * Moved out of the activity unchanged so they can be pinned down by tests (see
 * PlaySelectionTest) before playback is rewired.
 */
internal object PlaySelection {

    /**
     * The queue a tap produces.
     *
     * [start] is where the tapped song ended up after the filtering, and
     * [tappedLocal] whether it was one of the phone's own files, which decides
     * which player plays the whole queue.
     */
    data class Selection(
        val playable: List<CatalogTrack>,
        val start: Int,
        val tappedLocal: Boolean,
    )

    /**
     * The tracks of [tracks] that can be played, starting from the one at
     * [index]; null when nothing can.
     *
     * Offline, the queue is only what can actually be played: files on the
     * phone, matched local files and downloads (the URIs in [downloaded]). Left
     * whole it would advance into a track that cannot be fetched.
     *
     * One player plays a queue: Spotify's engine or the phone's own files, not
     * both. A Spotify playlist's local entries are Spotify's to play, and an
     * entry with no file on this phone is left out, as the engine could only
     * skip it.
     *
     * The tapped song keeps its place wherever the filtering left it, falling
     * back to the top rather than to whatever now sits at the old index.
     */
    fun select(
        tracks: List<CatalogTrack>,
        index: Int,
        offline: Boolean,
        downloaded: Set<String>,
    ): Selection? {
        val reachable = if (!offline) {
            tracks
        } else {
            tracks.filter { it.uri.startsWith("local:") || it.localFile != null || it.uri in downloaded }
        }
        val tappedLocal = tracks.getOrNull(index)?.uri?.let(LocalLibrary::isLocal) == true
        val playable = reachable.filter {
            LocalLibrary.isLocal(it.uri) == tappedLocal &&
                (!LocalLibrary.isSpotifyLocal(it.uri) || it.localFile != null)
        }
        if (playable.isEmpty()) return null
        val wanted = tracks.getOrNull(index)?.uri
        val start = playable.indexOfFirst { it.uri == wanted }.coerceAtLeast(0)
        return Selection(playable, start, tappedLocal)
    }

    /** The tracks another Spotify Connect device can stream: all but the phone's own files. */
    fun streamed(playable: List<CatalogTrack>): List<CatalogTrack> =
        playable.filter { it.uri.startsWith("spotify:track:") || it.uri.startsWith("spotify:episode:") }

    /**
     * The part of the queue sent to another device: up to [before] songs
     * before [start] and [after] from it on, with the start's place in that
     * window.
     */
    fun remoteWindow(
        playable: List<CatalogTrack>,
        start: Int,
        before: Int,
        after: Int,
    ): Pair<List<String>, Int> {
        val from = (start - before).coerceAtLeast(0)
        val window = playable.subList(from, minOf(playable.size, start + after)).map { it.uri }
        return window to start - from
    }
}
