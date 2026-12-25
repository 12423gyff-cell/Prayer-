package com.example.scheduler

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.RafiqApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Play-compliant ForegroundService (mediaPlayback) that guarantees uninterrupted
 * 3-stage prayer audio playback (Announcement -> Adhan -> Post-Adhan Dua) for up to 6 minutes
 * even when the Android device enters Doze mode or the screen is locked.
 * Automatically releases its WakeLock and calls stopSelf() as soon as the last track ends or user dismisses.
 */
class PrayerAlertForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeNotificationId: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? RafiqApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        val container = app.container

        when (intent?.action) {
            ACTION_STOP_ALERT -> {
                container.audioManager.stop()
                val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, activeNotificationId)
                if (notifId > 0) {
                    container.notificationHelper.cancelNotification(notifId)
                }
                stopServiceCleanly()
                return START_NOT_STICKY
            }
            ACTION_START_ALERT -> {
                val prayerId = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_ID) ?: run {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val prayerName = intent.getStringExtra(NotificationHelper.EXTRA_PRAYER_NAME) ?: "الصلاة"
                val isFard = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_FARD, false)
                val formattedTime = intent.getStringExtra(NotificationHelper.EXTRA_FORMATTED_TIME) ?: ""
                val subtitle = intent.getStringExtra(NotificationHelper.EXTRA_SUBTITLE) ?: ""
                val dateKey = intent.getStringExtra(NotificationHelper.EXTRA_DATE_KEY) ?: ""
                val isTestAlarm = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, false)

                activeNotificationId = container.notificationHelper.notificationIdFor(prayerId, isTestAlarm)
                val initialNotification = container.notificationHelper.buildPrayerNotification(
                    prayerId = prayerId,
                    prayerName = prayerName,
                    isFard = isFard,
                    formattedTime = formattedTime,
                    subtitle = subtitle,
                    customAudioPlaying = true,
                    notificationId = activeNotificationId,
                    isTestAlarm = isTestAlarm
                )

                // Promote to foreground immediately within Android's 5-second FGS window
                try {
                    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    } else {
                        0
                    }
                    ServiceCompat.startForeground(this, activeNotificationId, initialNotification, fgsType)
                } catch (_: Exception) {
                    // Graceful fallback to standard high-priority notification if FGS start is restricted
                    container.notificationHelper.showBuiltNotification(activeNotificationId, initialNotification)
                }

                // Proactively open PrayerAlertActivity when allowed by OS (e.g., screen unlocked / app visible / fullScreenIntent granted)
                runCatching {
                    val alertScreenIntent = Intent(this, com.example.alert.PrayerAlertActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        putExtra(NotificationHelper.EXTRA_PRAYER_ID, prayerId)
                        putExtra(NotificationHelper.EXTRA_PRAYER_NAME, prayerName)
                        putExtra(NotificationHelper.EXTRA_IS_FARD, isFard)
                        putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, formattedTime)
                        putExtra(NotificationHelper.EXTRA_SUBTITLE, subtitle)
                        putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, activeNotificationId)
                        putExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, isTestAlarm)
                    }
                    startActivity(alertScreenIntent)
                }

                acquireBoundedWakeLock()

                serviceScope.launch {
                    val startedAudio = executeAlertSequence(
                        container = container,
                        prayerId = prayerId,
                        prayerName = prayerName,
                        isFard = isFard,
                        formattedTime = formattedTime,
                        subtitle = subtitle,
                        dateKey = dateKey,
                        isTestAlarm = isTestAlarm,
                        notificationId = activeNotificationId
                    )
                    if (!startedAudio) {
                        // No audio started (e.g. silent mode or disabled); post standard alert & release service while keeping notification
                        stopServiceCleanly(keepNotification = true)
                    }
                }
                return START_NOT_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    internal suspend fun executeAlertSequence(
        container: com.example.AppContainer,
        prayerId: String,
        prayerName: String,
        isFard: Boolean,
        formattedTime: String,
        subtitle: String,
        dateKey: String,
        isTestAlarm: Boolean,
        notificationId: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val settings = container.settingsRepository.getSettingsOnce()
        val isSunrise = prayerId == ReminderScheduler.PRAYER_ID_SUNRISE

        // Verify reminder is enabled (bypassed only in explicit 5-second test mode)
        val currentState = if (isTestAlarm || isSunrise) {
            if (!isTestAlarm && isSunrise && !settings.sunriseReminderEnabled) return false
            null
        } else {
            val st = container.prayerRepository.getPrayerWithStateOnce(prayerId)
            if (st == null || !st.isReminderEnabled) return false
            st
        }

        val effectiveIsFard = !isSunrise && (
            isFard || currentState?.isFardDaily == true || prayerId == "fard_jumuah"
        )
        val manifest = container.audioManifestRepository.refresh()
        val announcementTrack = manifest.findAnnouncementForPrayer(prayerId, effectiveIsFard)

        val chosenMuezzinId = currentState?.userState?.selectedAudioId?.ifBlank { settings.selectedMuezzinId }
            ?: settings.selectedMuezzinId
        val adhanTrack = if (effectiveIsFard) {
            manifest.findEffectiveMuezzin(chosenMuezzinId)
        } else {
            null
        }
        val postAdhanDuaTrack = if (effectiveIsFard) manifest.postAdhanDua else null

        val audioStarted = container.audioManager.playPrayerAlertSequence(
            isFard = effectiveIsFard,
            announcementsEnabled = settings.announcementsEnabled,
            adhanEnabled = settings.adhanEnabled,
            postAdhanDuaEnabled = settings.postAdhanDuaEnabled,
            announcementTrack = announcementTrack,
            adhanTrack = adhanTrack,
            postAdhanDuaTrack = postAdhanDuaTrack,
            onSequenceFinished = {
                // Detach foreground service when audio completes while keeping the alert notification active until user interacts
                stopServiceCleanly(keepNotification = true)
            }
        )

        if (!audioStarted) {
            val fallbackNotification = container.notificationHelper.buildPrayerNotification(
                prayerId = prayerId,
                prayerName = prayerName,
                isFard = effectiveIsFard,
                formattedTime = formattedTime,
                subtitle = subtitle,
                customAudioPlaying = false,
                notificationId = notificationId,
                isTestAlarm = isTestAlarm
            )
            container.notificationHelper.showBuiltNotification(notificationId, fallbackNotification)
        }

        // Safety net: ensure the 7-day rolling horizon stays healthy if service was invoked directly
        if (!isTestAlarm) {
            runCatching {
                container.reminderScheduler.ensureRollingSchedule(nowMillis + 10_000L)
            }
        }
        return audioStarted
    }

    private fun acquireBoundedWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rafiq:prayer_audio_wakelock").apply {
            setReferenceCounted(false)
            // 7-minute hard safety cap covers Announcement + longest Adhan (5:15) + Post-Adhan Dua (0:17)
            acquire(7L * 60_000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            runCatching {
                if (wl.isHeld) wl.release()
            }
        }
        wakeLock = null
    }

    private fun stopServiceCleanly(keepNotification: Boolean = false) {
        releaseWakeLock()
        runCatching {
            val behavior = if (keepNotification) {
                ServiceCompat.STOP_FOREGROUND_DETACH
            } else {
                ServiceCompat.STOP_FOREGROUND_REMOVE
            }
            ServiceCompat.stopForeground(this, behavior)
        }
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALERT = "com.example.ACTION_START_PRAYER_FGS"
        const val ACTION_STOP_ALERT = "com.example.ACTION_STOP_PRAYER_FGS"

        fun startAlert(
            context: Context,
            prayerId: String,
            prayerName: String,
            isFard: Boolean,
            formattedTime: String,
            subtitle: String,
            dateKey: String,
            isTestAlarm: Boolean = false
        ) {
            val intent = Intent(context, PrayerAlertForegroundService::class.java).apply {
                action = ACTION_START_ALERT
                putExtra(NotificationHelper.EXTRA_PRAYER_ID, prayerId)
                putExtra(NotificationHelper.EXTRA_PRAYER_NAME, prayerName)
                putExtra(NotificationHelper.EXTRA_IS_FARD, isFard)
                putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, formattedTime)
                putExtra(NotificationHelper.EXTRA_SUBTITLE, subtitle)
                putExtra(NotificationHelper.EXTRA_DATE_KEY, dateKey)
                putExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, isTestAlarm)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAlert(context: Context, notificationId: Int = 0) {
            val intent = Intent(context, PrayerAlertForegroundService::class.java).apply {
                action = ACTION_STOP_ALERT
                putExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, notificationId)
            }
            runCatching { context.startService(intent) }
        }
    }
}
