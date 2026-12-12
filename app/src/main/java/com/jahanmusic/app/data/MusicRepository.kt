package com.jahanmusic.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

data class DeviceSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val albumArtUri: Uri?,
    val contentUri: Uri
)

data class DeviceAlbum(
    val id: Long,
    val name: String,
    val artist: String,
    val songCount: Int
)

object MusicRepository {

    fun loadSongs(context: Context): List<DeviceSong> {
        val songs = mutableListOf<DeviceSong>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn) ?: "Unknown"
                val artist = cursor.getString(artistColumn) ?: "Unknown"
                val album = cursor.getString(albumColumn) ?: "Unknown"
                val duration = cursor.getLong(durationColumn)
                val albumId = cursor.getLong(albumIdColumn)

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                val albumArtUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId
                )

                songs.add(
                    DeviceSong(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        duration = duration,
                        albumArtUri = albumArtUri,
                        contentUri = contentUri
                    )
                )
            }
        }

        return songs
    }

    fun loadAlbums(context: Context): List<DeviceAlbum> {
        val albums = mutableMapOf<Long, DeviceAlbum>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Albums.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Albums._ID,
            MediaStore.Audio.Albums.ALBUM,
            MediaStore.Audio.Albums.ARTIST,
            MediaStore.Audio.Albums.NUMBER_OF_SONGS
        )

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Albums._ID)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Albums.ALBUM)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Albums.ARTIST)
            val songsCountColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Albums.NUMBER_OF_SONGS)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumName = cursor.getString(albumColumn) ?: "Unknown"
                val artist = cursor.getString(artistColumn) ?: "Unknown"
                val songCount = cursor.getInt(songsCountColumn)

                albums[id] = DeviceAlbum(id, albumName, artist, songCount)
            }
        }

        return albums.values.sortedBy { it.name }
    }

    // ── Extra metadata for the song-details window ──────────────────────────
    data class SongDetails(
        val path: String,
        val mimeType: String,
        val bitrate: Int,       // bits per second, 0 = unknown
        val dateAdded: Long,    // seconds since epoch
        val dateModified: Long  // seconds since epoch
    )

    fun loadDetails(context: Context, song: DeviceSong): SongDetails {
        var path = ""
        var mimeType = ""
        var dateAdded = 0L
        var dateModified = 0L

        val projection = arrayOf(
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED
        )

        try {
            context.contentResolver.query(song.contentUri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val iPath = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val iMime = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                    val iAdded = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                    val iModified = c.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                    if (iPath >= 0) path = c.getString(iPath) ?: ""
                    if (iMime >= 0) mimeType = c.getString(iMime) ?: ""
                    if (iAdded >= 0) dateAdded = c.getLong(iAdded)
                    if (iModified >= 0) dateModified = c.getLong(iModified)
                }
            }
        } catch (_: Exception) {
        }

        var bitrate = 0
        try {
            val retriever = android.media.MediaMetadataRetriever()
            retriever.setDataSource(context, song.contentUri)
            bitrate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            retriever.release()
        } catch (_: Exception) {
        }

        return SongDetails(path, mimeType, bitrate, dateAdded, dateModified)
    }

    // ── Deletion ────────────────────────────────────────────────────────────
    enum class DeleteResult { DONE, NEEDS_SYSTEM_CONFIRM, FAILED }

    fun deleteSong(context: Context, song: DeviceSong): DeleteResult {
        // Android 10 and below: the app may delete directly.
        return try {
            val rows = context.contentResolver.delete(song.contentUri, null, null)
            if (rows > 0) DeleteResult.DONE else trySystemConfirm(context, song)
        } catch (_: SecurityException) {
            trySystemConfirm(context, song)
        } catch (_: Exception) {
            DeleteResult.FAILED
        }
    }

    /**
     * Android 11+ refuses direct deletion of media the app does not own, so we
     * hand the request to the system confirmation dialog and let the caller
     * re-check whether the file is really gone.
     */
    private fun trySystemConfirm(context: Context, song: DeviceSong): DeleteResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return DeleteResult.FAILED
        return try {
            val intent = MediaStore.createDeleteRequest(
                context.contentResolver, listOf(song.contentUri)
            )
            val activity = context.findActivity()
                ?: return DeleteResult.FAILED
            activity.startIntentSenderForResult(intent.intentSender, REQUEST_DELETE, null, 0, 0, 0)
            DeleteResult.NEEDS_SYSTEM_CONFIRM
        } catch (_: Exception) {
            DeleteResult.FAILED
        }
    }

    fun songExists(context: Context, id: Long): Boolean {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        return try {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Audio.Media._ID),
                "${MediaStore.Audio.Media._ID} = ?",
                arrayOf(id.toString()),
                null
            )?.use { it.count > 0 } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private const val REQUEST_DELETE = 90210

    private fun Context.findActivity(): android.app.Activity? = when (this) {
        is android.app.Activity -> this
        is android.content.ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
