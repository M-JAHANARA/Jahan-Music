package com.jahanmusic.app.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jahanmusic.app.data.UpdatePrefs
import com.jahanmusic.app.ui.theme.AccentPurple
import com.jahanmusic.app.ui.theme.TextPrimary
import com.jahanmusic.app.ui.theme.TextSecondary
import com.jahanmusic.app.update.ReleaseInfo
import com.jahanmusic.app.update.UpdateChecker
import kotlinx.coroutines.launch

/** What the update window is currently doing. */
private enum class UpdateStage {
    Checking,     // request in flight
    UpToDate,     // newest release is this build
    Available,    // newer release found, notes on screen
    Downloading,  // APK streaming in
    Downloaded,   // APK on disk, waiting for Install
    Installing,   // handed to the system installer
    Failed        // something went wrong, message under the button
}

/**
 * Settings → به‌روزرسانی.
 *
 * Opens on a check (the row's icon spins while it runs), then shows the new
 * version, its release notes inside the same glowing table the star rating
 * uses, and one button that walks **Update Now → downloading → Install App**
 * and stays on "Install App" until the update is actually installed, even
 * across restarts. Every failure is reported under that button.
 */
@Composable
internal fun UpdateDialog(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(UpdateStage.Checking) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }

    val current = remember { UpdateChecker.currentVersion(context) }

    /** Runs the release query. Silent on failure — the window says it. */
    fun check() {
        stage = UpdateStage.Checking
        error = null
        scope.launch {
            val found = UpdateChecker.fetchLatestRelease()
            if (found == null) {
                stage = UpdateStage.Failed
                error = "بررسی به‌روزرسانی ممکن نشد؛ اتصال اینترنت خود را بررسی کنید."
                return@launch
            }
            release = found
            stage = if (UpdateChecker.isNewer(found.version, current)) {
                UpdateStage.Available
            } else {
                UpdateStage.UpToDate
            }
        }
    }

    /**
     * Every time the window opens: if an APK was already downloaded it goes
     * straight back to "Install App", otherwise a fresh check runs. This is
     * what keeps the Install state alive across app restarts.
     */
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        error = null
        progress = 0f

        val pending = UpdatePrefs.pendingApkPath(context)
        if (pending != null && UpdatePrefs.hasPendingUpdate(context)) {
            stage = UpdateStage.Downloaded
            release = release ?: ReleaseInfo(
                version = UpdatePrefs.pendingVersion(context),
                notes = "",
                apkUrl = null
            )
        } else {
            check()
        }
    }

    fun download(url: String, version: String) {
        stage = UpdateStage.Downloading
        error = null
        progress = 0f
        scope.launch {
            try {
                val file = UpdateChecker.downloadApk(context, url) {
                    progress = it
                }
                UpdatePrefs.setPendingUpdate(context, version, file.absolutePath)
                stage = UpdateStage.Downloaded
            } catch (t: Throwable) {
                stage = UpdateStage.Failed
                error = "دانلود به‌روزرسانی ناتمام ماند؛ دوباره تلاش کنید."
            }
        }
    }

    fun install() {
        val path = UpdatePrefs.pendingApkPath(context)
        if (path == null) {
            stage = UpdateStage.Failed
            error = "فایل به‌روزرسانی پیدا نشد؛ لطفاً دوباره دانلود کنید."
            return
        }
        stage = UpdateStage.Installing
        error = null
        val ok = UpdateChecker.installApk(context, java.io.File(path))
        if (ok) {
            // The installer takes over from here; remember the version so the
            // "updated successfully" window can greet the next launch.
            UpdatePrefs.markJustInstalled(context, UpdatePrefs.pendingVersion(context))
        } else {
            stage = UpdateStage.Failed
            error = "نصب برنامه ممکن نشد؛ لطفاً دوباره تلاش کنید."
        }
    }

    SettingsWindow(visible = visible, onDismiss = onDismiss) {
        WindowHeader(title = "به‌روزرسانی برنامه", onClose = onDismiss)
        Spacer(Modifier.height(WindowVGap))

        // ── Version, centred under the title ─────────────────────────────
        val shownVersion = release?.version
            ?: UpdatePrefs.pendingVersion(context).ifBlank { current }
        Text(
            text = "نسخه $shownVersion",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = AccentPurple,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(WindowVGap))

        // ── Release notes, in the same glowing table as the star rating ──
        when (stage) {
            UpdateStage.Checking -> CenteredNote("در حال بررسی نسخه جدید…")

            UpdateStage.UpToDate -> CenteredNote(" برنامه شما به‌روز است.")

            UpdateStage.Failed -> CenteredNote("بررسی نسخه جدید انجام نشد.")

            else -> GlowPanel(
                modifier = Modifier.fillMaxWidth(),
                glowAlpha = 0.26f
            ) {
                val notes = release?.notes.orEmpty()
                val bullets = parseBullets(notes)
                if (bullets.isEmpty()) {
                    Text(
                        text = "تغییرات این نسخه ثبت نشده است.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                )
                } else {
                    bullets.forEach { line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "•",
                                fontSize = 13.sp,
                                color = AccentPurple
                            )
                            Text(
                                text = line,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(WindowVGap))

        // ── Download progress, directly above the button ─────────────────
        if (stage == UpdateStage.Downloading) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x1FFFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(AccentPurple, AccentPurple.copy(alpha = 0.6f))
                                )
                            )
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(WindowVGap))
        }

        // ── The one button, walking through its states ───────────────────
        val label = when (stage) {
            UpdateStage.Checking -> "در حال بررسی…"
            UpdateStage.UpToDate -> "به‌روز هستید"
            UpdateStage.Available -> "به‌روزرسانی"
            UpdateStage.Downloading -> "در حال دانلود…"
            UpdateStage.Downloaded -> "نصب برنامه"
            UpdateStage.Installing -> "در حال نصب…"
            UpdateStage.Failed -> "تلاش دوباره"
        }
        val enabled = stage == UpdateStage.Available ||
            stage == UpdateStage.Downloaded ||
            stage == UpdateStage.Failed
        val background = when (stage) {
            // Grey once the installer has been handed the file, and it stays
            // grey until the update is really installed.
            UpdateStage.Installing -> Color(0xFF4A4A5A)
            UpdateStage.Downloaded -> AccentPurple
            else -> AccentPurple.copy(alpha = 0.85f)
        }

        WindowPrimaryButton(
            text = label,
            enabled = enabled && stage != UpdateStage.Installing,
            background = background
        ) {
            when (stage) {
                UpdateStage.Available -> release?.apkUrl?.let { url ->
                    download(url, release!!.version)
                } ?: run {
                    stage = UpdateStage.Failed
                    error = "فایل به‌روزرسانی در این نسخه منتشر نشده است."
                }

                UpdateStage.Downloaded -> install()
                UpdateStage.Failed -> check()
                else -> Unit
            }
        }

        // ── Failures stay inside the window, under the button ────────────
        WindowError(error)
    }
}

/** One-line status used while checking / when already current. */
@Composable
private fun CenteredNote(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Turns a release body into bullet lines: existing `-` / `*` / `•` markers
 * are stripped, and any other non-blank line becomes a bullet of its own, so
 * notes written either way render as one list.
 */
private fun parseBullets(notes: String): List<String> =
    notes.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { line ->
            when {
                line.startsWith("- ") || line.startsWith("* ") ||
                    line.startsWith("• ") -> line.substring(2).trim()
                else -> line
            }
        }
        .filter { it.isNotEmpty() }
