package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RafiqApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PrayerAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PRAYER_ALARM = "com.example.ACTION_PRAYER_ALARM"
        const val ACTION_DISMISS_ALERT = "com.example.ACTION_DISMISS_ALERT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? RafiqApplication ?: return
        val container = app.container

        when (intent.action) {
            ACTION_DISMISS_ALERT -> {
                val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, 0)
                container.audioManager.stop()
                PrayerAlertForegroundService.stopAlert(context, notifId)
                container.notificationHelper.cancelNotification(notifId)
            }
            ACTION_PRAYER_ALARM -> {
                val prayerId = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID) ?: return
                val prayerName = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_NAME) ?: "الصلاة"
                val isFard = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_FARD, false)
                val formattedTime = intent.getStringExtra(NotificationHelper.EXTRA_FORMATTED_TIME) ?: ""
                val subtitle = intent.getStringExtra(NotificationHelper.EXTRA_SUBTITLE) ?: ""
                val dateKey = intent.getStringExtra(NotificationHelper.EXTRA_DATE_KEY) ?: ""
                val isTestAlarm = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, false)

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        handleAlarmFired(
                            context = context,
                            container = container,
                            prayerId = prayerId,
                            prayerName = prayerName,
                            isFard = isFard,
                            formattedTime = formattedTime,
                            subtitle = subtitle,
                            dateKey = dateKey,
                            isTestAlarm = isTestAlarm
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    internal suspend fun handleAlarmFired(
        context: Context,
        container: com.example.AppContainer,
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        dateKey: String,
        isTestAlarm: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        // 1. Prevent duplicate firing for the same prayer on the same date (bypassed only for explicit live test alarms)
        if (!isTestAlarm && dateKey.isNotBlank() && container.prayerRepository.hasAlarmFired(prayerId, dateKey)) {
            return false
        }

        val settings = container.settingsRepository.getSettingsOnce()
        val isSunrise = prayerId == ReminderScheduler.PRAYER_ID_SUNRISE

        // 2. Verify reminder is still enabled by the user (bypassed only in live test mode)
        val currentState = if (isTestAlarm) {
            null
        } else if (isSunrise) {
            if (!settings.sunriseReminderEnabled) return false
            null
        } else {
            val st = container.prayerRepository.getPrayerWithStateOnce(prayerId)
            if (st == null || !st.isReminderEnabled) return false
            st
        }

        // 3. Log execution before starting playback to prevent duplicate triggers
        if (!isTestAlarm && dateKey.isNotBlank()) {
            container.prayerRepository.logAlarmFired(prayerId, dateKey, nowMillis)
        }

        val effectiveIsFard = !isSunrise && (
            isFard || currentState?.isFardDaily == true || prayerId == "fard_jumuah"
        )

        // 4. Immediately extend/renew the 7-day rolling schedule BEFORE/EVEN IF foreground service fails
        if (!isTestAlarm) {
            runCatching {
                container.reminderScheduler.rescheduleAll(nowMillis + 10_000L)
            }
            AlarmWatchdogWorker.schedulePeriodic(context.applicationContext)
        }

        // 5. Delegate uninterrupted 3-stage playback (Announcement -> Adhan -> Dua) to mediaPlayback ForegroundService
        val fgsStarted = runCatching {
            PrayerAlertForegroundService.startAlert(
                context = context,
                prayerId = prayerId,
                prayerName = prayerName,
                isFard = effectiveIsFard,
                formattedTime = formattedTime,
                subtitle = subtitle,
                dateKey = dateKey,
                isTestAlarm = isTestAlarm
            )
            true
        }.getOrDefault(false)

        if (!fgsStarted) {
            val notifId = container.notificationHelper.notificationIdFor(prayerId, isTestAlarm)
            val fallback = container.notificationHelper.buildPrayerNotification(
                prayerId = prayerId,
                prayerName = prayerName,
                isFard = effectiveIsFard,
                formattedTime = formattedTime,
                subtitle = subtitle,
                customAudioPlaying = false,
                notificationId = notifId,
                isTestAlarm = isTestAlarm
            )
            container.notificationHelper.showBuiltNotification(notifId, fallback)
        }
        return true
    }
}
