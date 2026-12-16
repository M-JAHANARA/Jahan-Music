package com.jahanmusic.app.data

import android.content.Context

/**
 * Update and feedback state (Settings → به‌روزرسانی and امتیاز به برنامه).
 *
 * Kept in plain SharedPreferences, separately from [ThemePrefs] and the
 * DataStore-backed [Prefs], because these values must be readable
 * **synchronously** and **before the first frame** — the "an APK has already
 * been downloaded" state has to survive an app restart, and the pending-APK
 * path must be known the moment the Settings page opens so the button can
 * render as "Install App" rather than "Update Now".
 */
object UpdatePrefs {
    private const val NAME = "jahan_update"

    /** Version the user was on when a newer one was downloaded. */
    private const val KEY_PENDING_VERSION = "pending_version"

    /** Absolute path of the downloaded APK, valid until installed. */
    private const val KEY_PENDING_APK = "pending_apk"

    /** Version the update-success window has already been shown for. */
    private const val KEY_SHOWN_SUCCESS = "shown_success"

    /** When the background release check last ran (throttle). */
    private const val KEY_LAST_CHECK = "last_check_at"

    /** Version a "new version available" notification was already posted for. */
    private const val KEY_NOTIFIED_VERSION = "notified_version"

    /**
     * Version that was installed but whose success window has not been
     * confirmed yet. Read on every launch so the window survives the restart
     * the install itself causes.
     */
    private const val KEY_JUST_INSTALLED = "just_installed_version"

    /** Background checks run at most this often. */
    const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

    private fun sp(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    // ── A downloaded-but-not-yet-installed APK ─────────────────────────────
    /**
     * True when an APK has been downloaded but the user has not installed it
     * yet. The Settings button stays on "نصب برنامه" in this state, even across
     * restarts, so the update can never be silently lost.
     */
    fun hasPendingUpdate(context: Context): Boolean =
        !sp(context).getString(KEY_PENDING_APK, null).isNullOrBlank()

    fun pendingVersion(context: Context): String =
        sp(context).getString(KEY_PENDING_VERSION, "") ?: ""

    /** Path of the downloaded APK, or null if there is none. */
    fun pendingApkPath(context: Context): String? =
        sp(context).getString(KEY_PENDING_APK, null)?.takeIf { it.isNotBlank() }

    fun setPendingUpdate(context: Context, version: String, apkPath: String) {
        sp(context).edit()
            .putString(KEY_PENDING_VERSION, version)
            .putString(KEY_PENDING_APK, apkPath)
            .apply()
    }

    /** Called once the APK has been handed to the system installer. */
    fun clearPendingUpdate(context: Context) {
        sp(context).edit()
            .remove(KEY_PENDING_VERSION)
            .remove(KEY_PENDING_APK)
            .apply()
    }

    // ── "App updated successfully" window ───────────────────────────────────
    /** True when this window has already been acknowledged for [version]. */
    fun shownSuccessFor(context: Context, version: String): Boolean =
        sp(context).getString(KEY_SHOWN_SUCCESS, "") == version

    fun markSuccessShown(context: Context, version: String) {
        sp(context).edit().putString(KEY_SHOWN_SUCCESS, version).apply()
    }

    // ── Background release check ───────────────────────────────────────────
    /** True when [CHECK_INTERVAL_MS] has not elapsed since the last check. */
    fun checkRecently(context: Context): Boolean =
        System.currentTimeMillis() - sp(context).getLong(KEY_LAST_CHECK, 0L) <
            CHECK_INTERVAL_MS

    fun markChecked(context: Context) {
        sp(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    /** True when a notification for [version] has already been posted. */
    fun notifiedFor(context: Context, version: String): Boolean =
        sp(context).getString(KEY_NOTIFIED_VERSION, "") == version

    fun markNotified(context: Context, version: String) {
        sp(context).edit().putString(KEY_NOTIFIED_VERSION, version).apply()
    }

    // ── "App updated successfully" window ───────────────────────────────────
    /**
     * Records that [version] has just been installed. The success window is
     * raised on the next launch — the install restarts the app, so this is
     * the only way to remember that it happened.
     */
    fun markJustInstalled(context: Context, version: String) {
        sp(context).edit().putString(KEY_JUST_INSTALLED, version).apply()
    }

    /**
     * Version waiting to be confirmed, or null when there is nothing to
     * celebrate. The window stays up until [confirmSuccess] is called, so it
     * cannot be lost by backing out of Settings.
     */
    fun pendingSuccess(context: Context): String? =
        sp(context).getString(KEY_JUST_INSTALLED, null)?.takeIf { it.isNotBlank() }

    /** Called when the user presses تأیید on the success window. */
    fun confirmSuccess(context: Context) {
        sp(context).edit().remove(KEY_JUST_INSTALLED).apply()
    }
}