package dev.lelonio.square.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lelonio.square.benchmark.Square.awaitHome
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start to the home page with content, on whichever service the phone
 * is set to. Run once with Spotify and once with YouTube Music selected to
 * get both baselines.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun coldStartToHome() = rule.measureRepeated(
        packageName = Square.PACKAGE,
        metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
        // As installed from the store: the baseline profile, nothing more.
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = 10,
    ) {
        pressHome()
        startActivityAndWait()
        awaitHome()
    }
}
