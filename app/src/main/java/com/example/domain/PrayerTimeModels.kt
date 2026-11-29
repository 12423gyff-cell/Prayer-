package com.example.domain

import java.util.Calendar
import java.util.TimeZone

enum class CalculationMethod(
    val id: String,
    val labelAr: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int? = null
) {
    UMM_AL_QURA(
        id = "UMM_AL_QURA",
        labelAr = "أم القرى (مكة المكرمة)",
        fajrAngle = 18.5,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90
    ),
    MWL(
        id = "MWL",
        labelAr = "رابطة العالم الإسلامي",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    EGYPTIAN(
        id = "EGYPTIAN",
        labelAr = "الهيئة المصرية العامة للمساحة",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    ),
    KARACHI(
        id = "KARACHI",
        labelAr = "جامعة العلوم الإسلامية بكراتشي",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    ISNA(
        id = "ISNA",
        labelAr = "الجمعية الإسلامية لأمريكا الشمالية (ISNA)",
        fajrAngle = 15.0,
        ishaAngle = 15.0
    ),
    DUBAI(
        id = "DUBAI",
        labelAr = "دبي / الخليج",
        fajrAngle = 18.2,
        ishaAngle = 18.2
    ),
    KUWAIT(
        id = "KUWAIT",
        labelAr = "الكويت (وزارة الأوقاف)",
        fajrAngle = 18.0,
        ishaAngle = 17.5
    ),
    QATAR(
        id = "QATAR",
        labelAr = "قطر (تقويم قطر)",
        fajrAngle = 18.0,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90
    ),
    TURKEY(
        id = "TURKEY",
        labelAr = "رئاسة الشؤون الدينية (تركيا)",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    MOONSIGHTING_COMMITTEE(
        id = "MOONSIGHTING_COMMITTEE",
        labelAr = "لجنة تحري الهلال (أوروبا وخطوط العرض العليا)",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    SINGAPORE(
        id = "SINGAPORE",
        labelAr = "سنغافورة وجنوب شرق آسيا",
        fajrAngle = 20.0,
        ishaAngle = 18.0
    );

    companion object {
        fun fromId(id: String?): CalculationMethod =
            entries.firstOrNull { it.id == id } ?: UMM_AL_QURA
    }
}

enum class AsrMadhhab(val id: String, val labelAr: String, val shadowFactor: Int) {
    STANDARD("STANDARD", "الجمهور (الشافعي والمالكي والحنبلي)", 1),
    HANAFI("HANAFI", "الحنفي (ظل المثلين)", 2);

    companion object {
        fun fromId(id: String?): AsrMadhhab =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class HighLatitudeRule(val id: String, val labelAr: String) {
    AUTO_ANGLE_BASED("ANGLE_BASED", "تلقائي (قاعدة الزاوية — موصى به)"),
    ONE_SEVENTH("ONE_SEVENTH", "سُبع الليل"),
    MIDDLE_OF_NIGHT("MIDDLE_OF_NIGHT", "منتصف الليل"),
    NONE("NONE", "قياسي دون تعديل لخطوط العرض");

    companion object {
        fun fromId(id: String?): HighLatitudeRule =
            entries.firstOrNull { it.id == id } ?: AUTO_ANGLE_BASED
    }
}

enum class FardKey(val id: String, val prayerId: String, val arabicName: String) {
    FAJR("FAJR", "fard_fajr", "الفجر"),
    DHUHR("DHUHR", "fard_dhuhr", "الظهر"),
    ASR("ASR", "fard_asr", "العصر"),
    MAGHRIB("MAGHRIB", "fard_maghrib", "المغرب"),
    ISHA("ISHA", "fard_isha", "العشاء");

    companion object {
        fun fromId(id: String?): FardKey? = entries.firstOrNull { it.id == id }
        fun fromPrayerId(prayerId: String): FardKey? = entries.firstOrNull { it.prayerId == prayerId }
    }
}

data class CityLocation(
    val id: String,
    val nameAr: String,
    val countryAr: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val defaultMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA
)

data class PrayerMinuteAdjustments(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0
)

data class DailyPrayerSchedule(
    val dateKey: String,
    val fajrMillis: Long,
    val sunriseMillis: Long,
    val duhaStartMillis: Long,
    val duhaEndMillis: Long,
    val dhuhrMillis: Long,
    val asrMillis: Long,
    val maghribMillis: Long,
    val ishaMillis: Long,
    val lastThirdOfNightMillis: Long
) {
    fun millisForFard(key: FardKey): Long = when (key) {
        FardKey.FAJR -> fajrMillis
        FardKey.DHUHR -> dhuhrMillis
        FardKey.ASR -> asrMillis
        FardKey.MAGHRIB -> maghribMillis
        FardKey.ISHA -> ishaMillis
    }

    fun fiveFardEntries(): List<Pair<FardKey, Long>> = listOf(
        FardKey.FAJR to fajrMillis,
        FardKey.DHUHR to dhuhrMillis,
        FardKey.ASR to asrMillis,
        FardKey.MAGHRIB to maghribMillis,
        FardKey.ISHA to ishaMillis
    )
}

data class NextPrayerInfo(
    val key: FardKey,
    val prayerId: String,
    val displayName: String,
    val triggerTimeMillis: Long,
    val isTomorrow: Boolean
)

object BuiltInCities {
    val cities: List<CityLocation> = listOf(
        CityLocation("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityLocation("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6111, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityLocation("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityLocation("jeddah", "جدة", "السعودية", 21.4858, 39.1925, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityLocation("dammam", "الدمام", "السعودية", 26.4207, 50.0888, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA),
        CityLocation("cairo", "القاهرة", "مصر", 30.0444, 31.2357, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityLocation("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, "Africa/Cairo", CalculationMethod.EGYPTIAN),
        CityLocation("jerusalem", "القدس", "فلسطين", 31.7683, 35.2137, "Asia/Jerusalem", CalculationMethod.MWL),
        CityLocation("amman", "عمّان", "الأردن", 31.9539, 35.9106, "Asia/Amman", CalculationMethod.MWL),
        CityLocation("damascus", "دمشق", "سوريا", 33.5138, 36.2765, "Asia/Damascus", CalculationMethod.MWL),
        CityLocation("baghdad", "بغداد", "العراق", 33.3152, 44.3661, "Asia/Baghdad", CalculationMethod.MWL),
        CityLocation("kuwait", "الكويت", "الكويت", 29.3759, 47.9774, "Asia/Kuwait", CalculationMethod.KUWAIT),
        CityLocation("doha", "الدوحة", "قطر", 25.2854, 51.5310, "Asia/Qatar", CalculationMethod.QATAR),
        CityLocation("dubai", "دبي", "الإمارات", 25.2048, 55.2708, "Asia/Dubai", CalculationMethod.DUBAI),
        CityLocation("abudhabi", "أبو ظبي", "الإمارات", 24.4539, 54.3773, "Asia/Dubai", CalculationMethod.DUBAI),
        CityLocation("muscat", "مسقط", "عُمان", 23.5880, 58.3829, "Asia/Muscat", CalculationMethod.UMM_AL_QURA),
        CityLocation("manama", "المنامة", "البحرين", 26.2285, 50.5860, "Asia/Bahrain", CalculationMethod.UMM_AL_QURA),
        CityLocation("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, "Asia/Aden", CalculationMethod.UMM_AL_QURA),
        CityLocation("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, "Africa/Casablanca", CalculationMethod.MWL),
        CityLocation("tunis", "تونس", "تونس", 36.8065, 10.1815, "Africa/Tunis", CalculationMethod.MWL),
        CityLocation("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", CalculationMethod.MWL),
        CityLocation("khartoum", "الخرطوم", "السودان", 15.5007, 32.5599, "Africa/Khartoum", CalculationMethod.EGYPTIAN),
        CityLocation("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, "Europe/Istanbul", CalculationMethod.TURKEY),
        CityLocation("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, "Europe/London", CalculationMethod.MOONSIGHTING_COMMITTEE),
        CityLocation("paris", "باريس", "فرنسا", 48.8566, 2.3522, "Europe/Paris", CalculationMethod.MWL),
        CityLocation("newyork", "نيويورك", "الولايات المتحدة", 40.7128, -74.0060, "America/New_York", CalculationMethod.ISNA),
        CityLocation("kualalumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, "Asia/Kuala_Lumpur", CalculationMethod.SINGAPORE),
        CityLocation("jakarta", "جاكرتا", "إندونيسيا", -6.2088, 106.8456, "Asia/Jakarta", CalculationMethod.MWL)
    )

    val defaultCity: CityLocation = cities.first()

    fun findById(id: String?): CityLocation =
        cities.firstOrNull { it.id == id } ?: defaultCity

    fun findNearest(latitude: Double, longitude: Double): CityLocation {
        return cities.minByOrNull { city ->
            val dLat = city.latitude - latitude
            val dLon = city.longitude - longitude
            dLat * dLat + dLon * dLon
        } ?: defaultCity
    }
}

fun formatDateKey(calendar: Calendar): String {
    val y = calendar.get(Calendar.YEAR)
    val m = calendar.get(Calendar.MONTH) + 1
    val d = calendar.get(Calendar.DAY_OF_MONTH)
    return "%04d-%02d-%02d".format(java.util.Locale.US, y, m, d)
}

fun calendarAtDate(year: Int, month1Based: Int, day: Int, timeZone: TimeZone): Calendar {
    return Calendar.getInstance(timeZone).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}
