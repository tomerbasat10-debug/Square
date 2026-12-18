package dev.lelonio.square.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lelonio.square.benchmark.Square.awaitHome
import dev.lelonio.square.benchmark.Square.openFirstPlaylist
import dev.lelonio.square.benchmark.Square.scrollPlaylist
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Jank while scrolling a long playlist (Liked Songs), measured as frame times. */
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun scrollLongPlaylist() = rule.measureRepeated(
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
        },
    ) {
        scrollPlaylist()
    }
}
