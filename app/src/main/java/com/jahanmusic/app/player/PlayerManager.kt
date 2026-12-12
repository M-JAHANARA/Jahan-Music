package com.jahanmusic.app.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.jahanmusic.app.data.DeviceSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single ExoPlayer instance shared by UI (Compose), Service, Widget, Notification.
 * Media3 ExoPlayer = real device file playback.
 */
enum class RepeatMode {
    ORDER,       // sequential, stop at end
    LOOP_ALL,    // repeat the whole queue
    SHUFFLE_ALL, // shuffle the whole queue
    REPEAT_ONE   // repeat the current song
}

object PlayerManager {

    private var player: ExoPlayer? = null

    private val _currentSong = MutableStateFlow<DeviceSong?>(null)
    val currentSong: StateFlow<DeviceSong?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _queue = MutableStateFlow<List<DeviceSong>>(emptyList())
    val queue: StateFlow<List<DeviceSong>> = _queue.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _repeatOne = MutableStateFlow(false)
    val repeatOne: StateFlow<Boolean> = _repeatOne.asStateFlow()

    // 4-mode repeat: order → loop all → shuffle all → repeat one → order …
    private val _repeatMode = MutableStateFlow(RepeatMode.ORDER)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    // ── Playback speed (tempo) — cycles 1.0 → 1.25 → 1.5 → 2.0 → 0.75 → 0.5 ──
    private val speedCycle = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f, 0.5f)
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    // ── Sleep timer — minutes; 0 = off. Counts down while playing. ───────────
    private val _sleepTimerRemainingSec = MutableStateFlow(0)
    val sleepTimerRemainingSec: StateFlow<Int> = _sleepTimerRemainingSec.asStateFlow()

    /** Set / cycle the playback speed and apply it to the real player. */
    fun cycleSpeed(): Float {
        val current = _playbackSpeed.value
        val idx = speedCycle.indexOfFirst { it == current }
            .let { if (it >= 0) it else 0 }
        val next = speedCycle[(idx + 1) % speedCycle.size]
        setSpeed(next)
        return next
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        _playbackSpeed.value = clamped
        try { player?.setPlaybackSpeed(clamped) } catch (_: Exception) {}
    }

    /** Seek by a relative offset (±15 s buttons on the playback screen). */
    fun seekBy(deltaMs: Long) {
        val p = player ?: return
        val target = (p.currentPosition + deltaMs).coerceIn(0L, p.duration.coerceAtLeast(0L))
        seekTo(target)
    }

    /** Start a sleep timer for [minutes] (0 cancels it). */
    fun startSleepTimer(minutes: Int) {
        _sleepTimerRemainingSec.value = (minutes * 60).coerceAtLeast(0)
    }

    /** Called by the position ticker — pauses playback when the timer hits 0. */
    fun tickSleepTimer() {
        val remaining = _sleepTimerRemainingSec.value
        if (remaining <= 0) return
        if (remaining == 1) {
            _sleepTimerRemainingSec.value = 0
            try { player?.pause() } catch (_: Exception) {}
            _isPlaying.value = false
        } else {
            _sleepTimerRemainingSec.value = remaining - 1
        }
    }

    /** Cycle to the next repeat mode and APPLY it to the real player. */
    fun cycleRepeatMode(): RepeatMode {
        val next = when (_repeatMode.value) {
            RepeatMode.ORDER -> RepeatMode.LOOP_ALL
            RepeatMode.LOOP_ALL -> RepeatMode.SHUFFLE_ALL
            RepeatMode.SHUFFLE_ALL -> RepeatMode.REPEAT_ONE
            RepeatMode.REPEAT_ONE -> RepeatMode.ORDER
        }
        _repeatMode.value = next
        applyRepeatMode(next)
        return next
    }

    private fun applyRepeatMode(mode: RepeatMode) {
        val p = player
        _shuffle.value = mode == RepeatMode.SHUFFLE_ALL
        _repeatOne.value = mode == RepeatMode.REPEAT_ONE
        if (p == null) return
        p.shuffleModeEnabled = mode == RepeatMode.SHUFFLE_ALL
        p.repeatMode = when (mode) {
            RepeatMode.ORDER -> Player.REPEAT_MODE_OFF
            RepeatMode.LOOP_ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.SHUFFLE_ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.REPEAT_ONE -> Player.REPEAT_MODE_ONE
        }
    }

    fun getOrCreate(context: Context): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val appCtx = context.applicationContext
        val newPlayer = ExoPlayer.Builder(appCtx).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (duration > 0) _durationMs.value = duration
                }
            })
            repeatMode = Player.REPEAT_MODE_OFF
            shuffleModeEnabled = false
        }
        player = newPlayer
        applyRepeatMode(_repeatMode.value)
        EqualizerController.attachToSession(appCtx, newPlayer.audioSessionId)
        return newPlayer
    }

    fun audioSessionId(): Int = player?.audioSessionId ?: 0

    fun setQueue(
        songs: List<DeviceSong>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L
    ) {
        val p = player ?: return
        val start = startPositionMs.coerceAtLeast(0L)
        _queue.value = songs
        p.setMediaItems(songs.map { MediaItem.fromUri(it.contentUri) }, startIndex, start)
        p.prepare()
        _currentSong.value = songs.getOrNull(startIndex)
        _durationMs.value = songs.getOrNull(startIndex)?.duration ?: 0L
        _positionMs.value = start
        _isPlaying.value = false
    }

    /** Drops the queue entirely (used when the current song is deleted). */
    fun stopAndClear() {
        _queue.value = emptyList()
        _currentSong.value = null
        _isPlaying.value = false
        _positionMs.value = 0L
        _durationMs.value = 0L
        val p = player ?: return
        try {
            p.stop()
            p.clearMediaItems()
        } catch (_: Exception) {
        }
    }

    fun playSong(context: Context, songs: List<DeviceSong>, index: Int) {
        val p = getOrCreate(context)
        if (_queue.value != songs) {
            _queue.value = songs
            p.setMediaItems(songs.map { MediaItem.fromUri(it.contentUri) }, index, 0L)
            p.prepare()
        } else {
            if (p.currentMediaItemIndex != index) p.seekTo(index, 0L)
        }
        _currentSong.value = songs.getOrNull(index)
        _durationMs.value = songs.getOrNull(index)?.duration ?: p.duration.coerceAtLeast(0L)
        p.play()
        _isPlaying.value = true
    }

    fun togglePlayPause(): Boolean {
        val p = player ?: return false
        return if (p.isPlaying) {
            p.pause()
            _isPlaying.value = false
            false
        } else {
            p.play()
            _isPlaying.value = true
            true
        }
    }

    fun next(): DeviceSong? {
        val p = player ?: return null
        if (!p.hasNextMediaItem() && _queue.value.isNotEmpty()) {
            p.seekTo(0, 0L)
            p.play()
            _currentSong.value = _queue.value.firstOrNull()
            return _currentSong.value
        }
        p.seekToNextMediaItem()
        p.play()
        _currentSong.value = _queue.value.getOrNull(p.currentMediaItemIndex)
        return _currentSong.value
    }

    fun previous(): DeviceSong? {
        val p = player ?: return null
        if (p.currentPosition > 3000) {
            p.seekTo(0L)
            return _currentSong.value
        }
        if (!p.hasPreviousMediaItem() && _queue.value.isNotEmpty()) {
            val last = _queue.value.size - 1
            p.seekTo(last, 0L)
            p.play()
            _currentSong.value = _queue.value.getOrNull(last)
            return _currentSong.value
        }
        p.seekToPreviousMediaItem()
        p.play()
        _currentSong.value = _queue.value.getOrNull(p.currentMediaItemIndex)
        return _currentSong.value
    }

    fun seekTo(ms: Long) {
        player?.seekTo(ms)
        _positionMs.value = ms
    }

    fun updatePosition() {
        val p = player ?: return
        _positionMs.value = p.currentPosition.coerceAtLeast(0L)
        if (p.duration > 0) _durationMs.value = p.duration
        _queue.value.getOrNull(p.currentMediaItemIndex)?.let {
            if (it != _currentSong.value) _currentSong.value = it
        }
    }

    fun toggleShuffle(): Boolean {
        val mode = if (_repeatMode.value == RepeatMode.SHUFFLE_ALL) RepeatMode.LOOP_ALL else RepeatMode.SHUFFLE_ALL
        _repeatMode.value = mode
        applyRepeatMode(mode)
        return _shuffle.value
    }

    fun toggleRepeat(): Boolean {
        val mode = if (_repeatMode.value == RepeatMode.REPEAT_ONE) RepeatMode.LOOP_ALL else RepeatMode.REPEAT_ONE
        _repeatMode.value = mode
        applyRepeatMode(mode)
        return _repeatOne.value
    }

    fun release() {
        try { player?.release() } catch (_: Exception) {}
        player = null
    }
}
