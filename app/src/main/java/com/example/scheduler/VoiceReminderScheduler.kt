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
import com.example.audio.VoiceReminderClip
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
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

/**
 * Schedules, cancels, and validates automatic short Voice Reminders (both periodic and
 * spontaneous screen-unlock reminders) with strict Prayer-Time Quiet Guard (`-5 min` to `+30 min`
 * around every Fard prayer), Night Quiet Hours, Silent/Call/Video protection, and 45-90m cooldown.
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

        if (!isManualTest && audioManager.isExternalMediaOrVideoActive()) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.MEDIA_OR_VIDEO_PLAYING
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
     * Evaluates whether a screen-unlock (`ACTION_USER_PRESENT`) event should play a spontaneous
     * Dhikr reminder right now:
     * 1. Requires `voiceRemindersEnabled` AND `voiceReminderScreenUnlockEnabled`.
     * 2. Requires all standard safety gates (outside Prayer Guard `-5m..+30m`, outside Night Quiet Hours,
     *    not Silent/Vibrate, no Active Call, no Video/Media playing, no Adhan playing).
     * 3. Enforces the 45-to-90-minute randomized cooldown since the last reminder + intentional
     *    random gentleness skip (with a 15-minute snooze when skipped).
     */
    suspend fun evaluateScreenUnlockReadiness(
        nowMillis: Long = System.currentTimeMillis(),
        randomRoll0To99: Int = Random.nextInt(100),
        screenInteractiveOverride: Boolean? = true
    ): VoiceGuardEvaluation = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettingsOnce()
        if (!settings.voiceRemindersEnabled || !settings.voiceReminderScreenUnlockEnabled) {
            return@withContext VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.FEATURE_DISABLED
            )
        }

        val baseEval = evaluatePlaybackReadiness(
            nowMillis = nowMillis,
            isManualTest = false,
            screenInteractiveOverride = screenInteractiveOverride
        )
        if (!baseEval.allowed) {
            return@withContext baseEval
        }

        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val todayKey = formatLocalDayKey(nowMillis, tz)
        val savedDayKey = prefs.getString(KEY_DAILY_DATE_KEY, "").orEmpty()
        val dailyCount = if (savedDayKey == todayKey) {
            prefs.getInt(KEY_DAILY_PLAYED_COUNT, 0)
        } else {
            prefs.edit()
                .putString(KEY_DAILY_DATE_KEY, todayKey)
                .putInt(KEY_DAILY_PLAYED_COUNT, 0)
                .apply()
            0
        }

        val lastUnlockAt = prefs.getLong(KEY_LAST_UNLOCK_SALAWAT_AT_MS, 0L)
        val nextEligibleUnlockMs = prefs.getLong(KEY_NEXT_ELIGIBLE_UNLOCK_MS, 0L)

        val unlockEval = VoiceReminderPolicy.evaluateScreenUnlockCooldownAndProbability(
            nowMillis = nowMillis,
            lastReminderPlayedAtMillis = lastUnlockAt,
            nextEligibleUnlockMillis = nextEligibleUnlockMs,
            dailyPlayedCount = dailyCount,
            randomRoll0To99 = randomRoll0To99
        )

        if (!unlockEval.allowed && unlockEval.reason == VoiceGuardBlockReason.RANDOM_SKIP_FOR_GENTLENESS) {
            val snoozeUntil = unlockEval.blockedUntilMillis
                ?: (nowMillis + VoiceReminderPolicy.UNLOCK_SKIP_SNOOZE_MINUTES * 60_000L)
            prefs.edit().putLong(KEY_NEXT_ELIGIBLE_UNLOCK_MS, snoozeUntil).apply()
        }

        unlockEval
    }

    /**
     * Picks the best time-contextual clip for [nowMillis] without repeating recent clips.
     * Continuously alternates between the dedicated short Salawat clip (`salawat_short_continuous`)
     * and one of the 31 long spiritual reminder clips (`dhikr_01..dhikr_31`) on both periodic
     * 15-minute triggers and screen unlock events (unless approaching prayer prep window).
     */
    suspend fun selectContextualClipForMoment(
        nowMillis: Long = System.currentTimeMillis(),
        isScreenUnlock: Boolean = false
    ): VoiceReminderClip? = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettingsOnce()
        val triple = computeScheduleTriple(settings, nowMillis)
        val (preferredContexts, allowedContexts) = VoiceReminderPolicy.resolveTimeContextWindow(
            epochMillis = nowMillis,
            todaySchedule = triple.today,
            tomorrowSchedule = triple.tomorrow,
            timeZone = triple.timeZone,
            isScreenUnlock = isScreenUnlock
        )
        val preferPrep = VoiceReminderPolicy.isApproachingPrayerForPrepClip(
            epochMillis = nowMillis,
            todaySchedule = triple.today,
            tomorrowSchedule = triple.tomorrow
        )

        val catalog = voiceReminderRepository.getCatalogSync()
        val lastPlayedId = settings.lastPlayedVoiceClipId

        // Night-Before Fasting Reminder (Monday, Thursday, and White Days 13, 14, 15 Hijri):
        // On the evening/night before a fasting day, play the appropriate fasting clip
        // (White Days clip for 13/14/15 Hijri, or one of the two Monday/Thursday clips)
        val fastingTomorrow = com.example.domain.HijriFastingEngine.evaluateTomorrowFasting(
            nowMillis = nowMillis,
            timeZone = triple.timeZone,
            hijriAdjustmentDays = settings.hijriAdjustmentDays,
            lastPlayedClipId = lastPlayedId
        )
        val inEveningFastingWindow = com.example.domain.HijriFastingEngine.isEveningNightBeforeFastingWindow(
            nowMillis = nowMillis,
            todaySchedule = triple.today,
            timeZone = triple.timeZone
        )
        if (fastingTomorrow.isFastingTomorrow && inEveningFastingWindow && lastPlayedId !in com.example.domain.HijriFastingEngine.FASTING_CLIP_IDS) {
            val fastingClip = catalog.verifiedClips.firstOrNull { it.id == fastingTomorrow.primaryAudioClipId }
            if (fastingClip != null) {
                return@withContext fastingClip.copy(
                    titleAr = "${fastingTomorrow.bannerTitleAr} — ${fastingTomorrow.bannerMessageAr}"
                )
            }
        }

        val shortSalawatClip = catalog.verifiedClips.firstOrNull {
            it.id == VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID
        }

        // Screen unlock: always deliver the dedicated short Salawat clip upon unlocking the lockscreen!
        if (isScreenUnlock && shortSalawatClip != null) {
            return@withContext shortSalawatClip
        }

        // Periodic scheduled triggers: alternate between the dedicated short Salawat clip and
        // the 31 long contextual Dhikr clips (unless approaching prayer prep window).
        if (!preferPrep && shortSalawatClip != null && lastPlayedId != shortSalawatClip.id) {
            return@withContext shortSalawatClip
        }

        val recentIds = getRecentPlayedClipIds()
        voiceReminderRepository.pickContextualClip(
            lastPlayedClipId = lastPlayedId,
            recentClipIds = recentIds,
            preferredContexts = preferredContexts,
            allowedContexts = allowedContexts,
            preferPrayerPrep = preferPrep,
            catalog = catalog
        )
    }

    /**
     * Records that [clipId] was just played at [nowMillis], advancing the randomized 45-90m
     * unlock cooldown, updating the recent-clips ring buffer, and incrementing today's count.
     */
    suspend fun recordReminderPlayed(
        clipId: String,
        nowMillis: Long = System.currentTimeMillis(),
        randomCooldownUnit0To100: Int = Random.nextInt(101),
        isScreenUnlock: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (!isScreenUnlock) {
            settingsRepository.setLastPlayedVoiceClipId(clipId)
        }
        val settings = settingsRepository.getSettingsOnce()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val todayKey = formatLocalDayKey(nowMillis, tz)
        val savedDayKey = prefs.getString(KEY_DAILY_DATE_KEY, "").orEmpty()
        val prevCount = if (savedDayKey == todayKey) prefs.getInt(KEY_DAILY_PLAYED_COUNT, 0) else 0

        val updatedRecent = if (isScreenUnlock) {
            getRecentPlayedClipIds()
        } else {
            (listOf(clipId) + getRecentPlayedClipIds())
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_RECENT_CLIP_HISTORY)
        }

        val editor = prefs.edit()
            .putLong(KEY_LAST_REMINDER_PLAYED_AT_MS, nowMillis)
            .putString(KEY_DAILY_DATE_KEY, todayKey)
            .putInt(KEY_DAILY_PLAYED_COUNT, prevCount + 1)
            .putString(KEY_RECENT_CLIP_IDS, updatedRecent.joinToString(","))

        if (isScreenUnlock) {
            val cooldownMs = VoiceReminderPolicy.computeRandomizedUnlockCooldownMillis(randomCooldownUnit0To100)
            val nextUnlockMs = nowMillis + cooldownMs
            editor
                .putLong(KEY_LAST_UNLOCK_SALAWAT_AT_MS, nowMillis)
                .putLong(KEY_NEXT_ELIGIBLE_UNLOCK_MS, nextUnlockMs)
        }

        editor.apply()
    }

    fun getRecentPlayedClipIds(): List<String> {
        val raw = prefs.getString(KEY_RECENT_CLIP_IDS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

    fun resetCooldownStateForTest() {
        prefs.edit()
            .remove(KEY_LAST_REMINDER_PLAYED_AT_MS)
            .remove(KEY_LAST_UNLOCK_SALAWAT_AT_MS)
            .remove(KEY_NEXT_ELIGIBLE_UNLOCK_MS)
            .remove(KEY_DAILY_DATE_KEY)
            .remove(KEY_DAILY_PLAYED_COUNT)
            .remove(KEY_RECENT_CLIP_IDS)
            .apply()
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

    /**
     * Handles a blocked periodic trigger intelligently:
     * - If temporarily blocked by an active call, external video/media, silent mode, locked screen,
     *   or active Adhan, schedules a quick 3-minute retry instead of losing an entire interval.
     * - If blocked by Prayer Guard or Night Quiet Hours, schedules cleanly right after the window.
     */
    suspend fun handleBlockedTrigger(
        reason: VoiceGuardBlockReason,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (reason == VoiceGuardBlockReason.FEATURE_DISABLED) {
            cancel()
            return 0L
        }
        val isTransient = reason == VoiceGuardBlockReason.MEDIA_OR_VIDEO_PLAYING ||
            reason == VoiceGuardBlockReason.ACTIVE_CALL ||
            reason == VoiceGuardBlockReason.PHONE_SILENT_OR_VIBRATE ||
            reason == VoiceGuardBlockReason.SCREEN_LOCKED_OR_OFF ||
            reason == VoiceGuardBlockReason.ADHAN_PLAYING
        return if (isTransient) {
            rescheduleForTransientRetry(nowMillis)
        } else {
            reschedule(nowMillis)
        }
    }

    suspend fun rescheduleForTransientRetry(nowMillis: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            notificationHelper.ensureChannels()
            cancel()

            val settings = settingsRepository.getSettingsOnce()
            if (!settings.voiceRemindersEnabled) {
                return@withContext 0L
            }

            val triple = computeScheduleTriple(settings, nowMillis)
            val retryMillis = VoiceReminderPolicy.computeRetrySafeTriggerMillis(
                nowMillis = nowMillis,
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
            scheduleAlarm(retryMillis, pendingIntent, canExact)

            prefs.edit().putLong(KEY_NEXT_TRIGGER_MS, retryMillis).apply()
            _nextTriggerMillis.value = retryMillis
            retryMillis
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

    /**
     * Preserves an already-valid upcoming scheduled slot instead of resetting the countdown
     * every time the user opens the app or the background process restarts.
     */
    suspend fun ensureActiveSchedule(nowMillis: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            val settings = settingsRepository.getSettingsOnce()
            if (!settings.voiceRemindersEnabled) {
                cancel()
                return@withContext 0L
            }
            val scheduled = _nextTriggerMillis.value
            val maxReasonableHorizon = nowMillis + (settings.voiceReminderIntervalMinutes + 14 * 60) * 60_000L
            if (scheduled > nowMillis + 2_000L && scheduled <= maxReasonableHorizon) {
                val existingPi = buildAlarmPendingIntentOrNull()
                if (existingPi == null) {
                    val pi = buildAlarmPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT)
                    val canExact = PermissionStatusChecker.check(context).canScheduleExactAlarms
                    scheduleAlarm(scheduled, pi, canExact)
                }
                scheduled
            } else {
                reschedule(nowMillis)
            }
        }

    fun isScreenInteractiveAndUnlocked(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isInteractive = pm?.isInteractive ?: true
        val isLocked = km?.isKeyguardLocked ?: false
        return isInteractive && !isLocked
    }

    private fun formatLocalDayKey(epochMillis: Long, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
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
                val showIntent = Intent(context, com.example.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val showPi = PendingIntent.getActivity(
                    context,
                    VOICE_REMINDER_SHOW_REQUEST_CODE,
                    showIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPi)
                am.setAlarmClock(info, pendingIntent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }.onFailure {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: Throwable) {
            runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }.onFailure {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "rafiq_voice_reminder_prefs"
        private const val KEY_NEXT_TRIGGER_MS = "next_trigger_ms"
        private const val KEY_LAST_REMINDER_PLAYED_AT_MS = "last_reminder_played_at_ms"
        private const val KEY_LAST_UNLOCK_SALAWAT_AT_MS = "last_unlock_salawat_at_ms"
        private const val KEY_NEXT_ELIGIBLE_UNLOCK_MS = "next_eligible_unlock_ms"
        private const val KEY_DAILY_DATE_KEY = "daily_date_key"
        private const val KEY_DAILY_PLAYED_COUNT = "daily_played_count"
        private const val KEY_RECENT_CLIP_IDS = "recent_clip_ids"
        private const val MAX_RECENT_CLIP_HISTORY = 8
        private const val DAY_MS = 24L * 60L * 60L * 1000L
        const val VOICE_REMINDER_REQUEST_CODE = 910_500
        private const val VOICE_REMINDER_SHOW_REQUEST_CODE = 910_501
    }
}
