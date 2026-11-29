package com.example.domain

import com.batoulapps.adhan2.CalculationMethod as AdhanCalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.HighLatitudeRule as AdhanHighLatitudeRule
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerAdjustments
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.SunnahTimes
import com.batoulapps.adhan2.data.DateComponents
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor

/**
 * Offline astronomical prayer time calculation engine powered by Batoul Apps' `adhan-kotlin`
 * (`com.batoulapps.adhan2`) implementing Jean Meeus' Astronomical Algorithms, official regional
 * calculation method adjustments, high-latitude twilight rules, Sunnah night intervals, and
 * Umm Al-Qura Ramadan Isha (+30m) support.
 */
class PrayerTimeEngine {

    fun calculateDailySchedule(
        year: Int,
        month1Based: Int,
        day: Int,
        latitude: Double,
        longitude: Double,
        timeZone: TimeZone,
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        highLatitudeRule: HighLatitudeRule = HighLatitudeRule.AUTO_ANGLE_BASED,
        ramadanIshaPlus30: Boolean = true
    ): DailyPrayerSchedule {
        val baseCal = calendarAtDate(year, month1Based, day, timeZone)
        val dateComponents = DateComponents(year = year, month = month1Based, day = day)
        val params = buildAdhanParameters(
            method = method,
            madhhab = madhhab,
            adjustments = adjustments,
            highLatitudeRule = highLatitudeRule,
            isRamadan = ramadanIshaPlus30 && isRamadanDate(year, month1Based, day)
        )

        val adhanTimes = computeAdhanPrayerTimesSafely(
            latitude = latitude,
            longitude = longitude,
            dateComponents = dateComponents,
            params = params
        )
        val sunnahTimes = runCatching { SunnahTimes(adhanTimes) }.getOrNull()

        val fajrMillis = adhanTimes.fajr.toEpochMilliseconds()
        val sunriseMillis = adhanTimes.sunrise.toEpochMilliseconds()
        val dhuhrMillis = adhanTimes.dhuhr.toEpochMilliseconds()
        val asrMillis = adhanTimes.asr.toEpochMilliseconds()
        val maghribMillis = adhanTimes.maghrib.toEpochMilliseconds()
        val ishaMillis = adhanTimes.isha.toEpochMilliseconds()

        // Duha window: begins 15 minutes after sunrise until 10 minutes before Dhuhr
        val duhaStartMillis = sunriseMillis + 15L * 60_000L
        val duhaEndMillis = (dhuhrMillis - 10L * 60_000L).coerceAtLeast(duhaStartMillis + 60_000L)

        val lastThirdMillis = sunnahTimes?.lastThirdOfTheNight?.toEpochMilliseconds()
            ?: run {
                val fallbackNextFajr = fajrMillis + 86_400_000L
                val nightMillis = (fallbackNextFajr - maghribMillis).coerceAtLeast(3_600_000L)
                fallbackNextFajr - (nightMillis / 3L)
            }

        return DailyPrayerSchedule(
            dateKey = formatDateKey(baseCal),
            fajrMillis = fajrMillis,
            sunriseMillis = sunriseMillis,
            duhaStartMillis = duhaStartMillis,
            duhaEndMillis = duhaEndMillis,
            dhuhrMillis = dhuhrMillis,
            asrMillis = asrMillis,
            maghribMillis = maghribMillis,
            ishaMillis = ishaMillis,
            lastThirdOfNightMillis = lastThirdMillis
        )
    }

    fun calculateForMillis(
        epochMillis: Long,
        latitude: Double,
        longitude: Double,
        timeZone: TimeZone,
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
        highLatitudeRule: HighLatitudeRule = HighLatitudeRule.AUTO_ANGLE_BASED,
        ramadanIshaPlus30: Boolean = true
    ): DailyPrayerSchedule {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return calculateDailySchedule(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            latitude = latitude,
            longitude = longitude,
            timeZone = timeZone,
            method = method,
            madhhab = madhhab,
            adjustments = adjustments,
            highLatitudeRule = highLatitudeRule,
            ramadanIshaPlus30 = ramadanIshaPlus30
        )
    }

    private fun buildAdhanParameters(
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        adjustments: PrayerMinuteAdjustments,
        highLatitudeRule: HighLatitudeRule,
        isRamadan: Boolean
    ): CalculationParameters {
        val adhanMethod = when (method) {
            CalculationMethod.UMM_AL_QURA -> AdhanCalculationMethod.UMM_AL_QURA
            CalculationMethod.MWL -> AdhanCalculationMethod.MUSLIM_WORLD_LEAGUE
            CalculationMethod.EGYPTIAN -> AdhanCalculationMethod.EGYPTIAN
            CalculationMethod.KARACHI -> AdhanCalculationMethod.KARACHI
            CalculationMethod.ISNA -> AdhanCalculationMethod.NORTH_AMERICA
            CalculationMethod.DUBAI -> AdhanCalculationMethod.DUBAI
            CalculationMethod.KUWAIT -> AdhanCalculationMethod.KUWAIT
            CalculationMethod.QATAR -> AdhanCalculationMethod.QATAR
            CalculationMethod.TURKEY -> AdhanCalculationMethod.TURKEY
            CalculationMethod.MOONSIGHTING_COMMITTEE -> AdhanCalculationMethod.MOON_SIGHTING_COMMITTEE
            CalculationMethod.SINGAPORE -> AdhanCalculationMethod.SINGAPORE
        }

        val adhanMadhab = when (madhhab) {
            AsrMadhhab.STANDARD -> Madhab.SHAFI
            AsrMadhhab.HANAFI -> Madhab.HANAFI
        }

        val adhanHighLat = when (highLatitudeRule) {
            HighLatitudeRule.AUTO_ANGLE_BASED -> AdhanHighLatitudeRule.TWILIGHT_ANGLE
            HighLatitudeRule.ONE_SEVENTH -> AdhanHighLatitudeRule.SEVENTH_OF_THE_NIGHT
            HighLatitudeRule.MIDDLE_OF_NIGHT -> AdhanHighLatitudeRule.MIDDLE_OF_THE_NIGHT
            HighLatitudeRule.NONE -> null
        }

        val baseParams = adhanMethod.parameters
        val resolvedIshaInterval = if (method == CalculationMethod.UMM_AL_QURA && isRamadan) {
            120
        } else {
            baseParams.ishaInterval
        }

        return baseParams.copy(
            ishaInterval = resolvedIshaInterval,
            madhab = adhanMadhab,
            highLatitudeRule = adhanHighLat,
            prayerAdjustments = PrayerAdjustments(
                fajr = adjustments.fajr,
                sunrise = adjustments.sunrise,
                dhuhr = adjustments.dhuhr,
                asr = adjustments.asr,
                maghrib = adjustments.maghrib,
                isha = adjustments.isha
            )
        )
    }

    /**
     * Resolves prayer times via `adhan2` and falls back smoothly to the nearest non-polar
     * latitude (64.5°) if extreme polar circle coordinates (>65°) have no astronomical sunrise/sunset.
     */
    private fun computeAdhanPrayerTimesSafely(
        latitude: Double,
        longitude: Double,
        dateComponents: DateComponents,
        params: CalculationParameters
    ): PrayerTimes {
        val safeCoords = Coordinates(latitude.coerceIn(-89.9, 89.9), longitude.coerceIn(-180.0, 180.0))
        return runCatching {
            PrayerTimes(safeCoords, dateComponents, params)
        }.getOrElse {
            val clampedLat = latitude.coerceIn(-64.5, 64.5)
            val fallbackCoords = Coordinates(clampedLat, longitude.coerceIn(-180.0, 180.0))
            val fallbackParams = params.copy(
                highLatitudeRule = params.highLatitudeRule ?: AdhanHighLatitudeRule.SEVENTH_OF_THE_NIGHT
            )
            PrayerTimes(fallbackCoords, dateComponents, fallbackParams)
        }
    }

    fun resolveNextPrayer(
        nowMillis: Long,
        today: DailyPrayerSchedule,
        tomorrow: DailyPrayerSchedule
    ): NextPrayerInfo {
        val ordered = listOf(
            Triple(FardKey.FAJR, "صلاة الفجر", today.fajrMillis),
            Triple(FardKey.DHUHR, "صلاة الظهر", today.dhuhrMillis),
            Triple(FardKey.ASR, "صلاة العصر", today.asrMillis),
            Triple(FardKey.MAGHRIB, "صلاة المغرب", today.maghribMillis),
            Triple(FardKey.ISHA, "صلاة العشاء", today.ishaMillis)
        )
        val nextToday = ordered.firstOrNull { it.third > nowMillis }
        return if (nextToday != null) {
            NextPrayerInfo(
                key = nextToday.first,
                prayerId = nextToday.first.prayerId,
                displayName = nextToday.second,
                triggerTimeMillis = nextToday.third,
                isTomorrow = false
            )
        } else {
            NextPrayerInfo(
                key = FardKey.FAJR,
                prayerId = FardKey.FAJR.prayerId,
                displayName = "صلاة الفجر",
                triggerTimeMillis = tomorrow.fajrMillis,
                isTomorrow = true
            )
        }
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long): String {
        val diffSeconds = ((targetMillis - nowMillis) / 1000L).coerceAtLeast(0L)
        val hours = diffSeconds / 3600L
        val minutes = (diffSeconds % 3600L) / 60L
        val seconds = diffSeconds % 60L
        return "%02d:%02d:%02d".format(Locale.US, hours, minutes, seconds)
    }

    fun formatTime(epochMillis: Long, timeZone: TimeZone, use24Hour: Boolean): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return if (use24Hour) {
            "%02d:%02d".format(Locale.US, hour24, minute)
        } else {
            val suffix = if (hour24 < 12) "ص" else "م"
            val hour12 = when (val h = hour24 % 12) {
                0 -> 12
                else -> h
            }
            "%02d:%02d %s".format(Locale.US, hour12, minute, suffix)
        }
    }

    fun formatGregorianArabicDate(epochMillis: Long, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = GREGORIAN_MONTHS_AR[cal.get(Calendar.MONTH)]
        val year = cal.get(Calendar.YEAR)
        return "$day $month ${year}م"
    }

    fun formatHijriArabicDate(epochMillis: Long, timeZone: TimeZone, dayAdjustment: Int = 0): String {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            add(Calendar.DAY_OF_MONTH, dayAdjustment)
        }
        val dayOfWeek = WEEKDAYS_AR[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val (hYear, hMonth, hDay) = gregorianToHijri(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val monthName = HIJRI_MONTHS_AR[(hMonth - 1).coerceIn(0, 11)]
        return "$dayOfWeek $hDay $monthName ${hYear}هـ"
    }

    fun isRamadanDate(year: Int, month1Based: Int, day: Int): Boolean {
        val (_, hMonth, _) = gregorianToHijri(year, month1Based, day)
        return hMonth == 9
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

    /**
     * Kuwaiti / Tabular Islamic Calendar conversion (works across all API levels >= 24 offline).
     */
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

    companion object {
        private val WEEKDAYS_AR = arrayOf(
            "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
        )
        private val GREGORIAN_MONTHS_AR = arrayOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )
        private val HIJRI_MONTHS_AR = arrayOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
        )
    }
}
