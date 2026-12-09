package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.WidgetCategory

class WidgetSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WidgetUpdateScheduler.ACTION_CLOCK_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_USER_PRESENT,
            Intent.ACTION_SCREEN_ON -> {
                BaseMyWidgetProvider.refreshAllWidgets(context, WidgetCategory.CLOCK)
                if (intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
                    BaseMyWidgetProvider.refreshAllWidgets(context, WidgetCategory.CALENDAR)
                }
                WidgetUpdateScheduler.syncSchedules(context)
            }

            WidgetUpdateScheduler.ACTION_CALENDAR_MIDNIGHT,
            Intent.ACTION_DATE_CHANGED -> {
                BaseMyWidgetProvider.refreshAllWidgets(context, WidgetCategory.CALENDAR)
                BaseMyWidgetProvider.refreshAllWidgets(context, WidgetCategory.CLOCK)
                WidgetUpdateScheduler.syncSchedules(context)
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                BaseMyWidgetProvider.refreshAllWidgets(context, null)
                WidgetUpdateScheduler.syncSchedules(context)
            }
        }
    }
}
