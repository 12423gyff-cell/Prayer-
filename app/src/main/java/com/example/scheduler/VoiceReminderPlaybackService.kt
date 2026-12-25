package com.example.scheduler

import android.app.ActivityManager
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
 * Lightweight Play-compliant ForegroundService (`mediaPlayback`) + in-process WakeLock fallback
 * for playing short bundled voice reminder clips seamlessly without opening any full-screen UI.
 * Displays an auto-dismissing top heads-up banner notification with the vocalized Arabic Dhikr text
 * while the Sheikh's voice plays, then detaches cleanly so the banner stays readable for its full timeout.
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
        val preselectedTitle = intent.getStringExtra(EXTRA_CLIP_TITLE).orEmpty()
        val preselectedCategory = intent.getStringExtra(EXTRA_CATEGORY_LABEL).orEmpty()

        val fgsNotification = container.notificationHelper
            .buildVoiceReminderTransientNotification(
                clipTitle = preselectedTitle.ifBlank { "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ" },
                categoryLabel = preselectedCategory.ifBlank { "الصلاة على النبي ﷺ" },
                timeoutMs = 0L
            )
        val startedForeground = runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.VOICE_REMINDER_NOTIFICATION_ID,
                fgsNotification,
                fgsType
            )
            true
        }.getOrDefault(false)

        if (!startedForeground) {
            // Android 12–16 background FGS restriction: cleanly stop service and execute in-process
            stopSelf()
            runInProcessFallback(
                context = applicationContext,
                container = container,
                isManualTest = isManualTest,
                isScreenUnlock = isScreenUnlock
            )
            return START_NOT_STICKY
        }

        acquireShortWakeLock()

        serviceScope.launch {
            val started = executeVoiceReminderPlayback(
                container = container,
                isManualTest = isManualTest,
                isScreenUnlock = isScreenUnlock
            )
            if (!started) {
                stopServiceCleanly(removeNotification = true)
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
                    stopServiceCleanly(removeNotification = false)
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

    private fun stopServiceCleanly(removeNotification: Boolean) {
        releaseWakeLock()
        runCatching {
            val detachFlag = if (removeNotification) {
                ServiceCompat.STOP_FOREGROUND_REMOVE
            } else {
                ServiceCompat.STOP_FOREGROUND_DETACH
            }
            ServiceCompat.stopForeground(this, detachFlag)
        }
        if (removeNotification) {
            runCatching {
                (applicationContext as? RafiqApplication)?.container?.notificationHelper?.cancelVoiceReminderBanner()
            }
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
        const val EXTRA_CLIP_ID = "extra_clip_id"
        const val EXTRA_CLIP_TITLE = "extra_clip_title"
        const val EXTRA_CATEGORY_LABEL = "extra_category_label"
        const val EXTRA_CLIP_DURATION_MS = "extra_clip_duration_ms"

        private val fallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun canStartMediaForegroundServiceSafely(
            context: Context,
            isManualTest: Boolean
        ): Boolean {
            if (isManualTest || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            if (PermissionStatusChecker.check(context).isIgnoringBatteryOptimizations) return true
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            val myPid = android.os.Process.myPid()
            return am.runningAppProcesses.orEmpty().any {
                it.pid == myPid && it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
            }
        }

        /**
         * Shared, freeze-proof execution pipeline used by both the ForegroundService and
         * the direct in-process fallback (when Android 12–16 restricts background FGS promotion).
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
                if (!isManualTest && !isScreenUnlock) {
                    container.voiceReminderScheduler.handleBlockedTrigger(
                        reason = readiness.reason,
                        nowMillis = nowMillis
                    )
                }
                return false
            }

            val clip = container.voiceReminderScheduler.selectContextualClipForMoment(
                nowMillis = nowMillis,
                isScreenUnlock = isScreenUnlock
            ) ?: return false

            container.voiceReminderScheduler.recordReminderPlayed(
                clipId = clip.id,
                nowMillis = nowMillis,
                isScreenUnlock = isScreenUnlock
            )

            // Show persistent light-themed notification with the vocalized Dhikr text until tapped/cleared
            val categoryTitle = if (clip.id in com.example.domain.HijriFastingEngine.FASTING_CLIP_IDS) {
                "تذكير بصيام النافلة"
            } else {
                clip.timeContext.labelAr
            }
            container.notificationHelper.showVoiceReminderBanner(
                clipTitle = clip.titleAr,
                categoryLabel = categoryTitle,
                timeoutMs = 0L
            )

            val started = container.audioManager.playVoiceReminderClip(
                track = clip.toAudioTrackEntry(),
                bypassSilentCheck = isManualTest,
                onFinished = {
                    onClipFinished()
                }
            )

            if (!started) {
                onClipFinished()
            }

            if (!isManualTest && !isScreenUnlock) {
                container.voiceReminderScheduler.reschedule(nowMillis + 5_000L)
            }
            return true
        }

        private fun runInProcessFallback(
            context: Context,
            container: AppContainer,
            isManualTest: Boolean,
            isScreenUnlock: Boolean
        ) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wl = runCatching {
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "rafiq:voice_fallback_wl")?.apply {
                    setReferenceCounted(false)
                    acquire(22_000L)
                }
            }.getOrNull()

            fallbackScope.launch {
                val played = runVoiceReminderPipeline(
                    container = container,
                    isManualTest = isManualTest,
                    isScreenUnlock = isScreenUnlock,
                    onClipFinished = {
                        runCatching {
                            if (wl?.isHeld == true) wl.release()
                        }
                    }
                )
                if (!played) {
                    runCatching {
                        if (wl?.isHeld == true) wl.release()
                    }
                }
            }
        }

        suspend fun startVoiceReminderSuspending(
            context: Context,
            isManualTest: Boolean = false,
            isScreenUnlock: Boolean = false
        ) {
            val app = context.applicationContext as? RafiqApplication
            val container = app?.container

            if (container != null && !canStartMediaForegroundServiceSafely(context, isManualTest)) {
                runInProcessFallback(
                    context = context.applicationContext,
                    container = container,
                    isManualTest = isManualTest,
                    isScreenUnlock = isScreenUnlock
                )
                return
            }

            val preClip = runCatching {
                container?.voiceReminderScheduler?.selectContextualClipForMoment(
                    isScreenUnlock = isScreenUnlock
                )
            }.getOrNull()
            val intent = Intent(context, VoiceReminderPlaybackService::class.java).apply {
                action = ACTION_PLAY_VOICE_REMINDER
                putExtra(EXTRA_IS_MANUAL_TEST, isManualTest)
                putExtra(EXTRA_IS_SCREEN_UNLOCK, isScreenUnlock)
                if (preClip != null) {
                    putExtra(EXTRA_CLIP_ID, preClip.id)
                    putExtra(EXTRA_CLIP_TITLE, preClip.titleAr)
                    putExtra(EXTRA_CATEGORY_LABEL, preClip.timeContext.labelAr)
                    putExtra(EXTRA_CLIP_DURATION_MS, preClip.durationMs)
                }
            }
            val fgsStarted = runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)

            if (!fgsStarted && container != null) {
                runInProcessFallback(
                    context = context.applicationContext,
                    container = container,
                    isManualTest = isManualTest,
                    isScreenUnlock = isScreenUnlock
                )
            }
        }

        fun startVoiceReminder(
            context: Context,
            isManualTest: Boolean = false,
            isScreenUnlock: Boolean = false
        ) {
            fallbackScope.launch {
                startVoiceReminderSuspending(
                    context = context.applicationContext,
                    isManualTest = isManualTest,
                    isScreenUnlock = isScreenUnlock
                )
            }
        }
    }
}
