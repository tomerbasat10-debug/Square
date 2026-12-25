package dev.lelonio.square.ui.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import dev.lelonio.square.data.LyricLine
import dev.lelonio.square.data.LyricWord
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The words light up the way they are read, whichever way the song around them runs. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class)
class LyricsDirectionTest {
    /** A word not sung yet stands at 95%, so its far edge is this much in; a space is twice as wide. */
    private val AT_REST = 4f

    @get:Rule val compose = createComposeRule()

    private fun line(vararg words: LyricWord) =
        LyricLine(startTimeMs = 0, text = words.joinToString("") { it.text }, words = words.toList())

    private fun sing(line: LyricLine, at: Long, direction: LayoutDirection) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Box(Modifier.width(300.dp).background(Color.Black).testTag("line")) {
                    SyllableSyncLine(line = line, progressProvider = { at })
                }
            }
        }
        compose.mainClock.advanceTimeBy(300)
    }

    /** The brightest pixel of the first and the last quarter of what is written, left to right. */
    private fun ends(): Pair<Int, Int> {
        val file = File.createTempFile("lyrics", ".png")
        compose.onNodeWithTag("line").captureRoboImage(
            file, RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
        val shot = BitmapFactory.decodeFile(file.path)
        file.delete()
        val columns = (0 until shot.width).map { x ->
            (0 until shot.height).maxOf { y -> android.graphics.Color.green(shot.getPixel(x, y)) }
        }
        val first = columns.indexOfFirst { it > 60 }
        val last = columns.indexOfLast { it > 60 }
        assertTrue("nothing written", last > first && first >= 0)
        val quarter = (last - first) / 4
        return columns.subList(first, first + quarter).max() to columns.subList(last - quarter, last + 1).max()
    }

    private fun leftOf(text: String) =
        compose.onAllNodesWithText(text)[0].fetchSemanticsNode().boundsInRoot.left

    @Test fun `a Hebrew word fills from the right`() {
        sing(line(LyricWord(0, 800, "שלום")), at = 400, LayoutDirection.Rtl)
        val (left, right) = ends()
        assertTrue("left $left, right $right", right > left + 50)
    }

    @Test fun `a Hebrew word in an English song fills from the right`() {
        sing(line(LyricWord(0, 800, "שלום")), at = 400, LayoutDirection.Ltr)
        val (left, right) = ends()
        assertTrue("left $left, right $right", right > left + 50)
    }

    @Test fun `an English word in a Hebrew song fills from the left`() {
        sing(line(LyricWord(0, 800, "home")), at = 400, LayoutDirection.Rtl)
        val (left, right) = ends()
        assertTrue("left $left, right $right", left > right + 50)
    }

    @Test fun `the letters of a held English word keep their order in a Hebrew song`() {
        sing(line(LyricWord(1_000, 3_000, "yeah")), at = 0, LayoutDirection.Rtl)
        assertTrue(leftOf("y") < leftOf("h"))
    }

    @Test fun `the letters of a held Hebrew word keep their order in an English song`() {
        sing(line(LyricWord(1_000, 3_000, "שלום")), at = 0, LayoutDirection.Ltr)
        assertTrue(leftOf("ש") > leftOf("ם"))
    }

    @Test fun `the syllables of an English word keep their order in a Hebrew song`() {
        sing(
            line(
                LyricWord(1_000, 1_400, "אין "),
                LyricWord(1_400, 1_800, "con"), LyricWord(1_800, 2_200, "trol "),
                LyricWord(2_200, 2_600, "לי"),
            ),
            at = 0, LayoutDirection.Rtl,
        )
        assertTrue(leftOf("con") < leftOf("trol"))
        assertTrue(leftOf("לי") < leftOf("con"))
        assertTrue(leftOf("trol") < leftOf("אין"))
    }

    /** Words sung after the moment shown, so that none of them is lit or glowing yet. */
    private fun quiet(vararg words: String) =
        line(*words.mapIndexed { i, w -> LyricWord(1_000L + i * 300, 1_300L + i * 300, w) }.toTypedArray())

    private fun rightOf(text: String) =
        compose.onAllNodesWithText(text)[0].fetchSemanticsNode().boundsInRoot.right

    private fun topOf(text: String) =
        compose.onAllNodesWithText(text)[0].fetchSemanticsNode().boundsInRoot.top

    @Test fun `an English line in a Hebrew song reads from the left and hangs from the right`() {
        sing(quiet("De ", "me ", "la"), at = 0, LayoutDirection.Rtl)
        assertTrue(leftOf("De") < leftOf("me"))
        assertTrue(leftOf("me") < leftOf("la"))
        assertEquals(compose.onNodeWithTag("line").fetchSemanticsNode().boundsInRoot.right, rightOf("la"), AT_REST)
    }

    @Test fun `an English phrase inside a Hebrew line keeps its order`() {
        sing(quiet("אני ", "so ", "up ", "גם"), at = 0, LayoutDirection.Rtl)
        assertTrue(leftOf("גם") < leftOf("so"))
        assertTrue(leftOf("so") < leftOf("up"))
        assertTrue(leftOf("up") < leftOf("אני"))
    }

    @Test fun `every word of a mixed line is a space away from the next`() {
        sing(quiet("אני ", "so ", "up"), at = 0, LayoutDirection.Rtl)
        val inside = leftOf("up") - rightOf("so")
        val outside = leftOf("אני") - rightOf("up")
        assertTrue("inside $inside, outside $outside", inside > 5f && outside > 5f)
        assertEquals(inside, outside, AT_REST)
    }

    @Test fun `a phrase between two Hebrew words has one space on each side`() {
        sing(quiet("אני ", "so ", "up ", "גם"), at = 0, LayoutDirection.Rtl)
        val gaps = listOf(leftOf("so") - rightOf("גם"), leftOf("up") - rightOf("so"), leftOf("אני") - rightOf("up"))
        gaps.forEach { assertTrue("$gaps", it > 5f) }
        assertEquals("$gaps", gaps.min(), gaps.max(), AT_REST)
    }

    @Test fun `an English line that wraps in a Hebrew song keeps its first words first`() {
        sing(quiet("one ", "two ", "three ", "four ", "five ", "six"), at = 0, LayoutDirection.Rtl)
        assertTrue(leftOf("one") < leftOf("two"))
        assertTrue(topOf("one") < topOf("six"))
        // The last word of the first row reaches the same edge as the last row.
        val firstRow = listOf("one", "two", "three", "four", "five").filter { topOf(it) == topOf("one") }
        assertEquals(rightOf("six"), rightOf(firstRow.last()), AT_REST)
    }

    @Test fun `an English song is laid out as before`() {
        sing(quiet("one ", "two ", "three ", "four ", "five ", "six"), at = 0, LayoutDirection.Ltr)
        assertEquals(0f, leftOf("one"), AT_REST)
        assertTrue(leftOf("one") < leftOf("two"))
        assertTrue(topOf("one") < topOf("six"))
    }
}
