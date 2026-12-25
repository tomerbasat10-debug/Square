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
import dev.lelonio.square.ui.glass.GlassStyle

/**
 * Whether the box keeps up with the glass, told from how long its GPU takes
 * over the frames it draws: only that part, since the rest of a frame is slow
 * for reasons the glass has nothing to do with.
 *
 * Where it does not, the plain film is tried in its place, once, and stays only
 * if the box is clearly faster with it: a slow GPU can be slow for the rest of
 * the picture, and then the glass would be given up for nothing. Either answer
 * is remembered. A profile picked in the settings is never touched.
 */
object TvGlassWatch {
    fun start(activity: Activity, glass: GlassStore) {
        if (!Tv.active || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || glass.chosen || glass.kept) return
        // An emulator's times are the computer's, shared with all it does.
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") return
        activity.window.addOnFrameMetricsAvailableListener(Watch(activity, glass), Handler(Looper.getMainLooper()))
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private class Watch(activity: Activity, private val glass: GlassStore) : Window.OnFrameMetricsAvailableListener {
        @Suppress("DEPRECATION")
        private val frame = (1_000_000_000 / activity.windowManager.defaultDisplay.refreshRate.coerceIn(30f, 60f)).toLong()
        private var skip = WARM_UP
        private val times = LongArray(ROUND)
        private var seen = 0
        private var badRounds = 0

        /** What a frame took with the glass, while the film is being tried. */
        private var withGlass = 0L

        override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, dropped: Int) {
            val gpu = metrics.getMetric(FrameMetrics.GPU_DURATION)
            if (gpu <= 0) return
            // The first frames, of the app or of the film, also build their shaders.
            if (skip > 0) {
                skip--
                return
            }
            times[seen++] = gpu
            if (seen < ROUND) return
            seen = 0
            val usual = times.sortedArray()[ROUND / 2]
            Log.i(TAG, "${usual / 1_000_000} ms on the GPU, ${if (withGlass == 0L) "glass" else "film"}")
            if (withGlass > 0L) {
                window.removeOnFrameMetricsAvailableListener(this)
                if (glass.chosen) return
                if (usual < withGlass * CLEARLY) glass.tooHeavy() else glass.keep()
                return
            }
            // Twice running, some ten seconds of movement: a cover being
            // decoded or a page opening is no reason to doubt the glass.
            badRounds = if (usual > frame) badRounds + 1 else 0
            if (badRounds < 2 || glass.chosen) return
            withGlass = usual
            skip = WARM_UP
            glass.tryStyle(GlassStyle.TRANSPARENT)
        }
    }

    private const val TAG = "TvGlassWatch"
    private const val WARM_UP = 120
    private const val ROUND = 240
    private const val CLEARLY = 0.75f
}
