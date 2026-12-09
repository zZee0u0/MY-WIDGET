package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object WidgetUpdateScheduler {

    const val ACTION_CLOCK_TICK = "com.example.action.CLOCK_TICK_UPDATE"
    const val ACTION_CALENDAR_MIDNIGHT = "com.example.action.CALENDAR_MIDNIGHT_UPDATE"

    fun syncSchedules(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val hasClocks = mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java)).isNotEmpty()
        val hasCalendars = mgr.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java)).isNotEmpty()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val clockPi = PendingIntent.getBroadcast(
            context,
            9001,
            Intent(context, WidgetSystemReceiver::class.java).apply { action = ACTION_CLOCK_TICK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (hasClocks) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val interactive = pm?.isInteractive ?: true
            val nowMillis = System.currentTimeMillis()
            val nextMinuteMillis = if (interactive) {
                ((nowMillis / 60_000L) + 1L) * 60_000L + 250L
            } else {
                // Respect battery when screen is off by backing off to 15-minute intervals; screen-on triggers immediate refresh
                nowMillis + 15 * 60_000L
            }
            alarmManager.set(AlarmManager.RTC, nextMinuteMillis, clockPi)
        } else {
            alarmManager.cancel(clockPi)
        }

        val calPi = PendingIntent.getBroadcast(
            context,
            9002,
            Intent(context, WidgetSystemReceiver::class.java).apply { action = ACTION_CALENDAR_MIDNIGHT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (hasCalendars) {
            val now = ZonedDateTime.now()
            val nextMidnight = now.truncatedTo(ChronoUnit.DAYS).plusDays(1).plusSeconds(5)
            alarmManager.set(AlarmManager.RTC, nextMidnight.toInstant().toEpochMilli(), calPi)
        } else {
            alarmManager.cancel(calPi)
        }
    }
}
