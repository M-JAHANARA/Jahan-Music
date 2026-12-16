package com.jahanmusic.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.jahanmusic.app.MainActivity
import com.jahanmusic.app.R
import com.jahanmusic.app.data.UpdatePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Repository whose GitHub **Releases** page is the update source. */
private const val REPO = "M-JAHANARA/Jahan-Music"
private const val API = "https://api.github.com/repos/$REPO/releases/latest"
private const val CHANNEL_ID = "jahan_updates"
private const val NOTIFICATION_ID = 4218

/**
 * One published release, already trimmed down to what the update window needs.
 *
 * @property version normalised version, e.g. `"1.2.8"` (no leading `v`)
 * @property notes   the release body, shown as the bulleted change list
 * @property apkUrl  direct URL of the APK asset, when the release carries one
 */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?
)

/**
 * Everything the update feature needs: query the Releases page, compare
 * versions, download the APK with progress, hand it to the system installer,
 * and post the background "new version" notification.
 *
 * Network work runs on [Dispatchers.IO]; callers in Compose should wrap these
 * in a `rememberCoroutineScope()`.
 */
object UpdateChecker {

    // ── Version helpers ─────────────────────────────────────────────────────
    /** `"v1.2.8-beta.1"` → `[1, 2, 8]` — non-numeric segments are dropped. */
    private fun parts(version: String): List<Int> =
        version.trim()
            .removePrefix("v").removePrefix("V")
            .split('.', '-', '+')
            .mapNotNull { it.toIntOrNull() }

    /** True when [latest] is a higher version than [current]. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parts(latest)
        val b = parts(current)
        if (a.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** The version this build reports, read from the package manager. */
    fun currentVersion(context: Context): String = try {
        context.packageManager
            .getPackageInfo(context.packageName, 0)
            .versionName ?: ""
    } catch (_: Exception) {
        ""
    }

    // ── Release lookup ──────────────────────────────────────────────────────
    /**
     * Fetches the newest published release, or null when there is none, the
     * request fails, or the device is offline. Never throws.
     */
    suspend fun fetchLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "JahanMusic")
            }
            if (conn.responseCode != 200) return@withContext null

            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name").ifBlank { json.optString("name") }
            if (tag.isBlank()) return@withContext null

            val apk = json.optJSONArray("assets")?.let { array ->
                (0 until array.length())
                    .map { array.getJSONObject(it) }
                    .firstOrNull {
                        it.optString("name").endsWith(".apk", ignoreCase = true) &&
                            it.optString("browser_download_url").isNotBlank()
                    }
                    ?.optString("browser_download_url")
            }

            ReleaseInfo(
                version = tag.trim().removePrefix("v").removePrefix("V"),
                notes = json.optString("body").trim(),
                apkUrl = apk?.takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ── Download ────────────────────────────────────────────────────────────
    /**
     * Streams the APK into the cache and reports progress as 0f..1f.
     * The file lands in `cache/updates/`, which is the only path the
     * FileProvider exposes.
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "JahanMusic-update.apk")
        if (target.exists()) target.delete()

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L

            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buffer).also { read = it } > 0) {
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            if (target.length() == 0L) throw IllegalStateException("empty download")
            onProgress(1f)
            target
        } catch (t: Throwable) {
            target.delete()
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    // ── Install ─────────────────────────────────────────────────────────────
    /**
     * Hands the downloaded file to the system installer. Returns false when
     * no activity will accept it (no installer, file missing) so the window
     * can show the error in place.
     */
    fun installApk(context: Context, file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK
                )
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    // ── Background check + notification ─────────────────────────────────────
    /**
     * Runs the check the app does on its own, without the user tapping
     * anything: throttled, silent on failure, and it only ever notifies once
     * per release. Tapping the notification opens Settings and raises the
     * update window directly (see [UpdateEvents]).
     */
    suspend fun backgroundCheck(context: Context) {
        if (UpdatePrefs.checkRecently(context)) return
        UpdatePrefs.markChecked(context)

        val latest = fetchLatestRelease() ?: return
        val current = currentVersion(context)
        if (!isNewer(latest.version, current)) return
        if (UpdatePrefs.notifiedFor(context, latest.version)) return

        postUpdateNotification(context, latest.version)
        UpdatePrefs.markNotified(context, latest.version)
    }

    private fun postUpdateNotification(context: Context, version: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "به‌روزرسانی برنامه",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        // Notifications can be switched off system-wide; posting anyway
        // throws on API 33+, so back out quietly.
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_UPDATE, true)
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("نسخه جدیدی موجود است")
            .setContentText("نسخه $version آماده دانلود است")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check above and here.
        }
    }
}

/**
 * A one-shot signal from the notification (or anywhere else) telling the
 * Settings page to open its update window as soon as it is on screen.
 */
object UpdateEvents {
    /** Set true to raise the update window; Settings consumes and clears it. */
    val pendingOpen = androidx.compose.runtime.mutableStateOf(false)
}
