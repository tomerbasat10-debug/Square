package dev.lelonio.square.data.repository

import dev.lelonio.square.backend.BackendId
import dev.lelonio.square.core.LoadState
import dev.lelonio.square.data.CatalogPlaylist
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.io.File

/**
 * The listener's library, for either service, with the copy last read kept on
 * disk so a start opens on it.
 *
 * Spotify's copy was kept like this already; YouTube Music's was not, so its
 * library (and the home page waiting behind it) was a spinner on every start
 * until the service answered, and for twenty seconds when it never did.
 *
 * @param dir where the copies are written; the app's files directory.
 */
class LibraryRepository(
    dir: File,
    io: CoroutineDispatcher = Dispatchers.IO,
) {

    /** The library as it is drawn: whose it is, and their playlists. */
    @Serializable
    data class Library(
        val displayName: String,
        val playlists: List<CatalogPlaylist>,
        val avatarUrl: String? = null,
    )

    /**
     * Spotify's keeps the name it has always had, so an update opens on the
     * copy the previous version wrote.
     */
    private val copies = BackendId.entries.associateWith { backend ->
        KeptCopy(
            File(
                dir,
                when (backend) {
                    BackendId.SPOTIFY -> "library-snapshot.json"
                    BackendId.YOUTUBE_MUSIC -> "library-snapshot-youtube.json"
                },
            ),
            Library.serializer(),
            io,
        )
    }

    /** The copy last kept for [backend], or null when there is none or it cannot be read. */
    suspend fun cached(backend: BackendId): Library? = copies.getValue(backend).read()

    /** Keeps [library] as the copy the next start opens on. */
    suspend fun keep(backend: BackendId, library: Library) = copies.getValue(backend).write(library)

    /** Throws away [backend]'s copy: somebody else's library must not be what the next account opens on. */
    fun forget(backend: BackendId) = copies.getValue(backend).delete()

    /** Loads [backend]'s library the one way every load goes; see [KeptCopy.load]. */
    fun load(
        backend: BackendId,
        timeoutMs: Long,
        fetch: suspend () -> Library,
    ): Flow<LoadState<Library>> = copies.getValue(backend).load(timeoutMs, fetch)
}
