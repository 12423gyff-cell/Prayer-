package com.example.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.RafiqApplication
import java.util.concurrent.TimeUnit

/**
 * Periodic self-healing watchdog (runs every 6 hours via WorkManager) that keeps the
 * 7-day rolling prayer alarm horizon, voice reminder schedule, and lightweight background
 * keeper service continuously healthy even if the user never opens the app for weeks.
 */
class AlarmWatchdogWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RafiqApplication ?: return Result.success()
        val container = app.container
        return try {
            container.notificationHelper.ensureChannels()
            container.prayerRepository.ensureSeededFromAssets()
            container.reminderScheduler.rescheduleAll()
            container.voiceReminderScheduler.ensureActiveSchedule()
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(applicationContext)
            val settings = container.settingsRepository.getSettingsOnce()
            VoiceReminderKeeperService.syncWithSettings(applicationContext, settings)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "rafiq_alarm_watchdog_6h"
        private const val REPEAT_INTERVAL_HOURS = 6L

        fun schedulePeriodic(context: Context, forceReplace: Boolean = false) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<AlarmWatchdogWorker>(
                    REPEAT_INTERVAL_HOURS,
                    TimeUnit.HOURS
                )
                    .setInitialDelay(15L, TimeUnit.MINUTES)
                    .build()
                val policy = if (forceReplace) {
                    ExistingPeriodicWorkPolicy.UPDATE
                } else {
                    ExistingPeriodicWorkPolicy.KEEP
                }
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, policy, request)
            }
        }
    }
}
