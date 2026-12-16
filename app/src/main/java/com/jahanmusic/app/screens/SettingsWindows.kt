package com.jahanmusic.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jahanmusic.app.ui.theme.AccentPurple
import com.jahanmusic.app.ui.theme.TextPrimary
import com.jahanmusic.app.ui.theme.TextSecondary

// ═════════════════════════════════════════════════════════════════════════
//  Shared window chrome for every Settings dialog
//
//  Rhythm rules, applied to all three windows:
//    · one horizontal inset for every element (page titles excepted)
//    · one vertical gap between every element, top and bottom alike
//    · page titles are centred; everything else keeps the same side margins
//    · failures are rendered inside the window, directly under its button
// ═════════════════════════════════════════════════════════════════════════

/** Side margin every element inside a window shares. */
internal val WindowHPadding = 20.dp

/** Vertical gap between every element, from the first row to the last. */
internal val WindowVGap = 14.dp

/**
 * A centred window that sizes itself from the screen: it always keeps a
 * distance from every side and scrolls if the content is taller than that.
 */
@Composable
internal fun SettingsWindow(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .heightIn(max = maxHeight - 56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xF21A1A2E))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x30FFFFFF), Color(0x0BFFFFFF))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color(0x44FFFFFF), Color(0x14FFFFFF))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
                    .padding(horizontal = WindowHPadding, vertical = 20.dp)
                    .verticalScroll(rememberScrollState()),
                content = content
            )
        }
    }
}

/**
 * Top row of a window: the page title sits dead centre, the close button on
 * the visual left (the window is used inside the RTL settings screen).
 */
@Composable
internal fun WindowHeader(title: String, onClose: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(30.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x1AFFFFFF))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("✕", fontSize = 13.sp, color = TextSecondary)
        }
    }
}

/**
 * The primary button of a window. Its label lives in [text] so callers can
 * swap it for a success / progress message and animate the change.
 */
@Composable
internal fun WindowPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Color = AccentPurple,
    onClick: () -> Unit
) {
    // A short pop whenever the label changes, so "submitted" / "install"
    // states announce themselves instead of snapping in.
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "buttonPop"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) background else Color(0xFF4A4A5A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) Color.White else Color(0xFF9A9AA8)
        )
    }
}

/**
 * A panel with the app's accent glowing up from its bottom edge, fading to
 * transparent at the top — the same lighting the star table and the update
 * notes table are built on.
 */
@Composable
internal fun GlowPanel(
    modifier: Modifier = Modifier,
    corner: RoundedCornerShape = RoundedCornerShape(18.dp),
    glowAlpha: Float = 0.30f,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape = corner)
            .background(
                Brush.verticalGradient(
                    // top → bottom: nothing, then the accent warming in
                    listOf(
                        Color.Transparent,
                        AccentPurple.copy(alpha = 0.06f),
                        AccentPurple.copy(alpha = glowAlpha)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color(0x22FFFFFF), AccentPurple.copy(alpha = 0.45f))
                ),
                shape = corner
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        content = content
    )
}

/** Small right-aligned caption used above every field. */
@Composable
internal fun WindowCaption(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = TextSecondary,
        textAlign = TextAlign.End,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Error slot. Rendered in the window, right under the button it belongs to,
 * so a failed submit or a failed download never leaves the dialog.
 */
@Composable
internal fun WindowError(message: String?) {
    if (message.isNullOrBlank()) return
    Text(
        text = message,
        fontSize = 12.sp,
        color = Color(0xFFFF8A80),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    )
}

// ═════════════════════════════════════════════════════════════════════════
//  1. Default tab
// ═════════════════════════════════════════════════════════════════════════

/**
 * Settings → تب پیش‌فرض: pick which bottom-nav tab the app opens on.
 *
 * Three rows, right-aligned like the ⋮ window; the chosen one is tinted with
 * the accent and carries a checkmark. The choice is written straight to
 * [com.jahanmusic.app.data.ThemePrefs] and read back at every cold start.
 */
@Composable
internal fun DefaultTabDialog(
    visible: Boolean,
    currentTab: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsWindow(visible = visible, onDismiss = onDismiss) {
        WindowHeader(title = "تب پیش‌فرض", onClose = onDismiss)
        Spacer(Modifier.height(WindowVGap))

        val labels = listOf("خانه", "آهنگ‌ها", "آلبوم‌ها")
        labels.forEachIndexed { index, label ->
            val selected = index == currentTab
            // A gentle slide-in per row so the list reads as one list.
            val alpha by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(220),
                label = "tabRow"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { this.alpha = alpha }
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) AccentPurple.copy(alpha = 0.28f)
                        else Color(0x14FFFFFF)
                    )
                    .border(
                        1.dp,
                        if (selected) AccentPurple else Color(0x1FFFFFFF),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) TextPrimary else TextSecondary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
                Spacer(Modifier.width(10.dp))
                // Checkmark only on the chosen tab
                AnimatedVisibility(visible = selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "انتخاب شده",
                        tint = AccentPurple,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (index != labels.lastIndex) Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(WindowVGap))
        WindowPrimaryButton(text = "تأیید") { onDismiss() }
    }
}
