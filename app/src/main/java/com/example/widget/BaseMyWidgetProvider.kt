package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.WidgetRepository
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.music.MusicActionReceiver
import com.example.music.MusicBridge
import com.example.renderer.MusicPlaybackSnapshot
import com.example.renderer.WidgetBitmapRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.roundToInt

abstract class BaseMyWidgetProvider : AppWidgetProvider() {

    abstract val defaultCategory: WidgetCategory

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        providerScope.launch {
            try {
                for (appWidgetId in appWidgetIds) {
                    updateSingleWidgetInternal(context, appWidgetManager, appWidgetId, defaultCategory)
                }
                WidgetUpdateScheduler.syncSchedules(context)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        providerScope.launch {
            try {
                updateSingleWidgetInternal(context, appWidgetManager, appWidgetId, defaultCategory, newOptions)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        providerScope.launch {
            try {
                WidgetRepository(context).removeAppWidgetIds(appWidgetIds)
                WidgetUpdateScheduler.syncSchedules(context)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdateScheduler.syncSchedules(context)
    }

    override fun onDisabled(context: Context) {
        WidgetUpdateScheduler.syncSchedules(context)
    }

    companion object {
        private val providerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        suspend fun updateSingleWidgetInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            fallbackCategory: WidgetCategory,
            explicitOptions: Bundle? = null
        ) {
            val repo = WidgetRepository(context)
            var config = repo.getConfigForAppWidgetId(appWidgetId)
            if (config == null) {
                val pending = repo.consumePendingPinConfig()
                config = if (pending != null) {
                    repo.bindConfigToAppWidgetId(appWidgetId, pending)
                    pending
                } else {
                    WidgetConfig.defaultForCategory(fallbackCategory)
                }
            }

            val options = explicitOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val (widthPx, heightPx) = computeTargetBitmapSize(context, options, config)

            val musicSnapshot = if (config.category == WidgetCategory.MUSIC) {
                MusicBridge.refreshExternalSessions(context)
                MusicBridge.snapshotFor(config.musicConfig.source)
            } else {
                MusicPlaybackSnapshot()
            }

            val bitmap = WidgetBitmapRenderer.renderWidgetBitmap(
                context = context,
                config = config,
                widthPx = widthPx,
                heightPx = heightPx,
                nowDateTime = ZonedDateTime.now(),
                musicSnapshot = musicSnapshot
            )

            val views = if (config.category == WidgetCategory.MUSIC) {
                buildMusicRemoteViews(context, appWidgetId, config, bitmap)
            } else {
                buildStandardRemoteViews(context, appWidgetId, config, bitmap)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildStandardRemoteViews(
            context: Context,
            appWidgetId: Int,
            config: WidgetConfig,
            bitmap: android.graphics.Bitmap
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_host_layout)
            views.setImageViewBitmap(R.id.widget_bitmap_view, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_WIDGET_DESIGN_ID, config.id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val pi = PendingIntent.getActivity(
                context,
                appWidgetId + 10_000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root_container, pi)
            return views
        }

        private fun buildMusicRemoteViews(
            context: Context,
            appWidgetId: Int,
            config: WidgetConfig,
            bitmap: android.graphics.Bitmap
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_music_host_layout)
            views.setImageViewBitmap(R.id.widget_bitmap_view, bitmap)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_WIDGET_DESIGN_ID, config.id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val openPi = PendingIntent.getActivity(
                context,
                appWidgetId + 20_000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_bitmap_view, openPi)

            fun musicActionPi(action: String, offset: Int): PendingIntent {
                val intent = Intent(context, MusicActionReceiver::class.java).apply {
                    this.action = action
                    putExtra(MusicBridge.EXTRA_MUSIC_SOURCE, config.musicConfig.source.name)
                }
                return PendingIntent.getBroadcast(
                    context,
                    appWidgetId * 10 + offset,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            views.setOnClickPendingIntent(R.id.btn_music_prev, musicActionPi(MusicBridge.ACTION_PREV, 1))
            views.setOnClickPendingIntent(R.id.btn_music_play_pause, musicActionPi(MusicBridge.ACTION_PLAY_PAUSE, 2))
            views.setOnClickPendingIntent(R.id.btn_music_next, musicActionPi(MusicBridge.ACTION_NEXT, 3))
            return views
        }

        fun computeTargetBitmapSize(
            context: Context,
            options: Bundle?,
            config: WidgetConfig
        ): Pair<Int, Int> {
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val maxW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0

            val fallbackW = config.sizePreset.cols * 82
            val fallbackH = config.sizePreset.rows * 82

            val dpW = max(minW, (maxW * 0.85f).roundToInt()).takeIf { it > 40 } ?: fallbackW
            val dpH = max(minH, (maxH * 0.85f).roundToInt()).takeIf { it > 40 } ?: fallbackH

            var pxW = (dpW * density).roundToInt().coerceAtLeast(180)
            var pxH = (dpH * density).roundToInt().coerceAtLeast(180)

            // Cap bitmap dimensions so Binder IPC never fails on high-density displays
            val maxSide = 740
            if (pxW > maxSide || pxH > maxSide) {
                val scale = maxSide.toFloat() / max(pxW, pxH).toFloat()
                pxW = (pxW * scale).roundToInt().coerceAtLeast(160)
                pxH = (pxH * scale).roundToInt().coerceAtLeast(160)
            }
            return pxW to pxH
        }

        fun updateWidgetImmediate(context: Context, appWidgetId: Int, fallbackCategory: WidgetCategory) {
            val mgr = AppWidgetManager.getInstance(context)
            providerScope.launch {
                updateSingleWidgetInternal(context, mgr, appWidgetId, fallbackCategory)
            }
        }

        fun refreshAllWidgets(context: Context, categoryFilter: WidgetCategory? = null) {
            val mgr = AppWidgetManager.getInstance(context)
            val providers = listOf(
                PhotoWidgetProvider::class.java to WidgetCategory.PHOTO,
                PhotoWideWidgetProvider::class.java to WidgetCategory.PHOTO,
                PhotoTallWidgetProvider::class.java to WidgetCategory.PHOTO,
                ClockWidgetProvider::class.java to WidgetCategory.CLOCK,
                CalendarWidgetProvider::class.java to WidgetCategory.CALENDAR,
                MusicWidgetProvider::class.java to WidgetCategory.MUSIC
            )
            providerScope.launch {
                val repo = WidgetRepository(context)
                for ((cls, cat) in providers) {
                    val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
                    for (id in ids) {
                        val saved = repo.getConfigForAppWidgetId(id)
                        val effectiveCat = saved?.category ?: cat
                        if (categoryFilter == null || effectiveCat == categoryFilter) {
                            updateSingleWidgetInternal(context, mgr, id, cat)
                        }
                    }
                }
            }
        }

        fun refreshAllMusicWidgets(context: Context) {
            refreshAllWidgets(context, WidgetCategory.MUSIC)
        }

        const val EXTRA_WIDGET_DESIGN_ID = "extra_widget_design_id"
    }
}

class PhotoWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.PHOTO
}

class PhotoWideWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.PHOTO
}

class PhotoTallWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.PHOTO
}

class ClockWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.CLOCK
}

class CalendarWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.CALENDAR
}

class MusicWidgetProvider : BaseMyWidgetProvider() {
    override val defaultCategory: WidgetCategory = WidgetCategory.MUSIC
}
