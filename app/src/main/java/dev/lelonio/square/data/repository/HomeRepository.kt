package dev.lelonio.square.data.repository

import dev.lelonio.square.backend.HomeChip
import dev.lelonio.square.backend.HomeFeed
import dev.lelonio.square.backend.HomeRow
import dev.lelonio.square.core.LoadState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.io.File

/**
 * YouTube Music's home page, with its first page kept on disk so a start opens
 * on the shelves it had last time rather than on a spinner.
 *
 * Only the first page of the unfiltered home is kept: the pages after it are
 * fetched as the list runs out, and a chip's page is chosen, not opened on.
 * Spotify's home is assembled from many sources in MainViewModel and moves
 * here in a later step.
 */
class HomeRepository(
    dir: File,
    io: CoroutineDispatcher = Dispatchers.IO,
) {

    /** The first page as it is drawn. */
    @Serializable
    data class Page(
        val rows: List<HomeRow>,
        val chips: List<HomeChip> = emptyList(),
        /**
         * Kept for the shape of the page, never used to ask for more: a
         * continuation goes stale, so more is only asked for once the fresh
         * first page has replaced this one.
         */
        val cursor: String? = null,
    )

    private val youtube = KeptCopy(File(dir, "home-youtube.json"), Page.serializer(), io)

    suspend fun cached(): Page? = youtube.read()

    /** Throws the kept page away: it is the signed-in account's own. */
    fun forget() = youtube.delete()

    /** The first page, the kept copy at once and then the fresh one; see [KeptCopy.load]. */
    fun load(timeoutMs: Long, fetch: suspend () -> HomeFeed): Flow<LoadState<Page>> =
        youtube.load(timeoutMs) {
            val feed = fetch()
            Page(rows = feed.rows, chips = feed.chips, cursor = feed.cursor)
        }
}
