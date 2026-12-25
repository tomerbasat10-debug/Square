package dev.lelonio.square.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lelonio.square.data.CatalogArtist
import dev.lelonio.square.ui.tv.tvFocus

/**
 * The artists of a song, each a stop of the remote: a finger lands on the name
 * it wants in one line of text, and a remote has no finger. A name with no page
 * to go to is only read.
 */
@Composable
internal fun ArtistNames(
    artists: List<CatalogArtist>,
    modifier: Modifier = Modifier,
    onOpen: (uri: String, name: String) -> Unit,
) {
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        artists.forEachIndexed { index, artist ->
            val uri = artist.uri
            Text(
                if (index < artists.lastIndex && uri == null) "${artist.name}," else artist.name,
                style = MaterialTheme.typography.bodyMedium,
                color = GlassInkDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(
                        if (uri == null) {
                            Modifier
                        } else {
                            Modifier
                                .tvFocus(RoundedCornerShape(50), scale = 1f)
                                .clickable(interactionSource = null, indication = null) { onOpen(uri, artist.name) }
                        },
                    )
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}
