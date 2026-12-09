package com.example.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.MusicSource
import com.example.renderer.MusicPlaybackSnapshot
import com.example.widget.BaseMyWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MusicPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private var progressJob: Job? = null
    private var currentIndex: Int = 0
    private var isPrepared: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        mediaSession = MediaSession(this, "MyWidgetMusicSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = togglePlayPause(forcePlay = true)
                override fun onPause() = togglePlayPause(forcePause = true)
                override fun onSkipToNext() = skip(1)
                override fun onSkipToPrevious() = skip(-1)
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_INDEX -> {
                val idx = intent.getIntExtra(EXTRA_TRACK_INDEX, 0)
                scope.launch {
                    ensureTracksLoaded()
                    playTrackAt(idx)
                }
            }
            MusicBridge.ACTION_PLAY_PAUSE -> {
                scope.launch {
                    ensureTracksLoaded()
                    togglePlayPause()
                }
            }
            MusicBridge.ACTION_NEXT -> {
                scope.launch {
                    ensureTracksLoaded()
                    skip(1)
                }
            }
            MusicBridge.ACTION_PREV -> {
                scope.launch {
                    ensureTracksLoaded()
                    skip(-1)
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun ensureTracksLoaded() {
        if (MusicBridge.localTracks.value.isEmpty() && LocalMusicRepository.hasAudioPermission(this)) {
            LocalMusicRepository.queryLocalTracks(this)
        }
    }

    private fun playTrackAt(index: Int) {
        val tracks = MusicBridge.localTracks.value
        if (tracks.isEmpty()) {
            MusicBridge.updateLocalSnapshot(
                MusicPlaybackSnapshot(
                    source = MusicSource.LOCAL_MUSIC,
                    trackTitle = "No local songs found",
                    artist = "Grant audio permission in app",
                    isConnected = false
                )
            )
            BaseMyWidgetProvider.refreshAllMusicWidgets(this)
            return
        }
        currentIndex = ((index % tracks.size) + tracks.size) % tracks.size
        val track = tracks[currentIndex]

        runCatching {
            mediaPlayer?.release()
            isPrepared = false
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(this@MusicPlaybackService, track.contentUri)
                setOnPreparedListener { mp ->
                    isPrepared = true
                    mp.start()
                    updateStateAndNotify(track, isPlaying = true)
                    startProgressLoop(track)
                }
                setOnCompletionListener {
                    skip(1)
                }
                prepareAsync()
            }
        }.onFailure {
            updateStateAndNotify(track, isPlaying = false, statusMsg = "Unable to play track")
        }
    }

    private fun togglePlayPause(forcePlay: Boolean = false, forcePause: Boolean = false) {
        val tracks = MusicBridge.localTracks.value
        if (tracks.isEmpty()) {
            playTrackAt(0)
            return
        }
        val mp = mediaPlayer
        if (mp == null || !isPrepared) {
            playTrackAt(MusicBridge.currentLocalIndex.value)
            return
        }
        val track = tracks.getOrNull(currentIndex) ?: return
        val shouldPlay = when {
            forcePlay -> true
            forcePause -> false
            else -> !mp.isPlaying
        }
        if (shouldPlay && !mp.isPlaying) {
            mp.start()
            updateStateAndNotify(track, isPlaying = true)
            startProgressLoop(track)
        } else if (!shouldPlay && mp.isPlaying) {
            mp.pause()
            progressJob?.cancel()
            updateStateAndNotify(track, isPlaying = false)
        }
    }

    private fun skip(delta: Int) {
        val tracks = MusicBridge.localTracks.value
        if (tracks.isEmpty()) return
        playTrackAt(currentIndex + delta)
    }

    private fun startProgressLoop(track: LocalAudioTrack) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && mediaPlayer?.isPlaying == true) {
                val pos = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
                val current = MusicBridge.localSnapshot.value
                MusicBridge.updateLocalSnapshot(
                    current.copy(positionMs = pos, durationMs = track.durationMs),
                    trackIndex = currentIndex
                )
                delay(2000L)
            }
        }
    }

    private fun updateStateAndNotify(track: LocalAudioTrack, isPlaying: Boolean, statusMsg: String = "") {
        val art = LocalMusicRepository.loadAlbumArt(this, track)
        val pos = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
        MusicBridge.updateLocalSnapshot(
            MusicPlaybackSnapshot(
                source = MusicSource.LOCAL_MUSIC,
                trackTitle = track.title,
                artist = track.artist,
                album = track.album,
                albumArtBitmap = art,
                isPlaying = isPlaying,
                positionMs = pos,
                durationMs = track.durationMs,
                isConnected = true,
                statusMessage = statusMsg.ifBlank { if (isPlaying) "Playing" else "Paused" }
            ),
            trackIndex = currentIndex
        )
        val pbState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS
            )
            .setState(
                if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                pos,
                1f
            )
            .build()
        mediaSession?.setPlaybackState(pbState)

        if (isPlaying) {
            startForeground(NOTIFICATION_ID, buildNotification(track, true))
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification(track, false))
        }
        BaseMyWidgetProvider.refreshAllMusicWidgets(this)
    }

    private fun buildNotification(track: LocalAudioTrack, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, MusicPlaybackService::class.java).apply { action = MusicBridge.ACTION_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, MusicPlaybackService::class.java).apply { action = MusicBridge.ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPauseIntent
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_music),
                NotificationManager.IMPORTANCE_LOW
            )
            mgr.createNotificationChannel(ch)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        progressJob?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
        mediaSession?.release()
        mediaSession = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_INDEX = "com.example.action.PLAY_LOCAL_INDEX"
        const val EXTRA_TRACK_INDEX = "extra_track_index"
        private const val CHANNEL_ID = "my_widget_music_playback"
        private const val NOTIFICATION_ID = 4041

        fun sendAction(context: Context, action: String, trackIndex: Int? = null) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                this.action = action
                if (trackIndex != null) putExtra(EXTRA_TRACK_INDEX, trackIndex)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && action == ACTION_PLAY_INDEX) {
                runCatching { context.startForegroundService(intent) }.onFailure { context.startService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}
