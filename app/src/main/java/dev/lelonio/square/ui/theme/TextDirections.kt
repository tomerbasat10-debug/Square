package dev.lelonio.square.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * In Hebrew or Arabic, each text in its own direction.
 *
 * The page's direction was every text's: "50 Cent" read "Cent 50" and an
 * English sentence had its full stop before it. What it says decides now, and
 * it stays on the side of the page it was on.
 *
 * The lyrics take theirs back off: they work with the direction of the song.
 */
@Composable
internal fun ownDirections(base: Typography): Typography {
    if (LocalLayoutDirection.current != LayoutDirection.Rtl) return base
    return remember(base) {
        base.copy(
            displayLarge = base.displayLarge.own(),
            displayMedium = base.displayMedium.own(),
            displaySmall = base.displaySmall.own(),
            headlineLarge = base.headlineLarge.own(),
            headlineMedium = base.headlineMedium.own(),
            headlineSmall = base.headlineSmall.own(),
            titleLarge = base.titleLarge.own(),
            titleMedium = base.titleMedium.own(),
            titleSmall = base.titleSmall.own(),
            bodyLarge = base.bodyLarge.own(),
            bodyMedium = base.bodyMedium.own(),
            bodySmall = base.bodySmall.own(),
            labelLarge = base.labelLarge.own(),
            labelMedium = base.labelMedium.own(),
            labelSmall = base.labelSmall.own(),
        )
    }
}

private fun TextStyle.own() = copy(textDirection = TextDirection.Content, textAlign = TextAlign.Right)

/** The same for a style that does not come from the theme. */
@Composable
internal fun TextStyle.ownDirection(): TextStyle =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) own() else this

/**
 * The side of the page a text starts on, or with [end] the other one. Start and
 * End are the text's own sides, and an English text's are not a Hebrew page's.
 */
@Composable
internal fun pageSide(end: Boolean = false): TextAlign =
    if ((LocalLayoutDirection.current == LayoutDirection.Rtl) != end) TextAlign.Right else TextAlign.Left

/** An arrow that says back or onward, turned to where that is on a page read from the right. */
@Composable
fun Modifier.turnsWithPage(): Modifier =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f) else this

/**
 * A song's transport and its bar, which run from the left in every language: on
 * a page read from the right their places swapped and their icons did not, and
 * "next" stood on the left pointing right, at pause.
 */
@Composable
fun Transport(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
