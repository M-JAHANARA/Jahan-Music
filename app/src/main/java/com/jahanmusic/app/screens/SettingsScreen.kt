package com.jahanmusic.app.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jahanmusic.app.components.MiuixNavigationBar
import com.jahanmusic.app.components.glassCard
import com.jahanmusic.app.ui.theme.*

/**
 * Settings rebuilt to match setting.png:
 * - header: back arrow FIRST at the top-left, then the page name
 * - six glass cards, each with a purple-gradient icon tile on the RIGHT
 *   (RTL) and title + subtitle to its left, in this order:
 *   appearance → language → default tab → rate → update → version
 * - the card list stops above the floating player/menu chrome.
 *
 * Three of those cards open a window built on the same chrome as the ⋮
 * window on the playback screen: the default-tab picker, the feedback form
 * and the update checker. The update card's icon spins while it checks, and
 * a background check that finds a newer release can raise the update window
 * from the notification (see [UpdateEvents]).
 */
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToAllSongs: () -> Unit = {},
    onNavigateToAlbums: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    showFooter: Boolean = true,
    // ── Window state, owned by MainTabsScreen ──────────────────────────
    // This page sits inside a HorizontalPager, and the floating glass nav
    // bar is drawn AFTER that pager — so anything overlayed here would land
    // underneath the chrome and its buttons would be unreachable. The three
    // windows are therefore composed by MainTabsScreen, above the chrome,
    // and this page only asks for them.
    defaultTab: Int = 0,
    updateWindowOpen: Boolean = false,
    onOpenDefaultTab: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
    onOpenUpdate: () -> Unit = {}
) {
    var selectedNavIndex by remember { mutableIntStateOf(3) }

    // The Updates row's icon spin itself lives in SettingCard, driven by
    // [updateWindowOpen] — no animation is run here.

    val defaultTabLabel = listOf("خانه", "آهنگ‌ها", "آلبوم‌ها")
        .getOrElse(defaultTab) { "خانه" }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(containerColor = Color.Transparent,
            contentColor = TextPrimary,
            bottomBar = {
                if (showFooter) {
                MiuixNavigationBar(
                    selectedIndex = selectedNavIndex,
                    onItemSelected = { index ->
                        selectedNavIndex = index
                        when (index) {
                            0 -> onNavigateToHome()
                            1 -> onNavigateToAllSongs()
                            2 -> onNavigateToAlbums()
                        }
                    }
                )
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            ) {
                // Header: back arrow FIRST at the top-left, then the page name
                // (Row forced LTR so the arrow is on the left, like the others)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                    }
                    Text(
                        text = "تنظیمات",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                }

                // The six cards from setting.png (scrollable on small screens;
                // bottom inset keeps the last card above the floating chrome)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = SettingsBottomInset)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingCard(Icons.Default.Palette, "تنظیمات ظاهری", "تغییر تم، رنگ‌ها و ظاهر برنامه", onClick = onNavigateToAppearance)
                    SettingCard(Icons.Default.Translate, "زبان", "انتخاب زبان برنامه")
                    SettingCard(
                        Icons.Default.GridView, "تب پیش‌فرض",
                        "شروع برنامه روی «$defaultTabLabel»",
                        onClick = onOpenDefaultTab
                    )
                    SettingCard(
                        Icons.Default.Star, "امتیاز به برنامه",
                        "با حمایت شما، بهتر میشویم",
                        onClick = onOpenFeedback
                    )
                    SettingCard(
                        Icons.Default.Sync, "به روزرسانی",
                        "بررسی و نصب نسخه جدید",
                        spinning = updateWindowOpen,
                        onClick = onOpenUpdate
                    )
                    SettingCard(Icons.Default.Info, "نسخه فعلی", "v1.2.8")
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

/**
 * Settings → به‌روزرسانی, first launch after an install: one centred line
 * and a confirm button in the accent's own shade.
 *
 * Composed by MainTabsScreen (like the other three windows) so it draws
 * above the floating chrome.
 */
@Composable
internal fun UpdateSuccessDialog(version: String?, onConfirm: () -> Unit) {
    SettingsWindow(visible = version != null, onDismiss = onConfirm) {
        WindowHeader(title = "به‌روزرسانی برنامه", onClose = onConfirm)
        Spacer(Modifier.height(WindowVGap))
        Text(
            text = "برنامه با موفقیت به‌روزرسانی شد.",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (!version.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "نسخه $version",
                fontSize = 13.sp,
                color = AccentPurple,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(WindowVGap))
        WindowPrimaryButton(text = "تأیید", background = AccentPurple.copy(alpha = 0.85f)) {
            onConfirm()
        }
    }
}

/**
 * One settings card from setting.png: glass card with a purple-gradient
 * rounded-square icon tile on the right (RTL first child), title + subtitle
 * right-aligned next to it.
 *
 * @param spinning keeps the icon turning — used by the Updates row while its
 *                 update check is running.
 */
@Composable
private fun SettingCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    spinning: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    // Only the Updates row ever spins, and only while its window is open —
    // every other card keeps a static icon. The animation is created inside
    // the branch, so a resting card runs none at all.
    //
    // It must NOT be built as `infiniteRepeatable(tween(0))`: Compose rejects
    // a zero-duration infinite animation outright with an
    // IllegalArgumentException, which killed the app the moment this page
    // was composed.
    val rotation = if (spinning) {
        rememberInfiniteTransition(label = "cardSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "cardRotation"
        ).value
    } else {
        0f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .glassCard(RoundedCornerShape(18.dp))
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Purple-gradient icon tile (light violet → deep purple, like the image)
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFB98CFF), Color(0xFF7A3FD0))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                title,
                tint = Color.White,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, fontSize = 13.sp, color = TextSecondary)
        }
    }
}
