package dev.lelonio.square.ui.tv

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.fill.GearSix
import com.adamglin.phosphoricons.fill.House
import com.adamglin.phosphoricons.fill.MusicNotes
import dev.lelonio.square.R
import dev.lelonio.square.ui.glass.GlassEffectConfig
import dev.lelonio.square.ui.glass.GlassStyle
import dev.lelonio.square.ui.glass.backdrop.backdrops.emptyBackdrop
import dev.lelonio.square.ui.player.PlaybackState
import java.io.File
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The places open and close under the remote, and only move while they do. */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "w960dp-h540dp-land-xhdpi")
class TvSidebarTest {
    @get:Rule val compose = createComposeRule()

    private fun television(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, on)
        Tv.detect(context)
    }

    @Before fun on() = television(true)
    @After fun off() = television(false)

    /** A remote, not a finger: nothing clickable takes the focus under one. */
    private val remote = object : InputModeManager {
        override val inputMode = InputMode.Keyboard
        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalInputModeManager provides remote) {
            Box(Modifier.fillMaxSize().background(Color.DarkGray)) {
                Box(Modifier.offset(400.dp, 200.dp).size(100.dp).testTag("page").tvFocus().focusable())
                TvSidebar(
                    places = listOf(
                        TvPlace("home", R.string.home, PhosphorIcons.Fill.House),
                        TvPlace("library", R.string.library, PhosphorIcons.Fill.MusicNotes),
                    ),
                    settings = TvPlace("settings", R.string.settings, PhosphorIcons.Fill.GearSix),
                    current = "home",
                    playback = PlaybackState(hasItem = true, title = "A long song title, cut short", artist = "Somebody"),
                    backdrop = emptyBackdrop(),
                    config = GlassEffectConfig(style = GlassStyle.TRANSPARENT),
                    onPlace = {},
                    onPlayer = {},
                    backOpens = false,
                )
            }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("page").requestFocus()
        compose.mainClock.advanceTimeBy(1_000)
    }

    /** Words composed on this very frame are only whole the second time they are drawn here. */
    private fun shot(name: String) {
        val first = File.createTempFile("sidebar", ".png")
        compose.onRoot().captureRoboImage(first, RoborazziOptions(taskType = RoborazziTaskType.Record))
        first.delete()
        compose.onRoot().captureRoboImage("src/test/screenshots/tv_sidebar_$name.png")
    }

    private fun open() {
        TvFocus.pressedSideways = true
        TvFocus.sidebar.requestFocus()
    }

    @Test fun `it looks the same folded, on the way and open`() {
        show()
        shot("folded")
        compose.runOnIdle { open() }
        compose.mainClock.advanceTimeBy(120)
        shot("on_the_way")
        compose.mainClock.advanceTimeBy(1_500)
        assertTrue(TvFocus.inSidebar)
        shot("open")
        compose.onNodeWithTag("page").requestFocus()
        compose.mainClock.advanceTimeBy(120)
        shot("closing")
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("page").assertIsFocused()
    }

    @OptIn(InternalComposeTracingApi::class)
    @Test fun `opening moves it without composing its places on every frame`() {
        show()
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
            compose.runOnIdle { open() }
            repeat(60) { compose.mainClock.advanceTimeByFrame() }
        } finally {
            Composer.setTracer(null)
        }
        assertTrue(TvFocus.inSidebar)
        println("composed while opening: TvSidebar=${seen["TvSidebar"]} Place=${seen["Place"]} NowPlaying=${seen["NowPlaying"]} all=${seen.values.sum()}")
        assertTrue("$seen", (seen["TvSidebar"] ?: 0) <= 4)
        assertTrue("$seen", (seen["Place"] ?: 0) <= 12)
    }
}
