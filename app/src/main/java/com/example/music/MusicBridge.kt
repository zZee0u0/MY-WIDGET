package com.example.music

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.model.MusicSource
import com.example.renderer.MusicPlaybackSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalAudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumId: Long
)

object MusicBridge {
    private val _localTracks = MutableStateFlow<List<LocalAudioTrack>>(emptyList())
    val localTracks: StateFlow<List<LocalAudioTrack>> = _localTracks.asStateFlow()

    private val _currentLocalIndex = MutableStateFlow(0)
    val currentLocalIndex: StateFlow<Int> = _currentLocalIndex.asStateFlow()

    private val _localSnapshot = MutableStateFlow(
        MusicPlaybackSnapshot(
            source = MusicSource.LOCAL_MUSIC,
            trackTitle = "No local track selected",
            artist = "Tap to choose local music",
            isConnected = false,
            statusMessage = "Load songs from your device"
        )
    )
    val localSnapshot: StateFlow<MusicPlaybackSnapshot> = _localSnapshot.asStateFlow()

    private val _spotifySnapshot = MutableStateFlow(
        MusicPlaybackSnapshot(
            source = MusicSource.SPOTIFY,
            trackTitle = "Spotify",
            artist = "Connect notification access or open Spotify",
            isConnected = false,
            statusMessage = "Tap to open Spotify"
        )
    )
    val spotifySnapshot: StateFlow<MusicPlaybackSnapshot> = _spotifySnapshot.asStateFlow()

    private val _youtubeMusicSnapshot = MutableStateFlow(
        MusicPlaybackSnapshot(
            source = MusicSource.YOUTUBE_MUSIC,
            trackTitle = "YouTube Music",
            artist = "Connect notification access or open YT Music",
            isConnected = false,
            statusMessage = "Tap to open YouTube Music"
        )
    )
    val youtubeMusicSnapshot: StateFlow<MusicPlaybackSnapshot> = _youtubeMusicSnapshot.asStateFlow()

    fun updateLocalTracks(tracks: List<LocalAudioTrack>) {
        _localTracks.value = tracks
        if (tracks.isNotEmpty() && _currentLocalIndex.value !in tracks.indices) {
            _currentLocalIndex.value = 0
        }
    }

    fun updateLocalSnapshot(snapshot: MusicPlaybackSnapshot, trackIndex: Int? = null) {
        if (trackIndex != null) _currentLocalIndex.value = trackIndex
        _localSnapshot.value = snapshot
    }

    fun updateExternalSnapshot(source: MusicSource, snapshot: MusicPlaybackSnapshot) {
        when (source) {
            MusicSource.SPOTIFY -> _spotifySnapshot.value = snapshot
            MusicSource.YOUTUBE_MUSIC -> _youtubeMusicSnapshot.value = snapshot
            MusicSource.LOCAL_MUSIC -> _localSnapshot.value = snapshot
        }
    }

    fun snapshotFor(source: MusicSource): MusicPlaybackSnapshot = when (source) {
        MusicSource.LOCAL_MUSIC -> _localSnapshot.value
        MusicSource.SPOTIFY -> _spotifySnapshot.value
        MusicSource.YOUTUBE_MUSIC -> _youtubeMusicSnapshot.value
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun isPackageInstalled(context: Context, packageName: String?): Boolean {
        if (packageName == null) return true
        return runCatching {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            true
        }.getOrElse {
            @Suppress("DEPRECATION")
            runCatching { context.packageManager.getPackageInfo(packageName, 0); true }.getOrDefault(false)
        }
    }

    fun openExternalMusicApp(context: Context, source: MusicSource): Boolean {
        val pkg = source.packageName ?: return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun refreshExternalSessions(context: Context) {
        if (!isNotificationAccessEnabled(context)) return
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val component = ComponentName(context, WidgetMediaNotificationListener::class.java)
        val controllers = runCatching { manager.getActiveSessions(component) }.getOrNull() ?: return
        syncControllers(controllers)
    }

    fun syncControllers(controllers: List<MediaController>) {
        var foundSpotify = false
        var foundYt = false
        for (controller in controllers) {
            when (controller.packageName) {
                MusicSource.SPOTIFY.packageName -> {
                    foundSpotify = true
                    _spotifySnapshot.value = extractSnapshot(MusicSource.SPOTIFY, controller)
                }
                MusicSource.YOUTUBE_MUSIC.packageName -> {
                    foundYt = true
                    _youtubeMusicSnapshot.value = extractSnapshot(MusicSource.YOUTUBE_MUSIC, controller)
                }
            }
        }
        if (!foundSpotify) {
            _spotifySnapshot.value = MusicPlaybackSnapshot(
                source = MusicSource.SPOTIFY,
                trackTitle = "Spotify",
                artist = "Play a song in Spotify to sync",
                isConnected = false,
                statusMessage = "Waiting for active Spotify playback"
            )
        }
        if (!foundYt) {
            _youtubeMusicSnapshot.value = MusicPlaybackSnapshot(
                source = MusicSource.YOUTUBE_MUSIC,
                trackTitle = "YouTube Music",
                artist = "Play a song in YT Music to sync",
                isConnected = false,
                statusMessage = "Waiting for active YT Music playback"
            )
        }
    }

    private fun extractSnapshot(source: MusicSource, controller: MediaController): MusicPlaybackSnapshot {
        val meta = controller.metadata
        val state = controller.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: source.displayName
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: "Playing via ${source.displayName}"
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val art: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0L } ?: 180_000L
        val pos = state?.position ?: 0L
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        return MusicPlaybackSnapshot(
            source = source,
            trackTitle = title,
            artist = artist,
            album = album,
            albumArtBitmap = art,
            isPlaying = isPlaying,
            positionMs = pos,
            durationMs = duration,
            isConnected = true,
            statusMessage = if (isPlaying) "Playing" else "Paused"
        )
    }

    fun sendExternalTransportAction(context: Context, source: MusicSource, action: String): Boolean {
        if (!isNotificationAccessEnabled(context)) return false
        val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return false
        val component = ComponentName(context, WidgetMediaNotificationListener::class.java)
        val controllers = runCatching { manager.getActiveSessions(component) }.getOrNull() ?: return false
        val target = controllers.firstOrNull { it.packageName == source.packageName } ?: return false
        val controls = target.transportControls
        when (action) {
            ACTION_PLAY_PAUSE -> {
                val isPlaying = target.playbackState?.state == PlaybackState.STATE_PLAYING
                if (isPlaying) controls.pause() else controls.play()
            }
            ACTION_NEXT -> controls.skipToNext()
            ACTION_PREV -> controls.skipToPrevious()
            else -> return false
        }
        return true
    }

    const val ACTION_PLAY_PAUSE = "com.example.action.MUSIC_PLAY_PAUSE"
    const val ACTION_NEXT = "com.example.action.MUSIC_NEXT"
    const val ACTION_PREV = "com.example.action.MUSIC_PREV"
    const val EXTRA_MUSIC_SOURCE = "extra_music_source"
}
