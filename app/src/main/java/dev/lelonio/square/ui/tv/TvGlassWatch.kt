package dev.lelonio.square.ui.tv

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.annotation.RequiresApi
import dev.lelonio.square.data.GlassStore

/**
 * Whether the box keeps up with the glass, told from how long its GPU takes
 * over the frames it draws: only that part, since the rest of a frame is slow
 * for reasons the glass has nothing to do with.
 *
 * Where it does not, the glass goes down to the plain film, once, and stays so.
 * A profile picked in the settings is never touched.
 */
object TvGlassWatch {
    fun start(activity: Activity, glass: GlassStore) {
        if (!Tv.active || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || glass.chosen) return
        // An emulator's times are the computer's, shared with all it does.
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") return
        activity.window.addOnFrameMetricsAvailableListener(Watch(activity, glass), Handler(Looper.getMainLooper()))
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private class Watch(activity: Activity, private val glass: GlassStore) : Window.OnFrameMetricsAvailableListener {
        @Suppress("DEPRECATION")
        private val frame = (1_000_000_000 / activity.windowManager.defaultDisplay.refreshRate.coerceIn(30f, 60f)).toLong()
        private var skipped = 0
        private var seen = 0
        private var slow = 0
        private var badRounds = 0

        override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropped: Int) {
            val gpu = metrics.getMetric(FrameMetrics.GPU_DURATION)
            if (gpu <= 0) return
            // The first frames also build their shaders.
            if (skipped < WARM_UP) {
                skipped++
                return
            }
            seen++
            if (gpu > frame) slow++
            if (seen < ROUND) return
            Log.i("TvGlassWatch", "$slow of $seen frames over ${frame / 1_000_000} ms on the GPU")
            // Twice running, some ten seconds of movement: a cover being
            // decoded or a page opening is no reason to lose the glass.
            badRounds = if (slow > ROUND * TOO_MANY) badRounds + 1 else 0
            if (badRounds >= 2) {
                window.removeOnFrameMetricsAvailableListener(this)
                glass.tooHeavy()
            }
            seen = 0
            slow = 0
        }
    }

    private const val WARM_UP = 120
    private const val ROUND = 240
    private const val TOO_MANY = 0.5f
}
