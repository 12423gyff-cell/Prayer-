package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.repository.PrayerRepository
import com.example.data.settings.UserSettingsRepository
import com.example.domain.FardKey
import com.example.domain.PrayerTimeEngine
import com.example.domain.ReminderRuleResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

data class ScheduledAlarmItem(
    val prayerId: String,
    val prayerName: String,
    val dateKey: String,
    val triggerMillis: Long,
    val requestCode: Int
)

data class RescheduleReport(
    val scheduledCount: Int,
    val usedExactAlarms: Boolean,
    val scheduledItems: List<ScheduledAlarmItem>
)

/**
 * Cancels stale alarms and schedules verified future prayer, Sunnah, and optional Sunrise alarms via AlarmManager.
 * - Uses AlarmManager.setAlarmClock for Fard/Jumuah when exact alarms are allowed (highest Doze-bypass reliability).
 * - Uses unique request codes per (prayerId, dateKey) so multi-day alarms never overwrite each other.
 * - Supports scheduling a real 5-second live test alarm via AlarmManager to verify end-to-end playback.
 */
class ReminderScheduler(
    private val context: Context,
    private val prayerRepository: PrayerRepository,
    private val settingsRepository: UserSettingsRepository,
    private val engine: PrayerTimeEngine,
    private val notificationHelper: NotificationHelper
) {
    private val prefs = context.getSharedPreferences("rafiq_scheduled_alarms", Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    suspend fun rescheduleAll(
        nowMillis: Long = System.currentTimeMillis(),
        daysAhead: Int = DEFAULT_HORIZON_DAYS
    ): RescheduleReport =
        withContext(Dispatchers.IO) {
            notificationHelper.ensureChannels()
            val previousCodes = prefs.getStringSet(KEY_ACTIVE_CODES, emptySet()).orEmpty()

            val settings = settingsRepository.getSettingsOnce()
            val tz = TimeZone.getTimeZone(settings.timeZoneId)
            val allPrayers = prayerRepository.getAllPrayersWithStateOnce()
            val canExact = PermissionStatusChecker.check(context).canScheduleExactAlarms
            val safeDays = daysAhead.coerceIn(1, 14)

            val scheduledCodes = mutableSetOf<String>()
            val scheduledItems = mutableListOf<ScheduledAlarmItem>()

            for (item in allPrayers) {
                val upcomingTriggers = ReminderRuleResolver.resolveUpcomingTriggers(
                    record = item.record,
                    state = item.userState,
                    nowMillis = nowMillis,
                    engine = engine,
                    latitude = settings.latitude,
                    longitude = settings.longitude,
                    timeZone = tz,
                    method = settings.calculationMethod,
                    madhhab = settings.asrMadhhab,
                    adjustments = settings.adjustments,
                    use24Hour = settings.use24HourFormat,
                    daysAhead = safeDays,
                    highLatitudeRule = settings.highLatitudeRule,
                    ramadanIshaPlus30 = settings.ramadanIshaPlus30,
                    ishraqOffsetMinutes = settings.ishraqOffsetMinutes
                )

                if (upcomingTriggers.isEmpty()) {
                    prayerRepository.updateScheduledStatus(item.record.id, isScheduled = false, triggerMillis = 0L)
                    continue
                }

                val hasAdhanSequence = item.isFardDaily || item.record.id == "fard_jumuah"
                val subtitle = if (hasAdhanSequence) "حيّ على الصلاة" else upcomingTriggers.first().ruleSummaryAr

                for (resolved in upcomingTriggers) {
                    val requestCode = buildUniqueRequestCode(item.record.id, resolved.dateKey)
                    val formattedTime = engine.formatTime(resolved.triggerTimeMillis, tz, settings.use24HourFormat)

                    val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                        action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
                        putExtra(NotificationHelper.EXTRA_PRAYER_ID, item.record.id)
                        putExtra(NotificationHelper.EXTRA_PRAYER_NAME, item.record.name)
                        putExtra(NotificationHelper.EXTRA_IS_FARD, hasAdhanSequence)
                        putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, formattedTime)
                        putExtra(NotificationHelper.EXTRA_SUBTITLE, subtitle)
                        putExtra(NotificationHelper.EXTRA_DATE_KEY, resolved.dateKey)
                        putExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, false)
                    }

                    val pendingIntent = PendingIntent.getBroadcast(
                        context,
                        requestCode,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    schedulePlatformAlarm(
                        triggerAtMillis = resolved.triggerTimeMillis,
                        pendingIntent = pendingIntent,
                        canExact = canExact,
                        useAlarmClock = hasAdhanSequence
                    )
                    scheduledCodes.add(requestCode.toString())
                    scheduledItems.add(
                        ScheduledAlarmItem(
                            prayerId = item.record.id,
                            prayerName = item.record.name,
                            dateKey = resolved.dateKey,
                            triggerMillis = resolved.triggerTimeMillis,
                            requestCode = requestCode
                        )
                    )
                }

                prayerRepository.updateScheduledStatus(
                    prayerId = item.record.id,
                    isScheduled = true,
                    triggerMillis = upcomingTriggers.first().triggerTimeMillis
                )
            }

            // Optional Sunrise / Ishraq reminder (plays sunrise/Ishraq announcement ONLY — never Adhan or Dua)
            if (settings.sunriseReminderEnabled) {
                var scheduledSunriseDays = 0
                val baseCal = java.util.Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
                for (dayOffset in 0..safeDays) {
                    val cal = (baseCal.clone() as java.util.Calendar).apply {
                        add(java.util.Calendar.DAY_OF_MONTH, dayOffset)
                    }
                    val sched = engine.calculateForMillis(
                        epochMillis = cal.timeInMillis,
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
                    val ishraqTriggerMillis = sched.ishraqMillis
                    if (ishraqTriggerMillis <= nowMillis + 1_000L) continue

                    val sunriseDateKey = sched.dateKey
                    val sunriseCode = buildUniqueRequestCode(PRAYER_ID_SUNRISE, sunriseDateKey)
                    val formattedIshraq = engine.formatTime(ishraqTriggerMillis, tz, settings.use24HourFormat)
                    val formattedSunrise = engine.formatTime(sched.sunriseMillis, tz, settings.use24HourFormat)

                    val sunriseIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                        action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
                        putExtra(NotificationHelper.EXTRA_PRAYER_ID, PRAYER_ID_SUNRISE)
                        putExtra(NotificationHelper.EXTRA_PRAYER_NAME, "صلاة الإشراق (الضحى المبكر)")
                        putExtra(NotificationHelper.EXTRA_IS_FARD, false)
                        putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, formattedIshraq)
                        putExtra(
                            NotificationHelper.EXTRA_SUBTITLE,
                            "بعد الشروق ($formattedSunrise) بـ ${settings.ishraqOffsetMinutes} دقيقة"
                        )
                        putExtra(NotificationHelper.EXTRA_DATE_KEY, sunriseDateKey)
                        putExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, false)
                    }
                    val sunrisePi = PendingIntent.getBroadcast(
                        context,
                        sunriseCode,
                        sunriseIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    schedulePlatformAlarm(
                        triggerAtMillis = ishraqTriggerMillis,
                        pendingIntent = sunrisePi,
                        canExact = canExact,
                        useAlarmClock = false
                    )
                    scheduledCodes.add(sunriseCode.toString())
                    scheduledItems.add(
                        ScheduledAlarmItem(
                            prayerId = PRAYER_ID_SUNRISE,
                            prayerName = "صلاة الإشراق",
                            dateKey = sunriseDateKey,
                            triggerMillis = ishraqTriggerMillis,
                            requestCode = sunriseCode
                        )
                    )
                    scheduledSunriseDays += 1
                    if (scheduledSunriseDays >= safeDays) break
                }
            }

            // Cancel ONLY stale request codes no longer present in the new 7-day rolling schedule
            // (schedule-before-cancel guarantees zero empty-alarm window if killed mid-update).
            cancelCodes(previousCodes - scheduledCodes)
            prefs.edit()
                .putStringSet(KEY_ACTIVE_CODES, scheduledCodes)
                .putLong(KEY_LAST_FULL_RESCHEDULE_MS, nowMillis)
                .apply()

            RescheduleReport(
                scheduledCount = scheduledItems.size,
                usedExactAlarms = canExact,
                scheduledItems = scheduledItems
            )
        }

    /**
     * Lightweight check used by background keeper & resume hooks: refreshes the 7-day horizon
     * if empty, stale (> 12 hours), or missing active codes.
     */
    suspend fun ensureRollingSchedule(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val lastMs = prefs.getLong(KEY_LAST_FULL_RESCHEDULE_MS, 0L)
        val activeCodes = prefs.getStringSet(KEY_ACTIVE_CODES, emptySet()).orEmpty()
        val needsRefresh = activeCodes.isEmpty() || (nowMillis - lastMs) >= STALE_HORIZON_REFRESH_MS
        if (needsRefresh) {
            rescheduleAll(nowMillis)
            return true
        }
        return false
    }

    /**
     * Schedules a real live test alarm through AlarmManager after [delaySeconds] seconds
     * to verify the complete AlarmManager -> Receiver -> ForegroundService -> (Announcement -> Adhan -> Dua) flow.
     */
    suspend fun scheduleLiveTestAlarm(
        isFard: Boolean = true,
        delaySeconds: Int = 5,
        nowMillis: Long = System.currentTimeMillis()
    ): Long = withContext(Dispatchers.IO) {
        notificationHelper.ensureChannels()
        val settings = settingsRepository.getSettingsOnce()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val triggerAt = nowMillis + delaySeconds.coerceIn(2, 60) * 1_000L
        val formattedTime = engine.formatTime(triggerAt, tz, settings.use24HourFormat)
        val canExact = PermissionStatusChecker.check(context).canScheduleExactAlarms

        val prayerId = if (isFard) FardKey.FAJR.prayerId else "nafilah_duha"
        val prayerName = if (isFard) "صلاة الفجر" else "صلاة الضحى"
        val subtitle = if (isFard) {
            "حي على الصلاة"
        } else {
            "سنة مؤكدة"
        }

        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
            putExtra(NotificationHelper.EXTRA_PRAYER_ID, prayerId)
            putExtra(NotificationHelper.EXTRA_PRAYER_NAME, prayerName)
            putExtra(NotificationHelper.EXTRA_IS_FARD, isFard)
            putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, formattedTime)
            putExtra(NotificationHelper.EXTRA_SUBTITLE, subtitle)
            putExtra(NotificationHelper.EXTRA_DATE_KEY, "test_$triggerAt")
            putExtra(NotificationHelper.EXTRA_IS_TEST_ALARM, true)
        }

        val requestCode = if (isFard) TEST_ALARM_REQUEST_CODE_FARD else TEST_ALARM_REQUEST_CODE_SUNNAH
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        schedulePlatformAlarm(
            triggerAtMillis = triggerAt,
            pendingIntent = pi,
            canExact = canExact,
            useAlarmClock = isFard
        )
        triggerAt
    }

    fun cancelAllPreviouslyScheduled() {
        val oldCodes = prefs.getStringSet(KEY_ACTIVE_CODES, emptySet()).orEmpty()
        cancelCodes(oldCodes)
        prefs.edit().remove(KEY_ACTIVE_CODES).apply()
    }

    private fun cancelCodes(codes: Set<String>) {
        val am = alarmManager ?: return
        for (codeStr in codes) {
            val code = codeStr.toIntOrNull() ?: continue
            val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerAlarmReceiver.ACTION_PRAYER_ALARM
            }
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun schedulePlatformAlarm(
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        canExact: Boolean,
        useAlarmClock: Boolean
    ) {
        val am = alarmManager ?: return
        try {
            if (canExact) {
                if (useAlarmClock) {
                    val showAppIntent = PendingIntent.getActivity(
                        context,
                        ALARM_CLOCK_SHOW_CODE,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    am.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerAtMillis, showAppIntent),
                        pendingIntent
                    )
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            // Safe fallback if exact alarm privilege was revoked between check and schedule
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    companion object {
        const val PRAYER_ID_SUNRISE = "sunrise"
        const val DEFAULT_HORIZON_DAYS = 7
        private const val KEY_ACTIVE_CODES = "active_request_codes"
        private const val KEY_LAST_FULL_RESCHEDULE_MS = "last_full_reschedule_ms"
        private const val STALE_HORIZON_REFRESH_MS = 12L * 60L * 60L * 1000L
        private const val ALARM_CLOCK_SHOW_CODE = 900_001
        const val TEST_ALARM_REQUEST_CODE_FARD = 900_101
        const val TEST_ALARM_REQUEST_CODE_SUNNAH = 900_102

        fun buildUniqueRequestCode(prayerId: String, dateKey: String): Int {
            val raw = "$prayerId|$dateKey".hashCode()
            return (raw and 0x7FFFFFFF).coerceAtLeast(1)
        }
    }
}
