package dev.lelonio.square.ui.tv

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.fill.XCircle
import com.adamglin.phosphoricons.regular.MagnifyingGlass
import com.adamglin.phosphoricons.regular.Microphone
import dev.lelonio.square.R
import dev.lelonio.square.ui.theme.Ink

/**
 * What the bar's search field is to a thumb: the words, a microphone and the
 * cross that clears them, side by side at the top of the page.
 *
 * The field only becomes one you type in once it is pressed. A real text field
 * brings the keyboard up as soon as the remote passes over it, and a keyboard
 * covers half of a television.
 */
@Composable
fun TvSearchField(
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** What the remote lands on as its page opens. */
    first: Boolean = false,
    placeholder: String = stringResource(R.string.search_placeholder),
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var typing by remember { mutableStateOf(false) }
    // Which of the two is to have the focus as they change places.
    var handBack by remember { mutableStateOf(false) }
    val pane = remember { FocusRequester() }

    val ask = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
    // Not every box has something that listens.
    val listens = remember { ask.resolveActivity(context.packageManager) != null }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onQuery)
    }

    LaunchedEffect(typing) {
        if (!typing && handBack) {
            handBack = false
            runCatching { pane.requestFocus() }
        }
    }

    Row(
        modifier.fillMaxWidth().height(52.dp).tvRow(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (typing) {
            Pane {
                TypedField(query, onQuery) {
                    keyboard?.hide()
                    handBack = true
                    typing = false
                }
            }
        } else {
            Pane(
                Modifier
                    .focusRequester(pane)
                    .then(if (first) Modifier.tvFirst() else Modifier)
                    .tvFocus(CircleShape, scale = 1.02f)
                    .clip(CircleShape)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { typing = true },
            ) {
                Text(
                    query.ifEmpty { placeholder },
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink.copy(alpha = if (query.isEmpty()) 0.55f else 0.95f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (listens) {
            Round(PhosphorIcons.Regular.Microphone, stringResource(R.string.voice_search), { runCatching { voice.launch(ask) } })
        }
        if (query.isNotEmpty()) {
            Round(PhosphorIcons.Fill.XCircle, stringResource(R.string.clear), { onQuery("") })
        }
    }
}

@Composable
private fun RowScope.Pane(modifier: Modifier = Modifier, words: @Composable () -> Unit) {
    val ink = Ink
    Row(
        Modifier
            .weight(1f)
            .then(modifier)
            .height(52.dp)
            .background(ink.copy(alpha = 0.10f), CircleShape)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            PhosphorIcons.Regular.MagnifyingGlass,
            contentDescription = null,
            tint = ink.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp),
        )
        Box(Modifier.weight(1f)) { words() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypedField(query: String, onQuery: (String) -> Unit, onDone: () -> Unit) {
    val requester = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    var had by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    BackHandler(onBack = onDone)
    // The back that puts the keyboard away is the keyboard's own: the typing is
    // over with it, not a press later.
    val shown = WindowInsets.isImeVisible
    var wasShown by remember { mutableStateOf(false) }
    LaunchedEffect(shown) { if (shown) wasShown = true else if (wasShown) onDone() }
    BasicTextField(
        value = field,
        onValueChange = {
            field = it
            if (it.text != query) onQuery(it.text)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(color = Ink),
        cursorBrush = SolidColor(Ink),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused) had = true else if (had) onDone()
            },
    )
}

/** What dragging a row did, as a button at the end of it. */
@Composable
fun TvRowAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 12.dp)) { Round(icon, label, onClick, 44) }
}

@Composable
private fun Round(icon: ImageVector, label: String, onClick: () -> Unit) = Round(icon, label, onClick, 52)

@Composable
private fun Round(icon: ImageVector, label: String, onClick: () -> Unit, across: Int) {
    val ink = Ink
    Box(
        Modifier
            .tvFocus(CircleShape)
            .size(across.dp)
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.10f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = ink, modifier = Modifier.size(24.dp))
    }
}
