package com.example.music

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import com.example.model.MusicSource
import com.example.widget.BaseMyWidgetProvider

class WidgetMediaNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private val trackedCallbacks = mutableMapOf<MediaController, MediaController.Callback>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        val list = controllers ?: emptyList()
        attachCallbacks(list)
        MusicBridge.syncControllers(list)
        BaseMyWidgetProvider.refreshAllMusicWidgets(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, WidgetMediaNotificationListener::class.java)
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            val current = sessionManager?.getActiveSessions(component).orEmpty()
            attachCallbacks(current)
            MusicBridge.syncControllers(current)
            BaseMyWidgetProvider.refreshAllMusicWidgets(this)
        }
    }

    override fun onListenerDisconnected() {
        detachAllCallbacks()
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        super.onListenerDisconnected()
    }

    private fun attachCallbacks(controllers: List<MediaController>) {
        detachAllCallbacks()
        controllers.filter {
            it.packageName == MusicSource.SPOTIFY.packageName ||
                it.packageName == MusicSource.YOUTUBE_MUSIC.packageName
        }.forEach { controller ->
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    MusicBridge.refreshExternalSessions(this@WidgetMediaNotificationListener)
                    BaseMyWidgetProvider.refreshAllMusicWidgets(this@WidgetMediaNotificationListener)
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    MusicBridge.refreshExternalSessions(this@WidgetMediaNotificationListener)
                    BaseMyWidgetProvider.refreshAllMusicWidgets(this@WidgetMediaNotificationListener)
                }
            }
            controller.registerCallback(cb)
            trackedCallbacks[controller] = cb
        }
    }

    private fun detachAllCallbacks() {
        trackedCallbacks.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        trackedCallbacks.clear()
    }
}
