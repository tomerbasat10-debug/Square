package dev.lelonio.square.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A Spotify session that would not come is no reason for YouTube Music not to play. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class SessionKeeperTest {
    private var spotify = true
    private val job = Job()

    @Before fun attach() {
        SessionKeeper.attach(CoroutineScope(job)) { spotify }
        SessionKeeper.networkUp(returned = false)
        OfflineMode.setNoSession(true)
    }

    @After fun detach() {
        job.cancel()
        OfflineMode.setNoSession(false)
        SessionKeeper.attach(CoroutineScope(job)) { false }
    }

    @Test fun `leaving Spotify ends an offline that was about its session`() {
        spotify = false
        SessionKeeper.sourceChanged()
        assertEquals(null, OfflineMode.reason.value)
    }

    @Test fun `with no network it is still offline`() {
        SessionKeeper.networkGone()
        spotify = false
        SessionKeeper.sourceChanged()
        assertEquals(OfflineMode.Reason.NO_SESSION, OfflineMode.reason.value)
    }

    @Test fun `on Spotify it stays offline until the session is back`() {
        SessionKeeper.sourceChanged()
        assertEquals(OfflineMode.Reason.NO_SESSION, OfflineMode.reason.value)
    }
}
