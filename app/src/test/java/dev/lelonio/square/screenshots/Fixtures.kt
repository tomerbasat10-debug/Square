package dev.lelonio.square.screenshots

import dev.lelonio.square.data.CatalogPlaylist
import dev.lelonio.square.data.CatalogTrack

/**
 * Made-up content for the captures. No artwork URLs: nothing is fetched in a
 * test, so every picture shows its placeholder and every run is identical.
 */
object Fixtures {
    val playlists = listOf(
        CatalogPlaylist(uri = "spotify:user:me:collection", name = "Liked Songs", subtitle = "1,204 songs"),
        CatalogPlaylist(uri = "spotify:playlist:1", name = "Morning Run", subtitle = "Playlist · Tomer"),
        CatalogPlaylist(uri = "spotify:playlist:2", name = "Late Night Jazz", subtitle = "Playlist · Tomer"),
        CatalogPlaylist(uri = "spotify:album:3", name = "Blue Hours", subtitle = "Album · The Quiet Set"),
        CatalogPlaylist(uri = "spotify:playlist:4", name = "Focus", subtitle = "Playlist · Square"),
        CatalogPlaylist(uri = "spotify:artist:5", name = "Nova Lane", subtitle = "Artist", isArtist = true),
        CatalogPlaylist(uri = "spotify:playlist:6", name = "Road Trip 2026", subtitle = "Playlist · Tomer"),
    )

    val tracks = listOf(
        "Paper Planes" to "Nova Lane",
        "Glass Harbour" to "The Quiet Set",
        "Slow Motion" to "Avery Sun",
        "Northern Lights" to "Nova Lane",
        "Second Wind" to "Marlo",
        "Coastline" to "The Quiet Set",
        "Neon Rain" to "Kite Season",
        "Afterglow" to "Avery Sun",
    ).mapIndexed { i, (name, artist) ->
        CatalogTrack(
            uri = "spotify:track:t$i",
            name = name,
            artist = artist,
            album = "Album $i",
            durationMs = 180_000L + i * 7_000L,
        )
    }
}

/** Search results, new releases and the like, labelled with [kind]. */
fun Fixtures.items(kind: String) = listOf(
    "Blue Hours", "Paper Planes", "Static Bloom", "Night Drive", "Low Tide", "Small Hours",
).mapIndexed { i, title ->
    dev.lelonio.square.data.SearchItem(
        uri = "spotify:${kind.lowercase()}:i$i",
        title = title,
        subtitle = "$kind · Nova Lane",
        artworkUrl = null,
    )
}
