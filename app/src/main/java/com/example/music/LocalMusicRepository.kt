package com.example.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.model.MusicSource
import com.example.renderer.MusicPlaybackSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LocalMusicRepository {

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun queryLocalTracks(context: Context): List<LocalAudioTrack> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) return@withContext emptyList()
        val tracks = mutableListOf<LocalAudioTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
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

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                while (cursor.moveToNext() && tracks.size < 150) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown Track"
                    val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Unknown Artist"
                    val album = cursor.getString(albumCol) ?: ""
                    val dur = cursor.getLong(durCol).coerceAtLeast(1000L)
                    val albumId = cursor.getLong(albumIdCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    tracks.add(
                        LocalAudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = dur,
                            contentUri = contentUri,
                            albumId = albumId
                        )
                    )
                }
            }
        }
        MusicBridge.updateLocalTracks(tracks)
        if (tracks.isNotEmpty() && !MusicBridge.localSnapshot.value.isConnected) {
            val first = tracks.first()
            val art = loadAlbumArt(context, first)
            MusicBridge.updateLocalSnapshot(
                MusicPlaybackSnapshot(
                    source = MusicSource.LOCAL_MUSIC,
                    trackTitle = first.title,
                    artist = first.artist,
                    album = first.album,
                    albumArtBitmap = art,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = first.durationMs,
                    isConnected = true,
                    statusMessage = "${tracks.size} tracks ready"
                ),
                trackIndex = 0
            )
        }
        tracks
    }

    fun loadAlbumArt(context: Context, track: LocalAudioTrack): Bitmap? {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, track.contentUri)
            val embedded = retriever.embeddedPicture
            retriever.release()
            if (embedded != null) {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                return BitmapFactory.decodeByteArray(embedded, 0, embedded.size, opts)
            }
        }
        return runCatching {
            val albumArtUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                track.albumId
            )
            context.contentResolver.openInputStream(albumArtUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
