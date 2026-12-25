package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.lelonio.square.data.CatalogArtist
import dev.lelonio.square.data.LyricLine
import dev.lelonio.square.data.Lyrics
import dev.lelonio.square.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import dev.lelonio.square.ui.player.ArtistNames
import dev.lelonio.square.ui.player.ClassicLyricsView
import dev.lelonio.square.ui.player.KaraokeDial
import dev.lelonio.square.ui.player.LyricsView
import dev.lelonio.square.ui.player.QueueActions
import dev.lelonio.square.ui.player.QueueEntry
import dev.lelonio.square.ui.player.QueueList
import dev.lelonio.square.ui.player.TranslationToggle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the player does by touch alone, done with the remote. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, qualifiers = "w960dp-h540dp-land")
class TvPlayerTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    private fun press(keys: List<Key>) = keys.forEach { key ->
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.mainClock.advanceTimeBy(400)
    }

    /** As Android sends it to an app that opted in to the new back: never as a key. */
    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(400)
        assertEquals("back left the player", false, compose.activity.isFinishing)
    }

    private val song = Lyrics(
        lines = (0 until 12).map { LyricLine(startTimeMs = it * 5_000L, text = "line $it", words = emptyList()) },
        synced = true,
    )

    private fun words(classic: Boolean, sought: (Long) -> Unit) {
        val at = mutableLongStateOf(10_500L)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.size(500.dp, 460.dp)) {
                if (classic) {
                    ClassicLyricsView(song, at, isPlaying = false, onSeek = sought)
                } else {
                    LyricsView(song, at, isPlaying = false, onSeek = sought)
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.runOnIdle { TvFocus.words.requestFocus() }
        compose.mainClock.advanceTimeBy(300)
    }

    @Test fun `a line is chosen up and down, and the song goes to it`() {
        var sought: Long? = null
        words(classic = false) { sought = it }
        press(listOf(Key.DirectionCenter, Key.DirectionDown, Key.DirectionDown))
        assertNull(sought)
        press(listOf(Key.DirectionCenter))
        assertEquals(20_000L, sought)
    }

    @Test fun `the classic words are chosen the same way`() {
        var sought: Long? = null
        words(classic = true) { sought = it }
        press(listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionCenter))
        assertEquals(5_000L, sought)
    }

    @Test fun `back leaves the lines without moving the song`() {
        var sought: Long? = null
        words(classic = false) { sought = it }
        press(listOf(Key.DirectionCenter, Key.DirectionDown))
        back()
        // Taken hold of again, it starts from the line being sung.
        press(listOf(Key.DirectionCenter, Key.DirectionCenter))
        assertEquals(10_000L, sought)
    }

    @Test fun `the karaoke is turned up and down`() {
        var amount by mutableStateOf(0f)
        compose.setContent {
            KaraokeDial(amount, { amount = it }, rememberLayerBackdrop(), Modifier.testTag("dial"), description = "dial")
        }
        compose.onNodeWithTag("dial").requestFocus()
        press(listOf(Key.DirectionUp))
        assertEquals("moved before it was taken hold of", 0f, amount, 0f)
        compose.onNodeWithTag("dial").requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionUp, Key.DirectionUp, Key.DirectionDown))
        assertEquals(0.2f, amount, 0.001f)
        press(listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionDown))
        assertEquals(0f, amount, 0f)
    }

    @Test fun `the words are moved against the sound a twentieth of a second at a time`() {
        var ms by mutableStateOf(0)
        compose.setContent {
            Box(Modifier.size(500.dp, 460.dp)) {
                TvSyncDial(ms, { ms = it }, rememberLayerBackdrop(), Modifier.testTag("sync"))
            }
        }
        compose.onNodeWithTag("sync").requestFocus()
        press(listOf(Key.DirectionUp))
        assertEquals("moved before it was taken hold of", 0, ms)
        compose.onNodeWithTag("sync").requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionUp, Key.DirectionUp))
        assertEquals(150, ms)
        // Earlier than the sound as well: a television can be behind it.
        press(List(5) { Key.DirectionDown })
        assertEquals(-100, ms)
        back()
        press(listOf(Key.DirectionUp))
        assertEquals("moved after it was let go of", -100, ms)
    }

    @Test fun `the words are never moved past a second`() {
        var ms by mutableStateOf(980)
        compose.setContent { TvSyncDial(ms, { ms = it }, rememberLayerBackdrop(), Modifier.testTag("sync")) }
        compose.onNodeWithTag("sync").requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionUp))
        assertEquals(1_000, ms)
    }

    /** The words go as a song ends, and whatever of theirs the remote was on with them. */
    private fun songEnds(on: String) {
        var words by mutableStateOf(true)
        compose.setContent {
            TvRoot {
                Box(Modifier.size(960.dp, 540.dp)) {
                    Box(Modifier.size(80.dp).testTag("page").tvFocus().focusable())
                    Row(Modifier.fillMaxSize().tvTrap(first = TvFocus.play)) {
                        Box(Modifier.size(80.dp).testTag("play").focusRequester(TvFocus.play).tvFocus().focusable())
                        Column(Modifier.tvToWords()) {
                            if (words) {
                                Box(Modifier.size(80.dp).testTag("words").focusRequester(TvFocus.words).tvFocus().focusable())
                                Box(Modifier.size(80.dp).testTag("button").tvFocus().focusable())
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("play").assertIsFocused()
        compose.onNodeWithTag(on).requestFocus()
        compose.onNodeWithTag(on).assertIsFocused()
        words = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2_000)
        words = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2_000)
        val has = listOf("play", "words", "button").filter {
            compose.onNodeWithTag(it).fetchSemanticsNode().config
                .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Focused) { false }
        }
        assertEquals("nothing in the player has the remote", 1, has.size)
    }

    @Test fun `a song ending under the words leaves the remote in the player`() = songEnds("words")

    @Test fun `a song ending under their buttons leaves the remote in the player`() = songEnds("button")

    @Test fun `back lets go of the karaoke, as it was left`() {
        var amount by mutableStateOf(0f)
        compose.setContent {
            KaraokeDial(amount, { amount = it }, rememberLayerBackdrop(), Modifier.testTag("dial"), description = "dial")
        }
        compose.onNodeWithTag("dial").requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionUp))
        back()
        press(listOf(Key.DirectionUp))
        assertEquals(0.1f, amount, 0.001f)
    }

    @Test fun `the translation is turned on`() {
        var on by mutableStateOf(false)
        compose.setContent {
            TranslationToggle(on, onChange = { on = it }, backdrop = rememberLayerBackdrop(), modifier = Modifier.testTag("toggle"))
        }
        compose.onNodeWithTag("toggle").requestFocus()
        press(listOf(Key.DirectionCenter))
        assertEquals(true, on)
    }

    private val queue = listOf("now", "a", "b", "c").mapIndexed { at, name ->
        QueueEntry(index = at, uri = name, title = name, artist = "", isCurrent = at == 0)
    }

    private fun queue(moved: (Int, Int) -> Unit) {
        compose.setContent {
            Box(Modifier.size(500.dp, 460.dp)) {
                QueueList(queue, QueueActions(onPlay = {}, onRemove = {}, onMove = moved, onPlayNext = {}))
            }
        }
        compose.onAllNodesWithContentDescription("Move", useUnmergedTree = true)[0].requestFocus()
    }

    @Test fun `a track is carried down the queue and put there`() {
        val moves = mutableListOf<Pair<Int, Int>>()
        queue { from, to -> moves += from to to }
        press(listOf(Key.DirectionCenter, Key.DirectionDown, Key.DirectionDown))
        assertEquals("told before it was put down", emptyList<Pair<Int, Int>>(), moves)
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf(1 to 3), moves)
    }

    @Test fun `back puts a carried track where it was`() {
        val moves = mutableListOf<Pair<Int, Int>>()
        queue { from, to -> moves += from to to }
        press(listOf(Key.DirectionCenter, Key.DirectionDown))
        back()
        assertEquals(emptyList<Pair<Int, Int>>(), moves)
        press(listOf(Key.DirectionCenter, Key.DirectionCenter))
        assertEquals(emptyList<Pair<Int, Int>>(), moves)
    }

    @Test fun `every artist of a song has a place of their own`() {
        val opened = mutableListOf<String>()
        compose.setContent {
            Column {
                ArtistNames(
                    listOf(CatalogArtist("One", "spotify:artist:1"), CatalogArtist("Two", "spotify:artist:2"), CatalogArtist("Three", null)),
                ) { uri, _ -> opened += uri }
            }
        }
        compose.onNodeWithText("One").requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionRight))
        compose.onNodeWithText("Two").assertIsFocused()
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("spotify:artist:1", "spotify:artist:2"), opened)
    }
}
