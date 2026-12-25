package dev.lelonio.square.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
 * `headlineSmall` is left out: it is the lyrics', which follow the page.
 */
@Composable
internal fun ownDirections(base: Typography): Typography {
    if (LocalLayoutDirection.current != LayoutDirection.Rtl) return base
    return remember(base) {
        fun TextStyle.own() = copy(textDirection = TextDirection.Content, textAlign = TextAlign.Right)
        base.copy(
            displayLarge = base.displayLarge.own(),
            displayMedium = base.displayMedium.own(),
            displaySmall = base.displaySmall.own(),
            headlineLarge = base.headlineLarge.own(),
            headlineMedium = base.headlineMedium.own(),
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
