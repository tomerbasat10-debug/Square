package dev.lelonio.square.screenshots

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lelonio.square.SquareApplication
import dev.lelonio.square.ui.MainViewModel
import dev.lelonio.square.ui.library.LibraryScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screens that read SquareApplication's stores directly, so they run with the
 * real application (its native calls are no-ops here; see robolectric.properties).
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = SquareApplication::class)
class AppScreenshotTest(private val look: Look) {
    @get:Rule val compose = createComposeRule()

    private val ready = MainViewModel.UiState.Ready(displayName = "Tomer", playlists = Fixtures.playlists)

    @Test fun library() = compose.snap("library", look) { backdrop ->
        LibraryScreen(
            state = ready,
            contentPadding = PaddingValues(),
            onLogIn = {}, onRetry = {}, onLogOut = {},
            onOpenPlaylist = {},
            playlistOrder = emptyList(),
            backdrop = backdrop,
        )
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks() = allLooks()
    }
}
