package dev.lelonio.square.ui.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.lelonio.square.R
import dev.lelonio.square.ui.player.qrOf

/**
 * A link on a television, which has no browser to open it: shown as a code for
 * the phone. Everything in the app that opens a page asks [LocalUriHandler].
 */
@Composable
fun TvLinks(content: @Composable () -> Unit) {
    if (!Tv.active) {
        content()
        return
    }
    var link by remember { mutableStateOf<String?>(null) }
    val handler = remember {
        object : UriHandler {
            override fun openUri(uri: String) {
                link = uri
            }
        }
    }
    CompositionLocalProvider(LocalUriHandler provides handler, content = content)
    link?.let { TvLink(it) { link = null } }
}

@Composable
private fun TvLink(link: String, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val here = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { here.requestFocus() } }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF101012).copy(alpha = 0.94f))
                // OK closes it as back does: there is nothing else to press.
                .tvOnKey(Key.DirectionCenter) { onClose(); true }
                .tvOnKey(Key.Enter) { onClose(); true }
                .focusRequester(here)
                .focusable(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.tv_link),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                remember(link) { qrOf(link) }?.let { qr ->
                    Image(
                        bitmap = qr,
                        contentDescription = link,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .background(Color.White, RoundedCornerShape(24.dp))
                            .padding(22.dp)
                            .size(216.dp),
                    )
                }
                Text(
                    link.removePrefix("https://"),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.66f),
                    modifier = Modifier.widthIn(max = 560.dp),
                )
            }
        }
    }
}
