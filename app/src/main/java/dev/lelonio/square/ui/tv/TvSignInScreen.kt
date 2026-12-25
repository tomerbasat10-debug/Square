package dev.lelonio.square.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import dev.lelonio.square.R
import dev.lelonio.square.auth.SpotifyPairing
import dev.lelonio.square.ui.onboarding.ListDivider
import dev.lelonio.square.ui.onboarding.ListStep
import dev.lelonio.square.ui.onboarding.PrimaryButton
import dev.lelonio.square.ui.onboarding.Prose
import dev.lelonio.square.ui.onboarding.ProseText
import dev.lelonio.square.ui.onboarding.SetupScaffold
import dev.lelonio.square.ui.onboarding.StepHeader
import dev.lelonio.square.ui.onboarding.setupCard
import dev.lelonio.square.ui.player.qrOf
import dev.lelonio.square.ui.theme.Ink

/** How to sign in to Spotify on a television: [code] to point a phone at, or to type. See [SpotifyPairing]. */
@Composable
fun TvSignInScreen(code: SpotifyPairing.Code, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    SetupScaffold(
        top = {},
        primary = { PrimaryButton(stringResource(R.string.cancel), onClick = onCancel) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(36.dp),
        ) {
            Column(Modifier.weight(1f)) {
                StepHeader(stringResource(R.string.tv_sign_in_title))
                ProseText(stringResource(R.string.tv_sign_in_intro))
                Column(Modifier.padding(top = 20.dp).setupCard()) {
                    ListStep(1, stringResource(R.string.tv_sign_in_step_1))
                    ListDivider()
                    ListStep(2, stringResource(R.string.tv_sign_in_step_2))
                    ListDivider()
                    ListStep(3, stringResource(R.string.tv_sign_in_step_3)) {
                        Text(
                            "${code.page}  ·  ${code.code}",
                            style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr),
                            fontWeight = FontWeight.SemiBold,
                            color = Ink,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = Ink, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.tv_sign_in_waiting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Prose,
                    )
                }
            }
            remember(code) { qrOf(code.link) }?.let { qr ->
                Image(
                    bitmap = qr,
                    contentDescription = code.link,
                    // Its squares stay squares: smoothed, a camera across the
                    // room has less to go by.
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(24.dp))
                        // The quiet margin a camera needs around it.
                        .padding(22.dp)
                        .size(216.dp),
                )
            }
        }
    }
}
