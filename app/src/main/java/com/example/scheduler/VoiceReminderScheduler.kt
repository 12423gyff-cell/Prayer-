package com.example.scheduler

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.audio.PrayerAudioManager
import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceGuardEvaluation
import com.example.audio.VoiceReminderRepository
import com.example.data.settings.UserSettings
import com.example.data.settings.UserSettingsRepository
import com.example.domain.DailyPrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.domain.VoiceReminderPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.TimeZone

/**
 * Schedules, cancels, and validates automatic short Voice Reminders with strict
 * Prayer-Time Quiet Guard (`-5 min` to `+30 min` around every Fard prayer) and Night Quiet Hours.
 */
class VoiceReminderScheduler(
    private val context: Context,
    private val settingsRepository: UserSettingsRepository,
    private val voiceReminderRepository: VoiceReminderRepository,
    private val engine: PrayerTimeEngine,
    private val audioManager: PrayerAudioManager,
    private val notificationHelper: NotificationHelper
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private val _nextTriggerMillis = MutableStateFlow(prefs.getLong(KEY_NEXT_TRIGGER_MS, 0L))
    val nextTriggerMillis: StateFlow<Long> = _nextTriggerMillis.asStateFlow()

    data class ScheduleTriple(
        val yesterday: DailyPrayerSchedule,
        val today: DailyPrayerSchedule,
        val tomorrow: DailyPrayerSchedule,
        val timeZone: TimeZone
    )

    fun computeScheduleTriple(settings: UserSettings, nowMillis: Long): ScheduleTriple {
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val yesterday = engine.calculateForMillis(
            epochMillis = nowMillis - DAY_MS,
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZone = tz,
            method = settings.calculationMethod,
            madhhab = settings.asrMadhhab,
            adjustments = settings.adjustments,
            highLatitudeRule = settings.highLatitudeRule,
            ramadanIshaPlus30 = settings.ramadanIshaPlus30,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            locationId = settings.cityId
        )
        val today = engine.calculateForMillis(
            epochMillis = nowMillis,
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZone = tz,
            method = settings.calculationMethod,
            madhhab = settings.asrMadhhab,
            adjustments = settings.adjustments,
            highLatitudeRule = settings.highLatitudeRule,
            ramadanIshaPlus30 = settings.ramadanIshaPlus30,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            locationId = settings.cityId
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = nowMillis,
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZone = tz,
            method = settings.calculationMethod,
            madhhab = settings.asrMadhhab,
            adjustments = settings.adjustments,
            highLatitudeRule = settings.highLatitudeRule,
            ramadanIshaPlus30 = settings.ramadanIshaPlus30,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            locationId = settings.cityId
        )
        return ScheduleTriple(yesterday, today, tomorrow, tz)
    }

    /**
     * Evaluates whether a voice reminder is permitted to play right now (belt-and-suspenders check).
     */
    suspend fun evaluatePlaybackReadiness(
        nowMillis: Long = System.currentTimeMillis(),
        isManualTest: Boolean = false,
        screenInteractiveOverride: Boolean? = null
    ): VoiceGuardEvaluation = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettingsOnce()
        if (!isManualTest && !settings.voiceRemindersEnabled) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.FEATURE_DISABLED
            )
        }

        val catalog = voiceReminderRepository.refresh()
        if (!catalog.hasVerifiedClips) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.NO_CLIPS_BUNDLED
            )
        }

        if (audioManager.isPlayingPrayerAlert()) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.ADHAN_PLAYING
            )
        }

        if (audioManager.isDeviceInActiveCall()) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.ACTIVE_CALL
            )
        }

        if (!isManualTest && audioManager.isDeviceSilentOrDnd()) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.PHONE_SILENT_OR_VIBRATE
            )
        }

        if (!isManualTest && settings.voiceReminderOnlyWhenScreenOn) {
            val interactive = screenInteractiveOverride ?: isScreenInteractiveAndUnlocked()
            if (!interactive) {
                return@withContext VoiceGuardEvaluation(
                    allowed = false,
                    reason = VoiceGuardBlockReason.SCREEN_LOCKED_OR_OFF
                )
            }
        }

        if (!isManualTest) {
            val triple = computeScheduleTriple(settings, nowMillis)
            val timeEval = VoiceReminderPolicy.evaluateTimeGuard(
                epochMillis = nowMillis,
                todaySchedule = triple.today,
                tomorrowSchedule = triple.tomorrow,
                yesterdaySchedule = triple.yesterday,
                timeZone = triple.timeZone,
                quietHoursEnabled = settings.voiceReminderQuietHoursEnabled,
                quietStartHour = settings.voiceReminderQuietStartHour,
                quietEndHour = settings.voiceReminderQuietEndHour
            )
            if (!timeEval.allowed) {
                return@withContext timeEval
            }
        }

        VoiceGuardEvaluation(allowed = true, reason = VoiceGuardBlockReason.ALLOWED)
    }

    /**
     * Schedules the next safe Voice Reminder alarm outside Prayer Guard (`-5m..+30m`) and Night Quiet Hours,
     * or cancels any pending alarm if the feature is disabled.
     * Returns the scheduled trigger epochMillis, or 0L if cancelled/disabled.
     */
    suspend fun reschedule(nowMillis: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            notificationHelper.ensureChannels()
            cancel()

            val settings = settingsRepository.getSettingsOnce()
            if (!settings.voiceRemindersEnabled) {
                return@withContext 0L
            }

            val triple = computeScheduleTriple(settings, nowMillis)
            val nextSafeMillis = VoiceReminderPolicy.computeNextSafeTriggerMillis(
                nowMillis = nowMillis,
                intervalMinutes = settings.voiceReminderIntervalMinutes,
                todaySchedule = triple.today,
                tomorrowSchedule = triple.tomorrow,
                yesterdaySchedule = triple.yesterday,
                timeZone = triple.timeZone,
                quietHoursEnabled = settings.voiceReminderQuietHoursEnabled,
                quietStartHour = settings.voiceReminderQuietStartHour,
                quietEndHour = settings.voiceReminderQuietEndHour
            )

            val pendingIntent = buildAlarmPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT)
            val canExact = PermissionStatusChecker.check(context).canScheduleExactAlarms
            scheduleAlarm(nextSafeMillis, pendingIntent, canExact)

            prefs.edit().putLong(KEY_NEXT_TRIGGER_MS, nextSafeMillis).apply()
            _nextTriggerMillis.value = nextSafeMillis
            nextSafeMillis
        }

    fun cancel() {
        val am = alarmManager
        val existing = buildAlarmPendingIntentOrNull()
        if (am != null && existing != null) {
            am.cancel(existing)
            existing.cancel()
        }
        prefs.edit().remove(KEY_NEXT_TRIGGER_MS).apply()
        _nextTriggerMillis.value = 0L
    }

    fun isScreenInteractiveAndUnlocked(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isInteractive = pm?.isInteractive ?: true
        val isLocked = km?.isKeyguardLocked ?: false
        return isInteractive && !isLocked
    }

    private fun buildAlarmPendingIntent(baseFlags: Int): PendingIntent {
        val intent = Intent(context, VoiceReminderReceiver::class.java).apply {
            action = VoiceReminderReceiver.ACTION_VOICE_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            VOICE_REMINDER_REQUEST_CODE,
            intent,
            baseFlags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildAlarmPendingIntentOrNull(): PendingIntent? {
        val intent = Intent(context, VoiceReminderReceiver::class.java).apply {
            action = VoiceReminderReceiver.ACTION_VOICE_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            VOICE_REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarm(
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        canExact: Boolean
    ) {
        val am = alarmManager ?: return
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    companion object {
        private const val PREFS_NAME = "rafiq_voice_reminder_prefs"
        private const val KEY_NEXT_TRIGGER_MS = "next_trigger_ms"
        private const val DAY_MS = 24L * 60L * 60L * 1000L
        const val VOICE_REMINDER_REQUEST_CODE = 910_500
    }
}
