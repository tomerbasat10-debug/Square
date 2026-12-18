package dev.lelonio.square.core

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AppErrorTest {

    /** Shaped like Retrofit's HttpException, which this file does not depend on. */
    private class FakeHttpException(private val status: Int) : RuntimeException("HTTP $status") {
        @Suppress("unused")
        fun code(): Int = status
    }

    @Test
    fun `no network is offline, however deep it is wrapped`() {
        assertEquals(AppError.OFFLINE, AppError.from(UnknownHostException("api.spotify.com")))
        assertEquals(
            AppError.OFFLINE,
            AppError.from(IllegalStateException("load", IOException("io", ConnectException("refused")))),
        )
    }

    @Test
    fun `slow answers are timed out, not offline`() {
        assertEquals(AppError.TIMED_OUT, AppError.from(SocketTimeoutException("read timed out")))
        val timeout = runCatching { runBlocking { withTimeout(1) { delay(1_000) } } }.exceptionOrNull()!!
        assertEquals(AppError.TIMED_OUT, AppError.from(timeout))
    }

    @Test
    fun `http statuses are read from the exception`() {
        assertEquals(AppError.SIGNED_OUT, AppError.from(FakeHttpException(401)))
        assertEquals(AppError.SIGNED_OUT, AppError.from(RuntimeException("wrapped", FakeHttpException(403))))
        assertEquals(AppError.RATE_LIMITED, AppError.from(FakeHttpException(429)))
        assertEquals(AppError.UNKNOWN, AppError.from(FakeHttpException(500)))
    }

    @Test
    fun `anything else is unknown`() {
        assertEquals(AppError.UNKNOWN, AppError.from(IllegalStateException("odd page")))
        assertEquals(AppError.UNKNOWN, AppError.from(RuntimeException("Track 429 not found")))
    }
}
