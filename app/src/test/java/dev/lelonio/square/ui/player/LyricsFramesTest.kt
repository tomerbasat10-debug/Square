package dev.lelonio.square.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import dev.lelonio.square.data.LyricLine
import dev.lelonio.square.data.LyricWord
import dev.lelonio.square.data.Lyrics
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a frame of the lyrics costs, and that it looks the same however little that is. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class LyricsFramesTest {
    @get:Rule val compose = createComposeRule()

    /** Lines three seconds long, every word sung on its own, the second one of each held. */
    private val song = Lyrics(
        lines = (0 until 8).map { i ->
            val at = 1_000L + i * 3_000L
            LyricLine(
                startTimeMs = at,
                text = "one held word",
                words = listOf(
                    LyricWord(at, at + 500, "one "),
                    LyricWord(at + 500, at + 1_900, "held "),
                    LyricWord(at + 1_900, at + 2_900, "word"),
                ),
            )
        },
        synced = true,
    )

    private val at = mutableLongStateOf(0L)

    /** A verse, ten seconds with nobody singing, and the next one; the last word in Hebrew. */
    private val pause = Lyrics(
        lines = listOf(1_000L, 14_000L, 17_000L).map { at ->
            LyricLine(
                startTimeMs = at,
                text = "one held מילה",
                words = listOf(
                    LyricWord(at, at + 500, "one "),
                    LyricWord(at + 500, at + 1_900, "held "),
                    LyricWord(at + 1_900, at + 2_900, "מילה"),
                ),
            )
        },
        synced = true,
    )

    private fun show(from: Long, lyrics: Lyrics = song) {
        at.longValue = from
        compose.mainClock.autoAdvance = false
        val began = compose.mainClock.currentTime
        compose.setContent {
            Box(Modifier.size(500.dp, 460.dp).background(Color.Black).testTag("words")) {
                LyricsView(
                    lyrics = lyrics,
                    positionMs = at,
                    isPlaying = true,
                    live = { from + compose.mainClock.currentTime - began },
                    onSeek = {},
                )
            }
        }
        compose.mainClock.advanceTimeBy(300)
    }

    /** Words composed on this very frame are only whole once they have been drawn again here, so until nothing changes. */
    private fun shot(name: String) {
        val words = compose.onNodeWithTag("words")
        val file = File.createTempFile("lyrics", ".png")
        var before = byteArrayOf()
        for (draw in 1..8) {
            words.captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
            val now = file.readBytes()
            if (now.contentEquals(before)) break
            before = now
        }
        file.delete()
        words.captureRoboImage("src/test/screenshots/lyrics_$name.png")
    }

    @Test fun `the words look the same all through a line and into the next`() {
        show(from = 4_000)
        shot("line_begins")
        compose.mainClock.advanceTimeBy(700)
        shot("held_word")
        compose.mainClock.advanceTimeBy(1_000)
        shot("held_word_ends")
        compose.mainClock.advanceTimeBy(1_300)
        shot("next_line_begins")
        compose.mainClock.advanceTimeBy(600)
        shot("line_left_behind")
    }

    @Test fun `the dots between verses look the same while they breathe`() {
        show(from = 2_000, lyrics = pause)
        shot("mixed_languages")
        compose.mainClock.advanceTimeBy(5_300)
        shot("first_dot")
        compose.mainClock.advanceTimeBy(4_500)
        shot("all_dots")
    }

    @OptIn(InternalComposeTracingApi::class)
    private fun composed(run: () -> Unit): Map<String, Int> {
        val seen = mutableMapOf<String, Int>()
        Composer.setTracer(object : CompositionTracer {
            override fun isTraceInProgress() = true
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                val name = info.substringBefore(" (").substringAfterLast('.')
                seen[name] = (seen[name] ?: 0) + 1
            }
            override fun traceEventEnd() = Unit
        })
        try {
            run()
        } finally {
            Composer.setTracer(null)
        }
        return seen
    }

    @Test fun `a line change does not compose every line on every frame`() {
        show(from = 5_000)
        // From the middle of one line to the middle of the next: 180 frames.
        val seen = composed { repeat(180) { compose.mainClock.advanceTimeByFrame() } }
        println("composed over one line: " + seen.entries.sortedByDescending { it.value }.take(14))
        assertTrue("$seen", (seen["LyricLineItem"] ?: 0) < 60)
        // The words and letters of the line that begins, not each step of their light.
        assertTrue("$seen", (seen["GlowGlyphText"] ?: 0) < 12)
    }

    @Test fun `the dots breathe without being composed`() {
        show(from = 11_600, lyrics = pause)
        val seen = composed { repeat(90) { compose.mainClock.advanceTimeByFrame() } }
        println("composed between verses: " + seen.entries.sortedByDescending { it.value }.take(14))
        assertTrue("$seen", (seen["PulsingGlowDot"] ?: 0) < 60)
        assertEquals("$seen", 0, seen["InterludeDotsItem"] ?: 0)
    }
}
