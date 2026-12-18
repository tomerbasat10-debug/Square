package dev.lelonio.square.data.repository

import dev.lelonio.square.backend.BackendId
import dev.lelonio.square.core.AppError
import dev.lelonio.square.core.LoadState
import dev.lelonio.square.data.CatalogPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.UnknownHostException

class LibraryRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository() = LibraryRepository(folder.root, Dispatchers.Unconfined)

    private val mine = LibraryRepository.Library(
        displayName = "Tomer",
        playlists = listOf(CatalogPlaylist(uri = "yt:playlist:1", name = "Road")),
    )

    @Test
    fun `nothing kept and a fresh answer is loading then content, and is kept`() = runBlocking {
        val repo = repository()
        val states = repo.load(BackendId.YOUTUBE_MUSIC, timeoutMs = 1_000) { mine }.toList()

        assertEquals(listOf(LoadState.Loading, LoadState.Content(mine)), states)
        assertEquals(mine, repo.cached(BackendId.YOUTUBE_MUSIC))
    }

    @Test
    fun `a kept copy is shown at once and replaced by the fresh one`() = runBlocking {
        val repo = repository()
        repo.keep(BackendId.YOUTUBE_MUSIC, mine)
        val fresh = mine.copy(playlists = mine.playlists + CatalogPlaylist(uri = "yt:playlist:2", name = "Night"))

        val states = repo.load(BackendId.YOUTUBE_MUSIC, timeoutMs = 1_000) { fresh }.toList()

        assertEquals(listOf(LoadState.Content(mine, refreshing = true), LoadState.Content(fresh)), states)
        assertEquals(fresh, repo.cached(BackendId.YOUTUBE_MUSIC))
    }

    @Test
    fun `a failed refresh keeps the kept copy on screen with the reason`() = runBlocking {
        val repo = repository()
        repo.keep(BackendId.YOUTUBE_MUSIC, mine)

        val last = repo.load(BackendId.YOUTUBE_MUSIC, timeoutMs = 1_000) {
            throw UnknownHostException("music.youtube.com")
        }.toList().last()

        assertEquals(LoadState.Content(mine, error = AppError.OFFLINE), last)
        assertEquals(mine, repo.cached(BackendId.YOUTUBE_MUSIC))
    }

    @Test
    fun `a failure with nothing kept is failed`() = runBlocking {
        val last = repository().load(BackendId.YOUTUBE_MUSIC, timeoutMs = 1_000) {
            throw IllegalStateException("bad page")
        }.toList().last()

        assertEquals(LoadState.Failed(AppError.UNKNOWN), last)
    }

    @Test
    fun `a load that never answers times out`() = runBlocking {
        val last = repository().load(BackendId.YOUTUBE_MUSIC, timeoutMs = 50) {
            delay(10_000)
            mine
        }.toList().last()

        assertEquals(LoadState.Failed(AppError.TIMED_OUT), last)
    }

    @Test
    fun `each service keeps its own copy, and forgetting one leaves the other`() = runBlocking {
        val repo = repository()
        val spotify = mine.copy(displayName = "spotify")
        repo.keep(BackendId.SPOTIFY, spotify)
        repo.keep(BackendId.YOUTUBE_MUSIC, mine)

        repo.forget(BackendId.YOUTUBE_MUSIC)

        assertNull(repo.cached(BackendId.YOUTUBE_MUSIC))
        assertEquals(spotify, repo.cached(BackendId.SPOTIFY))
    }

    @Test
    fun `spotify's copy is read from the file earlier versions wrote`() = runBlocking {
        folder.newFile("library-snapshot.json").writeText(
            """{"displayName":"old","playlists":[{"uri":"spotify:playlist:x","name":"Kept"}],"extra":1}""",
        )

        val kept = repository().cached(BackendId.SPOTIFY)

        assertEquals("old", kept?.displayName)
        assertEquals("Kept", kept?.playlists?.single()?.name)
    }
}
