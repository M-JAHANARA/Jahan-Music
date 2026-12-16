package com.jahanmusic.app

import android.app.Application
import com.jahanmusic.app.data.ThemePrefs
import com.jahanmusic.app.player.PlayerManager
import com.jahanmusic.app.update.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class JahanMusicApp : Application() {

    /** Own scope so the release check never ties into a screen's lifecycle. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        // Restore the saved theme (accent + wallpaper + blur) before first frame
        try { ThemePrefs.bootstrap(this) } catch (_: Exception) {}
        // Pre-create player on app start (Android 12+ safe)
        try { PlayerManager.getOrCreate(this) } catch (_: Exception) {}
        // Quiet, throttled look for a newer release — notifies only when one
        // exists, and only once per version.
        appScope.launch {
            try { UpdateChecker.backgroundCheck(this@JahanMusicApp) }
            catch (_: Exception) { }
        }
    }
}
