package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import dev.lelonio.square.data.SpotifyWrapped
import dev.lelonio.square.ui.home.WrappedStories

/** The year's stories, turned and held with the remote. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, qualifiers = "w960dp-h540dp-land")
class TvWrappedTest {

    @get:Rule val compose = createComposeRule()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    private var closed = false
    private var played: String? = null

    private fun story(n: Int, lines: Int = 1, song: Boolean = false) = SpotifyWrapped.Story(
        id = "s$n",
        title = "story $n",
        accent = null,
        blocks = (0 until lines).map { SpotifyWrapped.Block.Line("line $n.$it", style = 1, color = null) },
        song = if (song) SpotifyWrapped.Song("uri:$n", "song $n", "artist", null) else null,
    )

    private fun open(stories: List<SpotifyWrapped.Story>, direction: LayoutDirection = LayoutDirection.Ltr) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                WrappedStories(stories, onPlay = { played = it.uri }, onDismiss = { closed = true })
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
    }

    private fun press(keys: List<Key>) = keys.forEach { key ->
        compose.onNode(isDialog()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
    }

    private fun shows(n: Int) = compose.onNodeWithText("line $n.0").assertExists()

    @Test fun `right goes on and left goes back`() {
        open(List(3) { story(it) })
        press(listOf(Key.DirectionRight, Key.DirectionRight))
        shows(2)
        press(listOf(Key.DirectionLeft))
        shows(1)
        assertFalse(closed)
    }

    @Test fun `in hebrew left goes on`() {
        open(List(3) { story(it) }, LayoutDirection.Rtl)
        press(listOf(Key.DirectionLeft))
        shows(1)
        press(listOf(Key.DirectionRight))
        shows(0)
    }

    @Test fun `left alone, the stories go on`() {
        open(List(3) { story(it) })
        compose.mainClock.advanceTimeBy(7_500)
        shows(1)
    }

    @Test fun `OK holds a story and lets it go`() {
        open(List(3) { story(it) })
        press(listOf(Key.DirectionCenter))
        compose.mainClock.advanceTimeBy(20_000)
        shows(0)
        press(listOf(Key.DirectionCenter))
        compose.mainClock.advanceTimeBy(7_500)
        shows(1)
    }

    @Test fun `down is on the song, which waits, and OK plays it`() {
        open(listOf(story(0, song = true), story(1), story(2)))
        press(listOf(Key.DirectionDown))
        compose.mainClock.advanceTimeBy(20_000)
        shows(0)
        press(listOf(Key.DirectionCenter))
        assertEquals("uri:0", played)
        // On from there, to a story with no song: the remote is on the story.
        press(listOf(Key.DirectionRight))
        shows(1)
        press(listOf(Key.DirectionCenter))
        compose.mainClock.advanceTimeBy(20_000)
        shows(1)
    }

    @Test fun `up is on the way out`() {
        open(List(2) { story(it) })
        press(listOf(Key.DirectionUp, Key.DirectionCenter))
        assertTrue(closed)
    }

    @Test fun `down reads a long story before it goes on to the song`() {
        open(listOf(story(0, lines = 14, song = true), story(1)))
        press(listOf(Key.DirectionDown))
        press(listOf(Key.DirectionCenter))
        assertNull("went past the words", played)
        press(List(8) { Key.DirectionDown })
        compose.onNodeWithText("line 0.13").assertIsDisplayed()
        press(listOf(Key.DirectionCenter))
        assertEquals("uri:0", played)
    }
}
