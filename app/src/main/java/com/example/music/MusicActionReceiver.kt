package com.example.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.MusicSource
import com.example.widget.BaseMyWidgetProvider

class MusicActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val sourceName = intent.getStringExtra(MusicBridge.EXTRA_MUSIC_SOURCE)
        val source = runCatching { MusicSource.valueOf(sourceName ?: "") }.getOrDefault(MusicSource.LOCAL_MUSIC)

        when (source) {
            MusicSource.LOCAL_MUSIC -> {
                MusicPlaybackService.sendAction(context, action)
            }
            MusicSource.SPOTIFY, MusicSource.YOUTUBE_MUSIC -> {
                val handled = MusicBridge.sendExternalTransportAction(context, source, action)
                if (!handled) {
                    MusicBridge.openExternalMusicApp(context, source)
                } else {
                    MusicBridge.refreshExternalSessions(context)
                    BaseMyWidgetProvider.refreshAllMusicWidgets(context)
                }
            }
        }
    }
}
