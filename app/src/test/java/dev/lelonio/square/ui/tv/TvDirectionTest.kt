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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import dev.lelonio.square.ui.player.GlassProgressBar
import dev.lelonio.square.ui.player.TimeRow

/** A page read from the right, with English on it. */
@OptIn(ExperimentalTestApi::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, qualifiers = "w960dp-h540dp-land")
class TvDirectionTest {

    @get:Rule val compose = createComposeRule()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    private fun hebrew(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }

    @Test fun `an english name reads from the left, on the right of the page`() {
        lateinit var name: TextLayoutResult
        lateinit var hebrew: TextLayoutResult
        hebrew {
            MaterialTheme(typography = tvTypography(MaterialTheme.typography)) {
                Column(Modifier.fillMaxWidth()) {
                    Text("50 Cent.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, onTextLayout = { name = it })
                    Text("שלום.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, onTextLayout = { hebrew = it })
                }
            }
        }
        compose.waitForIdle()
        assertTrue("50 after Cent", name.getHorizontalPosition(0, true) < name.getHorizontalPosition(3, true))
        assertTrue("the full stop first", name.getHorizontalPosition(7, true) > name.getHorizontalPosition(3, true))
        assertEquals(name.size.width.toFloat(), name.getLineRight(0), 2f)
        assertEquals(hebrew.size.width.toFloat(), hebrew.getLineRight(0), 2f)
        assertTrue(hebrew.getHorizontalPosition(0, true) > hebrew.getHorizontalPosition(4, true))
    }

    @Test fun `the song's time runs from the left`() {
        val at = mutableLongStateOf(5_000L)
        hebrew { TimeRow(at, 100_000L) }
        val now = compose.onNodeWithText("0:05").getUnclippedBoundsInRoot()
        val all = compose.onNodeWithText("1:40").getUnclippedBoundsInRoot()
        assertTrue(now.left < all.left)
    }

    @Test fun `right moves the song on`() {
        val at = mutableLongStateOf(50_000L)
        var sought = 0L
        hebrew {
            GlassProgressBar(at, 100_000L, { sought = it }, Color.White, Color.Gray, Modifier.testTag("bar"))
        }
        compose.onRoot().performKeyInput { pressKey(Key.Tab); pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        assertTrue("went to $sought", sought > 50_000L)
    }

    @Test fun `a link is shown as a code, and OK closes it`() {
        hebrew {
            TvLinks {
                val uri = LocalUriHandler.current
                androidx.compose.material3.TextButton({ uri.openUri("https://example.com/page") }) { Text("open") }
            }
        }
        compose.onNodeWithText("open").performClick()
        compose.onNodeWithContentDescription("https://example.com/page").assertExists()
        compose.onNode(isDialog()).performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("https://example.com/page").assertDoesNotExist()
    }

    @Test fun `logging out takes a second press, soon after`() {
        var out = 0
        compose.mainClock.autoAdvance = false
        hebrew {
            val sure = tvSure("Log out") { out++ }
            androidx.compose.material3.TextButton(sure.press, Modifier.testTag("out")) { Text(sure.label) }
        }
        compose.mainClock.advanceTimeBy(300)
        fun press() {
            compose.onNodeWithTag("out").performClick()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(300)
        }
        press()
        assertEquals(0, out)
        compose.onNodeWithText("Log out? Press again").assertExists()
        compose.mainClock.advanceTimeBy(6_000)
        press()
        assertEquals("the first press was still counted", 0, out)
        press()
        assertEquals(1, out)
    }
}
