package com.jahanmusic.app.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jahanmusic.app.ui.theme.AccentPurple
import com.jahanmusic.app.ui.theme.TextPrimary
import com.jahanmusic.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/** Maximum length of a feedback comment. */
private const val MAX_COMMENT = 500

/** Where a submitted comment lands, pre-filled, in the project's repo. */
private const val REPO = "M-JAHANARA/Jahan-Music"

/** Subject choices, right-to-left as they appear in one row. */
private val SUBJECTS = listOf(
    "پیشنهاد",
    "انتقاد",
    "گزارش باگ",
    "درخواست امکان",
    "سایر"
)

/**
 * Settings → امتیاز به برنامه.
 *
 * Layout, top to bottom, all sharing one side margin and one vertical gap:
 *   centred intro line · glowing star table · right-aligned "write your
 *   review" · comment field with a live 0/500 counter bottom-left ·
 *   right-aligned subject prompt · one row of subject chips · submit button ·
 *   error slot.
 *
 * Submitting opens the repo's issue form already filled in with the subject,
 * the star rating and the comment — no account or token is needed on the
 * app's side, and a failure to open the browser is reported in the window
 * itself rather than swallowed.
 */
@Composable
internal fun FeedbackDialog(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(SUBJECTS.first()) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }

    // Success state: the button rewrites itself, holds for a few seconds,
    // then returns to "ثبت بازخورد" with its original colour.
    LaunchedEffect(submitted) {
        if (submitted) {
            delay(3_200)
            submitted = false
        }
    }

    // Reset every time the window is reopened so a stale draft never shows.
    LaunchedEffect(visible) {
        if (visible) {
            rating = 0
            comment = ""
            subject = SUBJECTS.first()
            error = null
            submitted = false
        }
    }

    SettingsWindow(visible = visible, onDismiss = onDismiss) {
        WindowHeader(title = "امتیاز به برنامه", onClose = onDismiss)
        Spacer(Modifier.height(WindowVGap))

        // ── Centred intro ────────────────────────────────────────────────
        Text(
            text = "نظر خود را با ما به اشتراک بگذارید.",
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(WindowVGap))

        // ── Glowing star table ───────────────────────────────────────────
        GlowPanel(modifier = Modifier.fillMaxWidth(), glowAlpha = 0.26f) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (star in 1..5) {
                    StarButton(
                        filled = star <= rating,
                        onClick = { rating = star }
                    )
                    if (star != 5) Spacer(Modifier.width(10.dp))
                }
            }
        }

        Spacer(Modifier.height(WindowVGap))

        // ── "Write your review." ─────────────────────────────────────────
        WindowCaption("نظر خود را بنویسید.")

        Spacer(Modifier.height(8.dp))

        // ── Comment field with the 0/500 counter ─────────────────────────
        CommentField(
            value = comment,
            onChange = { comment = it.take(MAX_COMMENT) }
        )

        Spacer(Modifier.height(WindowVGap))

        // ── Subject prompt ───────────────────────────────────────────────
        WindowCaption("موضوع نظر شما چیست؟")

        Spacer(Modifier.height(8.dp))

        // ── Subject chips, one RTL row ───────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x0FFFFFFF))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
        ) {
            SUBJECTS.forEach { option ->
                SubjectChip(
                    label = option,
                    selected = option == subject,
                    modifier = Modifier.weight(1f),
                    onClick = { subject = option }
                )
            }
        }

        Spacer(Modifier.height(WindowVGap))

        // ── Submit (or the success message it becomes) ───────────────────
        WindowPrimaryButton(
            text = if (submitted) "نظر شما ثبت شد" else "ثبت بازخورد",
            background = if (submitted) AccentPurple.copy(alpha = 0.45f)
                         else AccentPurple.copy(alpha = 0.85f)
        ) {
            error = submitFeedback(
                context = context,
                subject = subject,
                rating = rating,
                comment = comment
            ) ?: run {
                submitted = true
                null
            }
        }

        // ── Failures stay inside the window, under the button ────────────
        WindowError(error)
    }
}

/**
 * Opens the repo's issue form with the subject, the star rating and the
 * comment already in place. Returns null on success or an error message to
 * show in the window.
 */
private fun submitFeedback(
    context: android.content.Context,
    subject: String,
    rating: Int,
    comment: String
): String? {
    val stars = buildString {
        repeat(5) { append(if (it < rating) "★" else "☆") }
    }

    // Subject line first, then the rating, then the comment — exactly the
    // order the release notes are written in.
    val body = buildString {
        appendLine(subject)
        appendLine("$stars ($rating/5)")
        appendLine()
        appendLine(comment.ifBlank { "—" })
    }

    val url = "https://github.com/$REPO/issues/new" +
        "?title=" + Uri.encode(subject) +
        "&body=" + Uri.encode(body) +
        "&labels=" + Uri.encode("feedback")

    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        null
    } catch (_: Exception) {
        "باز کردن صفحه بازخورد ممکن نشد؛ لطفاً اتصال اینترنت خود را بررسی کنید."
    }
}

/**
 * One of the five stars. Fills with the chosen accent and springs out a
 * little when selected, so tapping feels like a physical press.
 */
@Composable
private fun StarButton(filled: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (filled) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "starScale"
    )
    val tint by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = tween(200),
        label = "starFill"
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(
                AccentPurple.copy(alpha = 0.10f + 0.22f * tint)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "★",
            fontSize = 26.sp,
            color = AccentPurple.copy(alpha = 0.35f + 0.65f * tint)
        )
    }
}

/**
 * Comment box. The placeholder sits where the first line will, and the
 * `0/500` counter is pinned to the bottom-left of the field, its digits
 * easing up as the count grows and stopping dead at 500.
 */
@Composable
private fun CommentField(value: String, onChange: (String) -> Unit) {
    val count = value.length
    // The number glides rather than snapping, then pops once at the limit.
    val animatedCount by animateFloatAsState(
        targetValue = count.toFloat(),
        animationSpec = tween(160),
        label = "charCount"
    )
    val limitPop by animateFloatAsState(
        targetValue = if (count >= MAX_COMMENT) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "limitPop"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x14FFFFFF))
            .border(
                1.dp,
                if (count >= MAX_COMMENT) AccentPurple.copy(alpha = 0.7f)
                else Color(0x22FFFFFF),
                RoundedCornerShape(16.dp)
            )
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 26.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                color = TextPrimary,
                textAlign = TextAlign.Start,
                lineHeight = 20.sp
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(AccentPurple),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier
                .fillMaxWidth()
                .height(94.dp),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        Text(
                            text = "تجربه خود را با ما به اشتراک بگذارید.",
                            fontSize = 14.sp,
                            color = TextSecondary.copy(alpha = 0.7f)
                        )
                    }
                    inner()
                }
            }
        )

        // Bottom-left of the field, counter opposite the RTL text start.
        Text(
            text = "${animatedCount.toInt()}/$MAX_COMMENT",
            fontSize = 11.sp,
            fontWeight = if (count >= MAX_COMMENT) FontWeight.Bold
                         else FontWeight.Medium,
            color = if (count >= MAX_COMMENT) AccentPurple else TextSecondary,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .graphicsLayer { scaleX = limitPop; scaleY = limitPop }
        )
    }
}

/**
 * One subject. Smaller and quieter than the star tiles — same accent glow,
 * minimal footprint — with a fill-and-border snap when it becomes the
 * chosen subject.
 */
@Composable
private fun SubjectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val glow by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(180),
        label = "chipGlow"
    )

    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                AccentPurple.copy(alpha = 0.10f + 0.30f * glow)
            )
            .border(
                1.dp,
                AccentPurple.copy(alpha = 0.25f + 0.70f * glow),
                RoundedCornerShape(12.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
