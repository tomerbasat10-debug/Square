package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** When the player goes quiet, and what brings it back. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, qualifiers = "w960dp-h540dp-land")
class TvAmbientTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private var ready by mutableStateOf(true)
    private lateinit var amount: State<Float>

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() {
        television(true)
        TvAmbient.wake()
        compose.mainClock.autoAdvance = false
    }

    @After fun off() = television(false)

    private fun player() {
        compose.setContent { amount = rememberTvAmbient(ready) }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun pass(ms: Long) {
        // With the clock held, what was changed from out here is not seen by itself.
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    private fun press(code: Int, action: Int = KeyEvent.ACTION_DOWN): Boolean {
        var kept = false
        compose.runOnUiThread { kept = TvAmbient.onKey(KeyEvent(action, code)) }
        compose.mainClock.advanceTimeByFrame()
        return kept
    }

    @Test fun `left alone it goes quiet, and not before`() {
        player()
        pass(TvAmbient.AFTER_MS - 1_000)
        assertFalse(TvAmbient.shown)
        pass(4_000)
        assertTrue(TvAmbient.shown)
        assertEquals(1f, amount.value, 0.01f)
    }

    @Test fun `a press brings it back and does nothing else`() {
        player()
        pass(TvAmbient.AFTER_MS + 2_000)
        assertTrue("the press went on to the app", press(KeyEvent.KEYCODE_DPAD_CENTER))
        assertTrue(press(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP))
        assertFalse(TvAmbient.shown)
        assertFalse("the next press was kept too", press(KeyEvent.KEYCODE_DPAD_CENTER))
        pass(1_000)
        assertEquals(0f, amount.value, 0.01f)
    }

    @Test fun `the volume and the next song leave it as it is`() {
        player()
        pass(TvAmbient.AFTER_MS + 2_000)
        assertFalse(press(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(press(KeyEvent.KEYCODE_MEDIA_NEXT))
        assertTrue(TvAmbient.shown)
    }

    @Test fun `back only brings it back`() {
        player()
        pass(TvAmbient.AFTER_MS + 2_000)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeByFrame()
        assertFalse(TvAmbient.shown)
        assertFalse(compose.activity.isFinishing)
    }

    @Test fun `paused it is an ordinary player`() {
        player()
        pass(TvAmbient.AFTER_MS + 2_000)
        ready = false
        pass(1_000)
        assertFalse(TvAmbient.shown)
        pass(TvAmbient.AFTER_MS * 3)
        assertFalse(TvAmbient.shown)
    }

    @Test fun `a phone never does`() {
        television(false)
        player()
        pass(TvAmbient.AFTER_MS * 3)
        assertFalse(TvAmbient.shown)
    }
}
