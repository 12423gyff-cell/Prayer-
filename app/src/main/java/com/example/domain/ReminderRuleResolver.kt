package com.example.domain

import com.example.data.local.PrayerRecordEntity
import com.example.data.local.UserPrayerStateEntity
import java.util.Calendar
import java.util.TimeZone

data class ResolvedReminderTrigger(
    val prayerId: String,
    val triggerTimeMillis: Long,
    val dateKey: String,
    val ruleSummaryAr: String
)

/**
 * Resolves exact upcoming reminder trigger timestamps according to each prayer's Sharia timing rule.
 * Ensures weekly Friday Jumuah is never scheduled daily, Sunnahs are anchored to their Fard/window,
 * and non-schedulable record types (groups, prostrations, concessions, disputed) are never auto-scheduled.
 */
object ReminderRuleResolver {

    const val RULE_AT_PRAYER_TIME = "AT_PRAYER_TIME"
    const val RULE_RELATIVE_TO_FARD = "RELATIVE_TO_FARD"
    const val RULE_DUHA_WINDOW = "DUHA_WINDOW"
    const val RULE_LAST_THIRD = "LAST_THIRD_OF_NIGHT"
    const val RULE_WEEKLY_FRIDAY = "WEEKLY_FRIDAY_BEFORE_DHUHR"
    const val RULE_FIXED_TIME = "FIXED_TIME"
    const val RULE_MANUAL_ONLY = "MANUAL_ONLY"

    fun availableRulesFor(record: PrayerRecordEntity): List<Pair<String, String>> {
        return when (record.scheduleCapability) {
            "FARD_DAILY" -> listOf(
                RULE_AT_PRAYER_TIME to "عند دخول وقت الصلاة"
            )
            "WEEKLY_FRIDAY" -> listOf(
                RULE_WEEKLY_FRIDAY to "أسبوعياً يوم الجمعة قبل الظهر"
            )
            "SUNNAH_RELATIVE" -> listOf(
                RULE_RELATIVE_TO_FARD to "مرتبط بوقت الفريضة المقابلة",
                RULE_FIXED_TIME to "وقت مخصص يومياً"
            )
            "DUHA_WINDOW" -> listOf(
                RULE_DUHA_WINDOW to "داخل نافذة صلاة الضحى (بعد الشروق)",
                RULE_FIXED_TIME to "وقت مخصص داخل النهار"
            )
            "LAST_THIRD_OR_CUSTOM" -> listOf(
                RULE_LAST_THIRD to "الثلث الأخير من الليل (حساب فلكي)",
                RULE_FIXED_TIME to "وقت ليلي محدد"
            )
            "WITR_WINDOW" -> listOf(
                RULE_RELATIVE_TO_FARD to "بعد صلاة العشاء بمدة محددة",
                RULE_LAST_THIRD to "الثلث الأخير من الليل",
                RULE_FIXED_TIME to "وقت ليلي محدد"
            )
            "OPTIONAL_MANUAL" -> listOf(
                RULE_FIXED_TIME to "تذكير اختياري بوقت محدد",
                RULE_MANUAL_ONLY to "بدون تذكير تلقائي"
            )
            else -> listOf(
                RULE_MANUAL_ONLY to "غير قابل للجدولة التلقائية (مرجع فقط)"
            )
        }
    }

    fun describeRule(
        record: PrayerRecordEntity,
        state: UserPrayerStateEntity,
        engine: PrayerTimeEngine,
        today: DailyPrayerSchedule,
        timeZone: TimeZone,
        use24Hour: Boolean
    ): String {
        if (record.scheduleCapability == "NONE") {
            return "مرجع تعليمي — لا يُجدول يومياً"
        }
        if (!state.isReminderEnabled) {
            return "التذكير متوقف"
        }
        return when (state.reminderRuleType) {
            RULE_AT_PRAYER_TIME -> {
                val fard = FardKey.fromId(state.linkedFardKey.ifBlank { record.linkedFardKey })
                if (fard != null) {
                    "عند الأذان • ${engine.formatTime(today.millisForFard(fard), timeZone, use24Hour)}"
                } else {
                    "عند دخول وقت الصلاة"
                }
            }
            RULE_RELATIVE_TO_FARD -> {
                val fard = FardKey.fromId(state.linkedFardKey.ifBlank { record.linkedFardKey })
                val offset = state.offsetMinutes
                val fardName = fard?.arabicName ?: "الفريضة"
                val relText = when {
                    offset == 0 -> "عند أذان $fardName"
                    offset > 0 -> "بعد $fardName بـ $offset د"
                    else -> "قبل $fardName بـ ${-offset} د"
                }
                if (fard != null) {
                    val t = today.millisForFard(fard) + offset * 60_000L
                    "$relText • ${engine.formatTime(t, timeZone, use24Hour)}"
                } else {
                    relText
                }
            }
            RULE_DUHA_WINDOW -> {
                val t = (today.duhaStartMillis + state.offsetMinutes.coerceAtLeast(0) * 60_000L)
                    .coerceAtMost(today.duhaEndMillis)
                "نافذة الضحى • ${engine.formatTime(t, timeZone, use24Hour)}"
            }
            RULE_LAST_THIRD -> {
                "الثلث الأخير • ${engine.formatTime(today.lastThirdOfNightMillis, timeZone, use24Hour)}"
            }
            RULE_WEEKLY_FRIDAY -> {
                val minsBefore = (-state.offsetMinutes).coerceAtLeast(15)
                "كل جمعة قبل الظهر بـ $minsBefore د"
            }
            RULE_FIXED_TIME -> {
                val cal = Calendar.getInstance(timeZone).apply {
                    set(Calendar.HOUR_OF_DAY, state.fixedHour)
                    set(Calendar.MINUTE, state.fixedMinute)
                    set(Calendar.SECOND, 0)
                }
                "وقت محدد • ${engine.formatTime(cal.timeInMillis, timeZone, use24Hour)}"
            }
            else -> "تذكير اختياري غير مفعّل"
        }
    }

    fun resolveNextTrigger(
        record: PrayerRecordEntity,
        state: UserPrayerStateEntity,
        nowMillis: Long,
        engine: PrayerTimeEngine,
        latitude: Double,
        longitude: Double,
        timeZone: TimeZone,
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        adjustments: PrayerMinuteAdjustments,
        use24Hour: Boolean,
        highLatitudeRule: HighLatitudeRule = HighLatitudeRule.AUTO_ANGLE_BASED,
        ramadanIshaPlus30: Boolean = true,
        ishraqOffsetMinutes: Int = 15
    ): ResolvedReminderTrigger? {
        if (!state.isReminderEnabled || record.scheduleCapability == "NONE") return null
        if (state.reminderRuleType == RULE_MANUAL_ONLY) return null

        val todayCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val tomorrowCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }

        val todaySchedule = engine.calculateForMillis(
            todayCal.timeInMillis, latitude, longitude, timeZone, method, madhhab, adjustments,
            highLatitudeRule, ramadanIshaPlus30, ishraqOffsetMinutes
        )
        val tomorrowSchedule = engine.calculateForMillis(
            tomorrowCal.timeInMillis, latitude, longitude, timeZone, method, madhhab, adjustments,
            highLatitudeRule, ramadanIshaPlus30, ishraqOffsetMinutes
        )

        val ruleSummary = describeRule(record, state, engine, todaySchedule, timeZone, use24Hour)

        return when (state.reminderRuleType) {
            RULE_AT_PRAYER_TIME -> {
                val fard = FardKey.fromId(state.linkedFardKey.ifBlank { record.linkedFardKey }) ?: return null
                val todayMillis = todaySchedule.millisForFard(fard)
                if (todayMillis > nowMillis + 5_000L) {
                    ResolvedReminderTrigger(record.id, todayMillis, todaySchedule.dateKey, ruleSummary)
                } else {
                    ResolvedReminderTrigger(record.id, tomorrowSchedule.millisForFard(fard), tomorrowSchedule.dateKey, ruleSummary)
                }
            }
            RULE_RELATIVE_TO_FARD -> {
                val fard = FardKey.fromId(state.linkedFardKey.ifBlank { record.linkedFardKey }) ?: return null
                val offsetMs = state.offsetMinutes * 60_000L
                val todayTarget = todaySchedule.millisForFard(fard) + offsetMs
                if (todayTarget > nowMillis + 5_000L) {
                    ResolvedReminderTrigger(record.id, todayTarget, todaySchedule.dateKey, ruleSummary)
                } else {
                    val tomorrowTarget = tomorrowSchedule.millisForFard(fard) + offsetMs
                    ResolvedReminderTrigger(record.id, tomorrowTarget, tomorrowSchedule.dateKey, ruleSummary)
                }
            }
            RULE_DUHA_WINDOW -> {
                val offsetMs = state.offsetMinutes.coerceAtLeast(0) * 60_000L
                val todayTarget = (todaySchedule.duhaStartMillis + offsetMs).coerceAtMost(todaySchedule.duhaEndMillis)
                if (todayTarget > nowMillis + 5_000L) {
                    ResolvedReminderTrigger(record.id, todayTarget, todaySchedule.dateKey, ruleSummary)
                } else {
                    val tomorrowTarget = (tomorrowSchedule.duhaStartMillis + offsetMs).coerceAtMost(tomorrowSchedule.duhaEndMillis)
                    ResolvedReminderTrigger(record.id, tomorrowTarget, tomorrowSchedule.dateKey, ruleSummary)
                }
            }
            RULE_LAST_THIRD -> {
                // Check yesterday's night last-third (which falls in early hours of today) first
                val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -1) }
                val yesterdaySchedule = engine.calculateForMillis(
                    yesterdayCal.timeInMillis, latitude, longitude, timeZone, method, madhhab, adjustments,
                    highLatitudeRule, ramadanIshaPlus30, ishraqOffsetMinutes
                )
                when {
                    yesterdaySchedule.lastThirdOfNightMillis > nowMillis + 5_000L -> {
                        ResolvedReminderTrigger(record.id, yesterdaySchedule.lastThirdOfNightMillis, todaySchedule.dateKey, ruleSummary)
                    }
                    todaySchedule.lastThirdOfNightMillis > nowMillis + 5_000L -> {
                        val dateCal = Calendar.getInstance(timeZone).apply { timeInMillis = todaySchedule.lastThirdOfNightMillis }
                        ResolvedReminderTrigger(record.id, todaySchedule.lastThirdOfNightMillis, formatDateKey(dateCal), ruleSummary)
                    }
                    else -> {
                        val dateCal = Calendar.getInstance(timeZone).apply { timeInMillis = tomorrowSchedule.lastThirdOfNightMillis }
                        ResolvedReminderTrigger(record.id, tomorrowSchedule.lastThirdOfNightMillis, formatDateKey(dateCal), ruleSummary)
                    }
                }
            }
            RULE_WEEKLY_FRIDAY -> {
                val fridayCal = (todayCal.clone() as Calendar)
                var daysUntilFriday = (Calendar.FRIDAY - fridayCal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                fridayCal.add(Calendar.DAY_OF_MONTH, daysUntilFriday)
                var fridaySchedule = engine.calculateForMillis(
                    fridayCal.timeInMillis, latitude, longitude, timeZone, method, madhhab, adjustments,
                    highLatitudeRule, ramadanIshaPlus30, ishraqOffsetMinutes
                )
                val offsetMs = (if (state.offsetMinutes >= 0) -60 else state.offsetMinutes) * 60_000L
                var target = fridaySchedule.dhuhrMillis + offsetMs
                if (target <= nowMillis + 5_000L) {
                    fridayCal.add(Calendar.DAY_OF_MONTH, 7)
                    fridaySchedule = engine.calculateForMillis(
                        fridayCal.timeInMillis, latitude, longitude, timeZone, method, madhhab, adjustments,
                        highLatitudeRule, ramadanIshaPlus30, ishraqOffsetMinutes
                    )
                    target = fridaySchedule.dhuhrMillis + offsetMs
                }
                ResolvedReminderTrigger(record.id, target, fridaySchedule.dateKey, ruleSummary)
            }
            RULE_FIXED_TIME -> {
                val candidate = (todayCal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, state.fixedHour)
                    set(Calendar.MINUTE, state.fixedMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (candidate.timeInMillis <= nowMillis + 5_000L) {
                    candidate.add(Calendar.DAY_OF_MONTH, 1)
                }
                ResolvedReminderTrigger(record.id, candidate.timeInMillis, formatDateKey(candidate), ruleSummary)
            }
            else -> null
        }
    }
}
