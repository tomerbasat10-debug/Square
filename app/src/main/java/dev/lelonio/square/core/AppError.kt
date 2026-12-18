package dev.lelonio.square.core

import androidx.annotation.StringRes
import dev.lelonio.square.R
import kotlinx.coroutines.TimeoutCancellationException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Why something could not be loaded, as the listener needs to hear it.
 *
 * The screens used to show `Throwable.message`, which is whatever the library
 * underneath happened to say: a host name, a class name, or nothing. The raw
 * chain still goes to the log; what reaches the screen is one of these, each
 * with a sentence that is translated.
 */
enum class AppError(@StringRes val message: Int) {
    /** No network, or none that reaches anything. */
    OFFLINE(R.string.error_offline),

    /** The service was reached and did not answer in time. */
    TIMED_OUT(R.string.error_timed_out),

    /** The account's session is gone and has to be signed into again. */
    SIGNED_OUT(R.string.error_signed_out),

    /** The service is refusing because it has been asked too often. */
    RATE_LIMITED(R.string.error_rate_limited),

    /** Anything else. */
    UNKNOWN(R.string.error_unknown),
    ;

    companion object {
        /**
         * Sorts a failure into one of the kinds above.
         *
         * Looks down the whole cause chain: the interesting exception is
         * usually two wrappers deep (Retrofit in OkHttp in a coroutine).
         */
        fun from(error: Throwable): AppError {
            val chain = generateSequence(error, Throwable::cause).take(MAX_DEPTH).toList()
            // Timeouts first: a SocketTimeoutException is an InterruptedIOException,
            // and both are better told as "too slow" than as "offline".
            if (chain.any { it is TimeoutCancellationException || it is SocketTimeoutException }) {
                return TIMED_OUT
            }
            if (chain.any {
                    it is UnknownHostException || it is ConnectException ||
                        it is NoRouteToHostException || it is SSLException ||
                        it is InterruptedIOException
                }
            ) {
                return OFFLINE
            }
            val code = chain.firstNotNullOfOrNull(::httpCode)
            return when (code) {
                401, 403 -> SIGNED_OUT
                429 -> RATE_LIMITED
                else -> UNKNOWN
            }
        }

        /**
         * The HTTP status a failure carries, if any.
         *
         * Read by name rather than by type, so this file needs neither Retrofit
         * nor Ktor: both of their exceptions expose a `code()` or a `code`.
         */
        private fun httpCode(error: Throwable): Int? =
            runCatching { error.javaClass.getMethod("code").invoke(error) as? Int }.getOrNull()
                ?: Regex("""\b(401|403|429)\b""").find(error.message.orEmpty())
                    ?.takeIf { error.message.orEmpty().contains("HTTP", ignoreCase = true) }
                    ?.value?.toInt()

        private const val MAX_DEPTH = 8
    }
}
