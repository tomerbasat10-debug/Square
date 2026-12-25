package dev.lelonio.square.ui.tv

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/**
 * Whether this is a television.
 *
 * One app for phones and televisions: everything the big screen and the remote
 * need asks here, and answers nothing on a phone. Every modifier in this
 * package returns what it was given when [active] is false, so a phone lays
 * out, draws and focuses exactly as it did without them.
 */
object Tv {
    /** Set once, as the process starts, before anything is composed. */
    var active: Boolean = false
        private set

    fun detect(context: Context) {
        val mode = context.getSystemService(UiModeManager::class.java)?.currentModeType
        active = mode == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
}
