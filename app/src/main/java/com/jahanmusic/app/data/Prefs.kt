package com.jahanmusic.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val PREFS_NAME = "jahan_prefs"
private val ACCESS_GRANTED = booleanPreferencesKey("access_granted_once")
private val LAST_SONG_ID = longPreferencesKey("last_song_id")
private val LAST_SONG_POS = longPreferencesKey("last_song_pos")
private val PLAYBACK_ANIMATION = stringPreferencesKey("playback_animation")

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = PREFS_NAME)

/**
 * Remembers that the user granted music access once, so the Access page
 * is never shown again on next launches (system permission is the source
 * of truth; this flag avoids re-prompting flows).
 */
object Prefs {
    fun accessGrantedFlow(context: Context): Flow<Boolean> =
        context.appDataStore.data.map { it[ACCESS_GRANTED] ?: false }

    suspend fun setAccessGranted(context: Context) {
        context.appDataStore.edit { it[ACCESS_GRANTED] = true }
    }

    // ── Last playing song: restored when the app opens ─────────────────────
    suspend fun getLastSongId(context: Context): Long =
        context.appDataStore.data.map { it[LAST_SONG_ID] ?: -1L }.first()

    suspend fun getLastSongPos(context: Context): Long =
        context.appDataStore.data.map { it[LAST_SONG_POS] ?: 0L }.first()

    suspend fun setLastSong(context: Context, id: Long, positionMs: Long) {
        context.appDataStore.edit {
            it[LAST_SONG_ID] = id
            it[LAST_SONG_POS] = positionMs.coerceAtLeast(0L)
        }
    }

    // ── Playback animation style (default "off" = user never picked one) ──
    fun playbackAnimationFlow(context: Context): Flow<String> =
        context.appDataStore.data.map { it[PLAYBACK_ANIMATION] ?: "off" }

    suspend fun setPlaybackAnimation(context: Context, style: String) {
        context.appDataStore.edit { it[PLAYBACK_ANIMATION] = style.ifBlank { "off" } }
    }
}
