package dev.lelonio.square.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

/** The app under test, and the few steps the benchmarks share. */
internal object Square {
    const val PACKAGE = "dev.lelonio.square"

    /** Long enough for a cold start on a mid-range phone, short enough to fail fast. */
    const val WAIT_MS = 15_000L

    /**
     * Waits until the home page has drawn real content: the app's own word
     * mark is there from the first frame, so wait for something scrollable
     * below it instead.
     */
    fun MacrobenchmarkScope.awaitHome() {
        device.wait(Until.hasObject(By.pkg(PACKAGE).depth(0)), WAIT_MS)
        device.wait(Until.hasObject(By.scrollable(true)), WAIT_MS)
        device.waitForIdle()
    }

    /** Opens the Library tab, then the first playlist in it (Liked Songs on most accounts). */
    fun MacrobenchmarkScope.openFirstPlaylist() {
        device.findObject(By.text("Library"))?.click()
        device.wait(Until.hasObject(By.text("Liked Songs")), WAIT_MS)
        device.findObject(By.text("Liked Songs"))?.click()
        device.wait(Until.hasObject(By.text("Songs")), WAIT_MS)
        device.waitForIdle()
    }

    /** Flings the playlist down and back up. */
    fun MacrobenchmarkScope.scrollPlaylist() {
        val list = device.findObject(By.scrollable(true)) ?: return
        list.setGestureMargin(device.displayWidth / 5)
        repeat(3) { list.fling(Direction.DOWN) }
        repeat(3) { list.fling(Direction.UP) }
        device.waitForIdle()
    }
}
