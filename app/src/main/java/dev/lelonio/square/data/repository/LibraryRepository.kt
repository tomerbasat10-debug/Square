package dev.lelonio.square.data.repository

import dev.lelonio.square.backend.BackendId
import dev.lelonio.square.core.AppError
import dev.lelonio.square.core.LoadState
import dev.lelonio.square.data.CatalogPlaylist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
    private val dir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    /** The library as it is drawn: whose it is, and their playlists. */
    @Serializable
    data class Library(
        val displayName: String,
        val playlists: List<CatalogPlaylist>,
        val avatarUrl: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Spotify's keeps the name it has always had, so an update opens on the
     * copy the previous version wrote.
     */
    private fun fileOf(backend: BackendId) = File(
        dir,
        when (backend) {
            BackendId.SPOTIFY -> "library-snapshot.json"
            BackendId.YOUTUBE_MUSIC -> "library-snapshot-youtube.json"
        },
    )

    /** The copy last kept for [backend], or null when there is none or it cannot be read. */
    suspend fun cached(backend: BackendId): Library? = withContext(io) {
        runCatching { json.decodeFromString<Library>(fileOf(backend).readText()) }.getOrNull()
    }

    /** Keeps [library] as the copy the next start opens on. Quietly: a failure only costs that. */
    suspend fun keep(backend: BackendId, library: Library) {
        withContext(io) {
            runCatching {
                val file = fileOf(backend)
                // Written beside and moved over, so a process killed mid-write
                // leaves the old copy rather than half of a new one.
                val partial = File(file.parentFile, file.name + ".part")
                partial.writeText(json.encodeToString(Library.serializer(), library))
                if (!partial.renameTo(file)) {
                    file.delete()
                    partial.renameTo(file)
                }
            }
        }
    }

    /**
     * Throws away the copy for [backend]: somebody else's library must not be
     * what the next account opens on.
     *
     * Not suspending, so a sign-out has done it before it returns.
     */
    fun forget(backend: BackendId) {
        fileOf(backend).delete()
    }

    /**
     * Loads [backend]'s library the one way every load goes.
     *
     * The kept copy first, at once, marked as refreshing; then [fetch], bounded
     * by [timeoutMs]. A fresh answer replaces the copy on screen and on disk. A
     * failure leaves the kept copy where it is, with the reason beside it, and
     * is only [LoadState.Failed] when there was nothing kept to show.
     */
    fun load(
        backend: BackendId,
        timeoutMs: Long,
        fetch: suspend () -> Library,
    ): Flow<LoadState<Library>> = flow {
        val kept = cached(backend)
        emit(if (kept != null) LoadState.Content(kept, refreshing = true) else LoadState.Loading)
        val fresh = try {
            withTimeout(timeoutMs) { fetch() }
        } catch (e: TimeoutCancellationException) {
            emit(fallback(kept, AppError.TIMED_OUT))
            return@flow
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(fallback(kept, AppError.from(e)))
            return@flow
        }
        keep(backend, fresh)
        emit(LoadState.Content(fresh))
    }

    private fun fallback(kept: Library?, error: AppError): LoadState<Library> =
        if (kept != null) LoadState.Content(kept, error = error) else LoadState.Failed(error)
}
