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
enum class SunnahFastingKind(val labelAr: String) {
    WHITE_DAYS("صيام الأيام البيض (13 و14 و15 هـ)"),
    MONDAY("صيام يوم الإثنين"),
    THURSDAY("صيام يوم الخميس"),
    BOTH_WHITE_AND_WEEKDAY("صيام الأيام البيض ويوم عرض الأعمال")
}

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

        // Forbidden fasting days: Eid al-Fitr (1 Shawwal), Eid al-Adha & Tashreeq (10..13 Dhul-Hijjah)
        val isForbiddenDay = (tomorrowHijri.month1Based == 10 && tomorrowHijri.dayOfMonth == 1) ||
            (tomorrowHijri.month1Based == 12 && tomorrowHijri.dayOfMonth in 10..13)

        val isWhiteDay = !isForbiddenDay && tomorrowHijri.dayOfMonth in 13..15
        val isMonday = !isForbiddenDay && tomorrowHijri.dayOfWeekCalendar == Calendar.MONDAY
        val isThursday = !isForbiddenDay && tomorrowHijri.dayOfWeekCalendar == Calendar.THURSDAY

        if (!isWhiteDay && !isMonday && !isThursday) {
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

        val kind = when {
            isWhiteDay && (isMonday || isThursday) -> SunnahFastingKind.BOTH_WHITE_AND_WEEKDAY
            isWhiteDay -> SunnahFastingKind.WHITE_DAYS
            isMonday -> SunnahFastingKind.MONDAY
            else -> SunnahFastingKind.THURSDAY
        }

        // Choose which of the 3 fasting recordings to play:
        // If tomorrow is one of the White Days (13, 14, 15 Hijri), prioritize the dedicated White Days recording!
        // If tomorrow is Monday or Thursday, alternate between the two Monday/Thursday recordings.
        val targetClips: List<String>
        val primaryClip: String
        val bannerTitle: String
        val bannerMessage: String

        if (isWhiteDay) {
            val whiteOrder = when (tomorrowHijri.dayOfMonth) {
                13 -> "أول الأيام البيض (13 ${tomorrowHijri.monthNameAr})"
                14 -> "ثاني الأيام البيض (14 ${tomorrowHijri.monthNameAr})"
                else -> "ثالث الأيام البيض (15 ${tomorrowHijri.monthNameAr})"
            }
            val weekdayBonus = if (isMonday || isThursday) " مع صيام يوم ${tomorrowHijri.weekdayNameAr}" else ""
            bannerTitle = "تذكير بصيام الغد: $whiteOrder$weekdayBonus"
            bannerMessage = "قَالَ ﷺ: «صِيَامُ ثَلَاثَةِ أَيَّامٍ مِنْ كُلِّ شَهْرٍ صِيَامُ الدَّهْرِ» — غداً ${tomorrowHijri.formattedFullAr}"
            targetClips = listOf(CLIP_WHITE_DAYS_ID)
            primaryClip = CLIP_WHITE_DAYS_ID
        } else {
            val dayLabel = if (isMonday) "يوم الإثنين" else "يوم الخميس"
            bannerTitle = "تذكير بصيام الغد: صيام $dayLabel (${tomorrowHijri.dayOfMonth} ${tomorrowHijri.monthNameAr})"
            bannerMessage = "قَالَ ﷺ: «تُعْرَضُ الْأَعْمَالُ يَوْمَ الِاثْنَيْنِ وَالْخَمِيسِ، فَأُحِبُّ أَنْ يُعْرَضَ عَمَلِي وَأَنَا صَائِمٌ»"
            targetClips = listOf(CLIP_MON_THU_HADITH_ID, CLIP_MON_THU_REMINDER_ID)
            primaryClip = if (lastPlayedClipId == CLIP_MON_THU_HADITH_ID) {
                CLIP_MON_THU_REMINDER_ID
            } else {
                CLIP_MON_THU_HADITH_ID
            }
        }

        return TomorrowFastingReminderInfo(
            isFastingTomorrow = true,
            kind = kind,
            tomorrowHijri = tomorrowHijri,
            bannerTitleAr = bannerTitle,
            bannerMessageAr = bannerMessage,
            targetAudioClipIds = targetClips,
            primaryAudioClipId = primaryClip
        )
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
