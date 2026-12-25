package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Down goes to the next row, whatever the cards of this one are like. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, qualifiers = "w960dp-h540dp-land")
class TvRowsTest {
    @get:Rule val compose = createComposeRule()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    @Test fun `down and up leave the row past a taller card`() {
        compose.setContent {
            Column(verticalArrangement = Arrangement.spacedBy(40.dp)) {
                listOf("above", "row", "below").forEach { row ->
                    Row(Modifier.focusGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // The second card's title takes two lines.
                        listOf(120.dp, 138.dp, 120.dp).forEachIndexed { at, height ->
                            androidx.compose.foundation.layout.Box(
                                Modifier.testTag("$row$at").size(100.dp, height).tvFocus().focusable(),
                            )
                        }
                    }
                }
            }
        }
        fun press(key: Key) {
            compose.onRoot().performKeyInput { pressKey(key) }
            compose.mainClock.advanceTimeBy(1_000)
        }
        compose.onNodeWithTag("row0").requestFocus()
        compose.mainClock.advanceTimeBy(1_000)
        press(Key.DirectionDown)
        compose.onNodeWithTag("below0").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("row0").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("above0").assertIsFocused()
    }
}
