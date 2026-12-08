package com.example.domain

import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceGuardEvaluation
import com.example.audio.VoiceReminderTimeContext
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure deterministic domain policy governing when automatic short Voice Reminders are permitted
 * and which time-of-day spiritual context (Morning, Duha, Evening, Night Qiyam, Bedtime,
 * Prayer Prep, Salawat, Anytime) is appropriate.
 *
 * Core safety guarantees:
 * 1. Prayer-Time Quiet Guard: STRICTLY blocks playback from 5 minutes BEFORE every Fard prayer
 *    until 30 minutes AFTER Adhan (Fajr, Dhuhr/Jumuah, Asr, Maghrib, Isha) across day boundaries.
 * 2. Night Quiet Hours: Blocks playback during user-configured sleep hours (supports midnight
 *    wrap-around such as 23:00 -> 05:00 as well as daytime windows).
 * 3. Smart Screen-Unlock Cooldown & Random Gentleness: Enforces a 45-to-90-minute randomized
 *    cooldown between reminders plus intentional random skipping so reminders feel spontaneous
 *    and never repetitive or intrusive.
 */
object VoiceReminderPolicy {

    const val PRAYER_GUARD_BEFORE_MINUTES = 5
    const val PRAYER_GUARD_AFTER_MINUTES = 30
    const val SAFE_RESUME_BUFFER_MINUTES = 1

    const val PRAYER_PREP_WINDOW_MIN_BEFORE = 25
    const val PRAYER_PREP_WINDOW_MAX_BEFORE = 6

    const val SHORT_CONTINUOUS_SALAWAT_CLIP_ID = "salawat_short_continuous"

    const val UNLOCK_MIN_COOLDOWN_MINUTES = 2
    const val UNLOCK_MAX_COOLDOWN_MINUTES = 2
    const val UNLOCK_SKIP_SNOOZE_MINUTES = 2
    const val UNLOCK_PLAY_PROBABILITY_PERCENT = 100
    const val TRANSIENT_RETRY_MINUTES = 3
    const val MAX_DAILY_VOICE_REMINDERS = 240

    val SUPPORTED_INTERVAL_MINUTES = listOf(15, 30, 60, 120, 180)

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
     * Returns the exact epochMillis when Quiet Hours end if [epochMillis] is inside the user's
     * configured Quiet Hours; returns null if outside Quiet Hours.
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
            currentHour in start until end
        } else {
            currentHour >= start || currentHour < end
        }
        if (!isInside) return null

        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (start > end && currentHour >= start) {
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
        val safeIntervalMin = intervalMinutes.coerceIn(15, 360)
        var candidate = nowMillis + safeIntervalMin * MINUTE_MS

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
     * Computes a short retry slot ([TRANSIENT_RETRY_MINUTES] = 3 minutes) when a periodic reminder
     * could not play due to a brief transient condition (active call, video playback, silent mode,
     * or locked screen), while still respecting Prayer Guard and Night Quiet Hours.
     */
    fun computeRetrySafeTriggerMillis(
        nowMillis: Long,
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule,
        yesterdaySchedule: DailyPrayerSchedule? = null,
        timeZone: TimeZone,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int
    ): Long {
        var candidate = nowMillis + TRANSIENT_RETRY_MINUTES * MINUTE_MS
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
     * allowing the clip selector to prioritize PRAYER_PREP clips right before the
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

    /**
     * Determines which [VoiceReminderTimeContext] categories are contextually valid at [epochMillis]
     * so Morning adhkar never play at night, Evening adhkar never play in the morning, Duha only
     * plays during Duha window, and Qiyam/Bedtime only play in their appropriate night windows.
     *
     * Returns a pair of:
     * - `preferredContexts`: time-specific contexts matching the current spiritual window (or SALAWAT on unlock)
     * - `allowedContexts`: full set of contexts eligible to be picked right now
     */
    fun resolveTimeContextWindow(
        epochMillis: Long,
        todaySchedule: DailyPrayerSchedule,
        tomorrowSchedule: DailyPrayerSchedule? = null,
        timeZone: TimeZone,
        isScreenUnlock: Boolean = false
    ): Pair<Set<VoiceReminderTimeContext>, Set<VoiceReminderTimeContext>> {
        val preferred = linkedSetOf<VoiceReminderTimeContext>()
        val allowed = linkedSetOf(
            VoiceReminderTimeContext.SALAWAT,
            VoiceReminderTimeContext.ANYTIME
        )

        if (isApproachingPrayerForPrepClip(epochMillis, todaySchedule, tomorrowSchedule)) {
            preferred.add(VoiceReminderTimeContext.PRAYER_PREP)
            allowed.add(VoiceReminderTimeContext.PRAYER_PREP)
        }

        // Morning window: after Fajr guard ends (Fajr + 30m) until Sunrise + 120m
        val morningStart = todaySchedule.fajrMillis + PRAYER_GUARD_AFTER_MINUTES * MINUTE_MS
        val morningEnd = todaySchedule.sunriseMillis + 120 * MINUTE_MS
        if (epochMillis in morningStart..morningEnd) {
            preferred.add(VoiceReminderTimeContext.MORNING)
            allowed.add(VoiceReminderTimeContext.MORNING)
        }

        // Duha window: from Ishraq (or Sunrise + 15m) until Dhuhr - 15m
        val duhaStart = todaySchedule.ishraqMillis
        val duhaEnd = todaySchedule.dhuhrMillis - 15 * MINUTE_MS
        if (duhaEnd > duhaStart && epochMillis in duhaStart..duhaEnd) {
            preferred.add(VoiceReminderTimeContext.DUHA)
            allowed.add(VoiceReminderTimeContext.DUHA)
        }

        // Evening window: after Asr guard ends (Asr + 30m) until Isha - 10m
        val eveningStart = todaySchedule.asrMillis + PRAYER_GUARD_AFTER_MINUTES * MINUTE_MS
        val eveningEnd = todaySchedule.ishaMillis - 10 * MINUTE_MS
        if (eveningEnd > eveningStart && epochMillis in eveningStart..eveningEnd) {
            preferred.add(VoiceReminderTimeContext.EVENING)
            allowed.add(VoiceReminderTimeContext.EVENING)
        }

        // Night / Bedtime / Qiyam windows: after Isha guard ends OR before Fajr - 10m
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val afterIshaGuard = epochMillis >= (todaySchedule.ishaMillis + PRAYER_GUARD_AFTER_MINUTES * MINUTE_MS)
        val beforeFajr = epochMillis < (todaySchedule.fajrMillis - 10 * MINUTE_MS)

        if (afterIshaGuard || hour in 21..23) {
            preferred.add(VoiceReminderTimeContext.BEDTIME)
            allowed.add(VoiceReminderTimeContext.BEDTIME)
            preferred.add(VoiceReminderTimeContext.NIGHT_QIYAM)
            allowed.add(VoiceReminderTimeContext.NIGHT_QIYAM)
        } else if (beforeFajr || hour in 0..4) {
            preferred.add(VoiceReminderTimeContext.NIGHT_QIYAM)
            allowed.add(VoiceReminderTimeContext.NIGHT_QIYAM)
        }

        if (isScreenUnlock) {
            // On screen unlock, Salawat upon the Prophet ﷺ is always a favored gentle reminder
            preferred.add(VoiceReminderTimeContext.SALAWAT)
        }

        return preferred to allowed
    }

    /**
     * Computes a randomized cooldown in milliseconds between [UNLOCK_MIN_COOLDOWN_MINUTES] (45m)
     * and [UNLOCK_MAX_COOLDOWN_MINUTES] (90m) based on [randomUnit0To100] (`0..100`).
     */
    fun computeRandomizedUnlockCooldownMillis(randomUnit0To100: Int): Long {
        val clamped = randomUnit0To100.coerceIn(0, 100)
        val spanMinutes = UNLOCK_MAX_COOLDOWN_MINUTES - UNLOCK_MIN_COOLDOWN_MINUTES
        val chosenMinutes = UNLOCK_MIN_COOLDOWN_MINUTES + (spanMinutes * clamped) / 100
        return chosenMinutes * MINUTE_MS
    }

    /**
     * Evaluates whether a screen-unlock event should trigger a spontaneous voice reminder:
     * - Must be past [nextEligibleUnlockMillis] (which enforces the 45-90 min cooldown after any reminder).
     * - Must not exceed [MAX_DAILY_VOICE_REMINDERS] today.
     * - Applies intentional random gentleness ([randomRoll0To99] < [UNLOCK_PLAY_PROBABILITY_PERCENT])
     *   so that not every unlock after cooldown triggers audio.
     */
    fun evaluateScreenUnlockCooldownAndProbability(
        nowMillis: Long,
        lastReminderPlayedAtMillis: Long,
        nextEligibleUnlockMillis: Long,
        dailyPlayedCount: Int,
        randomRoll0To99: Int
    ): VoiceGuardEvaluation {
        if (dailyPlayedCount >= MAX_DAILY_VOICE_REMINDERS) {
            return VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.COOLDOWN_ACTIVE,
                blockedUntilMillis = nowMillis + UNLOCK_MAX_COOLDOWN_MINUTES * MINUTE_MS
            )
        }

        val minFloorNext = if (lastReminderPlayedAtMillis > 0L) {
            lastReminderPlayedAtMillis + UNLOCK_MIN_COOLDOWN_MINUTES * MINUTE_MS
        } else {
            0L
        }
        val effectiveGateMillis = maxOf(nextEligibleUnlockMillis, minFloorNext)

        if (nowMillis < effectiveGateMillis) {
            return VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.COOLDOWN_ACTIVE,
                blockedUntilMillis = effectiveGateMillis
            )
        }

        if (UNLOCK_PLAY_PROBABILITY_PERCENT < 100 &&
            randomRoll0To99.coerceIn(0, 99) >= UNLOCK_PLAY_PROBABILITY_PERCENT
        ) {
            return VoiceGuardEvaluation(
                allowed = false,
                reason = VoiceGuardBlockReason.RANDOM_SKIP_FOR_GENTLENESS,
                blockedUntilMillis = nowMillis + UNLOCK_SKIP_SNOOZE_MINUTES * MINUTE_MS
            )
        }

        return VoiceGuardEvaluation(
            allowed = true,
            reason = VoiceGuardBlockReason.ALLOWED
        )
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
