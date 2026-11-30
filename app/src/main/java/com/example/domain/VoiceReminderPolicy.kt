package com.example.domain

import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceGuardEvaluation
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure deterministic domain policy governing when automatic short Voice Reminders are permitted.
 *
 * Core safety guarantees:
 * 1. Prayer-Time Quiet Guard: STRICTLY blocks playback from 5 minutes BEFORE every Fard prayer
 *    until 30 minutes AFTER Adhan (Fajr, Dhuhr/Jumuah, Asr, Maghrib, Isha) across day boundaries.
 * 2. Night Quiet Hours: Blocks playback during user-configured sleep hours (supports midnight
 *    wrap-around such as 23:00 -> 05:00 as well as daytime windows).
 * 3. Safe Slot Computation: Automatically advances any blocked candidate time to the earliest
 *    safe moment outside both Prayer Guard and Night Quiet Hours.
 */
object VoiceReminderPolicy {

    const val PRAYER_GUARD_BEFORE_MINUTES = 5
    const val PRAYER_GUARD_AFTER_MINUTES = 30
    const val SAFE_RESUME_BUFFER_MINUTES = 1

    const val PRAYER_PREP_WINDOW_MIN_BEFORE = 25
    const val PRAYER_PREP_WINDOW_MAX_BEFORE = 6

    val SUPPORTED_INTERVAL_MINUTES = listOf(60, 120, 180)

    private const val MINUTE_MS = 60_000L

    data class GuardWindow(
        val startMillis: Long,
        val endMillis: Long,
        val prayerNameAr: String
    )

    /**
     * Builds all prayer guard windows `[adhan - 5m, adhan + 30m]` from yesterday (if supplied),
     * today, and tomorrow schedules to guarantee zero boundary gaps around midnight.
     */
    fun buildPrayerGuardWindows(
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule? = null,
        yesterdaySchedule: DailyPrayerSchedule? = null
    ): List<GuardWindow> {
        val beforeMs = PRAYER_GUARD_BEFORE_MINUTES * MINUTE_MS
        val afterMs = PRAYER_GUARD_AFTER_MINUTES * MINUTE_MS
        val schedules = listOfNotNull(yesterdaySchedule, todaySchedule, tomorrowSchedule)
        val windows = mutableListOf<GuardWindow>()
        for (sched in schedules) {
            for ((key, prayerTimeMs) in sched.fiveFardEntries()) {
                windows.add(
                    GuardWindow(
                        startMillis = prayerTimeMs - beforeMs,
                        endMillis = prayerTimeMs + afterMs,
                        prayerNameAr = key.arabicName
                    )
                )
            }
        }
        return windows.sortedBy { it.startMillis }
    }

    /**
     * Evaluates whether [epochMillis] is safe to play a voice reminder or blocked by either
     * a Prayer Guard window or Night Quiet Hours.
     */
    fun evaluateTimeGuard(
        epochMillis: Long,
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule? = null,
        yesterdaySchedule: DailyPrayerSchedule? = null,
        timeZone: TimeZone,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int
    ): VoiceGuardEvaluation {
        // 1. Check Prayer Guard Windows first (highest priority: NEVER interrupt prayer)
        val windows = buildPrayerGuardWindows(todaySchedule, tomorrowSchedule, yesterdaySchedule)
        val blockingPrayer = windows.firstOrNull { epochMillis in it.startMillis..it.endMillis }
        if (blockingPrayer != null) {
            return VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.PRAYER_GUARD_WINDOW,
                blockedUntilMillis = blockingPrayer.endMillis,
                blockingPrayerNameAr = blockingPrayer.prayerNameAr
            )
        }

        // 2. Check Night Quiet Hours
        if (quietHoursEnabled) {
            val quietEndMillis = computeQuietHoursEndIfInside(
                epochMillis = epochMillis,
                timeZone = timeZone,
                quietStartHour = quietStartHour.coerceIn(0, 23),
                quietEndHour = quietEndHour.coerceIn(0, 23)
            )
            if (quietEndMillis != null) {
                return VoiceGuardEvaluation(
                    allowed = false,
                    reason = VoiceGuardBlockReason.NIGHT_QUIET_HOURS,
                    blockedUntilMillis = quietEndMillis
                )
            }
        }

        return VoiceGuardEvaluation(
            allowed = true,
            reason = VoiceGuardBlockReason.ALLOWED
        )
    }

    /**
     * Returns true if [epochMillis] is inside the user's configured Quiet Hours, and returns
     * the exact epochMillis when Quiet Hours end; returns null if outside Quiet Hours.
     */
    fun computeQuietHoursEndIfInside(
        epochMillis: Long,
        timeZone: TimeZone,
        quietStartHour: Int,
        quietEndHour: Int
    ): Long? {
        val start = quietStartHour.coerceIn(0, 23)
        val end = quietEndHour.coerceIn(0, 23)
        if (start == end) return null

        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)

        val isInside = if (start < end) {
            // Same-day window (e.g., 13:00 -> 16:00)
            currentHour in start until end
        } else {
            // Midnight wrap-around window (e.g., 23:00 -> 05:00)
            currentHour >= start || currentHour < end
        }
        if (!isInside) return null

        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (start > end && currentHour >= start) {
                // Before midnight: end hour is tomorrow
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, end)
        }
        return endCal.timeInMillis
    }

    /**
     * Computes the next guaranteed safe trigger time >= [nowMillis] + [intervalMinutes],
     * automatically skipping over every Prayer Guard window (`-5m..+30m`) and Night Quiet Hours.
     */
    fun computeNextSafeTriggerMillis(
        nowMillis: Long,
        intervalMinutes: Int,
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule,
        yesterdaySchedule: DailyPrayerSchedule? = null,
        timeZone: TimeZone,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int
    ): Long {
        val safeIntervalMin = intervalMinutes.coerceIn(30, 360)
        var candidate = nowMillis + safeIntervalMin * MINUTE_MS

        // Iterate up to 24 shifts (guarantees termination even if quiet hours end inside Fajr guard)
        for (attempt in 0 until 24) {
            val eval = evaluateTimeGuard(
                epochMillis = candidate,
                todaySchedule = todaySchedule,
                tomorrowSchedule = tomorrowSchedule,
                yesterdaySchedule = yesterdaySchedule,
                timeZone = timeZone,
                quietHoursEnabled = quietHoursEnabled,
                quietStartHour = quietStartHour,
                quietEndHour = quietEndHour
            )
            if (eval.allowed) {
                return candidate
            }
            val resumeTarget = eval.blockedUntilMillis
            candidate = if (resumeTarget != null && resumeTarget >= candidate) {
                resumeTarget + SAFE_RESUME_BUFFER_MINUTES * MINUTE_MS
            } else {
                candidate + 5 * MINUTE_MS
            }
        }
        return candidate
    }

    /**
     * Returns true when [epochMillis] is 6 to 25 minutes before an upcoming Fard prayer,
     * allowing the clip selector to prioritize PRAYER_PREP clips (if bundled) right before the
     * 5-minute pre-Adhan guard window begins.
     */
    fun isApproachingPrayerForPrepClip(
        epochMillis: Long,
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule? = null
    ): Boolean {
        val schedules = listOfNotNull(todaySchedule, tomorrowSchedule)
        for (sched in schedules) {
            for ((_, prayerTimeMs) in sched.fiveFardEntries()) {
                val diffMin = (prayerTimeMs - epochMillis) / MINUTE_MS
                if (diffMin in PRAYER_PREP_WINDOW_MAX_BEFORE..PRAYER_PREP_WINDOW_MIN_BEFORE) {
                    return true
                }
            }
        }
        return false
    }

    fun formatArabicHour(hour24: Int): String {
        val h = hour24.coerceIn(0, 23)
        return when {
            h == 0 -> "12:00 ص"
            h < 12 -> "$h:00 ص"
            h == 12 -> "12:00 م"
            else -> "${h - 12}:00 م"
        }
    }
}
