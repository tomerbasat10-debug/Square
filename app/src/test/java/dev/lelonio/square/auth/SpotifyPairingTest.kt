package dev.lelonio.square.auth

import dev.lelonio.square.auth.SpotifyPairing.Answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Signing in from a phone: the code to show, and what Spotify answers while it waits. */
class SpotifyPairingTest {

    private fun read(status: Int, error: String) = SpotifyPairing.read(status, """{"error":"$error"}""")

    @Test fun `the code is read as Spotify sends it`() {
        val code = SpotifyPairing.codeFrom(
            """{"device_code":"d","user_code":"TSPKNQ","verification_uri":"https://spotify.com/pair",
               "verification_uri_complete":"https://spotify.com/pair?code=TSPKNQ","expires_in":3599,"interval":5}""",
        )
        assertEquals("https://spotify.com/pair?code=TSPKNQ", code.link)
        assertEquals("spotify.com/pair", code.page)
        assertEquals("TSPKNQ", code.code)
        assertEquals(5_000L, code.everyMs)
    }

    @Test fun `not approved yet is a reason to go on waiting`() {
        assertEquals(Answer.Wait, read(400, "authorization_pending"))
        assertEquals(Answer.Slower, read(400, "slow_down"))
    }

    @Test fun `Spotify in trouble does not lose the code`() {
        assertEquals(Answer.Slower, SpotifyPairing.read(503, "<html>"))
        assertEquals(Answer.Slower, SpotifyPairing.read(429, ""))
    }

    @Test fun `a code that ran out asks for another, a refusal ends it`() {
        assertEquals(Answer.RanOut, read(400, "expired_token"))
        assertEquals(Answer.RanOut, read(400, "invalid_request"))
        assertEquals(Answer.Refused, read(400, "access_denied"))
    }

    @Test fun `approved is a session`() {
        val answer = SpotifyPairing.read(200, """{"access_token":"a","refresh_token":"r","expires_in":3600}""")
        assertTrue(answer is Answer.Approved)
        assertEquals("a", (answer as Answer.Approved).tokens.accessToken)
        assertEquals("r", answer.tokens.refreshToken)
    }

    @Test fun `anything else is a failure, not a wait without end`() {
        assertThrows(IllegalStateException::class.java) { read(400, "unauthorized_client") }
        assertThrows(IllegalStateException::class.java) { SpotifyPairing.read(404, "") }
    }
}
