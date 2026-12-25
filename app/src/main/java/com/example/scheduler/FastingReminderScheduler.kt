package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.settings.UserSettings
import com.example.data.settings.UserSettingsRepository
import com.example.domain.HijriFastingEngine
import com.example.domain.PrayerTimeEngine
import java.util.Calendar
import java.util.TimeZone

/**
 * مجدول تذكيرات الصيام المسنون في الليلة السابقة ومنبه السحور قبل الفجر:
 * - يبحث خلال الـ 14 يوماً القادمة عن أقرب يوم صيام مسنون مفعّل حسب إعدادات المستخدم
 *   (الإثنين والخميس، الأيام البيض 13–15، تاسوعاء وعاشوراء، عرفة، العشر من ذي الحجة، ست شوال).
 * - يجدول منبهاً دقيقاً في الليلة السابقة عبر setExactAndAllowWhileIdle مع بديل آمن إذا لم يُمنح الإذن الدقيق.
 * - يوفر جدولة منبه السحور قبل الفجر عند ضغط زر «نويت الصيام — ذكّرني بالسحور» وتأجيل ساعة عند الطلب.
 */
class FastingReminderScheduler(
    private val context: Context,
    private val settingsRepository: UserSettingsRepository,
    private val engine: PrayerTimeEngine,
    private val notificationHelper: NotificationHelper
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun rescheduleNextFastingReminder(nowMillis: Long = System.currentTimeMillis()): Long? {
        val settings = settingsRepository.getSettingsOnce()
        if (!settings.fastingRemindersEnabled) {
            cancelNightBeforeAlarm()
            return null
        }
        val trigger = findNextNightBeforeTrigger(settings, nowMillis) ?: run {
            cancelNightBeforeAlarm()
            return null
        }
        scheduleExactOrFallback(
            requestCode = REQ_NIGHT_BEFORE,
            triggerMillis = trigger.triggerMillis,
            intent = buildNightBeforeIntent(
                titleAr = trigger.titleAr,
                hadithTextAr = trigger.hadithTextAr,
                hijriDateAr = trigger.hijriDateAr,
                audioClipId = trigger.audioClipId,
                fastingDayFajrMillis = trigger.fastingDayFajrMillis
            )
        )
        return trigger.triggerMillis
    }

    fun scheduleSuhoorForFajr(
        fajrMillis: Long,
        leadMinutes: Int,
        labelAr: String = "موعد السحور لصيام الغد"
    ): Long {
        val safeLead = leadMinutes.coerceIn(15, 120)
        val triggerMillis = (fajrMillis - safeLead * 60_000L).coerceAtLeast(System.currentTimeMillis() + 5_000L)
        val intent = Intent(context, FastingReminderReceiver::class.java).apply {
            action = FastingReminderReceiver.ACTION_SUHOOR_ALARM
            putExtra(FastingReminderReceiver.EXTRA_TITLE_AR, labelAr)
            putExtra(FastingReminderReceiver.EXTRA_SUBTITLE_AR, "تبقّى $safeLead دقيقة على أذان الفجر — تسحروا فإن في السحور بركة")
        }
        scheduleExactOrFallback(
            requestCode = REQ_SUHOOR_ALARM,
            triggerMillis = triggerMillis,
            intent = intent
        )
        return triggerMillis
    }

    fun scheduleSnoozeOneHour(
        titleAr: String,
        hadithTextAr: String,
        hijriDateAr: String,
        audioClipId: String,
        fastingDayFajrMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val triggerMillis = nowMillis + 60 * 60_000L
        scheduleExactOrFallback(
            requestCode = REQ_SNOOZE_FASTING,
            triggerMillis = triggerMillis,
            intent = buildNightBeforeIntent(
                titleAr = titleAr,
                hadithTextAr = hadithTextAr,
                hijriDateAr = hijriDateAr,
                audioClipId = audioClipId,
                fastingDayFajrMillis = fastingDayFajrMillis
            )
        )
        return triggerMillis
    }

    fun cancelNightBeforeAlarm() {
        runCatching {
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_NIGHT_BEFORE,
                Intent(context, FastingReminderReceiver::class.java).apply {
                    action = FastingReminderReceiver.ACTION_NIGHT_BEFORE_FASTING
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    fun cancelSuhoorAlarm() {
        runCatching {
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_SUHOOR_ALARM,
                Intent(context, FastingReminderReceiver::class.java).apply {
                    action = FastingReminderReceiver.ACTION_SUHOOR_ALARM
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    data class NightBeforeTrigger(
        val triggerMillis: Long,
        val fastingDayFajrMillis: Long,
        val titleAr: String,
        val hadithTextAr: String,
        val hijriDateAr: String,
        val audioClipId: String
    )

    fun findNextNightBeforeTrigger(settings: UserSettings, nowMillis: Long): NightBeforeTrigger? {
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val baseCal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }

        for (dayOffset in 0..14) {
            val eveningCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, dayOffset)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val fastingCal = (eveningCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }
            val fastingHijri = HijriFastingEngine.resolveHijriDate(
                epochMillis = fastingCal.timeInMillis,
                timeZone = tz,
                hijriAdjustmentDays = settings.hijriAdjustmentDays
            )
            val evaluation = HijriFastingEngine.evaluateHijriDay(
                hijri = fastingHijri,
                includeMonThu = settings.fastingMonThuEnabled,
                includeWhiteDays = settings.fastingWhiteDaysEnabled,
                includeSeasonal = settings.fastingSeasonalEnabled,
                lastPlayedClipId = settings.lastPlayedVoiceClipId
            )
            if (!evaluation.isFastingDay || evaluation.isForbiddenDay || evaluation.kind == null) continue

            val eveningSchedule = engine.calculateForMillis(
                epochMillis = eveningCal.timeInMillis,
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
            val triggerMillis = resolveEveningTriggerMillis(eveningSchedule.maghribMillis, eveningSchedule.ishaMillis, eveningCal, settings, tz)
            if (triggerMillis <= nowMillis + 15_000L) continue

            val fastingSchedule = engine.calculateForMillis(
                epochMillis = fastingCal.timeInMillis,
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
            return NightBeforeTrigger(
                triggerMillis = triggerMillis,
                fastingDayFajrMillis = fastingSchedule.fajrMillis,
                titleAr = evaluation.hadithTitleAr.ifBlank { "تذكير بصيام الغد: ${evaluation.kind.labelAr}" },
                hadithTextAr = evaluation.hadithTextAr,
                hijriDateAr = fastingHijri.formattedFullAr,
                audioClipId = evaluation.audioClipId
            )
        }
        return null
    }

    private fun resolveEveningTriggerMillis(
        maghribMillis: Long,
        ishaMillis: Long,
        eveningCal: Calendar,
        settings: UserSettings,
        tz: TimeZone
    ): Long {
        val offsetMs = settings.fastingTriggerOffsetMinutes.coerceIn(5, 180) * 60_000L
        return when (settings.fastingTriggerMode) {
            "AFTER_ISHA" -> ishaMillis + offsetMs
            "CUSTOM_HOUR" -> Calendar.getInstance(tz).apply {
                timeInMillis = eveningCal.timeInMillis
                set(Calendar.HOUR_OF_DAY, settings.fastingCustomHour.coerceIn(17, 23))
                set(Calendar.MINUTE, settings.fastingCustomMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            else -> maghribMillis + offsetMs
        }
    }

    fun sendTestFastingNotification(settings: UserSettings) {
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val tomorrow = Calendar.getInstance(tz).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val tomorrowHijri = HijriFastingEngine.resolveHijriDate(tomorrow.timeInMillis, tz, settings.hijriAdjustmentDays)
        val tomorrowSchedule = engine.calculateForMillis(
            epochMillis = tomorrow.timeInMillis,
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
        val eval = HijriFastingEngine.evaluateHijriDay(tomorrowHijri)
        val title = if (eval.isFastingDay) eval.hadithTitleAr else "معاينة تذكير الصيام المسنون (ليلة الصيام)"
        val hadith = if (eval.isFastingDay) eval.hadithTextAr else "قَالَ ﷺ: «تُعْرَضُ الْأَعْمَالُ يَوْمَ الِاثْنَيْنِ وَالْخَمِيسِ، فَأُحِبُّ أَنْ يُعْرَضَ عَمَلِي وَأَنَا صَائِمٌ»"
        val suhoorPi = FastingReminderReceiver.createSuhoorActionPendingIntent(
            context = context,
            fajrMillis = tomorrowSchedule.fajrMillis,
            leadMinutes = settings.suhoorLeadMinutesBeforeFajr
        )
        val snoozePi = FastingReminderReceiver.createSnoozeActionPendingIntent(
            context = context,
            titleAr = title,
            hadithTextAr = hadith,
            hijriDateAr = tomorrowHijri.formattedFullAr,
            audioClipId = eval.audioClipId.ifBlank { HijriFastingEngine.CLIP_MON_THU_HADITH_ID },
            fastingDayFajrMillis = tomorrowSchedule.fajrMillis
        )
        val notification = notificationHelper.buildFastingReminderNotification(
            titleAr = title,
            hadithTextAr = hadith,
            hijriDateAr = tomorrowHijri.formattedFullAr,
            suhoorPendingIntent = suhoorPi,
            snoozePendingIntent = snoozePi
        )
        notificationHelper.showBuiltNotification(NotificationHelper.FASTING_NOTIFICATION_ID, notification)
    }

    private fun buildNightBeforeIntent(
        titleAr: String,
        hadithTextAr: String,
        hijriDateAr: String,
        audioClipId: String,
        fastingDayFajrMillis: Long
    ): Intent = Intent(context, FastingReminderReceiver::class.java).apply {
        action = FastingReminderReceiver.ACTION_NIGHT_BEFORE_FASTING
        putExtra(FastingReminderReceiver.EXTRA_TITLE_AR, titleAr)
        putExtra(FastingReminderReceiver.EXTRA_HADITH_AR, hadithTextAr)
        putExtra(FastingReminderReceiver.EXTRA_HIJRI_AR, hijriDateAr)
        putExtra(FastingReminderReceiver.EXTRA_AUDIO_CLIP_ID, audioClipId)
        putExtra(FastingReminderReceiver.EXTRA_FAJR_MILLIS, fastingDayFajrMillis)
    }

    private fun scheduleExactOrFallback(requestCode: Int, triggerMillis: Long, intent: Intent) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
    }

    companion object {
        const val REQ_NIGHT_BEFORE = 77_301
        const val REQ_SUHOOR_ALARM = 77_302
        const val REQ_SNOOZE_FASTING = 77_303
    }
}
