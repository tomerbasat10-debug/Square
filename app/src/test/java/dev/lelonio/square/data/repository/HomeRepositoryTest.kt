package dev.lelonio.square.data.repository

import dev.lelonio.square.backend.HomeChip
import dev.lelonio.square.backend.HomeFeed
import dev.lelonio.square.backend.HomeRow
import dev.lelonio.square.core.AppError
import dev.lelonio.square.core.LoadState
import dev.lelonio.square.data.CatalogPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.SocketTimeoutException

class HomeRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository() = HomeRepository(folder.root, Dispatchers.Unconfined)

    private val feed = HomeFeed(
        rows = listOf(
            HomeRow(
                title = "Party music",
                items = listOf(CatalogPlaylist(uri = "yt:playlist:80s", name = "'80s Pop")),
                strapline = "IT'S THAT TIME OF THE WEEK",
            ),
        ),
        cursor = "next-page",
        chips = listOf(HomeChip("Relax", "relax-params")),
    )

    private val page = HomeRepository.Page(feed.rows, feed.chips, feed.cursor)

    @Test
    fun `the first page is kept, chips and all, and opened on next time`() = runBlocking {
        val first = repository().load(timeoutMs = 1_000) { feed }.toList()
        assertEquals(listOf(LoadState.Loading, LoadState.Content(page)), first)

        val next = repository().load(timeoutMs = 1_000) { feed }.toList()
        assertEquals(LoadState.Content(page, refreshing = true), next.first())
    }

    @Test
    fun `a failed refresh leaves the kept shelves`() = runBlocking {
        repository().load(timeoutMs = 1_000) { feed }.toList()

        val last = repository().load(timeoutMs = 1_000) { throw SocketTimeoutException() }.toList().last()

        assertEquals(LoadState.Content(page, error = AppError.TIMED_OUT), last)
    }

    @Test
    fun `forgetting drops the kept page`() = runBlocking {
        val repo = repository()
        repo.load(timeoutMs = 1_000) { feed }.toList()

        repo.forget()

        assertNull(repo.cached())
    }
}
