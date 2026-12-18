package dev.lelonio.square.screenshots

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import dev.lelonio.square.playback.OfflineMode
import dev.lelonio.square.ui.components.LocalTabAccount
import dev.lelonio.square.ui.components.TabAccount
import dev.lelonio.square.ui.glass.GlassEffectConfig
import dev.lelonio.square.ui.glass.LocalGlassEffectConfig
import dev.lelonio.square.ui.glass.backdrop.Backdrop
import dev.lelonio.square.ui.glass.backdrop.backdrops.layerBackdrop
import dev.lelonio.square.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import dev.lelonio.square.ui.theme.Ink
import dev.lelonio.square.ui.theme.SquareTheme
import dev.lelonio.square.ui.theme.pageGround

/**
 * The looks every screen is captured in: dark and light with the default
 * (iOS 27) glass, and dark with the classic slider-driven glass.
 */
enum class Look(val dark: Boolean, val glass: GlassEffectConfig) {
    Dark(true, GlassEffectConfig()),
    Light(false, GlassEffectConfig()),
    DarkClassicGlass(true, GlassEffectConfig(ios27 = false)),
}

/** Every look, as parameters for ParameterizedRobolectricTestRunner. */
fun allLooks(): List<Array<Any>> = Look.entries.map { arrayOf<Any>(it) }

/**
 * Draws [content] the way SquareApp does: inside SquareTheme with the same
 * composition locals, over the same neutral page ground, with that ground
 * recorded into the backdrop the glass refracts. Night mode is set on the
 * configuration too, since the glass components read isSystemInDarkTheme()
 * on their own.
 */
@Composable
fun AppFrame(look: Look, content: @Composable (backdrop: Backdrop) -> Unit) {
    val base = LocalConfiguration.current
    val configuration = Configuration(base).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            if (look.dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    }
    CompositionLocalProvider(LocalConfiguration provides configuration) {
        SquareTheme(darkTheme = look.dark, animate = false) {
            CompositionLocalProvider(
                LocalContentColor provides Ink,
                LocalTabAccount provides TabAccount("Spotify", "Tomer", null) {},
                LocalGlassEffectConfig provides look.glass,
            ) {
                val backdrop = rememberLayerBackdrop()
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(pageGround()))
                    content(backdrop)
                }
            }
        }
    }
}

/** Longer than the longest wall-clock window in the glass (BackdropFreeze, 900 ms). */
private const val GLASS_WALL_CLOCK_MS = 1_200L

/** Sets [content] in an [AppFrame] and records it as `<name>_<look>.png`. */
fun ComposeContentTestRule.snap(
    name: String,
    look: Look,
    content: @Composable (backdrop: Backdrop) -> Unit,
) {
    // Online, whatever an earlier test left in this process-wide state.
    OfflineMode.setManual(false)
    OfflineMode.setNoSession(false)
    OfflineMode.setSlow(false)
    mainClock.autoAdvance = false
    setContent { AppFrame(look) { content(it) } }
    // Let entry animations settle on a fixed clock, so every run draws the
    // same frame.
    mainClock.advanceTimeBy(2_000)
    waitForIdle()
    // The glass times its hand-over fades and capture holds on the wall clock
    // (System.nanoTime in DrawBackdropModifier, BackdropFreeze), not on the
    // test's: up to 0.9 s. Wait that out for real and draw a few more frames,
    // so a slow machine and a fast one capture the same settled glass.
    Thread.sleep(GLASS_WALL_CLOCK_MS)
    mainClock.advanceTimeBy(100)
    waitForIdle()
    onRoot().captureRoboImage("src/test/screenshots/${name}_${look.name.lowercase()}.png")
}
