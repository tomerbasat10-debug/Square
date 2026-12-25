package dev.lelonio.square.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import dev.lelonio.square.R
import kotlinx.coroutines.delay

/** What a button says, and what a press of it does; see [tvSure]. */
class TvSure(val label: String, val press: () -> Unit)

/**
 * Something that costs a sign-in to undo, pressed twice on a television: a
 * remote pressed once too often, on the button beside "Retry", signed the
 * listener out, and signing back in takes a phone.
 */
@Composable
fun tvSure(label: String, act: () -> Unit): TvSure {
    if (!Tv.active) return TvSure(label, act)
    val latest by rememberUpdatedState(act)
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(asked) {
        if (!asked) return@LaunchedEffect
        delay(SURE_MS)
        asked = false
    }
    return TvSure(if (asked) stringResource(R.string.tv_sure, label) else label) {
        if (asked) latest()
        asked = !asked
    }
}

/** How long the second press is waited for. */
private const val SURE_MS = 5_000L
