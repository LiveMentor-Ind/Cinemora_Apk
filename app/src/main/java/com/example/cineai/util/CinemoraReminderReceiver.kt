package com.example.cineai.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver triggered by AlarmManager to send 2-3 day inactivity re-engagement reminders
 * and weekend specials even when CineMora is in the background or killed.
 */
class CinemoraReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            CinemoraNotificationHelper.init(context)
            CinemoraNotificationHelper.checkInactivityAndNotify(context)
            CinemoraNotificationHelper.checkWeekendSpecialAndNotify(context)
            // Schedule next check
            CinemoraNotificationHelper.scheduleInactivityAlarm(context)
        } catch (_: Exception) {}
    }
}
