package dev.lelonio.square.ui.player

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.ShadowLooper

/** Which output the delay of the words belongs to. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [34])
class LyricsOutputTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val music = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
    private fun device(type: Int) = AudioDeviceInfoBuilder.newBuilder().setType(type).build()

    /** As on a real one: the headphones are announced, and the music moved to them after. */
    @Test fun `headphones are followed once the music is on them`() {
        val audio = shadowOf(
            ApplicationProvider.getApplicationContext<android.app.Application>().getSystemService(AudioManager::class.java),
        )
        val television = device(AudioDeviceInfo.TYPE_HDMI)
        val headphones = device(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        audio.setAudioDevicesForAttributes(music, com.google.common.collect.ImmutableList.of(television))
        var seen: AudioOutput? = null
        compose.setContent { seen = rememberAudioOutput() }
        compose.waitForIdle()
        assertEquals("phone", seen?.key)

        audio.addOutputDevice(headphones, true)
        compose.waitForIdle()
        audio.setAudioDevicesForAttributes(music, com.google.common.collect.ImmutableList.of(headphones))
        ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS)
        compose.waitForIdle()
        assertEquals("bt", seen?.key?.substringBefore(':'))
    }
}
