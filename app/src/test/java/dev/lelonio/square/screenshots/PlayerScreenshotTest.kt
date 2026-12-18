package dev.lelonio.square.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lelonio.square.SquareApplication
import dev.lelonio.square.ui.MainViewModel
import dev.lelonio.square.ui.library.PlaylistScreen
import dev.lelonio.square.ui.player.MiniPlayer
import dev.lelonio.square.ui.player.PlaybackState
import dev.lelonio.square.ui.player.PlayerScreen
import dev.lelonio.square.ui.player.QueueActions
import dev.lelonio.square.ui.player.QueueEntry
import dev.lelonio.square.ui.player.QueueList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A playlist, an album and an artist page, the mini player, the open player and the queue. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = SquareApplication::class)
class PlayerScreenshotTest(private val look: Look) {
    @get:Rule val compose = createComposeRule()

    private val playing = PlaybackState(
        hasItem = true,
        mediaId = Fixtures.tracks[1].uri,
        title = Fixtures.tracks[1].name,
        artist = Fixtures.tracks[1].artist,
        album = "Blue Hours",
        isPlaying = true,
        durationMs = Fixtures.tracks[1].durationMs,
        hasNext = true,
        hasPrevious = true,
    )

    private val queue = Fixtures.tracks.mapIndexed { i, t ->
        QueueEntry(
            index = i,
            uri = t.uri,
            title = t.name,
            artist = t.artist,
            isCurrent = i == 1,
            played = i < 1,
            queued = i == 2,
            contextLabel = "Morning Run",
        )
    }

    private val queueActions = QueueActions(onPlay = {}, onRemove = {}, onMove = { _, _ -> }, onPlayNext = {})

    private fun page(kind: MainViewModel.DetailKind, name: String) = MainViewModel.PlaylistState(
        uri = "spotify:${kind.name.lowercase()}:p",
        name = name,
        tracks = Fixtures.tracks,
        kind = kind,
        description = "Made-up songs for the screenshot tests.",
        mine = kind == MainViewModel.DetailKind.PLAYLIST,
        albums = Fixtures.items("Album").take(4),
    )

    private fun detail(name: String, kind: MainViewModel.DetailKind) = compose.snap(name, look) { _ ->
        PlaylistScreen(
            state = page(kind, name.substringAfter('_').replaceFirstChar { it.uppercase() }),
            contentPadding = PaddingValues(),
            nowPlayingUri = Fixtures.tracks[1].uri,
            onBack = {},
            onPlay = { _, _, _ -> },
            onEnqueue = {},
            onShuffle = {},
            onPlayInOrder = { _, _ -> },
            onAddToPlaylist = {},
            onTrackMenu = {},
        )
    }

    @Test fun playlist() = detail("detail_playlist", MainViewModel.DetailKind.PLAYLIST)

    @Test fun album() = detail("detail_album", MainViewModel.DetailKind.ALBUM)

    @Test fun artist() = detail("detail_artist", MainViewModel.DetailKind.ARTIST)

    @Test fun miniPlayer() = compose.snap("mini_player", look) { backdrop ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            MiniPlayer(
                state = playing,
                progress = { 0.35f },
                backdrop = backdrop,
                onExpand = {}, onTogglePlay = {}, onNext = {},
            )
        }
    }

    @Test fun queue() = compose.snap("queue", look) { _ ->
        QueueList(queue = queue, actions = queueActions)
    }

    @Test fun player() = compose.snap("player", look) { backdrop ->
        PlayerScreen(
            state = playing,
            positionMs = mutableLongStateOf(64_000L),
            onCollapse = {}, onTogglePlay = {}, onNext = {}, onPrevious = {},
            onSeek = {}, onToggleShuffle = {}, onCycleRepeat = {},
            queue = queue,
            lyrics = null,
            lyricsLoading = false,
            credits = null,
            creditsLoading = false,
            onWantCredits = {},
            onPlayQueueItem = {},
            queueActions = queueActions,
            reverb = 0f,
            onSpeed = {}, onPitch = {}, onReverb = {},
            presets = emptyList(),
            onApplyPreset = {}, onSavePreset = {}, onDeletePreset = {},
            backdrop = backdrop,
            canvas = null,
            devices = MainViewModel.DevicesState(),
            onOpenDevices = {}, onCloseDevices = {}, onRefreshDevices = {},
            onSelectDevice = {}, onControlDevice = { _, _ -> },
            onAddToPlaylist = {},
            addToPlaylist = MainViewModel.AddToPlaylistState(),
            onPickPlaylist = {},
        )
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun looks() = allLooks()
    }
}
