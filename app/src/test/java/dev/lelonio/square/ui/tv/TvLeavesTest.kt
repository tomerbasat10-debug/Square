package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What has left the screen costs nothing, though the room behind it goes on moving. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land")
class TvLeavesTest {
    @get:Rule val compose = createComposeRule()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    @Test fun `a control that is gone is not drawn, and is back with the first of it`() {
        val amount = mutableFloatStateOf(0f)
        var drawn = 0
        lateinit var view: android.view.View
        compose.setContent {
            view = LocalView.current
            Box(Modifier.tvLeaves(amount)) {
                Box(
                    Modifier.size(80.dp).graphicsLayer {}.drawBehind {
                        drawn++
                        drawRect(Color.White)
                    },
                )
            }
        }
        val bitmap = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        fun drawnAt(value: Float): Int {
            amount.floatValue = value
            compose.waitForIdle()
            compose.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
            val before = drawn
            // Onto a bitmap every layer the page reaches is drawn afresh, as the
            // box's GPU does with glass over a moving room.
            compose.runOnUiThread { repeat(5) { view.draw(android.graphics.Canvas(bitmap)) } }
            return drawn - before
        }
        assertTrue("never drawn", drawnAt(0f) >= 5)
        assertTrue("not drawn on its way out", drawnAt(0.5f) >= 5)
        assertEquals("drawn while gone", 0, drawnAt(1f))
        assertTrue("not back", drawnAt(0.98f) >= 5)
    }
}
