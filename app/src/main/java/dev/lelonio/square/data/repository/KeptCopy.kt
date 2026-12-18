package dev.lelonio.square.data.repository

import dev.lelonio.square.core.AppError
import dev.lelonio.square.core.LoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * One value kept on disk between starts, so a page can open on it.
 *
 * Reads and writes are quiet: a copy that cannot be read is no copy, and one
 * that cannot be written only costs the next start its head start.
 */
class KeptCopy<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    private val io: CoroutineDispatcher,
) {
    suspend fun read(): T? = withContext(io) {
        runCatching { json.decodeFromString(serializer, file.readText()) }.getOrNull()
    }

    suspend fun write(value: T) {
        withContext(io) {
            runCatching {
                // Written beside and moved over, so a process killed mid-write
                // leaves the old copy rather than half of a new one.
                val partial = File(file.parentFile, file.name + ".part")
                partial.writeText(json.encodeToString(serializer, value))
                if (!partial.renameTo(file)) {
                    file.delete()
                    partial.renameTo(file)
                }
            }
        }
    }

    /** Not suspending, so a sign-out has done it before it returns. */
    fun delete() {
        file.delete()
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/**
 * The one way a kept value is loaded.
 *
 * The kept copy first, at once, marked as refreshing; then [fetch], bounded by
 * [timeoutMs]. A fresh answer replaces the copy on screen and on disk. A
 * failure leaves the kept copy where it is, with the reason beside it, and is
 * only [LoadState.Failed] when there was nothing kept to show.
 */
fun <T> KeptCopy<T>.load(timeoutMs: Long, fetch: suspend () -> T): Flow<LoadState<T>> = flow {
    val kept = read()
    emit(if (kept != null) LoadState.Content(kept, refreshing = true) else LoadState.Loading)
    val fresh = try {
        withTimeout(timeoutMs) { fetch() }
    } catch (e: TimeoutCancellationException) {
        emit(fallback(kept, AppError.TIMED_OUT))
        return@flow
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emit(fallback(kept, AppError.from(e)))
        return@flow
    }
    write(fresh)
    emit(LoadState.Content(fresh))
}

private fun <T> fallback(kept: T?, error: AppError): LoadState<T> =
    if (kept != null) LoadState.Content(kept, error = error) else LoadState.Failed(error)
