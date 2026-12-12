package com.jahanmusic.app.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jahanmusic.app.ui.theme.AccentMagenta
import com.jahanmusic.app.ui.theme.AccentPurple
import com.jahanmusic.app.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ─────────────────────────────────────────────────────────────────────────────
// Miuix (HyperOS) style navigation — ported from the KernelSU source-code
// (me/weishu/kernelsu/ui/component/miuix — FloatingBottomBar +
//  animation/DampedDragAnimation) onto the miuix-kmp design language
//  (top.yukonga.miuix.kmp — FloatingNavigationBar look: squircle floating
//  pill, drop shadow, icon+label items, damped drag selector).
// ─────────────────────────────────────────────────────────────────────────────

data class NavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: String
)

// Left-to-right order: home, songs, albums, settings (matches the swipeable pager)
val navItems = listOf(
    NavItem("خانه", Icons.Filled.Home, Icons.Outlined.Home, "home"),
    NavItem("آهنگ‌ها", Icons.Filled.MusicNote, Icons.Outlined.MusicNote, "songs"),
    NavItem("آلبوم‌ها", Icons.Filled.Album, Icons.Outlined.Album, "albums"),
    NavItem("تنظیمات", Icons.Filled.Settings, Icons.Outlined.Settings, "settings")
)

/** Corner radius of the floating bar (miuix squircle feel, HyperOS pill). */
private val BarCornerRadius = 24.dp
/** Corner radius of the traveling selector capsule. */
private val CapsuleCornerRadius = 17.dp

/**
 * Port of KernelSU's `me.weishu.kernelsu.ui.component.miuix.animation.
 * DampedDragAnimation`: the selector's position in tab space, driven by
 * damped rubber-band dragging with a spring settle.
 *
 * - [progress]  — the spring-animated selector position (in tabs).
 * - [drag]      — finger-driven position while dragging (null when released).
 * - [settleTo]  — animate onto a tab index (used by activateTab).
 * - [follow]    — the pager's live position; the selector tracks it until a
 *                 just-settled tab takes over and the pager catches up.
 */
internal class DampedDragAnimation {

    /** Spring-animated selector position in tab space (0 … tabCount-1). */
    var progress by mutableFloatStateOf(0f)
        internal set

    /** Target the spring chases — the pager position, or a settled tab. */
    var target by mutableFloatStateOf(0f)
        internal set

    /** Finger position in tab space while dragging; null when the finger is up. */
    var drag by mutableStateOf<Float?>(null)
        internal set

    /** Water stretch factor — the capsule elongates while it travels. */
    var stretch by mutableFloatStateOf(1f)
        internal set

    /** Tab the user just picked — wins over a stale pager position. */
    private var pending by mutableStateOf<Float?>(null)

    /**
     * Rubber-band damping applied to a raw finger offset, exactly like the
     * KernelSU floating bar: the capsule keeps tracking the finger but with
     * increasing resistance, so it never escapes the tab strip.
     */
    fun damp(raw: Float, min: Float, max: Float): Float = when {
        raw < min -> min + (raw - min) * 0.35f
        raw > max -> max + (raw - max) * 0.35f
        else -> raw
    }

    /** activateTab: the capsule springs onto a tab and holds it there. */
    fun settleTo(index: Float) {
        drag = null
        target = index
        pending = index
    }

    /**
     * The pager moved. While the capsule is holding a just-picked tab, keep
     * holding it until the pager catches up (no yank-back flash); afterwards
     * follow the pager live so content drags drive the selector.
     */
    fun follow(position: Float) {
        val held = pending
        if (held == null || abs(position - held) < 0.05f) {
            pending = null
            if (drag == null) target = position
        }
    }
}

/**
 * Miuix / HyperOS floating navigation bar.
 *
 * Floating squircle pill with a drop shadow (the FloatingNavigationBar look
 * from top.yukonga.miuix.kmp), icon + label items, and a selector capsule
 * that:
 * - slides between tabs with the damped spring ([DampedDragAnimation]),
 * - can be grabbed and dragged anywhere along the bar — it stretches like a
 *   drop of water and lands on the tab under the finger on release,
 * - follows the swipeable pager live when the content is dragged by hand.
 */
@Composable
fun MiuixNavigationBar(
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Live pager driving the selector; null = static (bar not attached to a pager). */
    followProgress: Float? = null,
) {
    // LTR: home left … settings right (matches the swipeable pager)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
        ) {
            val tabCount = navItems.size
            val density = LocalDensity.current

            // Tab cells live inside the bar's 4dp inner margins
            val cellWidth = (maxWidth - 8.dp) / tabCount
            val cellWidthPx = with(density) { cellWidth.toPx() }
            val cellMarginPx = with(density) { 4.dp.toPx() }

            val damper = remember(tabCount) { DampedDragAnimation() }
            // While the finger is up, the capsule chases the pager (or the
            // selected tab); while dragging, it chases the damped finger.
            if (damper.drag == null) {
                damper.follow(followProgress ?: selectedIndex.toFloat())
            }

            val animatedProgress by animateFloatAsState(
                targetValue = damper.drag ?: damper.target,
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = 210f
                ),
                label = "selector"
            )
            damper.progress = animatedProgress
            // Water stretch: the capsule elongates while it is travelling
            // (chasing the finger or springing between tabs).
            val stretch by animateFloatAsState(
                targetValue = 1f +
                        ((damper.drag ?: damper.target) - animatedProgress)
                            .absoluteValue
                            .coerceAtMost(0.5f) * 0.45f,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 260f),
                label = "dropStretch"
            )
            damper.stretch = stretch

            var pressedIndex by remember { mutableIntStateOf(-1) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // Grab & drag the selector anywhere on the bar.
                    .pointerInput(tabCount) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downX = down.position.x
                            val downY = down.position.y
                            var dragging = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.isEmpty() ||
                                    event.changes.none { it.pressed }
                                ) break
                                val p = event.changes.firstOrNull { it.pressed } ?: break
                                val dx = p.position.x - downX
                                val dy = p.position.y - downY
                                if (!dragging && abs(dx) > viewConfiguration.touchSlop &&
                                    abs(dx) > abs(dy)
                                ) {
                                    dragging = true
                                }
                                if (dragging) {
                                    damper.drag = damper.damp(
                                        raw = (p.position.x - cellMarginPx) / cellWidthPx,
                                        min = 0f,
                                        max = (tabCount - 1).toFloat()
                                    )
                                }
                            }
                            if (dragging) {
                                val targetIndex =
                                    (damper.drag ?: animatedProgress).roundToInt()
                                        .coerceIn(0, tabCount - 1)
                                damper.settleTo(targetIndex.toFloat())
                                onItemSelected(targetIndex)
                            }
                        }
                    }
            ) {
                // ── The traveling selector capsule first: it sits UNDER the
                //    icons (a miuix pill marking the active tab) — draggable
                //    and water-stretched while it travels. ───────────────────
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            IntOffset(
                                x = (cellMarginPx + animatedProgress * cellWidthPx).toInt(),
                                y = 0
                            )
                        }
                        .size(width = cellWidth, height = 56.dp)
                        .graphicsLayer {
                            scaleX = stretch
                            scaleY = 1f / sqrt(stretch)
                        }
                        .clip(RoundedCornerShape(CapsuleCornerRadius))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    AccentPurple.copy(alpha = 0.35f),
                                    AccentMagenta.copy(alpha = 0.28f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0x55FFFFFF), Color(0x14FFFFFF))
                            ),
                            shape = RoundedCornerShape(CapsuleCornerRadius)
                        )
                )

                // ── The bar (miuix floating pill) with its icon+label items ──
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(BarCornerRadius))
                        .clip(RoundedCornerShape(BarCornerRadius))
                        // Frosted dark glass fill, miuix surfaceContainer tone
                        .background(Color(0xB31A1A2E))
                        // Top-edge light catch (liquid rim)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x33FFFFFF), Color.Transparent),
                                startY = 0f,
                                endY = 60f
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color(0x22FFFFFF),
                            shape = RoundedCornerShape(BarCornerRadius)
                        )
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val isPressed = index == pressedIndex
                        // Lens under the finger: the pressed tab pops with the touch.
                        val lens by animateFloatAsState(
                            targetValue = if (isPressed) 1.18f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "lens"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .scale(lens)
                                .clip(RoundedCornerShape(CapsuleCornerRadius))
                                .pointerInput(index) {
                                    detectTapGestures(
                                        onPress = {
                                            pressedIndex = index
                                            // Select IMMEDIATELY on touch-down so
                                            // the capsule starts with no pause.
                                            damper.settleTo(index.toFloat())
                                            onItemSelected(index)
                                            tryAwaitRelease()
                                            pressedIndex = -1
                                        }
                                    )
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = if (isSelected || isPressed) Color.White else TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected || isPressed) Color.White else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Miuix navigation bar wired to the swipeable pager: dragging the content
 * drives the selector capsule live between tabs (replaces the old
 * SwipeableGlassNav water-drop footer).
 */
@Composable
fun MiuixSwipeableNav(
    selectedIndex: Int,
    pagerPage: Int = selectedIndex,
    pagerOffsetFraction: Float = 0f,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    MiuixNavigationBar(
        selectedIndex = selectedIndex,
        onItemSelected = onTabSelected,
        modifier = modifier,
        followProgress = (pagerPage + pagerOffsetFraction).coerceIn(
            0f,
            (navItems.size - 1).toFloat()
        )
    )
}