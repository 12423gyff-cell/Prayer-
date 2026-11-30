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
import com.example.domain.VoiceReminderPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight Play-compliant ForegroundService (`mediaPlayback`) for playing short bundled
 * voice reminder clips seamlessly without opening any full-screen UI or showing stop buttons.
 * Uses an ultra-quiet transient notification (`IMPORTANCE_MIN`, silent) that is immediately
 * removed (`STOP_FOREGROUND_REMOVE`) the moment the short clip finishes.
 */
class VoiceReminderPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? RafiqApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        val container = app.container

        if (intent?.action != ACTION_PLAY_VOICE_REMINDER) {
            stopSelf()
            return START_NOT_STICKY
        }

        val isManualTest = intent.getBooleanExtra(EXTRA_IS_MANUAL_TEST, false)

        // Immediately promote to foreground within Android's 5-second FGS window using an ultra-quiet notification
        val transientNotification = container.notificationHelper
            .buildVoiceReminderTransientNotification("تذكير صوتي هادئ")
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.VOICE_REMINDER_NOTIFICATION_ID,
                transientNotification,
                fgsType
            )
        } catch (_: Exception) {
            // Continue gracefully if FGS promotion is restricted
        }

        acquireShortWakeLock()

        serviceScope.launch {
            val started = executeVoiceReminderPlayback(
                container = container,
                isManualTest = isManualTest
            )
            if (!started) {
                stopServiceCleanly()
            }
        }

        return START_NOT_STICKY
    }

    internal suspend fun executeVoiceReminderPlayback(
        container: com.example.AppContainer,
        isManualTest: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val readiness = container.voiceReminderScheduler.evaluatePlaybackReadiness(
            nowMillis = nowMillis,
            isManualTest = isManualTest
        )
        if (!readiness.allowed) {
            if (!isManualTest) {
                container.voiceReminderScheduler.reschedule(nowMillis)
            }
            return false
        }

        val settings = container.settingsRepository.getSettingsOnce()
        val triple = container.voiceReminderScheduler.computeScheduleTriple(settings, nowMillis)
        val preferPrayerPrep = VoiceReminderPolicy.isApproachingPrayerForPrepClip(
            epochMillis = nowMillis,
            todaySchedule = triple.today,
            tomorrowSchedule = triple.tomorrow
        )

        val clip = container.voiceReminderRepository.pickNextClip(
            lastPlayedClipId = settings.lastPlayedVoiceClipId,
            preferPrayerPrep = preferPrayerPrep
        ) ?: return false

        container.settingsRepository.setLastPlayedVoiceClipId(clip.id)

        val started = container.audioManager.playVoiceReminderClip(
            track = clip.toAudioTrackEntry(),
            bypassSilentCheck = isManualTest,
            onFinished = {
                stopServiceCleanly()
            }
        )

        if (!isManualTest) {
            container.voiceReminderScheduler.reschedule(nowMillis + 5_000L)
        }
        return started
    }

    private fun acquireShortWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rafiq:voice_reminder_wakelock").apply {
            setReferenceCounted(false)
            // Bounded 90-second cap for short voice reminder clips
            acquire(90_000L)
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

    private fun stopServiceCleanly() {
        releaseWakeLock()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_VOICE_REMINDER = "com.example.ACTION_PLAY_VOICE_REMINDER"
        const val EXTRA_IS_MANUAL_TEST = "extra_is_manual_test"

        fun startVoiceReminder(context: Context, isManualTest: Boolean = false) {
            val intent = Intent(context, VoiceReminderPlaybackService::class.java).apply {
                action = ACTION_PLAY_VOICE_REMINDER
                putExtra(EXTRA_IS_MANUAL_TEST, isManualTest)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
