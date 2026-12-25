package dev.lelonio.square.data

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContributorLinkTest {
    private fun invite(link: String?) = SpotifyCreate.contributorInviteIn(link?.let(Uri::parse))

    @Test
    fun aPlaylistSharedToAddTo() = assertEquals(
        "spotify:playlist:37i9dQZF1DX4sWSpwq3LiO" to "abc",
        invite("https://open.spotify.com/playlist/37i9dQZF1DX4sWSpwq3LiO?pt=abc"),
    )

    /** Spotify's own scheme has no query to ask for, and Android throws when asked. */
    @Test
    fun aSpotifyUriIsNoInvitation() = assertNull(invite("spotify:playlist:37i9dQZF1DX4sWSpwq3LiO"))

    @Test
    fun anOrdinaryLinkIsNone() {
        assertNull(invite("https://open.spotify.com/playlist/37i9dQZF1DX4sWSpwq3LiO"))
        assertNull(invite(null))
    }
}
