package com.jahanmusic.app.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jahanmusic.app.data.DeviceAlbum
import com.jahanmusic.app.data.DeviceSong
import com.jahanmusic.app.data.MusicRepository
import com.jahanmusic.app.data.Prefs
import com.jahanmusic.app.player.EqualizerController
import com.jahanmusic.app.player.PlayerManager
import com.jahanmusic.app.player.RepeatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val _songs = MutableStateFlow<List<DeviceSong>>(emptyList())
    val songs: StateFlow<List<DeviceSong>> = _songs.asStateFlow()

    private val _albums = MutableStateFlow<List<DeviceAlbum>>(emptyList())
    val albums: StateFlow<List<DeviceAlbum>> = _albums.asStateFlow()

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    // Playback — delegated to PlayerManager (Media3 ExoPlayer singleton)
    val currentSong: StateFlow<DeviceSong?> = PlayerManager.currentSong
    val isPlaying: StateFlow<Boolean> = PlayerManager.isPlaying
    val positionMs: StateFlow<Long> = PlayerManager.positionMs
    val durationMs: StateFlow<Long> = PlayerManager.durationMs
    val shuffle: StateFlow<Boolean> = PlayerManager.shuffle
    val repeatOne: StateFlow<Boolean> = PlayerManager.repeatOne
    val repeatMode: StateFlow<RepeatMode> = PlayerManager.repeatMode
    val playbackSpeed: StateFlow<Float> = PlayerManager.playbackSpeed
    val sleepTimerRemainingSec: StateFlow<Int> = PlayerManager.sleepTimerRemainingSec

    // Extra metadata for the song-details window (loaded on demand)
    private val _songDetails = MutableStateFlow<MusicRepository.SongDetails?>(null)
    val songDetails: StateFlow<MusicRepository.SongDetails?> = _songDetails.asStateFlow()

    // Playback animation picked in the animation window ("off" = never chosen)
    private val _playbackAnimation = MutableStateFlow("off")
    val playbackAnimation: StateFlow<String> = _playbackAnimation.asStateFlow()

    // Equalizer UI state
    val eqBands = EqualizerController.bands
    val eqBass = EqualizerController.bass
    val eqVirtual = EqualizerController.virtualizerStrength

    private var progressJob: Job? = null

    init {
        // Restore the playback-animation style the user picked last time
        viewModelScope.launch {
            try {
                _playbackAnimation.value =
                    Prefs.playbackAnimationFlow(getApplication()).first()
            } catch (_: Exception) {
            }
        }
        // Keep position ticker running while playing
        progressJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                PlayerManager.updatePosition()
                PlayerManager.tickSleepTimer()
                tick++
                // Persist the playing song every 10 s so a killed app can restore it
                if (tick % 10 == 0) savePlaybackState()
                delay(1000)
            }
        }
    }

    /** Remembers the current song + position so the app can restore it on open. */
    fun savePlaybackState() {
        val context = getApplication<Application>()
        val id = PlayerManager.currentSong.value?.id ?: -1L
        val pos = PlayerManager.positionMs.value
        viewModelScope.launch {
            try {
                Prefs.setLastSong(context, id, pos)
            } catch (_: Exception) {
            }
        }
    }

    fun checkPermission(): Boolean {
        val context = getApplication<Application>()
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = ContextCompat.checkSelfPermission(
            context, permission
        ) == PackageManager.PERMISSION_GRANTED
        _hasPermission.value = granted
        if (granted) loadMusic()
        return granted
    }

    fun onPermissionGranted() {
        _hasPermission.value = true
        val context = getApplication<Application>()
        viewModelScope.launch {
            try { Prefs.setAccessGranted(context) } catch (_: Exception) {}
        }
        loadMusic()
    }

    fun loadMusic() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _songs.value = MusicRepository.loadSongs(context)
            _albums.value = MusicRepository.loadAlbums(context)
            // Init player queue so widget/notification have something
            if (_songs.value.isNotEmpty()) {
                try {
                    PlayerManager.getOrCreate(context)

                    // 1) Restore the song that was playing when the app was closed
                    val savedId = Prefs.getLastSongId(context)
                    val savedPos = Prefs.getLastSongPos(context)
                    val restoredIndex =
                        if (savedId > 0) _songs.value.indexOfFirst { it.id == savedId } else -1

                    if (restoredIndex >= 0) {
                        PlayerManager.setQueue(_songs.value, restoredIndex, savedPos)
                        PlayerManager.getOrCreate(context).pause()
                    } else if (PlayerManager.queue.value.isEmpty()) {
                        // 2) Otherwise just prepare the queue — don't autoplay
                        PlayerManager.setQueue(_songs.value, 0)
                        PlayerManager.getOrCreate(context).pause()
                    }
                } catch (_: Exception) {}
            }
        }
    }

    fun playAt(index: Int) {
        val context = getApplication<Application>()
        val list = _songs.value
        if (index in list.indices) {
            PlayerManager.playSong(context, list, index)
            savePlaybackState()
        }
    }

    fun playSong(song: DeviceSong) {
        val context = getApplication<Application>()
        val list = _songs.value
        val idx = list.indexOfFirst { it.id == song.id }.takeIf { it >= 0 } ?: 0
        PlayerManager.playSong(context, list.ifEmpty { listOf(song) }, idx)
        savePlaybackState()
    }

    fun togglePlayPause() {
        val playing = PlayerManager.togglePlayPause()
        if (!playing) savePlaybackState() // remember the exact spot on pause
    }
    fun next() = PlayerManager.next()
    fun previous() = PlayerManager.previous()
    fun seekTo(ms: Long) = PlayerManager.seekTo(ms)
    fun seekBy(deltaMs: Long) = PlayerManager.seekBy(deltaMs)
    fun cycleSpeed(): Float = PlayerManager.cycleSpeed()
    /** Sleep-timer presets in minutes: off → 15 → 30 → 45 → 60 → off … */
    fun cycleSleepTimer(): Int {
        val remaining = PlayerManager.sleepTimerRemainingSec.value
        val next = when {
            remaining <= 0 -> 15
            remaining <= 15 * 60 -> 30
            remaining <= 30 * 60 -> 45
            remaining <= 45 * 60 -> 60
            else -> 0
        }
        PlayerManager.startSleepTimer(next)
        return next
    }
    fun toggleShuffle() = PlayerManager.toggleShuffle()
    fun toggleRepeat() = PlayerManager.toggleRepeat()
    fun cycleRepeatMode(): RepeatMode = PlayerManager.cycleRepeatMode()

    // ── Details window ──────────────────────────────────────────────────────
    fun loadDetails(song: DeviceSong?) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            _songDetails.value = withContext(Dispatchers.IO) {
                song?.let { MusicRepository.loadDetails(context, it) }
            }
        }
    }

    // ── Playback-animation window ───────────────────────────────────────────
    fun setPlaybackAnimation(style: String) {
        val context = getApplication<Application>()
        _playbackAnimation.value = style
        viewModelScope.launch {
            try {
                Prefs.setPlaybackAnimation(context, style)
            } catch (_: Exception) {
            }
        }
    }

    // ── Speed window ────────────────────────────────────────────────────────
    fun setSpeed(speed: Float) = PlayerManager.setSpeed(speed)

    // ── Sleep-timer window ──────────────────────────────────────────────────
    fun setSleepTimer(minutes: Int) = PlayerManager.startSleepTimer(minutes)
    fun cancelSleepTimer() = PlayerManager.startSleepTimer(0)

    // ── Delete song ─────────────────────────────────────────────────────────
    fun deleteSong(song: DeviceSong, onFinished: (Boolean) -> Unit) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                MusicRepository.deleteSong(context, song)
            }
            when (result) {
                MusicRepository.DeleteResult.DONE -> {
                    finishDelete(song)
                    onFinished(true)
                }

                MusicRepository.DeleteResult.NEEDS_SYSTEM_CONFIRM -> {
                    // The system asked the user for confirmation — wait for it.
                    var gone = false
                    for (attempt in 0 until 8) {
                        delay(1200)
                        val exists = withContext(Dispatchers.IO) {
                            MusicRepository.songExists(context, song.id)
                        }
                        if (!exists) {
                            gone = true
                            break
                        }
                    }
                    if (gone) finishDelete(song)
                    onFinished(gone)
                }

                else -> onFinished(false)
            }
        }
    }

    private fun finishDelete(song: DeviceSong) {
        if (PlayerManager.currentSong.value?.id == song.id) {
            PlayerManager.stopAndClear()
        }
        _songs.value = _songs.value.filterNot { it.id == song.id }
        val context = getApplication<Application>()
        viewModelScope.launch {
            _albums.value = withContext(Dispatchers.IO) { MusicRepository.loadAlbums(context) }
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0) return "0:00"
        val totalSeconds = durationMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%d:%02d".format(minutes, seconds)
    }

    override fun onCleared() {
        progressJob?.cancel()
        super.onCleared()
    }
}
