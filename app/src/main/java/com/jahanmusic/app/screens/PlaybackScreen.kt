package com.jahanmusic.app.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.jahanmusic.app.R
import com.jahanmusic.app.data.DeviceSong
import com.jahanmusic.app.data.MusicRepository
import com.jahanmusic.app.effects.drawPlaybackEffect
import com.jahanmusic.app.effects.effectColor
import com.jahanmusic.app.effects.effectLabel
import com.jahanmusic.app.effects.playbackEffectKeys
import com.jahanmusic.app.player.RepeatMode
import com.jahanmusic.app.ui.theme.AccentMagenta
import com.jahanmusic.app.ui.theme.AccentPurple
import com.jahanmusic.app.ui.theme.AppBackground
import com.jahanmusic.app.viewmodel.MusicViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Playback screen (v1.2.7).
 *
 * Layout, right → left (the screen is RTL like every other content screen):
 *   top bar      : [⋮ more] [♡ favourite] [title/artist] [← back]   ← back sits at
 *                  the top-left exactly like Settings / Equalizer / Songs
 *   centre       : vinyl disc (tap → lyric page) that keeps turning for as
 *                  long as the song plays, with the chosen playback animation
 *                  running AROUND the whole disc — never over the song image
 *   tools row    : [playback modes] [playback animation] … [lyric]
 *   progress     : seekbar + times on the left, speed button on the right
 *   actions      : prev · play · next (the equalizer button lives in the ⋮
 *                  window, not on this screen)
 *   ⋮ opens the bottom window with five buttons: Equalizer · Share · Details ·
 *     Sleep Timer · Delete Song (right → left), each opening its own window.
 *   the animation button opens a full-screen page — a pager of live previews
 *     for all seven effects — exactly like the reference's "Sound Effect"
 *     screen (back · title · on/off switch · Cancel / Apply).
 */
@Composable
fun PlaybackScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEqualizer: () -> Unit,
    vm: MusicViewModel = viewModel()
) {
    val song by vm.currentSong.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val pos by vm.positionMs.collectAsState()
    val dur by vm.durationMs.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val speed by vm.playbackSpeed.collectAsState()
    val sleepRemaining by vm.sleepTimerRemainingSec.collectAsState()
    val animationStyle by vm.playbackAnimation.collectAsState()
    val details by vm.songDetails.collectAsState()
    // Shared context — read at composition time (used by the share option)
    val context = LocalContext.current

    var liked by remember { mutableStateOf(false) }
    var showLyricPage by remember { mutableStateOf(false) }
    // Windows
    var showMore by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showAnimation by remember { mutableStateOf(false) }
    // Drag-down-to-dismiss offset (DragDismissLayout)
    var dismissOffset by remember { mutableFloatStateOf(0f) }

    val anyWindow = showMore || showSpeed || showDetails || showSleep || showDelete || showAnimation

    // Metadata for the details window
    LaunchedEffect(song) { vm.loadDetails(song) }

    val progress = if (dur > 0) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    val total = if (dur > 0) dur else song?.duration ?: 0L
    val artUri = song?.albumArtUri

    // ── Vinyl rotation — RotationalView port (20 s / revolution) ────────────
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying, artUri) {
        if (isPlaying) {
            // animateTo cancels cleanly on pause and KEEPS the current angle,
            // so the disc resumes exactly where it stopped.
            //
            // The loop is what keeps the disc turning for the WHOLE song —
            // without it the record stopped dead after a single revolution.
            // After every turn the angle is folded back into 0..360 (a full
            // turn lands on exactly the same visual angle, so the fold is
            // invisible) which keeps float precision perfect forever.
            while (true) {
                rotation.animateTo(
                    targetValue = rotation.value + 360f,
                    animationSpec = tween(durationMillis = 20_000, easing = LinearEasing)
                )
                rotation.snapTo(rotation.value % 360f)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                // Drag-down-to-dismiss — paused while a window is open
                if (anyWindow) Modifier else Modifier.pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dismissOffset > 220f) onNavigateBack()
                            dismissOffset = 0f
                        },
                        onDragCancel = { dismissOffset = 0f }
                    ) { _, dragAmount ->
                        dismissOffset = (dismissOffset + dragAmount).coerceAtLeast(0f)
                    }
                }
            )
    ) {
        // Chosen appearance background (whole app theme)
        AppBackground(LocalContext.current)
        // Blurred album art as the whole background (MaskImageView + maskColor)
        if (artUri != null) {
            AsyncImage(
                model = artUri,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .scale(1.3f)
                    .blur(70.dp),
                contentScale = ContentScale.Crop
            )
        }
        // Scrim so text/icons stay readable over any art
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    colors = listOf(Color(0x59000000), Color(0x99000000), Color(0xCC000000))
                )
            )
        )

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .graphicsLayer {
                        translationY = dismissOffset
                        val s = (1f - dismissOffset / 2000f).coerceIn(0.92f, 1f)
                        scaleX = s
                        scaleY = s
                    }
                    .padding(horizontal = 18.dp)
            ) {
                // ── Top bar ──────────────────────────────────────────────────
                // Header forced LTR so the back arrow stays at the top-left
                // "like the others", with the actions pinned to the top-right.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    ) {
                        GlassCircleButton(size = 44.dp, onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song?.title ?: "آهنگ در حال پخش",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song?.artist ?: "",
                                fontSize = 13.sp,
                                color = Color(0xB3FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // Favourite — moved here, to the left of the ⋮ button
                        GlassCircleButton(size = 42.dp, onClick = { liked = !liked }) {
                            Icon(
                                if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                "Like",
                                tint = if (liked) Color(0xFFFF4D6D) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        // ⋮ — top-right corner, opens the bottom window
                        GlassCircleButton(size = 42.dp, onClick = { showMore = true }) {
                            Icon(Icons.Default.MoreVert, "More", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.9f))

                // ── Centre: disc ⇄ lyric page, crossfaded (ViewFlipper fades) ─
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth()
                        .weight(5.2f),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = showLyricPage,
                        animationSpec = tween(durationMillis = 320),
                        label = "pageCrossfade"
                    ) { lyricPage ->
                        if (lyricPage) {
                            LyricVisualizerPanel(
                                isPlaying = isPlaying,
                                title = song?.title ?: "—",
                                artist = song?.artist ?: "",
                                onTap = { showLyricPage = false }
                            )
                        } else {
                            VinylDisc(
                                artUri = artUri,
                                rotationDeg = rotation.value,
                                isPlaying = isPlaying,
                                onTap = { showLyricPage = true }
                            )
                        }
                    }

                    // Playback animation around the WHOLE vinyl disc — not
                    // around the inner image. The layer fills this box, so its
                    // centre is the disc's centre and the effect has the room
                    // it needs to run outside the record's edge.
                    if (!showLyricPage && animationStyle != "off" && isPlaying) {
                        PlaybackAnimationLayer(
                            style = animationStyle,
                            animate = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1.2f))

                // ── Tools row: playback modes · playback animation · … · lyric ─
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Playback modes — takes the favourite button's old place
                    GlassCircleButton(size = 42.dp, onClick = { vm.cycleRepeatMode() }) {
                        when (repeatMode) {
                            RepeatMode.ORDER -> Icon(
                                Icons.Default.Repeat, "Order",
                                tint = Color(0xB3FFFFFF), modifier = Modifier.size(21.dp)
                            )
                            RepeatMode.LOOP_ALL -> Icon(
                                Icons.Default.Repeat, "Loop all",
                                tint = AccentPurple, modifier = Modifier.size(21.dp)
                            )
                            RepeatMode.SHUFFLE_ALL -> Icon(
                                Icons.Default.Shuffle, "Shuffle all",
                                tint = AccentMagenta, modifier = Modifier.size(21.dp)
                            )
                            RepeatMode.REPEAT_ONE -> Icon(
                                Icons.Default.RepeatOne, "Repeat one",
                                tint = AccentPurple, modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    // Playback animation — next to the playback modes button
                    GlassCircleButton(size = 42.dp, onClick = { showAnimation = true }) {
                        Icon(
                            Icons.Default.Animation, "Playback animation",
                            tint = if (animationStyle != "off") AccentMagenta else Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    GlassCircleButton(size = 42.dp, onClick = { showLyricPage = !showLyricPage }) {
                        Icon(
                            if (showLyricPage) Icons.Default.MusicNote else Icons.Default.Lyrics,
                            "Lyrics",
                            tint = if (showLyricPage) AccentMagenta else Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ── Progress + playback speed (no number beside the button) ──
                // Button comes first so it sits at the right in RTL, with the
                // progress bar filling the left side next to it.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tempo button — opens the speed window
                    GlassCircleButton(size = 42.dp, onClick = { showSpeed = true }) {
                        Icon(Icons.Default.Speed, "Speed", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Slider(
                            value = progress,
                            onValueChange = { v -> vm.seekTo((v * total).toLong()) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = AccentPurple,
                                activeTrackColor = AccentMagenta,
                                inactiveTrackColor = Color(0x33FFFFFF)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(vm.formatDuration(pos), fontSize = 12.sp, color = Color(0xB3FFFFFF))
                            Text(vm.formatDuration(total), fontSize = 12.sp, color = Color(0xB3FFFFFF))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // ── Transport controls, centred ─────────────────────────────
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassCircleButton(size = 52.dp, onClick = { vm.previous() }) {
                            Icon(Icons.Default.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(modifier = Modifier.width(22.dp))

                        // Big play/pause: accent gradient ring, glass inside
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(AccentPurple, AccentMagenta)))
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF)))
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x14FFFFFF))),
                                    shape = CircleShape
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { vm.togglePlayPause() }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(42.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(22.dp))
                        GlassCircleButton(size = 52.dp, onClick = { vm.next() }) {
                            Icon(Icons.Default.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }

                }

                Spacer(modifier = Modifier.height(10.dp))
                Spacer(modifier = Modifier.navigationBarsPadding().height(8.dp))
            }

            // ── ⋮ window: five buttons, right → left ──────────────────────────
            AnimatedVisibility(
                visible = showMore,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showMore = false },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    AnimatedVisibility(
                        visible = showMore,
                        enter = slideInVertically(tween(220)) { it } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))
                    ) {
                        MoreSheet(
                            onEqualizer = {
                                showMore = false
                                onNavigateToEqualizer()
                            },
                            onShare = {
                                shareSong(context, song?.title, song?.artist)
                                showMore = false
                            },
                            onDetails = {
                                showMore = false
                                showDetails = true
                            },
                            onSleep = {
                                showMore = false
                                showSleep = true
                            },
                            onDelete = {
                                showMore = false
                                showDelete = true
                            }
                        )
                    }
                }
            }

            // ── Speed window (same place as the ⋮ window) ────────────────────
            AnimatedVisibility(
                visible = showSpeed,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showSpeed = false },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    AnimatedVisibility(
                        visible = showSpeed,
                        enter = slideInVertically(tween(220)) { it } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))
                    ) {
                        SpeedSheet(
                            currentSpeed = speed,
                            onApply = {
                                vm.setSpeed(it)
                                showSpeed = false
                            },
                            onClose = { showSpeed = false }
                        )
                    }
                }
            }

            // ── Details window ───────────────────────────────────────────────
            DetailsWindow(
                visible = showDetails,
                song = song,
                details = details,
                onClose = { showDetails = false }
            )

            // ── Sleep-timer window ───────────────────────────────────────────
            SleepTimerWindow(
                visible = showSleep,
                remainingSec = sleepRemaining,
                onStart = {
                    vm.setSleepTimer(it)
                    showSleep = false
                },
                onCancelTimer = { vm.cancelSleepTimer() },
                onClose = { showSleep = false }
            )

            // ── Delete-song window (shorter than the other two) ──────────────
            DeleteSongWindow(
                visible = showDelete,
                songTitle = song?.title ?: "",
                onConfirm = {
                    val target = song
                    if (target == null) {
                        showDelete = false
                    } else {
                        vm.deleteSong(target) { ok ->
                            showDelete = false
                            if (ok) {
                                onNavigateBack()
                            } else {
                                Toast.makeText(context, "حذف آهنگ انجام نشد", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onClose = { showDelete = false }
            )

            // ── Playback-animation page (full screen, like the reference) ────
            AnimationPage(
                visible = showAnimation,
                current = animationStyle,
                onApply = {
                    vm.setPlaybackAnimation(it)
                    showAnimation = false
                },
                onClose = { showAnimation = false }
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Windows
// ═════════════════════════════════════════════════════════════════════════

/**
 * The ⋮ window — one row of five buttons, right → left:
 * Equalizer · Share · Details · Sleep Timer · Delete Song.
 */
@Composable
private fun MoreSheet(
    onEqualizer: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onSleep: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xE61A1A2E))
            .background(
                Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x0BFFFFFF)))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x14FFFFFF))),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 8.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SheetAction("اکولایزر", Icons.Default.Equalizer, Modifier.weight(1f), onEqualizer)
            SheetAction("اشتراک", Icons.Default.Share, Modifier.weight(1f), onShare)
            SheetAction("جزئیات", Icons.Default.Info, Modifier.weight(1f), onDetails)
            SheetAction("تایمر خواب", Icons.Default.Timer, Modifier.weight(1f), onSleep)
            SheetAction("حذف آهنگ", Icons.Default.Delete, Modifier.weight(1f), onDelete)
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x0FFFFFFF))))
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = Color(0xB3FFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Speed window — same place as the ⋮ window, laid out like the reference photo. */
@Composable
private fun SpeedSheet(
    currentSpeed: Float,
    onApply: (Float) -> Unit,
    onClose: () -> Unit
) {
    var selected by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }
    val options = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xE61A1A2E))
            .background(
                Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x0BFFFFFF)))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x14FFFFFF))),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Text("سرعت پخش", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "سرعت پخش آهنگ را تغییر دهید",
            fontSize = 12.sp,
            color = Color(0x80FFFFFF)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text("سرعت فعلی:", fontSize = 13.sp, color = Color(0xB3FFFFFF))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            formatSpeed(selected),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { s ->
                ChoiceChip(
                    label = formatSpeed(s),
                    selected = abs(s - selected) < 0.01f,
                    modifier = Modifier.weight(1f)
                ) { selected = s }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WindowButton("شروع", Color(0xFF2FA45F), Modifier.weight(1f)) { onApply(selected) }
            WindowButton("لغو", Color(0x33FFFFFF), Modifier.weight(1f), onClick = onClose)
        }
    }
}

/**
 * A centred window that sizes itself from the screen: it always keeps a
 * distance from every side and scrolls if the content is taller than that.
 */
@Composable
private fun DialogWindow(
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
                        Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x0BFFFFFF)))
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x14FFFFFF))),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
                    .padding(horizontal = 18.dp, vertical = 20.dp)
                    .verticalScroll(rememberScrollState()),
                content = content
            )
        }
    }
}

/** Window header: title on the right, close button on the left. */
@Composable
private fun ColumnScope.WindowHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        GlassCircleButton(size = 34.dp, onClick = onClose) {
            Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(17.dp))
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
}

/** Details window — the reference photo, all labels in Persian. */
@Composable
private fun DetailsWindow(
    visible: Boolean,
    song: DeviceSong?,
    details: MusicRepository.SongDetails?,
    onClose: () -> Unit
) {
    DialogWindow(visible = visible, onDismiss = onClose) {
        WindowHeader("جزئیات آهنگ", onClose)

        val rows = listOf(
            "نام خواننده" to (song?.artist ?: "—"),
            "نام آهنگ" to (song?.title ?: "—"),
            "آلبوم" to (song?.album ?: "—"),
            "مدت زمان" to formatLongDuration(song?.duration ?: 0L),
            "نوع فرمت" to formatFileFormat(details?.mimeType),
            "وضوح صدا" to formatBitrate(details?.bitrate ?: 0),
            "رزولوشن" to "—",
            "تاریخ افزوده" to formatDate(details?.dateAdded ?: 0L),
            "رتبه بندی" to "—",
            "فیچر شده" to "—",
            "تاریخ آخرین تغییر" to formatDate(details?.dateModified ?: 0L),
            "مسیر" to (details?.path?.takeIf { it.isNotBlank() } ?: "—")
        )
        rows.forEach { (label, value) -> InfoRow(label, value) }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = Color(0x80FFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            color = Color.White,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Sleep-timer window — laid out like the reference photo. */
@Composable
private fun SleepTimerWindow(
    visible: Boolean,
    remainingSec: Int,
    onStart: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onClose: () -> Unit
) {
    var minutes by remember { mutableIntStateOf(15) }
    val presets = listOf(15, 30, 45, 60, 90)

    DialogWindow(visible = visible, onDismiss = onClose) {
        WindowHeader("تایمر خواب", onClose)

        Text(
            "پخش خودکار موسیقی را متوقف می کند",
            fontSize = 12.5.sp,
            color = Color(0x80FFFFFF)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text("زمان تا خاموش شدن:", fontSize = 13.sp, color = Color(0xB3FFFFFF))
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "00:%02d:00".format(minutes),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { m ->
                ChoiceChip(
                    label = "$m دقیقه",
                    selected = m == minutes,
                    modifier = Modifier.weight(1f)
                ) { minutes = m }
            }
        }

        if (remainingSec > 0) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "تایمر در حال اجرا: ${formatCountdown(remainingSec)}",
                    fontSize = 11.5.sp,
                    color = Color(0x80FFFFFF),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "لغو تایمر",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentMagenta,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCancelTimer
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WindowButton("شروع", Color(0xFF2FA45F), Modifier.weight(1f)) { onStart(minutes) }
            WindowButton("لغو", Color(0x33FFFFFF), Modifier.weight(1f), onClick = onClose)
        }
    }
}

/** Delete-song window — same idea, but deliberately shorter. */
@Composable
private fun DeleteSongWindow(
    visible: Boolean,
    songTitle: String,
    onConfirm: () -> Unit,
    onClose: () -> Unit
) {
    var deleting by remember { mutableStateOf(false) }
    // Never leave the spinner behind when the window is closed
    LaunchedEffect(visible) { if (!visible) deleting = false }

    DialogWindow(
        visible = visible,
        onDismiss = { if (!deleting) onClose() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Delete, "Delete",
                tint = Color(0xFFFF6B6B),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "حذف آهنگ",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            "آیا از حذف این آهنگ مطمئن هستید؟",
            fontSize = 14.sp,
            color = Color.White
        )
        if (songTitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                songTitle,
                fontSize = 12.sp,
                color = Color(0x80FFFFFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(18.dp))

        if (deleting) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AccentMagenta,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("در حال حذف…", fontSize = 13.sp, color = Color(0xB3FFFFFF))
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WindowButton("حذف", Color(0xFFD64545), Modifier.weight(1f)) {
                    deleting = true
                    onConfirm()
                }
                WindowButton("لغو", Color(0x33FFFFFF), Modifier.weight(1f), onClick = onClose)
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Playback-animation page  (the reference's "Sound Effect" screen)
// ═════════════════════════════════════════════════════════════════════════

/** Resource id of the reference's demo art for [key] (effect_icon_1..7). */
private fun fxIconRes(key: String): Int = when (key) {
    "crystal_sonic" -> R.drawable.fx_icon_1
    "dynamic_scale" -> R.drawable.fx_icon_2
    "explosive_particles" -> R.drawable.fx_icon_3
    "music_ray" -> R.drawable.fx_icon_4
    "psychedelic_waves" -> R.drawable.fx_icon_5
    "beat_melody" -> R.drawable.fx_icon_6
    else -> R.drawable.fx_icon_7
}

/** Resource id of the matching blurred backdrop (effect_icon_blur_1..7). */
private fun fxBkRes(key: String): Int = when (key) {
    "crystal_sonic" -> R.drawable.fx_blur_1
    "dynamic_scale" -> R.drawable.fx_blur_2
    "explosive_particles" -> R.drawable.fx_blur_3
    "music_ray" -> R.drawable.fx_blur_4
    "psychedelic_waves" -> R.drawable.fx_blur_5
    "beat_melody" -> R.drawable.fx_blur_6
    else -> R.drawable.fx_blur_7
}

/**
 * The playback-animation page — a full screen (not a little list window) with
 * a title bar over a horizontal pager holding the seven effects, exactly like
 * the reference clip: back arrow · title · on/off switch on top, one big live
 * preview per page with its neighbours peeking in at the sides, Cancel and
 * Apply underneath. Each preview is the reference's demo art turning in the
 * middle with the effect running around it, so the choice is made by LOOKING
 * at the animation instead of guessing from its name.
 */
@Composable
private fun AnimationPage(
    visible: Boolean,
    current: String,
    onApply: (String) -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 3 },
        exit = fadeOut(tween(170))
    ) {
        // Only composed while the page is on screen, so the pager always
        // re-opens on the style that is already applied.
        AnimationPageContent(current = current, onApply = onApply, onClose = onClose)
    }
}

@Composable
private fun AnimationPageContent(
    current: String,
    onApply: (String) -> Unit,
    onClose: () -> Unit
) {
    // The reference's switch in the title bar: is the effect on at all?
    var enabled by remember { mutableStateOf(current != "off") }
    val pagerState = rememberPagerState(
        initialPage = playbackEffectKeys.indexOf(current).coerceAtLeast(0),
        pageCount = { playbackEffectKeys.size }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07070C))
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // ── Title bar: back · title · on/off ─────────────────────────────
        // Forced LTR so the back arrow sits top-left, like every other screen
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                GlassCircleButton(size = 42.dp, onClick = onClose) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "انیمیشن پخش",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                EffectSwitch(on = enabled, onToggle = { enabled = !enabled })
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // ── The seven effects, one per page, neighbours peeking in ────────
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 26.dp),
            pageSpacing = 14.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) { page ->
            val key = playbackEffectKeys[page]
            val onScreen = page == pagerState.currentPage
            // The card is a fixed-ratio panel, so it never fills the whole
            // page — keep it centred whichever way the pager places pages.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                EffectPreviewCard(
                    key = key,
                    animate = enabled && onScreen,
                    rotate = onScreen
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WindowButton("اعمال", Color(0xFF2FA45F), Modifier.weight(1f)) {
                onApply(if (enabled) playbackEffectKeys[pagerState.currentPage] else "off")
            }
            WindowButton("لغو", Color(0x33FFFFFF), Modifier.weight(1f), onClick = onClose)
        }

        Spacer(modifier = Modifier.navigationBarsPadding().height(10.dp))
    }
}

/**
 * One page of the animation pager — the reference's effect item: the blurred
 * demo backdrop, the name on top and the demo art turning in the middle with
 * the effect running around it.
 */
@Composable
private fun EffectPreviewCard(
    key: String,
    animate: Boolean,
    rotate: Boolean
) {
    val colour = effectColor(key)

    // The demo art turns like the reference's rotating album view
    var rot by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(rotate) {
        if (!rotate) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) rot += (now - last) / 1_000_000_000f * 18f
                last = now
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            // The reference's card is a fixed-ratio panel floating in the
            // page, with its neighbours peeking in at the sides.
            .aspectRatio(1f / 1.75f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF101018))
            .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
    ) {
        // Blurred demo backdrop, straight out of the reference's resources
        Image(
            painter = painterResource(fxBkRes(key)),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(colour.copy(alpha = 0.18f), Color(0xD90A0A12)))
            )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = effectLabel(key),
                modifier = Modifier.padding(horizontal = 16.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            // The layer is the full card width — the reference's EffectView
            // fills the whole item, so the radius it draws the effect around
            // (0.35 × width) lands exactly on the edge of the demo art.
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                // The demo art, turning in place
                Image(
                    painter = painterResource(fxIconRes(key)),
                    contentDescription = effectLabel(key),
                    modifier = Modifier
                        .fillMaxSize(0.7f)
                        .graphicsLayer { rotationZ = rot }
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                // …and the effect running around the outside of it
                if (animate) {
                    PlaybackAnimationLayer(
                        style = key,
                        animate = true,
                        modifier = Modifier.fillMaxSize(),
                        preview = true
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/** The reference's on/off switch, in the animation page's title bar. */
@Composable
private fun EffectSwitch(on: Boolean, onToggle: () -> Unit) {
    val thumb by animateFloatAsState(
        targetValue = if (on) 1f else 0f,
        animationSpec = tween(200),
        label = "fxSwitch"
    )
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (on) AccentMagenta else Color(0x33FFFFFF))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer { translationX = thumb * 20.dp.toPx() }
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Shared window pieces
// ═════════════════════════════════════════════════════════════════════════

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AccentPurple else Color(0x1AFFFFFF))
            .border(
                1.dp,
                if (selected) AccentMagenta else Color(0x22FFFFFF),
                RoundedCornerShape(12.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WindowButton(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Playback animation
// ═════════════════════════════════════════════════════════════════════════

/**
 * Draws one of the seven playback animations from the reference app around
 * the vinyl disc while the music plays.
 *
 * The layer is sized by the caller: on the playback screen it fills the
 * disc's box, so the effect runs around the WHOLE record (radius 0.39 × the
 * box width) instead of around the inner song image; in a preview it fills
 * the card's circle box and runs around the stand-in art in the middle.
 *
 * `animate = false` freezes the effect on a fixed pose.
 */
@Composable
private fun PlaybackAnimationLayer(
    style: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
    preview: Boolean = false
) {
    var t by remember(style, animate) { mutableFloatStateOf(0f) }

    LaunchedEffect(style, animate) {
        if (!animate) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) t += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }

    Canvas(modifier = modifier) {
        // Radius of the circle the effect has to surround
        val discRadius =
            if (preview) size.minDimension * 0.35f // middle of a preview card
            else size.width * 0.39f                 // the vinyl disc (0.78 × wide)
        drawPlaybackEffect(style, if (animate) t else 3.7f, discRadius)
    }
}

// ═════════════════════════════════════════════════════════════════════════
//  Helpers
// ═════════════════════════════════════════════════════════════════════════

/** mm:ss countdown for the sleep-timer badge. */
private fun formatCountdown(totalSec: Int): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d".format(m, s)
}

private fun formatSpeed(speed: Float): String {
    return if (speed == speed.toInt().toFloat()) "${speed.toInt()}.0x" else "${speed}x"
}

private fun formatLongDuration(durationMs: Long): String {
    if (durationMs <= 0) return "—"
    val total = durationMs / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatDate(epochSeconds: Long): String {
    if (epochSeconds <= 0) return "—"
    return try {
        SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(epochSeconds * 1000))
    } catch (_: Exception) {
        "—"
    }
}

private fun formatFileFormat(mime: String?): String = when {
    mime.isNullOrBlank() -> "—"
    mime.contains("mpeg") -> "MP3"
    mime.contains("mp4") || mime.contains("m4a") -> "M4A"
    mime.contains("flac") -> "FLAC"
    mime.contains("ogg") || mime.contains("opus") -> "OGG"
    mime.contains("wav") -> "WAV"
    mime.contains("aac") -> "AAC"
    else -> mime.substringAfter('/', mime).uppercase(Locale.US)
}

private fun formatBitrate(bps: Int): String =
    if (bps > 0) "${bps / 1000}kbps" else "—"

private fun shareSong(context: android.content.Context, title: String?, artist: String?) {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "🎵 ${title ?: ""} — ${artist ?: ""}\n(Jahan Music)"
            )
        }
        context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری آهنگ"))
    } catch (_: Exception) {}
}

/**
 * The vinyl disc — a port of the reference's RotationalView:
 * circular art that spins 360° per 20 s while playing, holding its angle
 * perfectly still when paused, with the soft shadow of the reference art.
 */
@Composable
private fun VinylDisc(
    artUri: android.net.Uri?,
    rotationDeg: Float,
    isPlaying: Boolean,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        // Grooves: faint concentric rings of the record behind the art
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF1B1B22), Color(0xFF0C0C10))
                    )
                )
                .border(1.dp, Color(0x22FFFFFF), CircleShape)
        )
        // Rotating art disc
        Box(
            modifier = Modifier
                .fillMaxSize(0.82f)
                .graphicsLayer { rotationZ = rotationDeg }
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF2A3A34), Color(0xFF16211E)))
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap
                ),
            contentAlignment = Alignment.Center
        ) {
            if (artUri != null) {
                AsyncImage(
                    model = artUri,
                    contentDescription = "Album Art",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    Icons.Outlined.MusicNote, "Album Art",
                    tint = Color(0x66FFFFFF),
                    modifier = Modifier.size(110.dp)
                )
            }
        }
        // Centre spindle hole — the vinyl's tone-arm mark
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(0xCC0A0A0F))
                .border(1.dp, Color(0x33FFFFFF), CircleShape)
        )
        // Pulse ring breathing only while playing (subtitle of the rotation)
        val pulse by animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0.94f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "pulse"
        )
        Box(
            modifier = Modifier
                .fillMaxSize(0.9f)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    alpha = if (isPlaying) 0.5f else 0f
                }
                .clip(CircleShape)
                .border(1.dp, AccentMagenta.copy(alpha = 0.35f), CircleShape)
        )
    }
}

/**
 * Lyric / visualizer page — the reference's VisualizerView + LyricView pair:
 * title / artist in large type with an animated spectrum whose amplitude
 * follows playback (calm when paused).
 */
@Composable
private fun LyricVisualizerPanel(
    isPlaying: Boolean,
    title: String,
    artist: String,
    onTap: () -> Unit
) {
    val bars = 36
    val seeds = remember { List(bars) { Random.nextInt(0, 1000) } }
    // Continuous phase while playing (VisualizerView-style), frozen when paused
    val infinite = rememberInfiniteTransition(label = "viz")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "vizPhase"
    )
    val amp = if (isPlaying) 1f else 0.12f

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = artist, fontSize = 14.sp, color = Color(0xB3FFFFFF))
        Spacer(modifier = Modifier.height(10.dp))
        // Spectrum (visualizer)
        Row(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(120.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            seeds.forEachIndexed { i, seed ->
                val level = (0.5f + 0.5f * sin(phase + seed * 0.037f)) * amp
                val barHeight = (10f + 100f * level).dp
                Box(
                    modifier = Modifier
                        .padding(horizontal = 1.dp)
                        .width(5.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(AccentMagenta.copy(alpha = 0.9f), AccentPurple.copy(alpha = 0.5f))
                            )
                        )
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "برای دیدن آلبوم بزنید",
            fontSize = 12.sp,
            color = Color(0x80FFFFFF)
        )
    }
    // Tap anywhere → back to the disc
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
    )
}

/** Glass circle button — translucent + hairline border, ripple-free tap. */
@Composable
private fun GlassCircleButton(
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x0FFFFFFF)))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))),
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}
