package com.example.scheduler

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.alert.PrayerAlertActivity

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_FARD_ID = "rafiq_fard_alerts"
        const val CHANNEL_SUNNAH_ID = "rafiq_sunnah_reminders"
        const val EXTRA_PRAYER_ID = "extra_prayer_id"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_IS_FARD = "extra_is_fard"
        const val EXTRA_FORMATTED_TIME = "extra_formatted_time"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"
    }

    fun notificationIdFor(prayerId: String, isTestAlarm: Boolean = false): Int {
        val base = (prayerId.hashCode() and 0x7FFF) + 1000
        return if (isTestAlarm) base + 5000 else base
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val fardChannel = NotificationChannel(
            CHANNEL_FARD_ID,
            context.getString(R.string.notification_channel_fard_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_fard_desc)
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val sunnahChannel = NotificationChannel(
            CHANNEL_SUNNAH_ID,
            context.getString(R.string.notification_channel_sunnah_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_sunnah_desc)
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(fardChannel)
        nm.createNotificationChannel(sunnahChannel)
    }

    fun buildPrayerNotification(
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        customAudioPlaying: Boolean,
        notificationId: Int = notificationIdFor(prayerId),
        isTestAlarm: Boolean = false
    ): Notification {
        ensureChannels()
        val status = PermissionStatusChecker.check(context)

        val alertIntent = Intent(context, PrayerAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PRAYER_ID, prayerId)
            putExtra(EXTRA_PRAYER_NAME, prayerName)
            putExtra(EXTRA_IS_FARD, isFard)
            putExtra(EXTRA_FORMATTED_TIME, formattedTime)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detailPrayerId = if (prayerId == ReminderScheduler.PRAYER_ID_SUNRISE) "nafilah_duha" else prayerId
        val detailIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PRAYER_ID, detailPrayerId)
        }
        val detailPendingIntent = PendingIntent.getActivity(
            context,
            notificationId + 1,
            detailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_DISMISS_ALERT
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val baseHeadline = if (isFard) "حان الآن وقت $prayerName" else "تذكير بـ $prayerName"
        val headline = if (isTestAlarm) "اختبار: $baseHeadline" else baseHeadline
        val channelId = if (isFard) CHANNEL_FARD_ID else CHANNEL_SUNNAH_ID

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(headline)
            .setContentText(
                if (formattedTime.isNotBlank()) "$formattedTime • $subtitle" else subtitle
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isFard) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(0, context.getString(R.string.open_prayer_details), detailPendingIntent)
            .addAction(0, context.getString(R.string.close_alert), dismissPendingIntent)

        // When our own AudioManager is playing verified audio, keep notification silent to avoid overlap
        if (customAudioPlaying) {
            builder.setSilent(true)
        }

        // Only attach fullScreenIntent if Android allows it; otherwise gracefully fall back to standard notification
        if (status.canUseFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return builder.build()
    }

    fun showBuiltNotification(notificationId: Int, notification: Notification) {
        val status = PermissionStatusChecker.check(context)
        if (!status.canPostNotifications) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked concurrently.
        }
    }

    fun showPrayerNotification(
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        customAudioPlaying: Boolean,
        isTestAlarm: Boolean = false
    ): Int {
        val notificationId = notificationIdFor(prayerId, isTestAlarm)
        val notification = buildPrayerNotification(
            prayerId = prayerId,
            prayerName = prayerName,
            isFard = isFard,
            formattedTime = formattedTime,
            subtitle = subtitle,
            customAudioPlaying = customAudioPlaying,
            notificationId = notificationId,
            isTestAlarm = isTestAlarm
        )
        showBuiltNotification(notificationId, notification)
        return notificationId
    }

    fun cancelNotification(notificationId: Int) {
        if (notificationId <= 0) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }
}
