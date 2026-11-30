package com.example.cineai.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.cineai.MainActivity
import com.example.cineai.R

object CinemoraNotificationHelper {

    private const val CHANNEL_ID = "cinemora_engagement"
    private const val CHANNEL_NAME = "Cinemora Cinema Updates"
    private const val CHANNEL_DESC = "Notifications for new premieres, creator followers, and movie updates"
    private const val PREFS_NAME = "cinemora_notifications_prefs"
    private const val KEY_LAST_NOTIF_TIME = "last_notification_timestamp"
    private const val KEY_LAST_ACTIVE_TIME = "last_active_timestamp"
    private const val KEY_LAST_WEEKEND_NOTIF_TIME = "last_weekend_notif_timestamp"
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    private const val TWO_DAYS_MS = 48L * 60L * 60L * 1000L
    private const val FOUR_DAYS_MS = 4L * 24L * 60L * 60L * 1000L

    fun init(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
                enableLights(true)
                enableVibration(true)
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val CREATOR_WEEKEND_MESSAGES = listOf(
        Pair(
            "🎬 Studio Pulse: Audiences Are Gathering",
            "Indie cineastes are exploring Cinemora this weekend. Check your filmmaker dashboard, viewer ratings, and engagement metrics."
        ),
        Pair(
            "🌟 Director's Spotlight",
            "Bold independent cinema begins with visionary storytellers. See how fellow creators are premiering and connect with new supporters."
        ),
        Pair(
            "📽️ Studio Insights: Weekend Traffic Is Live",
            "Cinema fans are streaming original works tonight. Open your Creator Studio to inspect your community reach and qualified views."
        ),
        Pair(
            "✨ Creative Inspiration",
            "Every story deserves a screen. Unwind with acclaimed works from the creator community and spark ideas for your next release."
        ),
        Pair(
            "🎞️ Community Box Office Pulse",
            "Audiences across the platform are discovering new indie voices. Check new follower reactions and reviews on your film."
        ),
        Pair(
            "🎥 Behind The Lens: Your Audience Awaits",
            "Weekend screening hours are at their peak. Share your film with your audience or review your production milestones."
        )
    )

    private val VIEWER_WEEKEND_MESSAGES = listOf(
        Pair(
            "🍿 Friday Premiere Lounge",
            "Kick off your weekend with hand-curated independent cinema streaming ad-free. Your personal screening begins now."
        ),
        Pair(
            "🎬 Saturday Night Cinema",
            "Immerse yourself in tonight's top-rated indie stories and original gems crafted by passionate filmmakers on Cinemora."
        ),
        Pair(
            "🌙 Sunday Cinema Sanctuary",
            "Slow down and escape into unforgettable cinematic worlds before the new week begins. Fresh releases are streaming now."
        ),
        Pair(
            "✨ Curated Indie Discovery",
            "Tired of mainstream algorithms? Discover authentic, award-worthy creator films selected especially for film lovers."
        ),
        Pair(
            "🎟️ Front Row Festival Screening",
            "Original stories, gripping drama, and visionary sci-fi are waiting on Cinemora — where every film deserves a screen."
        ),
        Pair(
            "💫 Hidden Gem Spotlight",
            "A newly acclaimed independent release is trending this weekend. Grab your popcorn and enjoy the magic of pure cinema."
        )
    )

    private val CREATOR_INACTIVITY_MESSAGES = listOf(
        Pair(
            "🎬 Your Filmmaker Studio Misses You",
            "The community is active and discovering cinema. Check back into your studio to review audience feedback and stats."
        ),
        Pair(
            "🌟 Return to the Director's Chair",
            "Audiences on Cinemora are looking for fresh, original stories. Check what's captivating cineastes this week."
        )
    )

    private val VIEWER_INACTIVITY_MESSAGES = listOf(
        Pair(
            "🍿 Cinemora Misses You!",
            "Fresh independent films and premiere releases are waiting for you — where your film deserves a screen."
        ),
        Pair(
            "🎥 New Stories Streaming Now",
            "Don't miss the newest indie festival arrivals. Your next favorite film is waiting on Cinemora."
        )
    )

    private fun isUserCreator(context: Context): Boolean {
        return try {
            val userPrefs = context.getSharedPreferences("cinemora_user_session", Context.MODE_PRIVATE)
            val role = userPrefs.getString("role", "VIEWER") ?: "VIEWER"
            role.equals("CREATOR", ignoreCase = true) || role.equals("ADMIN", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks if the user has been inactive for 2-3 days and sends an emotional,
     * inviting welcome-back notification without spamming.
     */
    fun checkInactivityAndNotify(context: Context) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val lastActive = prefs.getLong(KEY_LAST_ACTIVE_TIME, 0L)
        val lastNotif = prefs.getLong(KEY_LAST_NOTIF_TIME, 0L)

        // If inactive for more than 48 hours and we haven't notified in the last 24 hours
        if (lastActive > 0 && (now - lastActive > TWO_DAYS_MS) && (now - lastNotif > ONE_DAY_MS)) {
            val isCreator = isUserCreator(context)
            val list = if (isCreator) CREATOR_INACTIVITY_MESSAGES else VIEWER_INACTIVITY_MESSAGES
            val lastIdx = prefs.getInt("last_inactivity_notif_idx", -1)
            val nextIdx = (lastIdx + 1) % list.size
            prefs.edit()
                .putInt("last_inactivity_notif_idx", nextIdx)
                .putLong(KEY_LAST_NOTIF_TIME, now)
                .apply()

            val (title, message) = list[nextIdx]
            sendNotification(
                context = context,
                notificationId = 1001,
                title = title,
                message = message
            )
        }

        // Update active timestamp to now
        prefs.edit().putLong(KEY_LAST_ACTIVE_TIME, now).apply()
    }

    /**
     * Schedules a recurring 48-hour inactivity reminder check using AlarmManager
     */
    fun scheduleInactivityAlarm(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, CinemoraReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                9001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + TWO_DAYS_MS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: Exception) {}
    }

    /**
     * Weekend Cinema Special notification:
     * Sent on Friday, Saturday, or Sunday with rotating personalized messaging for creators vs viewers.
     */
    fun checkWeekendSpecialAndNotify(context: Context) {
        val calendar = java.util.Calendar.getInstance()
        val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
        val isWeekend = dayOfWeek == java.util.Calendar.FRIDAY ||
                dayOfWeek == java.util.Calendar.SATURDAY ||
                dayOfWeek == java.util.Calendar.SUNDAY

        if (!isWeekend) return

        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val lastWeekendNotif = prefs.getLong(KEY_LAST_WEEKEND_NOTIF_TIME, 0L)

        // Sent at most once per 3-4 days (strict anti-spam cooldown)
        if (now - lastWeekendNotif > FOUR_DAYS_MS) {
            val isCreator = isUserCreator(context)
            val list = if (isCreator) CREATOR_WEEKEND_MESSAGES else VIEWER_WEEKEND_MESSAGES

            val lastIdx = prefs.getInt("last_special_notif_idx", -1)
            val nextIdx = (lastIdx + 1) % list.size
            prefs.edit()
                .putInt("last_special_notif_idx", nextIdx)
                .putLong(KEY_LAST_WEEKEND_NOTIF_TIME, now)
                .apply()

            val (title, message) = list[nextIdx]
            sendNotification(
                context = context,
                notificationId = 1004,
                title = title,
                message = message
            )
        }
    }

    /**
     * Sends notification when a creator gains a new follower.
     */
    fun notifyNewFollower(context: Context, followerMessageOrName: String) {
        val message = if (followerMessageOrName.contains(" ")) {
            followerMessageOrName
        } else {
            "$followerMessageOrName is now following your filmmaker journey on Cinemora."
        }
        sendNotification(
            context = context,
            notificationId = (System.currentTimeMillis() % 100000).toInt(),
            title = "New Audience Follower!",
            message = message
        )
    }

    /**
     * Sends notification when a new premiere film arrives.
     */
    fun notifyNewPremiere(context: Context, filmTitle: String, genre: String) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val lastNotif = prefs.getLong(KEY_LAST_NOTIF_TIME, 0L)

        if (now - lastNotif > ONE_DAY_MS) { // at most once per day for film releases
            sendNotification(
                context = context,
                notificationId = 1003,
                title = "New Premiere: $filmTitle",
                message = "Now streaming in $genre on Cinemora - where your film deserves a screen."
            )
            prefs.edit().putLong(KEY_LAST_NOTIF_TIME, now).apply()
        }
    }

    const val NOTIFICATION_ID_APP_UPDATE = 8888

    /**
     * Direct broadcast notification dispatched from Admin dashboard.
     */
    fun sendBroadcastNotification(context: Context, title: String, message: String, downloadUrl: String? = null) {
        val intent = if (!downloadUrl.isNullOrBlank()) {
            val raw = downloadUrl.trim()
            val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        }
        sendNotification(
            context = context,
            notificationId = NOTIFICATION_ID_APP_UPDATE,
            title = title,
            message = message,
            customIntent = intent
        )
    }

    /**
     * Cancels and removes the app update notification once the user has updated to the new version.
     */
    fun cancelAppUpdateNotification(context: Context) {
        try {
            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.cancel(NOTIFICATION_ID_APP_UPDATE)
        } catch (_: Exception) {}
    }

    /**
     * Schedules and confirms a 24-hour reminder when a film's daily Drive bandwidth has capped.
     */
    fun scheduleScreeningReminder(context: Context, filmTitle: String) {
        try {
            val prefs = getPrefs(context)
            val now = System.currentTimeMillis()
            prefs.edit().putLong("drive_quota_reminder_${filmTitle.hashCode()}", now + ONE_DAY_MS).apply()

            android.widget.Toast.makeText(
                context,
                "✓ Reminder set! We'll notify you when '$filmTitle' resumes screening tomorrow.",
                android.widget.Toast.LENGTH_LONG
            ).show()

            sendNotification(
                context = context,
                notificationId = (System.currentTimeMillis() % 90000 + 10000).toInt(),
                title = "🎬 Screening Reserved: $filmTitle",
                message = "Your VIP screening pass is held. Stream access will automatically reopen tomorrow on Cinemora!"
            )
        } catch (_: Exception) {}
    }

    private fun sendNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        customIntent: Intent? = null
    ) {
        try {
            val intent = customIntent ?: Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.cinemora_icon)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission denied on Android 13+
        } catch (_: Exception) {}
    }
}
