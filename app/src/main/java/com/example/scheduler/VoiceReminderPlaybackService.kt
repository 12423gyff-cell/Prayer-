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
import com.example.AppContainer
import com.example.RafiqApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight Play-compliant ForegroundService (`mediaPlayback`) for playing short bundled
 * voice reminder clips seamlessly without opening any full-screen UI or showing stop buttons.
 * Displays a silent auto-dismissing top banner notification with the vocalized Arabic Dhikr text
 * while the Sheikh's voice plays, then automatically removes it when playback completes.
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
        val isScreenUnlock = intent.getBooleanExtra(EXTRA_IS_SCREEN_UNLOCK, false)

        // Immediately promote to foreground within Android's 5-second FGS window
        val initialNotification = container.notificationHelper
            .buildVoiceReminderTransientNotification(
                clipTitle = "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ",
                categoryLabel = "ذكر وتذكير"
            )
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.VOICE_REMINDER_NOTIFICATION_ID,
                initialNotification,
                fgsType
            )
        } catch (_: Exception) {
            // Continue gracefully if FGS promotion is restricted
        }

        acquireShortWakeLock()

        serviceScope.launch {
            val started = executeVoiceReminderPlayback(
                container = container,
                isManualTest = isManualTest,
                isScreenUnlock = isScreenUnlock
            )
            if (!started) {
                stopServiceCleanly()
            }
        }

        return START_NOT_STICKY
    }

    internal suspend fun executeVoiceReminderPlayback(
        container: AppContainer,
        isManualTest: Boolean,
        isScreenUnlock: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return runVoiceReminderPipeline(
            container = container,
            isManualTest = isManualTest,
            isScreenUnlock = isScreenUnlock,
            nowMillis = nowMillis,
            onClipFinished = {
                serviceScope.launch {
                    delay(1_200L)
                    stopServiceCleanly()
                }
            }
        )
    }

    private fun acquireShortWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rafiq:voice_reminder_wakelock").apply {
            setReferenceCounted(false)
            acquire(30_000L)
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
        runCatching {
            (applicationContext as? RafiqApplication)?.container?.notificationHelper?.cancelVoiceReminderBanner()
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
        const val EXTRA_IS_SCREEN_UNLOCK = "extra_is_screen_unlock"

        private val fallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /**
         * Shared, freeze-proof execution pipeline used by both the ForegroundService and
         * the direct in-process fallback (if Android 14-16 restricts background FGS promotion).
         */
        internal suspend fun runVoiceReminderPipeline(
            container: AppContainer,
            isManualTest: Boolean,
            isScreenUnlock: Boolean = false,
            nowMillis: Long = System.currentTimeMillis(),
            onClipFinished: () -> Unit = {}
        ): Boolean {
            val readiness = container.voiceReminderScheduler.evaluatePlaybackReadiness(
                nowMillis = nowMillis,
                isManualTest = isManualTest,
                screenInteractiveOverride = if (isScreenUnlock) true else null
            )
            if (!readiness.allowed) {
                if (!isManualTest) {
                    container.voiceReminderScheduler.reschedule(nowMillis)
                }
                return false
            }

            val clip = container.voiceReminderScheduler.selectContextualClipForMoment(
                nowMillis = nowMillis,
                isScreenUnlock = isScreenUnlock
            ) ?: return false

            container.voiceReminderScheduler.recordReminderPlayed(
                clipId = clip.id,
                nowMillis = nowMillis
            )

            // Show the silent auto-dismissing top heads-up banner with the vocalized Dhikr text
            val bannerTimeoutMs = (clip.durationMs.coerceIn(3_500L, 12_000L) + 3_500L)
            container.notificationHelper.showVoiceReminderBanner(
                clipTitle = clip.titleAr,
                categoryLabel = clip.timeContext.labelAr,
                timeoutMs = bannerTimeoutMs
            )

            val started = container.audioManager.playVoiceReminderClip(
                track = clip.toAudioTrackEntry(),
                bypassSilentCheck = isManualTest,
                onFinished = {
                    onClipFinished()
                }
            )

            // Even if audio stream is temporarily muted/busy, keep the top Dhikr banner visible
            // for its timeout so the user always sees the Salawat / Tasbih reminder message.
            if (!started) {
                onClipFinished()
            }

            if (!isManualTest) {
                container.voiceReminderScheduler.reschedule(nowMillis + 5_000L)
            }
            return true
        }

        fun startVoiceReminder(
            context: Context,
            isManualTest: Boolean = false,
            isScreenUnlock: Boolean = false
        ) {
            val intent = Intent(context, VoiceReminderPlaybackService::class.java).apply {
                action = ACTION_PLAY_VOICE_REMINDER
                putExtra(EXTRA_IS_MANUAL_TEST, isManualTest)
                putExtra(EXTRA_IS_SCREEN_UNLOCK, isScreenUnlock)
            }
            val fgsStarted = runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)

            if (!fgsStarted) {
                // Resilient non-blocking in-process fallback so screen-unlock Dhikr never fails or crashes
                val app = context.applicationContext as? RafiqApplication ?: return
                val container = app.container
                fallbackScope.launch {
                    runVoiceReminderPipeline(
                        container = container,
                        isManualTest = isManualTest,
                        isScreenUnlock = isScreenUnlock,
                        onClipFinished = {
                            fallbackScope.launch {
                                delay(1_500L)
                                container.notificationHelper.cancelVoiceReminderBanner()
                            }
                        }
                    )
                }
            }
        }
    }
}
