package dev.lelonio.square.screenshots

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lelonio.square.data.CatalogPlaylist
import dev.lelonio.square.ui.MainViewModel
import dev.lelonio.square.ui.home.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenshotTest(private val look: Look) {
    @get:Rule val compose = createComposeRule()

    @Test fun ready() = compose.snap("home_ready", look) { backdrop ->
        HomeScreen(
            state = MainViewModel.UiState.Ready(displayName = "Tomer", playlists = Fixtures.playlists),
            contentPadding = PaddingValues(),
            onLogIn = {}, onRetry = {}, onLogOut = {},
            onOpenPlaylist = {},
            playlistOrder = emptyList(),
            recent = Fixtures.tracks.take(4),
            onPlayRecent = { _, _ -> },
            onPlayFeed = { _, _, _ -> },
            feed = MainViewModel.FeedState(topTracks = Fixtures.tracks),
            onOpenItem = {},
            onOpenSettings = {},
            backdrop = backdrop,
        )
    }

    @Test fun loggedOut() = compose.snap("home_logged_out", look) { backdrop ->
        HomeScreen(
            state = MainViewModel.UiState.LoggedOut,
            contentPadding = PaddingValues(),
            onLogIn = {}, onRetry = {}, onLogOut = {},
            onOpenPlaylist = {},
            playlistOrder = emptyList(),
            recent = emptyList(),
            onPlayRecent = { _, _ -> },
            onPlayFeed = { _, _, _ -> },
            feed = MainViewModel.FeedState(),
            onOpenItem = {},
            onOpenSettings = {},
            backdrop = backdrop,
        )
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks() = allLooks()
    }
}
