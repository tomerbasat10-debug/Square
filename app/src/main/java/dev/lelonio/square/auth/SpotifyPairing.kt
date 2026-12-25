package dev.lelonio.square.auth

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Signing in to Spotify on a television, from any phone.
 *
 * The other sign-in opens Spotify's page in a browser and hears back on
 * 127.0.0.1; a television has no browser, and typing a password with a remote
 * is nobody's idea of a sign-in. So Spotify is asked for a code (RFC 8628), the
 * listener approves it on spotify.com/pair on their phone, and this asks until
 * it is approved. What comes back is the same session the browser would have
 * given; see [SpotifyOAuth].
 *
 * Being picked in the Spotify app's list of devices, the way speakers are
 * signed in, was tried first: its current versions ask who this is and then
 * never send the account.
 */
object SpotifyPairing {
    private const val TAG = "SpotifyPairing"
    private const val AUTHORIZE_URL = "https://accounts.spotify.com/oauth2/device/authorize"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val GRANT = "urn:ietf:params:oauth:grant-type:device_code"

    private val http = OkHttpClient()

    /** What the listener needs: the page with the code already in it, for a camera, and the two apart, for typing. */
    class Code(val link: String, val page: String, val code: String, internal val device: String, internal val everyMs: Long)

    /** The listener said no on their phone. */
    class Refused : IllegalStateException("the sign-in was refused on the phone")

    /**
     * Waits until the listener has approved. [onCode] is given the code to show,
     * and another one whenever that one has run out.
     */
    suspend fun signIn(onCode: (Code) -> Unit): SpotifyOAuth.Tokens = withContext(Dispatchers.IO) {
        var tokens: SpotifyOAuth.Tokens? = null
        while (tokens == null) tokens = approval(ask().also(onCode))
        tokens
    }

    /** The session once [code] is approved; null when it has run out. */
    private suspend fun approval(code: Code): SpotifyOAuth.Tokens? {
        var every = code.everyMs
        while (true) {
            delay(every)
            val (status, body) = try {
                post(TOKEN_URL, "grant_type" to GRANT, "device_code" to code.device, "client_id" to SpotifyOAuth.CLIENT_ID)
            } catch (e: IOException) {
                // The network away for a moment is no reason to lose the code.
                Log.w(TAG, "not reached: ${e.javaClass.simpleName}")
                continue
            }
            when (val answer = read(status, body)) {
                is Answer.Approved -> return answer.tokens.also { Log.i(TAG, "approved") }
                Answer.Wait -> Unit
                Answer.Slower -> every += SLOWER_MS
                Answer.RanOut -> return null.also { Log.i(TAG, "the code ran out") }
                Answer.Refused -> throw Refused()
            }
        }
    }

    private fun ask(): Code {
        val (status, body) = post(AUTHORIZE_URL, "client_id" to SpotifyOAuth.CLIENT_ID, "scope" to SpotifyOAuth.scope)
        if (status != 200) error("no pairing code ($status)")
        return codeFrom(body)
    }

    private fun post(url: String, vararg fields: Pair<String, String>): Pair<Int, String> {
        val form = FormBody.Builder().apply { fields.forEach { (name, value) -> add(name, value) } }.build()
        return http.newCall(Request.Builder().url(url).post(form).build()).execute().use {
            it.code to it.body?.string().orEmpty()
        }
    }

    internal fun codeFrom(body: String): Code = JSONObject(body).run {
        val page = getString("verification_uri")
        Code(
            link = optString("verification_uri_complete").ifEmpty { page },
            page = page.removePrefix("https://"),
            code = getString("user_code"),
            device = getString("device_code"),
            everyMs = optLong("interval", 5).coerceAtLeast(1) * 1000,
        )
    }

    internal sealed interface Answer {
        class Approved(val tokens: SpotifyOAuth.Tokens) : Answer
        data object Wait : Answer
        data object Slower : Answer
        data object RanOut : Answer
        data object Refused : Answer
    }

    /** What Spotify said to "has it been approved yet?". */
    internal fun read(status: Int, body: String): Answer {
        if (status == 200) return Answer.Approved(SpotifyOAuth.tokensFrom(body))
        // Its servers in trouble: the code is as good as it was.
        if (status == 429 || status >= 500) return Answer.Slower
        return when (runCatching { JSONObject(body).optString("error") }.getOrNull()) {
            "authorization_pending" -> Answer.Wait
            "slow_down" -> Answer.Slower
            "access_denied" -> Answer.Refused
            // Run out, or used: Spotify calls both of them an invalid code.
            "expired_token", "invalid_request", "invalid_grant" -> Answer.RanOut
            else -> error("pairing failed ($status)")
        }
    }

    private const val SLOWER_MS = 5_000L
}
