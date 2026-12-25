package dev.lelonio.square.playback.stems

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import dev.lelonio.square.ui.tv.Tv
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The model that fills a small television box's memory is not one it is offered. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class StemsOfferedTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun start(television: Boolean, gigabytes: Double, saved: String? = null) {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, television)
        Tv.detect(context)
        shadowOf(context.getSystemService(ActivityManager::class.java)).setMemoryInfo(
            ActivityManager.MemoryInfo().apply { totalMem = (gigabytes * 1024 * 1024 * 1024).toLong() },
        )
        context.getSharedPreferences("stems", Context.MODE_PRIVATE).edit().putString("model", saved).commit()
        Stems.init(context)
    }

    @After fun phone() = start(television = false, gigabytes = 8.0)

    @Test fun `a small box has the light model, whatever was chosen before`() {
        start(television = true, gigabytes = 1.9, saved = "QUALITY")
        assertEquals(listOf(Stems.Choice.LIGHT), Stems.offered)
        assertEquals(Stems.Choice.LIGHT, Stems.choice.value)
        Stems.choose(Stems.Choice.QUALITY)
        assertEquals(Stems.Choice.LIGHT, Stems.choice.value)
    }

    @Test fun `a larger box has both`() {
        start(television = true, gigabytes = 3.8)
        assertEquals(Stems.Choice.QUALITY, Stems.choice.value)
        assertEquals(Stems.Choice.entries, Stems.offered)
    }

    @Test fun `a phone has what it always had, however small`() {
        start(television = false, gigabytes = 1.9)
        assertEquals(Stems.Choice.QUALITY, Stems.choice.value)
        assertEquals(Stems.Choice.entries, Stems.offered)
    }
}
