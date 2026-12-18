package dev.lelonio.square.screenshots

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lelonio.square.data.HomeShelf
import dev.lelonio.square.data.SearchResults
import dev.lelonio.square.ui.MainViewModel
import dev.lelonio.square.ui.browse.NewScreen
import dev.lelonio.square.ui.browse.RadioScreen
import dev.lelonio.square.ui.search.SearchScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The tabs other than Home, each with made-up content. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabScreenshotTest(private val look: Look) {
    @get:Rule val compose = createComposeRule()

    private val ready = MainViewModel.UiState.Ready(displayName = "Tomer", playlists = Fixtures.playlists)

    @Test fun search() = compose.snap("search", look) { backdrop ->
        SearchScreen(
            state = MainViewModel.SearchState(
                query = "nova",
                results = SearchResults(
                    tracks = Fixtures.tracks.take(5),
                    artists = Fixtures.items("Artist").take(3),
                    albums = Fixtures.items("Album").take(4),
                    playlists = Fixtures.items("Playlist").take(4),
                ),
            ),
            webApi = MainViewModel.WebApiState(),
            contentPadding = PaddingValues(),
            nowPlayingUri = Fixtures.tracks[1].uri,
            onClientIdChange = {}, onConnectWebApi = {},
            onPlayTrack = { _, _ -> },
            history = emptyList(),
            onClearHistory = {}, onRemoveHistory = {},
            onEnqueue = {}, onTrackMenu = {}, onOpenContext = {}, onQuery = {},
            backdrop = backdrop,
        )
    }

    @Test fun newReleases() = compose.snap("new", look) { _ ->
        NewScreen(
            page = MainViewModel.NewPage(
                hero = Fixtures.items("Album").take(3),
                thisWeek = Fixtures.items("Single").take(4),
                recent = Fixtures.items("Album").drop(2),
                songs = Fixtures.tracks.take(4),
            ),
            followed = MainViewModel.FollowedReleaseState(),
            onRefreshFollowed = {},
            shelves = emptyList(),
            shelvesLoading = false,
            contentPadding = PaddingValues(),
            onOpen = {},
            onPlaySong = { _, _ -> },
            onSongMenu = {},
        )
    }

    @Test fun radio() = compose.snap("radio", look) { _ ->
        RadioScreen(
            seeds = Fixtures.tracks.take(6),
            shelves = listOf(HomeShelf(title = "Mixes for you", items = Fixtures.playlists.drop(1))),
            shelvesLoading = false,
            loading = false,
            contentPadding = PaddingValues(),
            onOpen = {},
            onOpenMix = {},
        )
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks() = allLooks()
    }
}
