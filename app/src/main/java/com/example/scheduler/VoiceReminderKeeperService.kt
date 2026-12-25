package com.example.scheduler

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.RafiqApplication
import com.example.data.settings.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * Lightweight, silent (`IMPORTANCE_MIN`), Android 14–16 Play-compliant (`specialUse`) background
 * keeper service that:
 * 1. Keeps the dynamic `ACTION_USER_PRESENT` / `ACTION_SCREEN_ON` receiver alive so short Salawat
 *    triggers reliably whenever the user unlocks their lockscreen.
 * 2. Listens to `ACTION_TIME_TICK` (fires once per minute only while the screen is awake — zero
 *    extra wakeups during sleep) to catch and fire any periodic reminder delayed by OEM battery savers.
 * 3. Automatically re-arms overdue alarms and returns `START_STICKY` so the OS restarts it if reclaimed.
 */
class VoiceReminderKeeperService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var unlockReceiver: ScreenUnlockVoiceReminderReceiver? = null
    private var timeTickReceiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        unlockReceiver = ScreenUnlockVoiceReminderReceiver.registerDynamically(applicationContext)
        registerMinuteWatchdog()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_KEEPER) {
            stopKeeperCleanly()
            return START_NOT_STICKY
        }

        val app = applicationContext as? RafiqApplication ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        val container = app.container

        val initialNotification = container.notificationHelper.buildKeeperNotification()
        val promoted = runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.VOICE_KEEPER_NOTIFICATION_ID,
                initialNotification,
                fgsType
            )
            true
        }.getOrDefault(false)

        if (!promoted) {
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            val settings = container.settingsRepository.getSettingsOnce()
            if (!settings.voiceRemindersEnabled || !settings.voiceReminderBackgroundKeeperEnabled) {
                stopKeeperCleanly()
                return@launch
            }
            val nextMs = container.voiceReminderScheduler.ensureActiveSchedule()
            if (nextMs > 0L) {
                val tz = TimeZone.getTimeZone(settings.timeZoneId)
                val label = container.prayerTimeEngine.formatTime(nextMs, tz, settings.use24HourFormat)
                val updated = container.notificationHelper.buildKeeperNotification(label)
                container.notificationHelper.showBuiltNotification(
                    NotificationHelper.VOICE_KEEPER_NOTIFICATION_ID,
                    updated
                )
            }
        }

        return START_STICKY
    }

    private fun registerMinuteWatchdog() {
        if (timeTickReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Intent.ACTION_TIME_TICK) return
                val app = context.applicationContext as? RafiqApplication ?: return
                val container = app.container
                serviceScope.launch {
                    val settings = container.settingsRepository.getSettingsOnce()
                    if (!settings.voiceRemindersEnabled || !settings.voiceReminderBackgroundKeeperEnabled) {
                        stopKeeperCleanly()
                        return@launch
                    }
                    val now = System.currentTimeMillis()
                    container.reminderScheduler.ensureRollingSchedule(now)
                    val scheduled = container.voiceReminderScheduler.nextTriggerMillis.value
                    if (scheduled in 1L..now) {
                        val ready = container.voiceReminderScheduler.evaluatePlaybackReadiness(
                            nowMillis = now,
                            isManualTest = false
                        )
                        if (ready.allowed) {
                            VoiceReminderPlaybackService.startVoiceReminderSuspending(
                                context = applicationContext,
                                isManualTest = false,
                                isScreenUnlock = false
                            )
                        } else {
                            container.voiceReminderScheduler.handleBlockedTrigger(
                                reason = ready.reason,
                                nowMillis = now
                            )
                        }
                    } else if (scheduled <= 0L) {
                        container.voiceReminderScheduler.ensureActiveSchedule(now)
                    }
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK)
        runCatching {
            ContextCompat.registerReceiver(
                applicationContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            timeTickReceiver = receiver
        }
    }

    private fun stopKeeperCleanly() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onDestroy() {
        unlockReceiver?.let { r ->
            runCatching { applicationContext.unregisterReceiver(r) }
        }
        unlockReceiver = null
        timeTickReceiver?.let { r ->
            runCatching { applicationContext.unregisterReceiver(r) }
        }
        timeTickReceiver = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_KEEPER = "com.example.ACTION_START_VOICE_KEEPER"
        const val ACTION_STOP_KEEPER = "com.example.ACTION_STOP_VOICE_KEEPER"

        fun syncWithSettings(context: Context, settings: UserSettings) {
            val shouldRun = settings.voiceRemindersEnabled && settings.voiceReminderBackgroundKeeperEnabled
            if (shouldRun) {
                start(context)
            } else {
                stop(context)
            }
        }

        fun start(context: Context) {
            val intent = Intent(context, VoiceReminderKeeperService::class.java).apply {
                action = ACTION_START_KEEPER
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceReminderKeeperService::class.java).apply {
                action = ACTION_STOP_KEEPER
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
