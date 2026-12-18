package dev.lelonio.square.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import dev.lelonio.square.benchmark.Square.awaitHome
import dev.lelonio.square.benchmark.Square.openFirstPlaylist
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opening and closing the player from the mini player, measured as frame
 * times. Needs something loaded in the player: the setup starts the first
 * song of the first playlist.
 */
@RunWith(AndroidJUnit4::class)
class PlayerBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun openAndClosePlayer() = rule.measureRepeated(
        packageName = Square.PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.WARM,
        iterations = 5,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            awaitHome()
            openFirstPlaylist()
            // Play: the button on the page's header.
            device.findObject(By.text("Play"))?.click()
            device.wait(Until.hasObject(By.text("Now playing")), Square.WAIT_MS)
            device.pressBack()
            device.waitForIdle()
        },
    ) {
        // The mini player sits just above the tab bar.
        device.click(device.displayWidth / 2, device.displayHeight - device.displayHeight / 7)
        device.wait(Until.hasObject(By.text("Now playing")), Square.WAIT_MS)
        device.waitForIdle()
        device.pressBack()
        device.wait(Until.gone(By.text("Now playing")), Square.WAIT_MS)
        device.waitForIdle()
    }
}
