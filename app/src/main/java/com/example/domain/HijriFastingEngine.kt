package com.example.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor

/**
 * نوع صيام النافلة لليوم القادم (أو اليوم المحدد):
 * - WHITE_DAYS: الأيام البيض (13 و14 و15 من كل شهر هجري)
 * - MONDAY: صيام يوم الإثنين
 * - THURSDAY: صيام يوم الخميس
 * - BOTH_WHITE_AND_WEEKDAY: اجتماع يوم من الأيام البيض مع الإثنين أو الخميس
 */
enum class SunnahFastingKind(val labelAr: String, val shortBadgeAr: String) {
    WHITE_DAYS("صيام الأيام البيض (13 و14 و15 هـ)", "أيام بيض • صيام"),
    MONDAY("صيام يوم الإثنين", "صيام الإثنين"),
    THURSDAY("صيام يوم الخميس", "صيام الخميس"),
    BOTH_WHITE_AND_WEEKDAY("صيام الأيام البيض ويوم عرض الأعمال", "أيام بيض • صيام"),
    TASUA("صيام يوم تاسوعاء (9 محرم)", "تاسوعاء • صيام"),
    ASHURA("صيام يوم عاشوراء (10 محرم)", "عاشوراء • صيام"),
    ARAFAH("صيام يوم عرفة (9 ذو الحجة)", "عرفة • صيام"),
    DHUL_HIJJAH_NINE("صيام العشر من ذي الحجة", "ذي الحجة • صيام"),
    SHAWWAL_SIX("صيام ستٍّ من شوال", "ست من شوال"),
    MUHARRAM_OPTIONAL("نافلة صيام في شهر المحرم", "محرم • نافلة"),
    SHABAN_OPTIONAL("نافلة صيام في شعبان", "شعبان • نافلة")
}

data class FastingDayEvaluation(
    val isFastingDay: Boolean,
    val isForbiddenDay: Boolean,
    val forbiddenLabelAr: String = "",
    val kind: SunnahFastingKind? = null,
    val badgeLabelAr: String = "",
    val hadithTitleAr: String = "",
    val hadithTextAr: String = "",
    val audioClipId: String = ""
)

data class HijriWheelDayItem(
    val epochMillis: Long,
    val hijri: HijriDateComponents,
    val gregorianShortAr: String,
    val evaluation: FastingDayEvaluation,
    val isToday: Boolean,
    val dayOffsetFromToday: Int
)

data class HijriDateComponents(
    val year: Int,
    val month1Based: Int,
    val dayOfMonth: Int,
    val monthNameAr: String,
    val weekdayNameAr: String,
    val dayOfWeekCalendar: Int
) {
    val formattedFullAr: String
        get() = "$weekdayNameAr $dayOfMonth $monthNameAr ${year}هـ"

    val formattedShortAr: String
        get() = "$dayOfMonth $monthNameAr ${year}هـ"
}

/**
 * حالة تذكير الليلة السابقة لصيام الغد (تُفحص مساء اليوم أو عند فتح الشاشة ليلاً).
 */
data class TomorrowFastingReminderInfo(
    val isFastingTomorrow: Boolean,
    val kind: SunnahFastingKind?,
    val tomorrowHijri: HijriDateComponents,
    val bannerTitleAr: String,
    val bannerMessageAr: String,
    val targetAudioClipIds: List<String>,
    val primaryAudioClipId: String
)

/**
 * موسم إيماني في المؤقت الهجري السنوي (12 شهراً هجرياً).
 */
data class HijriAnnualMilestone(
    val id: String,
    val titleAr: String,
    val subtitleAr: String,
    val targetHijriMonth: Int,
    val targetHijriDay: Int,
    val targetHijriDateLabelAr: String,
    val daysRemaining: Int,
    val isActiveToday: Boolean,
    val badgeLabelAr: String
)

/**
 * يوم صيام قادم في جدول الأيام القادمة (الإثنين والخميس والأيام البيض).
 */
data class UpcomingFastingDayItem(
    val epochMillis: Long,
    val hijriDate: HijriDateComponents,
    val gregorianShortAr: String,
    val kind: SunnahFastingKind,
    val daysFromToday: Int,
    val audioClipId: String
)

/**
 * محرك التقويم والمؤقت الهجري السنوي وتذكيرات صيام الإثنين والخميس والأيام البيض:
 * - يحسب التاريخ الهجري مع مراعاة تعديل الرؤية الشرعية (`hijriAdjustmentDays`).
 * - يكتشف تلقائياً ما إذا كان الغد يوم صيام (إثنين، خميس، أو 13/14/15 هـ) ويختار التسجيل الصوتي المناسب:
 *   • الأيام البيض (13، 14، 15 هـ) -> `fasting_white_days` («صيام ثلاثة أيام من كل شهر صيام الدهر»)
 *   • الإثنين والخميس -> `fasting_mon_thu_hadith` أو `fasting_mon_thu_reminder`
 * - يولّد المؤقت الهجري السنوي لجميع مواسم الطاعات في الأشهر الهجرية الـ 12 وعداد الأيام المتبقية.
 */
object HijriFastingEngine {

    const val CLIP_WHITE_DAYS_ID = "fasting_white_days"
    const val CLIP_MON_THU_HADITH_ID = "fasting_mon_thu_hadith"
    const val CLIP_MON_THU_REMINDER_ID = "fasting_mon_thu_reminder"

    val FASTING_CLIP_IDS = setOf(
        CLIP_WHITE_DAYS_ID,
        CLIP_MON_THU_HADITH_ID,
        CLIP_MON_THU_REMINDER_ID
    )

    private val WEEKDAYS_AR = arrayOf(
        "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    )

    private val GREGORIAN_MONTHS_AR = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    val HIJRI_MONTHS_AR = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )

    fun resolveHijriDate(
        epochMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int = 0
    ): HijriDateComponents {
        val actualCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
        }
        val weekdayIdx = (actualCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        val weekdayAr = WEEKDAYS_AR[weekdayIdx]
        val dayOfWeekCal = actualCal.get(Calendar.DAY_OF_WEEK)

        val adjustedCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            add(Calendar.DAY_OF_MONTH, hijriAdjustmentDays)
        }
        val (hYear, hMonth, hDay) = gregorianToHijri(
            adjustedCal.get(Calendar.YEAR),
            adjustedCal.get(Calendar.MONTH) + 1,
            adjustedCal.get(Calendar.DAY_OF_MONTH)
        )
        val monthName = HIJRI_MONTHS_AR[(hMonth - 1).coerceIn(0, 11)]
        return HijriDateComponents(
            year = hYear,
            month1Based = hMonth,
            dayOfMonth = hDay,
            monthNameAr = monthName,
            weekdayNameAr = weekdayAr,
            dayOfWeekCalendar = dayOfWeekCal
        )
    }

    /**
     * يفحص هل الغد (بالنسبة إلى [nowMillis]) هو يوم صيام نافلة (الإثنين، الخميس، أو الأيام البيض 13/14/15 هـ)،
     * ويحدد الشعار العلوي والتسجيل الصوتي المخصص للتذكير في الليلة السابقة.
     * (يُستثنى يوم العيد 1 شوال وأيام التشريق 10-13 ذو الحجة).
     */
    fun evaluateTomorrowFasting(
        nowMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int = 0,
        lastPlayedClipId: String = ""
    ): TomorrowFastingReminderInfo {
        val tomorrowCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, 1)
        }
        val tomorrowHijri = resolveHijriDate(
            epochMillis = tomorrowCal.timeInMillis,
            timeZone = timeZone,
            hijriAdjustmentDays = hijriAdjustmentDays
        )

        val evaluation = evaluateHijriDay(
            hijri = tomorrowHijri,
            lastPlayedClipId = lastPlayedClipId
        )

        if (!evaluation.isFastingDay || evaluation.kind == null) {
            return TomorrowFastingReminderInfo(
                isFastingTomorrow = false,
                kind = null,
                tomorrowHijri = tomorrowHijri,
                bannerTitleAr = "",
                bannerMessageAr = "",
                targetAudioClipIds = emptyList(),
                primaryAudioClipId = ""
            )
        }

        val targetClips = when (evaluation.kind) {
            SunnahFastingKind.WHITE_DAYS,
            SunnahFastingKind.BOTH_WHITE_AND_WEEKDAY -> listOf(CLIP_WHITE_DAYS_ID)
            SunnahFastingKind.MONDAY,
            SunnahFastingKind.THURSDAY -> listOf(CLIP_MON_THU_HADITH_ID, CLIP_MON_THU_REMINDER_ID)
            else -> listOf(CLIP_WHITE_DAYS_ID, CLIP_MON_THU_HADITH_ID)
        }

        return TomorrowFastingReminderInfo(
            isFastingTomorrow = true,
            kind = evaluation.kind,
            tomorrowHijri = tomorrowHijri,
            bannerTitleAr = evaluation.hadithTitleAr.ifBlank { "تذكير بصيام الغد: ${evaluation.kind.labelAr}" },
            bannerMessageAr = evaluation.hadithTextAr,
            targetAudioClipIds = targetClips,
            primaryAudioClipId = evaluation.audioClipId
        )
    }

    /**
     * يقيّم يوماً هجرياً محدداً ويعيد نوع الصيام المسنون والشارة المختصرة للويدجت والحديث النبوي المناسب،
     * مع استبعاد أيام التحريم (عيد الفطر 1 شوال، عيد الأضحى وأيام التشريق 10–13 ذو الحجة).
     */
    fun evaluateHijriDay(
        hijri: HijriDateComponents,
        includeMonThu: Boolean = true,
        includeWhiteDays: Boolean = true,
        includeSeasonal: Boolean = true,
        includeMonthSuggestions: Boolean = false,
        lastPlayedClipId: String = ""
    ): FastingDayEvaluation {
        val m = hijri.month1Based
        val d = hijri.dayOfMonth
        val isEidFitr = m == 10 && d == 1
        val isEidAdhaOrTashreeq = m == 12 && d in 10..13
        if (isEidFitr || isEidAdhaOrTashreeq) {
            val label = when {
                isEidFitr -> "عيد الفطر"
                d == 10 -> "عيد الأضحى"
                else -> "أيام التشريق"
            }
            return FastingDayEvaluation(
                isFastingDay = false,
                isForbiddenDay = true,
                forbiddenLabelAr = label,
                badgeLabelAr = label
            )
        }

        // Priority 1: Major annual prophetic fasting days
        if (includeSeasonal && m == 12 && d == 9) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.ARAFAH,
                badgeLabelAr = SunnahFastingKind.ARAFAH.shortBadgeAr,
                hadithTitleAr = "صيام يوم عرفة (9 ذو الحجة)",
                hadithTextAr = "قَالَ ﷺ: «صِيَامُ يَوْمِ عَرَفَةَ أَحْتَسِبُ عَلَى اللهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ وَالسَّنَةَ الَّتِي بَعْدَهُ»",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }
        if (includeSeasonal && m == 1 && d == 10) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.ASHURA,
                badgeLabelAr = SunnahFastingKind.ASHURA.shortBadgeAr,
                hadithTitleAr = "صيام يوم عاشوراء (10 محرم)",
                hadithTextAr = "قَالَ ﷺ: «صِيَامُ يَوْمِ عَاشُورَاءَ أَحْتَسِبُ عَلَى اللهِ أَنْ يُكَفِّرَ السَّنَةَ الَّتِي قَبْلَهُ»",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }
        if (includeSeasonal && m == 1 && d == 9) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.TASUA,
                badgeLabelAr = SunnahFastingKind.TASUA.shortBadgeAr,
                hadithTitleAr = "صيام يوم تاسوعاء (9 محرم)",
                hadithTextAr = "قَالَ ﷺ: «لَئِنْ بَقِيتُ إِلَى قَابِلٍ لَأَصُومَنَّ التَّاسِعَ» (مخالفةً لليهود وسنةً نبوية).",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }

        val isWhiteDay = includeWhiteDays && d in 13..15 && m != 9
        val isMonday = includeMonThu && hijri.dayOfWeekCalendar == Calendar.MONDAY && m != 9
        val isThursday = includeMonThu && hijri.dayOfWeekCalendar == Calendar.THURSDAY && m != 9
        val isDhulHijjahFirst8 = includeSeasonal && m == 12 && d in 1..8

        if (isWhiteDay) {
            val whiteOrder = when (d) {
                13 -> "أول الأيام البيض (13 ${hijri.monthNameAr})"
                14 -> "ثاني الأيام البيض (14 ${hijri.monthNameAr})"
                else -> "ثالث الأيام البيض (15 ${hijri.monthNameAr})"
            }
            val kind = if (isMonday || isThursday) SunnahFastingKind.BOTH_WHITE_AND_WEEKDAY else SunnahFastingKind.WHITE_DAYS
            val weekdayBonus = if (isMonday || isThursday) " مع صيام يوم ${hijri.weekdayNameAr}" else ""
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = kind,
                badgeLabelAr = "أيام بيض • صيام",
                hadithTitleAr = "تذكير بصيام: $whiteOrder$weekdayBonus",
                hadithTextAr = "قَالَ ﷺ: «صِيَامُ ثَلَاثَةِ أَيَّامٍ مِنْ كُلِّ شَهْرٍ صِيَامُ الدَّهْرِ» — ${hijri.formattedFullAr}",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }

        if (isMonday || isThursday) {
            val kind = if (isMonday) SunnahFastingKind.MONDAY else SunnahFastingKind.THURSDAY
            val dayLabel = if (isMonday) "يوم الإثنين" else "يوم الخميس"
            val primaryClip = if (lastPlayedClipId == CLIP_MON_THU_HADITH_ID) CLIP_MON_THU_REMINDER_ID else CLIP_MON_THU_HADITH_ID
            val badge = if (isDhulHijjahFirst8) "ذي الحجة • $dayLabel" else "صيام"
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = kind,
                badgeLabelAr = badge,
                hadithTitleAr = "تذكير بصيام $dayLabel (${d} ${hijri.monthNameAr})",
                hadithTextAr = "قَالَ ﷺ: «تُعْرَضُ الْأَعْمَالُ يَوْمَ الِاثْنَيْنِ وَالْخَمِيسِ، فَأُحِبُّ أَنْ يُعْرَضَ عَمَلِي وَأَنَا صَائِمٌ»",
                audioClipId = primaryClip
            )
        }

        if (isDhulHijjahFirst8) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.DHUL_HIJJAH_NINE,
                badgeLabelAr = SunnahFastingKind.DHUL_HIJJAH_NINE.shortBadgeAr,
                hadithTitleAr = "صيام العشر من ذي الحجة ($d ذو الحجة)",
                hadithTextAr = "قَالَ ﷺ: «مَا مِنْ أَيَّامٍ الْعَمَلُ الصَّالِحُ فِيهِنَّ أَحَبُّ إِلَى اللهِ مِنْ هَذِهِ الْأَيَّامِ»",
                audioClipId = CLIP_MON_THU_HADITH_ID
            )
        }

        // Ramadan itself is obligatory fasting
        if (m == 9) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = null,
                badgeLabelAr = "رمضان • فريضة",
                hadithTitleAr = "شهر رمضان المبارك ($d رمضان)",
                hadithTextAr = "قَالَ ﷺ: «مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ»",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }

        if (includeSeasonal && m == 10 && d in 2..7) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.SHAWWAL_SIX,
                badgeLabelAr = SunnahFastingKind.SHAWWAL_SIX.shortBadgeAr,
                hadithTitleAr = "صيام ستٍّ من شوال ($d شوال)",
                hadithTextAr = "قَالَ ﷺ: «مَنْ صَامَ رَمَضَانَ ثُمَّ أَتْبَعَهُ سِتًّا مِنْ شَوَّالٍ كَانَ كَصِيَامِ الدَّهْرِ»",
                audioClipId = CLIP_WHITE_DAYS_ID
            )
        }

        if (includeMonthSuggestions && m == 1) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.MUHARRAM_OPTIONAL,
                badgeLabelAr = SunnahFastingKind.MUHARRAM_OPTIONAL.shortBadgeAr,
                hadithTitleAr = "فضل الصيام في شهر المحرم",
                hadithTextAr = "قَالَ ﷺ: «أَفْضَلُ الصِّيَامِ بَعْدَ رَمَضَانَ شَهْرُ اللهِ الْمُحَرَّمُ»",
                audioClipId = CLIP_MON_THU_REMINDER_ID
            )
        }

        if (includeMonthSuggestions && m == 8 && d <= 28) {
            return FastingDayEvaluation(
                isFastingDay = true,
                isForbiddenDay = false,
                kind = SunnahFastingKind.SHABAN_OPTIONAL,
                badgeLabelAr = SunnahFastingKind.SHABAN_OPTIONAL.shortBadgeAr,
                hadithTitleAr = "الإكثار من الصيام في شعبان",
                hadithTextAr = "قَالَ ﷺ عن شعبان: «ذَلِكَ شَهْرٌ يَغْفُلُ النَّاسُ عَنْهُ بَيْنَ رَجَبٍ وَرَمَضَانَ، وَهُوَ شَهْرٌ تُرْفَعُ فِيهِ الْأَعْمَالُ إِلَى رَبِّ الْعَالَمِينَ»",
                audioClipId = CLIP_MON_THU_HADITH_ID
            )
        }

        return FastingDayEvaluation(
            isFastingDay = false,
            isForbiddenDay = false
        )
    }

    /**
     * يولّد قائمة أيام الشهر الهجري الكامل (29 أو 30 يوماً) لاستخدامها في بكرة التمرير الكاملة (Snap Fling Wheel).
     */
    fun getHijriMonthWheelDays(
        todayEpochMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int = 0,
        includeMonThu: Boolean = true,
        includeWhiteDays: Boolean = true,
        includeSeasonal: Boolean = true
    ): List<HijriWheelDayItem> {
        val todayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = todayEpochMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayHijri = resolveHijriDate(todayCal.timeInMillis, timeZone, hijriAdjustmentDays)
        val result = mutableListOf<HijriWheelDayItem>()
        for (offset in -30..30) {
            val probe = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val h = resolveHijriDate(probe.timeInMillis, timeZone, hijriAdjustmentDays)
            if (h.year == todayHijri.year && h.month1Based == todayHijri.month1Based) {
                val gDay = probe.get(Calendar.DAY_OF_MONTH)
                val gMonth = GREGORIAN_MONTHS_AR[probe.get(Calendar.MONTH)]
                val eval = evaluateHijriDay(
                    hijri = h,
                    includeMonThu = includeMonThu,
                    includeWhiteDays = includeWhiteDays,
                    includeSeasonal = includeSeasonal,
                    includeMonthSuggestions = true
                )
                result.add(
                    HijriWheelDayItem(
                        epochMillis = probe.timeInMillis,
                        hijri = h,
                        gregorianShortAr = "$gDay $gMonth ${probe.get(Calendar.YEAR)}م",
                        evaluation = eval,
                        isToday = offset == 0,
                        dayOffsetFromToday = offset
                    )
                )
            }
        }
        return result.sortedBy { it.hijri.dayOfMonth }
    }

    /**
     * يحوّل الأرقام اللاتينية إلى أرقام عربية هندية أو العكس لضبط عرض الساعة والتاريخ في الأدوات.
     */
    fun formatDigits(text: String, useArabicIndic: Boolean): String {
        if (!useArabicIndic) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '0'..'9') {
                sb.append(('٠'.code + (ch - '0')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * يفحص ما إذا كان الوقت الحالي [nowMillis] يقع في نافذة تذكير الليلة السابقة لصيام الغد
     * (من بعد صلاة المغرب بـ 30 دقيقة وحتى قبل الفجر بـ 20 دقيقة، مع مراعاة عدم الإزعاج).
     */
    fun isEveningNightBeforeFastingWindow(
        nowMillis: Long,
        todaySchedule: DailyPrayerSchedule,
        timeZone: TimeZone
    ): Boolean {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val afterMaghrib = nowMillis >= (todaySchedule.maghribMillis + 30 * 60_000L)
        return afterMaghrib || hour in 18..23
    }

    /**
     * يستخرج قائمة بأقرب أيام الصيام القادمة (الإثنين والخميس والأيام البيض 13 و14 و15 هـ)
     * خلال الـ 35 يوماً القادمة مع عدد الأيام المتبقية لكل يوم.
     */
    fun getUpcomingFastingDays(
        nowMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int = 0,
        limit: Int = 8
    ): List<UpcomingFastingDayItem> {
        val results = mutableListOf<UpcomingFastingDayItem>()
        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        for (offsetDays in 0..40) {
            if (results.size >= limit) break
            val dayCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offsetDays)
            }
            val hijri = resolveHijriDate(dayCal.timeInMillis, timeZone, hijriAdjustmentDays)
            val isForbidden = (hijri.month1Based == 10 && hijri.dayOfMonth == 1) ||
                (hijri.month1Based == 12 && hijri.dayOfMonth in 10..13)
            if (isForbidden) continue

            val isWhite = hijri.dayOfMonth in 13..15
            val isMon = hijri.dayOfWeekCalendar == Calendar.MONDAY
            val isThu = hijri.dayOfWeekCalendar == Calendar.THURSDAY
            if (!isWhite && !isMon && !isThu) continue

            val kind = when {
                isWhite && (isMon || isThu) -> SunnahFastingKind.BOTH_WHITE_AND_WEEKDAY
                isWhite -> SunnahFastingKind.WHITE_DAYS
                isMon -> SunnahFastingKind.MONDAY
                else -> SunnahFastingKind.THURSDAY
            }
            val gDay = dayCal.get(Calendar.DAY_OF_MONTH)
            val gMonth = GREGORIAN_MONTHS_AR[dayCal.get(Calendar.MONTH)]
            val clipId = if (isWhite) {
                CLIP_WHITE_DAYS_ID
            } else if (results.size % 2 == 0) {
                CLIP_MON_THU_HADITH_ID
            } else {
                CLIP_MON_THU_REMINDER_ID
            }

            results.add(
                UpcomingFastingDayItem(
                    epochMillis = dayCal.timeInMillis,
                    hijriDate = hijri,
                    gregorianShortAr = "$gDay $gMonth",
                    kind = kind,
                    daysFromToday = offsetDays,
                    audioClipId = clipId
                )
            )
        }
        return results
    }

    /**
     * يبني المؤقت الهجري السنوي (Annual Hijri Timer & Milestones) لمواسم الطاعات والصيام
     * على مدار السنة الهجرية (الأيام البيض القادمة، محرم وعاشوراء، رجب، شعبان، رمضان، شوال، عشر ذي الحجة ويوم عرفة).
     */
    fun buildAnnualHijriMilestones(
        nowMillis: Long,
        timeZone: TimeZone,
        hijriAdjustmentDays: Int = 0
    ): List<HijriAnnualMilestone> {
        val todayHijri = resolveHijriDate(nowMillis, timeZone, hijriAdjustmentDays)

        data class Spec(
            val id: String,
            val titleAr: String,
            val subtitleAr: String,
            val month: Int,
            val day: Int
        )

        // Include the upcoming White Days (13th of current or next Hijri month) + major annual Hijri milestones
        val nextWhiteMonth = if (todayHijri.dayOfMonth <= 15) todayHijri.month1Based else (todayHijri.month1Based % 12) + 1
        val nextWhiteDay = if (todayHijri.dayOfMonth in 13..15) todayHijri.dayOfMonth else 13
        val nextWhiteMonthName = HIJRI_MONTHS_AR[(nextWhiteMonth - 1).coerceIn(0, 11)]

        val specs = listOf(
            Spec(
                id = "white_days_monthly",
                titleAr = "صيام الأيام البيض (13 و14 و15 $nextWhiteMonthName)",
                subtitleAr = "وصية النبي ﷺ بصيام ثلاثة أيام من كل شهر كصيام الدهر",
                month = nextWhiteMonth,
                day = nextWhiteDay
            ),
            Spec(
                id = "muharram_new_year",
                titleAr = "رأس السنة الهجرية وشهر الله المحرم",
                subtitleAr = "أفضل الصيام بعد رمضان شهر الله المحرم",
                month = 1,
                day = 1
            ),
            Spec(
                id = "ashura_fasting",
                titleAr = "صيام تاسوعاء وعاشوراء (9 و10 محرم)",
                subtitleAr = "صيام يوم عاشوراء أحتسب على الله أن يكفر السنة التي قبله",
                month = 1,
                day = 10
            ),
            Spec(
                id = "rajab_month",
                titleAr = "دخول شهر رجب الحرام",
                subtitleAr = "من الأشهر الحرم المهيئة لشعبان ورمضان",
                month = 7,
                day = 1
            ),
            Spec(
                id = "shaban_month",
                titleAr = "دخول شهر شعبان المعظم",
                subtitleAr = "شهر ترفع فيه الأعمال إلى رب العالمين وكان ﷺ يكثر الصيام فيه",
                month = 8,
                day = 1
            ),
            Spec(
                id = "ramadan_blessed",
                titleAr = "حلول شهر رمضان المبارك",
                subtitleAr = "شهر الصيام والقيام وتلاوة القرآن والعتق من النيران",
                month = 9,
                day = 1
            ),
            Spec(
                id = "laylat_al_qadr_ten",
                titleAr = "العشر الأواخر من رمضان",
                subtitleAr = "تحرّي ليلة القدر التي هي خير من ألف شهر",
                month = 9,
                day = 21
            ),
            Spec(
                id = "shawwal_six_days",
                titleAr = "عيد الفطر وصيام ستٍّ من شوال",
                subtitleAr = "من صام رمضان ثم أتبعه ستاً من شوال كان كصيام الدهر",
                month = 10,
                day = 2
            ),
            Spec(
                id = "dhul_hijjah_ten",
                titleAr = "عشر ذي الحجة المباركة",
                subtitleAr = "ما من أيام العمل الصالح فيها أحب إلى الله من هذه الأيام",
                month = 12,
                day = 1
            ),
            Spec(
                id = "arafah_fasting",
                titleAr = "صيام يوم عرفة (9 ذو الحجة)",
                subtitleAr = "يكفّر السنة الماضية والباقية لغير الحاج",
                month = 12,
                day = 9
            )
        )

        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val milestones = specs.map { spec ->
            var foundDays = -1
            var matchedYear = todayHijri.year
            for (d in 0..380) {
                val probeCal = (baseCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, d)
                }
                val h = resolveHijriDate(probeCal.timeInMillis, timeZone, hijriAdjustmentDays)
                if (h.month1Based == spec.month && h.dayOfMonth == spec.day) {
                    foundDays = d
                    matchedYear = h.year
                    break
                }
            }
            val approxDays = if (foundDays >= 0) {
                foundDays
            } else {
                val curDayOfYear = (todayHijri.month1Based - 1) * 30 + todayHijri.dayOfMonth
                val targetDayOfYear = (spec.month - 1) * 30 + spec.day
                val diff = targetDayOfYear - curDayOfYear
                if (diff >= 0) diff else diff + 354
            }
            val monthAr = HIJRI_MONTHS_AR[(spec.month - 1).coerceIn(0, 11)]
            val badge = when (approxDays) {
                0 -> "اليوم"
                1 -> "غداً"
                2 -> "بعد يومين"
                in 3..10 -> "بعد $approxDays أيام"
                else -> "متبقي $approxDays يوم"
            }
            HijriAnnualMilestone(
                id = spec.id,
                titleAr = spec.titleAr,
                subtitleAr = spec.subtitleAr,
                targetHijriMonth = spec.month,
                targetHijriDay = spec.day,
                targetHijriDateLabelAr = "${spec.day} $monthAr ${matchedYear}هـ",
                daysRemaining = approxDays,
                isActiveToday = approxDays == 0,
                badgeLabelAr = badge
            )
        }

        return milestones.sortedBy { it.daysRemaining }
    }

    private fun toJulianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun gregorianToHijri(year: Int, month: Int, day: Int): Triple<Int, Int, Int> {
        val jd = floor(toJulianDay(year, month, day) + 0.5).toLong()
        var l = jd - 1948440L + 10632L
        val n = floor((l - 1) / 10631.0).toLong()
        l = l - 10631L * n + 354L
        val j = (floor((10985 - l) / 5316.0).toLong()) * (floor((50 * l) / 17719.0).toLong()) +
            (floor(l / 5670.0).toLong()) * (floor((43 * l) / 15238.0).toLong())
        l = l - (floor((30 - j) / 15.0).toLong()) * (floor((17719 * j) / 50.0).toLong()) -
            (floor(j / 16.0).toLong()) * (floor((15238 * j) / 43.0).toLong()) + 29L
        val hMonth = floor((24 * l) / 709.0).toInt()
        val hDay = (l - floor((709 * hMonth) / 24.0).toLong()).toInt()
        val hYear = (30 * n + j - 30).toInt()
        return Triple(hYear, hMonth.coerceIn(1, 12), hDay.coerceIn(1, 30))
    }
}
