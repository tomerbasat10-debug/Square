package dev.lelonio.square.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A page read from the right, with English on it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class)
class TextDirectionsTest {
    @get:Rule val compose = createComposeRule()

    private fun laidOut(text: String, direction: LayoutDirection): TextLayoutResult {
        lateinit var result: TextLayoutResult
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MaterialTheme(typography = ownDirections(MaterialTheme.typography)) {
                    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, onTextLayout = { result = it })
                }
            }
        }
        compose.waitForIdle()
        return result
    }

    private fun TextLayoutResult.at(index: Int) = getHorizontalPosition(index, true)

    @Test fun `an english name reads from the left, on the right of a hebrew page`() {
        val name = laidOut("50 Cent.", LayoutDirection.Rtl)
        assertTrue("50 after Cent", name.at(0) < name.at(3))
        assertTrue("the full stop first", name.at(7) > name.at(3))
        assertEquals(name.size.width.toFloat(), name.getLineRight(0), 2f)
    }

    @Test fun `hebrew still reads from the right`() {
        val name = laidOut("שלום.", LayoutDirection.Rtl)
        assertTrue(name.at(0) > name.at(4))
        assertEquals(name.size.width.toFloat(), name.getLineRight(0), 2f)
    }

    private fun value(direction: LayoutDirection): TextLayoutResult {
        lateinit var result: TextLayoutResult
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MaterialTheme(typography = ownDirections(MaterialTheme.typography)) {
                    Text(
                        "Pixel 9",
                        Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = pageSide(end = true),
                        onTextLayout = { result = it },
                    )
                }
            }
        }
        compose.waitForIdle()
        return result
    }

    @Test fun `an english value stands at the far end of a hebrew row`() =
        assertEquals(0f, value(LayoutDirection.Rtl).getLineLeft(0), 2f)

    @Test fun `and at the far end of an english one`() =
        value(LayoutDirection.Ltr).let { assertEquals(it.size.width.toFloat(), it.getLineRight(0), 2f) }

    @Test fun `an english page is as it was`() {
        val name = laidOut("50 Cent.", LayoutDirection.Ltr)
        assertEquals(0f, name.getLineLeft(0), 2f)
    }
}
