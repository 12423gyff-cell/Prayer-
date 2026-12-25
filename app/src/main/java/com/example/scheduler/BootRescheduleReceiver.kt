package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RafiqApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Actually reloads saved settings & Room prayer preferences, recalculates upcoming
 * astronomical prayer times, and reschedules all active reminders after reboot,
 * clock/date/timezone changes, or app updates (never just channel creation).
 */
class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val app = context.applicationContext as? RafiqApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.prayerRepository.ensureSeededFromAssets()
                app.container.reminderScheduler.rescheduleAll()
                app.container.voiceReminderScheduler.reschedule()
                app.container.fastingReminderScheduler.rescheduleNextFastingReminder()
                com.example.widget.WidgetUpdateHelper.updateAllWidgets(context.applicationContext)
                AlarmWatchdogWorker.schedulePeriodic(context.applicationContext)
                val settings = app.container.settingsRepository.getSettingsOnce()
                VoiceReminderKeeperService.syncWithSettings(context.applicationContext, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }
}
