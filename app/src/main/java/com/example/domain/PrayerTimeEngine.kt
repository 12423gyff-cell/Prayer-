package com.example.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure Kotlin offline astronomical prayer time calculation engine
 * based on NOAA / Jean Meeus solar position equations with 2-pass iterative solar refinement,
 * high-latitude twilight rules (Angle-Based, One-Seventh, Middle-of-Night),
 * and Umm Al-Qura Ramadan Isha (+30m) support.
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
        val utcOffsetHours = timeZone.getOffset(baseCal.timeInMillis) / 3_600_000.0
        val julianDay = toJulianDay(year, month1Based, day) - longitude / (15.0 * 24.0)

        // Two-pass iterative solar refinement for sub-minute accuracy
        val times = computeRefinedDayHours(
            julianDay = julianDay,
            latitude = latitude,
            longitude = longitude,
            utcOffsetHours = utcOffsetHours,
            method = method,
            madhhab = madhhab,
            highLatitudeRule = highLatitudeRule,
            isRamadan = ramadanIshaPlus30 && isRamadanDate(year, month1Based, day)
        )

        val fajrMillis = hoursToMillis(baseCal, times.fajr, adjustments.fajr)
        val sunriseMillis = hoursToMillis(baseCal, times.sunrise, adjustments.sunrise)
        val dhuhrMillis = hoursToMillis(baseCal, times.dhuhr, adjustments.dhuhr)
        val asrMillis = hoursToMillis(baseCal, times.asr, adjustments.asr)
        val maghribMillis = hoursToMillis(baseCal, times.maghrib, adjustments.maghrib)
        val ishaMillis = hoursToMillis(baseCal, times.isha, adjustments.isha)

        // Duha window: starts 15 minutes after sunrise until 10 minutes before Dhuhr
        val duhaStartMillis = sunriseMillis + 15L * 60_000L
        val duhaEndMillis = dhuhrMillis - 10L * 60_000L

        // Calculate tomorrow's Fajr with the exact same refined solver for Islamic night duration (Maghrib -> next Fajr)
        val nextDayCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val nextYear = nextDayCal.get(Calendar.YEAR)
        val nextMonth = nextDayCal.get(Calendar.MONTH) + 1
        val nextDay = nextDayCal.get(Calendar.DAY_OF_MONTH)
        val nextJd = toJulianDay(nextYear, nextMonth, nextDay) - longitude / (15.0 * 24.0)
        val nextOffsetHours = timeZone.getOffset(nextDayCal.timeInMillis) / 3_600_000.0
        val nextTimes = computeRefinedDayHours(
            julianDay = nextJd,
            latitude = latitude,
            longitude = longitude,
            utcOffsetHours = nextOffsetHours,
            method = method,
            madhhab = madhhab,
            highLatitudeRule = highLatitudeRule,
            isRamadan = ramadanIshaPlus30 && isRamadanDate(nextYear, nextMonth, nextDay)
        )
        val nextFajrMillis = hoursToMillis(nextDayCal, nextTimes.fajr, adjustments.fajr)

        val nightDurationMillis = (nextFajrMillis - maghribMillis).coerceAtLeast(3_600_000L)
        val lastThirdMillis = nextFajrMillis - (nightDurationMillis / 3L)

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

    private data class RefinedHours(
        val fajr: Double,
        val sunrise: Double,
        val dhuhr: Double,
        val asr: Double,
        val maghrib: Double,
        val isha: Double
    )

    private fun computeRefinedDayHours(
        julianDay: Double,
        latitude: Double,
        longitude: Double,
        utcOffsetHours: Double,
        method: CalculationMethod,
        madhhab: AsrMadhhab,
        highLatitudeRule: HighLatitudeRule,
        isRamadan: Boolean
    ): RefinedHours {
        val sunHorizonAngle = 0.833

        // Initial seed day-fractions (in hours) for Pass 1
        var fajr = 5.0
        var sunrise = 6.0
        var dhuhr = 12.0
        var asr = 15.0
        var maghrib = 18.0
        var isha = 19.5

        var fajrInvalid = false
        var ishaInvalid = false

        // 2 iterative passes: each prayer evaluates solar declination & equation of time at its own time-of-day
        repeat(2) {
            val dhuhrMid = computeMidDay(julianDay + dhuhr / 24.0, longitude, utcOffsetHours)
            dhuhr = dhuhrMid

            val sunriseRes = computeSunAngleHour(julianDay + sunrise / 24.0, latitude, sunHorizonAngle, dhuhrMid, isBeforeNoon = true)
            sunrise = sunriseRes.first

            val maghribRes = computeSunAngleHour(julianDay + maghrib / 24.0, latitude, sunHorizonAngle, dhuhrMid, isBeforeNoon = false)
            maghrib = maghribRes.first

            val fajrRes = computeSunAngleHour(julianDay + fajr / 24.0, latitude, method.fajrAngle, dhuhrMid, isBeforeNoon = true)
            fajr = fajrRes.first
            fajrInvalid = fajrRes.second

            asr = computeAsrTime(julianDay + asr / 24.0, latitude, madhhab.shadowFactor, dhuhrMid)

            val fixedIshaMin = method.ishaMinutesAfterMaghrib
            if (fixedIshaMin != null) {
                val extraRamadan = if (method == CalculationMethod.UMM_AL_QURA && isRamadan) 30 else 0
                isha = maghrib + ((fixedIshaMin + extraRamadan) / 60.0)
                ishaInvalid = false
            } else {
                val ishaAngle = method.ishaAngle ?: 17.0
                val ishaRes = computeSunAngleHour(julianDay + isha / 24.0, latitude, ishaAngle, dhuhrMid, isBeforeNoon = false)
                isha = ishaRes.first
                ishaInvalid = ishaRes.second
            }
        }

        // Apply standard High-Latitude adjustments if twilight fails or exceeds rule bounds
        if (highLatitudeRule != HighLatitudeRule.NONE) {
            val nightDuration = fixHour(sunrise - maghrib)
            val fajrPortion = nightPortion(method.fajrAngle, highLatitudeRule) * nightDuration
            val fajrDiff = fixHour(sunrise - fajr)
            if (fajrInvalid || fajrDiff > fajrPortion || fajr >= sunrise) {
                fajr = sunrise - fajrPortion
            }

            if (method.ishaMinutesAfterMaghrib == null) {
                val ishaAngle = method.ishaAngle ?: 17.0
                val ishaPortion = nightPortion(ishaAngle, highLatitudeRule) * nightDuration
                val ishaDiff = fixHour(isha - maghrib)
                if (ishaInvalid || ishaDiff > ishaPortion || isha <= maghrib) {
                    isha = maghrib + ishaPortion
                }
            }
        }

        return RefinedHours(
            fajr = fajr,
            sunrise = sunrise,
            dhuhr = dhuhr,
            asr = asr,
            maghrib = maghrib,
            isha = isha
        )
    }

    private fun nightPortion(angle: Double, rule: HighLatitudeRule): Double = when (rule) {
        HighLatitudeRule.AUTO_ANGLE_BASED -> angle / 60.0
        HighLatitudeRule.ONE_SEVENTH -> 1.0 / 7.0
        HighLatitudeRule.MIDDLE_OF_NIGHT -> 0.5
        HighLatitudeRule.NONE -> 0.5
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

    private fun computeMidDay(julianDayAtNoon: Double, longitude: Double, utcOffsetHours: Double): Double {
        val (_, eqTime) = solarPosition(julianDayAtNoon)
        return fixHour(12.0 + utcOffsetHours - (longitude / 15.0) - eqTime)
    }

    /**
     * Returns Pair(computedHour, isTwilightUndefinedAtLatitude).
     */
    private fun computeSunAngleHour(
        julianDayAtTime: Double,
        latitude: Double,
        angleDegrees: Double,
        dhuhrHours: Double,
        isBeforeNoon: Boolean
    ): Pair<Double, Boolean> {
        val (declination, _) = solarPosition(julianDayAtTime)
        val latRad = Math.toRadians(latitude)
        val declRad = Math.toRadians(declination)
        val angleRad = Math.toRadians(angleDegrees)

        val cosHourAngle = (-sin(angleRad) - sin(latRad) * sin(declRad)) /
            (cos(latRad) * cos(declRad))

        val undefined = cosHourAngle < -1.0 || cosHourAngle > 1.0 || cosHourAngle.isNaN()
        val clamped = cosHourAngle.coerceIn(-0.9999, 0.9999)
        val hourAngleHours = Math.toDegrees(acos(clamped)) / 15.0
        val result = if (isBeforeNoon) dhuhrHours - hourAngleHours else dhuhrHours + hourAngleHours
        return result to undefined
    }

    private fun computeAsrTime(
        julianDayAtAsr: Double,
        latitude: Double,
        shadowFactor: Int,
        dhuhrHours: Double
    ): Double {
        val (declination, _) = solarPosition(julianDayAtAsr)
        val latRad = Math.toRadians(latitude)
        val declRad = Math.toRadians(declination)
        val angleRad = -atan(1.0 / (shadowFactor + tan(abs(latRad - declRad))))
        val cosHourAngle = (-sin(angleRad) - sin(latRad) * sin(declRad)) /
            (cos(latRad) * cos(declRad))
        val clamped = cosHourAngle.coerceIn(-0.9999, 0.9999)
        val hourAngleHours = Math.toDegrees(acos(clamped)) / 15.0
        return dhuhrHours + hourAngleHours
    }

    /**
     * Returns Pair(solarDeclinationDegrees, equationOfTimeHours) for the given Julian Date.
     */
    private fun solarPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2.0 * g)))
        val e = 23.439 - 0.00000036 * d

        val ra = Math.toDegrees(
            atan2(
                cos(Math.toRadians(e)) * sin(Math.toRadians(l)),
                cos(Math.toRadians(l))
            )
        ) / 15.0
        val eqTime = q / 15.0 - fixHour(ra)
        val decl = Math.toDegrees(asin(sin(Math.toRadians(e)) * sin(Math.toRadians(l))))
        return decl to eqTime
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

    private fun hoursToMillis(midnightCal: Calendar, hours: Double, adjustmentMinutes: Int): Long {
        val totalMinutes = (hours * 60.0).roundToLong() + adjustmentMinutes
        return midnightCal.timeInMillis + totalMinutes * 60_000L
    }

    private fun fixAngle(a: Double): Double {
        var res = a % 360.0
        if (res < 0) res += 360.0
        return res
    }

    private fun fixHour(h: Double): Double {
        var res = h % 24.0
        if (res < 0) res += 24.0
        return res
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
