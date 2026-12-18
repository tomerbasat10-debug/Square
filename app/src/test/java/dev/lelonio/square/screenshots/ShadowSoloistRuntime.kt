package dev.lelonio.square.screenshots

import android.content.Context
import dev.lelonio.square.playback.soloist.SoloistRuntime
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * Robolectric has no native library directory, which SoloistRuntime reads
 * from SquareApplication's start-up; here there is simply no Soloist runtime.
 */
@Implements(SoloistRuntime::class)
class ShadowSoloistRuntime {
    @Implementation
    fun isSupported(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = false
}
