package dev.lelonio.square.core

/**
 * The one shape anything the app loads is in.
 *
 * Every page used to carry its own `loading` flag, its own idea of empty and
 * its own error string, and they disagreed: one page kept what it had when a
 * refresh failed, the next one swapped it for an error. This is what they all
 * read now, and the rule it carries is the important part: content that is on
 * screen stays on screen. A refresh that fails is [Content] with an [error],
 * never a [Failed].
 */
sealed interface LoadState<out T> {

    /** Nothing to show yet, and nothing kept from before. */
    data object Loading : LoadState<Nothing>

    /**
     * Something to show.
     *
     * @param refreshing a newer copy is being asked for; what is here is what
     *   was kept from the last time.
     * @param error why the last refresh did not replace it, if it did not.
     */
    data class Content<out T>(
        val value: T,
        val refreshing: Boolean = false,
        val error: AppError? = null,
    ) : LoadState<T>

    /** Asked for and answered: there is nothing. */
    data object Empty : LoadState<Nothing>

    /** Nothing kept, and the asking failed. */
    data class Failed(val error: AppError) : LoadState<Nothing>
}

/** What there is to draw, whichever state it came in. */
val <T> LoadState<T>.valueOrNull: T?
    get() = (this as? LoadState.Content<T>)?.value
