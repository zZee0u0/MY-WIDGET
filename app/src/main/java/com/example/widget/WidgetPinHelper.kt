package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.example.R
import com.example.data.WidgetRepository
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetConfigSerializer
import com.example.model.WidgetShape
import com.example.model.WidgetSizePreset
import com.example.music.MusicBridge
import com.example.renderer.MusicPlaybackSnapshot
import com.example.renderer.WidgetBitmapRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

enum class PinLaunchOutcome {
    REQUESTED_PIN_DIALOG,
    UNSUPPORTED_USE_MANUAL_PICKER
}

object WidgetPinHelper {

    private val _pinEvents = MutableSharedFlow<Pair<Int, String>>(extraBufferCapacity = 8)
    val pinEvents: SharedFlow<Pair<Int, String>> = _pinEvents.asSharedFlow()

    internal fun notifyPinned(appWidgetId: Int, widgetName: String) {
        _pinEvents.tryEmit(appWidgetId to widgetName)
    }

    fun providerClassForConfig(config: WidgetConfig): Class<out BaseMyWidgetProvider> {
        return when (config.category) {
            WidgetCategory.CLOCK -> ClockWidgetProvider::class.java
            WidgetCategory.CALENDAR -> CalendarWidgetProvider::class.java
            WidgetCategory.MUSIC -> MusicWidgetProvider::class.java
            WidgetCategory.PHOTO -> {
                when {
                    config.shape == WidgetShape.HORIZONTAL_RECTANGLE ||
                        config.shape == WidgetShape.PILL ||
                        config.shape == WidgetShape.ROUNDED_RECTANGLE ||
                        config.sizePreset == WidgetSizePreset.WIDE_4X2 -> PhotoWideWidgetProvider::class.java

                    config.shape == WidgetShape.VERTICAL_RECTANGLE ||
                        config.shape == WidgetShape.ARCH ||
                        config.sizePreset == WidgetSizePreset.TALL_2X4 -> PhotoTallWidgetProvider::class.java

                    else -> PhotoWidgetProvider::class.java
                }
            }
        }
    }

    fun canRequestDirectPin(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appWidgetManager = AppWidgetManager.getInstance(context)
        return appWidgetManager.isRequestPinAppWidgetSupported
    }

    suspend fun requestPinToHomeScreen(context: Context, config: WidgetConfig): PinLaunchOutcome {
        val repo = WidgetRepository(context)
        val saved = repo.saveWidgetDesign(config)
        repo.setPendingPinConfig(saved)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return PinLaunchOutcome.UNSUPPORTED_USE_MANUAL_PICKER
        }

        val appWidgetManager = AppWidgetManager.getInstance(context)
        if (!appWidgetManager.isRequestPinAppWidgetSupported) {
            return PinLaunchOutcome.UNSUPPORTED_USE_MANUAL_PICKER
        }

        val providerClass = providerClassForConfig(saved)
        val provider = ComponentName(context, providerClass)

        val callbackIntent = Intent(context, WidgetPinnedReceiver::class.java).apply {
            action = WidgetPinnedReceiver.ACTION_WIDGET_PINNED
            putExtra(WidgetPinnedReceiver.EXTRA_CONFIG_JSON, WidgetConfigSerializer.toJson(saved))
            putExtra(WidgetPinnedReceiver.EXTRA_CATEGORY, saved.category.name)
            putExtra(WidgetPinnedReceiver.EXTRA_WIDGET_NAME, saved.name)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val successCallback = PendingIntent.getBroadcast(
            context,
            saved.id.hashCode(),
            callbackIntent,
            piFlags
        )

        // Render live preview RemoteViews for the Android O+ system pin confirmation dialog
        val (previewW, previewH) = BaseMyWidgetProvider.computeTargetBitmapSize(context, null, saved)
        val musicSnapshot = if (saved.category == WidgetCategory.MUSIC) {
            MusicBridge.snapshotFor(saved.musicConfig.source)
        } else {
            MusicPlaybackSnapshot()
        }
        val previewBitmap = WidgetBitmapRenderer.renderWidgetBitmap(
            context = context,
            config = saved,
            widthPx = previewW,
            heightPx = previewH,
            nowDateTime = ZonedDateTime.now(),
            musicSnapshot = musicSnapshot
        )
        val previewLayoutId = if (saved.category == WidgetCategory.MUSIC) {
            R.layout.widget_music_host_layout
        } else {
            R.layout.widget_host_layout
        }
        val previewRemoteViews = RemoteViews(context.packageName, previewLayoutId).apply {
            setImageViewBitmap(R.id.widget_bitmap_view, previewBitmap)
        }

        val extras = Bundle().apply {
            putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewRemoteViews)
            putString(WidgetPinnedReceiver.EXTRA_CONFIG_JSON, WidgetConfigSerializer.toJson(saved))
        }

        val accepted = runCatching {
            appWidgetManager.requestPinAppWidget(provider, extras, successCallback)
        }.getOrDefault(false)

        return if (accepted) {
            PinLaunchOutcome.REQUESTED_PIN_DIALOG
        } else {
            PinLaunchOutcome.UNSUPPORTED_USE_MANUAL_PICKER
        }
    }
}

class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val json = intent.getStringExtra(EXTRA_CONFIG_JSON)
        val catName = intent.getStringExtra(EXTRA_CATEGORY)
        val widgetName = intent.getStringExtra(EXTRA_WIDGET_NAME) ?: "Widget"
        val fallbackCategory = runCatching { WidgetCategory.valueOf(catName ?: "") }.getOrDefault(WidgetCategory.PHOTO)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                val repo = WidgetRepository(context)
                val config = WidgetConfigSerializer.fromJson(json) ?: repo.consumePendingPinConfig()
                if (config != null) {
                    repo.bindConfigToAppWidgetId(appWidgetId, config)
                }
                BaseMyWidgetProvider.updateSingleWidgetInternal(
                    context = context,
                    appWidgetManager = AppWidgetManager.getInstance(context),
                    appWidgetId = appWidgetId,
                    fallbackCategory = config?.category ?: fallbackCategory
                )
                WidgetUpdateScheduler.syncSchedules(context)
                WidgetPinHelper.notifyPinned(appWidgetId, config?.name ?: widgetName)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        const val ACTION_WIDGET_PINNED = "com.example.action.WIDGET_PINNED"
        const val EXTRA_CONFIG_JSON = "extra_config_json"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_WIDGET_NAME = "extra_widget_name"
    }
}
