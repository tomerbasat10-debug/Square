package dev.lelonio.square.screenshots

import dev.lelonio.square.playback.NetworkWatch
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * No network watching in screenshot tests.
 *
 * SquareApplication starts it, and it starts SessionKeeper's reconnect loop on
 * real threads. With no engine here that loop sets OfflineMode on its own
 * schedule, and since OfflineMode is a process-wide object the offline banner
 * then turned up in whichever later capture it happened to overlap.
 */
@Implements(NetworkWatch::class)
class ShadowNetworkWatch {
    @Implementation
    fun start() = Unit
}
