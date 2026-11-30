package com.example.domain

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * طرق الحساب الفلكية المعتمدة لدى الجهات والمراجع السنية الموثوقة (منهج أهل السنة والجماعة).
 * لا تتضمن أي طرق أو إعدادات تابعة لمراجع غير معتمدة، وتفصل فصلاً تاماً بين زوايا الفجر/العشاء وبين مذهب العصر.
 */
enum class CalculationMethod(
    val id: String,
    val labelAr: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int? = null,
    val referenceAuthorityAr: String = ""
) {
    UMM_AL_QURA(
        id = "UMM_AL_QURA",
        labelAr = "أم القرى (مكة المكرمة)",
        fajrAngle = 18.5,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90,
        referenceAuthorityAr = "تقويم أم القرى الرسمي — المملكة العربية السعودية والجزيرة العربية"
    ),
    MWL(
        id = "MWL",
        labelAr = "رابطة العالم الإسلامي",
        fajrAngle = 18.0,
        ishaAngle = 17.0,
        referenceAuthorityAr = "المجمع الفقهي الإسلامي برابطة العالم الإسلامي — مكة المكرمة"
    ),
    EGYPTIAN(
        id = "EGYPTIAN",
        labelAr = "الهيئة المصرية العامة للمساحة",
        fajrAngle = 19.5,
        ishaAngle = 17.5,
        referenceAuthorityAr = "الهيئة المصرية العامة للمساحة ودار الإفتاء المصرية"
    ),
    KARACHI(
        id = "KARACHI",
        labelAr = "جامعة العلوم الإسلامية بكراتشي",
        fajrAngle = 18.0,
        ishaAngle = 18.0,
        referenceAuthorityAr = "جامعة العلوم الإسلامية بكراتشي — شبه القارة الهندية"
    ),
    DUBAI(
        id = "DUBAI",
        labelAr = "دبي / الهيئة العامة للشؤون الإسلامية",
        fajrAngle = 18.2,
        ishaAngle = 18.2,
        referenceAuthorityAr = "الهيئة العامة للشؤون الإسلامية والأوقاف — الإمارات"
    ),
    KUWAIT(
        id = "KUWAIT",
        labelAr = "الكويت (وزارة الأوقاف والشؤون الإسلامية)",
        fajrAngle = 18.0,
        ishaAngle = 17.5,
        referenceAuthorityAr = "وزارة الأوقاف والشؤون الإسلامية — دولة الكويت"
    ),
    QATAR(
        id = "QATAR",
        labelAr = "قطر (دار التقويم القطري)",
        fajrAngle = 18.0,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90,
        referenceAuthorityAr = "دار التقويم القطري ووزارة الأوقاف — دولة قطر"
    ),
    TURKEY(
        id = "TURKEY",
        labelAr = "رئاسة الشؤون الدينية (تركيا)",
        fajrAngle = 18.0,
        ishaAngle = 17.0,
        referenceAuthorityAr = "رئاسة الشؤون الدينية التركية (Diyanet)"
    ),
    MOONSIGHTING_COMMITTEE(
        id = "MOONSIGHTING_COMMITTEE",
        labelAr = "لجنة تحري الهلال (أوروبا وخطوط العرض العليا)",
        fajrAngle = 18.0,
        ishaAngle = 18.0,
        referenceAuthorityAr = "لجنة تحري الهلال العالمية (Moonsighting Committee Worldwide)"
    ),
    SINGAPORE(
        id = "SINGAPORE",
        labelAr = "سنغافورة وجنوب شرق آسيا (MUIS)",
        fajrAngle = 20.0,
        ishaAngle = 18.0,
        referenceAuthorityAr = "المجلس الإسلامي في سنغافورة وماليزيا وإندونيسيا"
    ),
    ISNA(
        id = "ISNA",
        labelAr = "الجمعية الإسلامية لأمريكا الشمالية (ISNA)",
        fajrAngle = 15.0,
        ishaAngle = 15.0,
        referenceAuthorityAr = "الجمعية الإسلامية لأمريكا الشمالية وكندا"
    ),
    CUSTOM(
        id = "CUSTOM",
        labelAr = "إعداد مخصص موثق (زوايا الفجر والعشاء)",
        fajrAngle = 18.0,
        ishaAngle = 17.0,
        referenceAuthorityAr = "إعداد فلكي مخصص يحدده المستخدم وفق تقويم بلده المحلي"
    );

    companion object {
        fun fromId(id: String?): CalculationMethod =
            entries.firstOrNull { it.id == id } ?: UMM_AL_QURA
    }
}

/**
 * المذاهب الفقهية السنية الأربعة لحساب وقت صلاة العصر (منهج أهل السنة والجماعة فقط).
 */
enum class AsrMadhhab(val id: String, val labelAr: String, val shadowFactor: Int) {
    STANDARD("STANDARD", "جمهور الفقهاء (المالكي والشافعي والحنبلي — ظل المثل)", 1),
    HANAFI("HANAFI", "المذهب الحنفي (ظل المثلين)", 2);

    companion object {
        fun fromId(id: String?): AsrMadhhab =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class HighLatitudeRule(val id: String, val labelAr: String) {
    AUTO_ANGLE_BASED("ANGLE_BASED", "تلقائي عند الحاجة (قاعدة الزاوية — موصى به لخطوط العرض > 45°)"),
    ONE_SEVENTH("ONE_SEVENTH", "سُبع الليل (لخطوط العرض العليا)"),
    MIDDLE_OF_NIGHT("MIDDLE_OF_NIGHT", "منتصف الليل (لخطوط العرض العليا)"),
    NONE("NONE", "قياسي دون تعديل لخطوط العرض (للمدن المعتدلة)");

    companion object {
        fun fromId(id: String?): HighLatitudeRule =
            entries.firstOrNull { it.id == id } ?: AUTO_ANGLE_BASED
    }
}

enum class LocationSource(val id: String, val labelAr: String) {
    CITY_DATABASE("CITY_DATABASE", "قاعدة المدن المحلية"),
    GPS("GPS", "نظام تحديد الموقع (GPS / الشبكة)"),
    MANUAL("MANUAL", "إدخال إحداثيات ومنطقة زمنية يدوي");

    companion object {
        fun fromId(id: String?): LocationSource =
            entries.firstOrNull { it.id == id } ?: CITY_DATABASE
    }
}

data class LocationProfile(
    val id: String,
    val name: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val locationSource: LocationSource = LocationSource.CITY_DATABASE,
    val isDefault: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isValid: Boolean
        get() = isValidCoordinates(latitude, longitude) && timeZoneId.isNotBlank()

    companion object {
        fun isValidCoordinates(latitude: Double, longitude: Double): Boolean {
            if (latitude.isNaN() || longitude.isNaN() || latitude.isInfinite() || longitude.isInfinite()) {
                return false
            }
            if (latitude < -90.0 || latitude > 90.0) return false
            if (longitude < -180.0 || longitude > 180.0) return false
            // Reject uninitialized zero-island coordinates (0.0, 0.0)
            if (abs(latitude) < 1e-6 && abs(longitude) < 1e-6) return false
            return true
        }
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
    val defaultMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA,
    val countryCode: String = ""
)

data class PrayerMinuteAdjustments(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
    val note: String = "",
    val updatedAtMillis: Long = 0L
)

/**
 * مدد انتظار الإقامة المستقلة لكل صلاة فريضة بالدقائق (0..120 دقيقة).
 * هذه المدد إعدادات تنظيمية محلية يضبطها المستخدم وليست مواقيت شرعية قطعية.
 */
data class IqamahDurations(
    val fajrMinutes: Int = 20,
    val dhuhrMinutes: Int = 15,
    val asrMinutes: Int = 15,
    val maghribMinutes: Int = 10,
    val ishaMinutes: Int = 15
) {
    fun minutesForFard(key: FardKey): Int = when (key) {
        FardKey.FAJR -> fajrMinutes.coerceIn(0, 120)
        FardKey.DHUHR -> dhuhrMinutes.coerceIn(0, 120)
        FardKey.ASR -> asrMinutes.coerceIn(0, 120)
        FardKey.MAGHRIB -> maghribMinutes.coerceIn(0, 120)
        FardKey.ISHA -> ishaMinutes.coerceIn(0, 120)
    }

    fun secondsForFard(key: FardKey): Long = minutesForFard(key) * 60L
}

enum class IqamahPhase {
    IDLE,
    UPCOMING,
    ADHAN_DUE,
    WAITING_FOR_IQAMAH,
    IQAMAH_TIME_REACHED,
    EXPIRED,
    DISABLED
}

data class IqamahUiState(
    val phase: IqamahPhase = IqamahPhase.IDLE,
    val fardKey: FardKey? = null,
    val prayerNameAr: String = "",
    val adhanInstantMillis: Long = 0L,
    val iqamahInstantMillis: Long = 0L,
    val totalWaitSeconds: Long = 0L,
    val remainingSeconds: Long = 0L,
    val formattedRemaining: String = "00:00",
    val progressFraction: Float = 0f,
    val statusTextAr: String = "",
    val dedupKey: String = ""
) {
    val configuredMinutes: Int
        get() = (totalWaitSeconds / 60L).toInt()

    val progress: Float
        get() = progressFraction

    val isVisibleOnHome: Boolean
        get() = phase == IqamahPhase.ADHAN_DUE ||
            phase == IqamahPhase.WAITING_FOR_IQAMAH ||
            phase == IqamahPhase.IQAMAH_TIME_REACHED
}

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
    val lastThirdOfNightMillis: Long,
    val ishraqMillis: Long = duhaStartMillis,
    val ishraqOffsetMinutes: Int = 15,
    val middleOfTheNightMillis: Long = (maghribMillis + lastThirdOfNightMillis) / 2L,
    val qiblaDirectionDegrees: Double = 0.0,
    val rawFajrMillis: Long = fajrMillis,
    val rawSunriseMillis: Long = sunriseMillis,
    val rawDhuhrMillis: Long = dhuhrMillis,
    val rawAsrMillis: Long = asrMillis,
    val rawMaghribMillis: Long = maghribMillis,
    val rawIshaMillis: Long = ishaMillis,
    val timeZoneId: String = "Asia/Riyadh",
    val locationId: String = "makkah",
    val calculationMethodId: String = CalculationMethod.UMM_AL_QURA.id,
    val usedHighLatitudeFallback: Boolean = false,
    val diagnosticNoteAr: String = ""
) {
    val middleOfNightMillis: Long
        get() = middleOfTheNightMillis

    fun millisForFard(key: FardKey): Long = when (key) {
        FardKey.FAJR -> fajrMillis
        FardKey.DHUHR -> dhuhrMillis
        FardKey.ASR -> asrMillis
        FardKey.MAGHRIB -> maghribMillis
        FardKey.ISHA -> ishaMillis
    }

    fun rawMillisForFard(key: FardKey): Long = when (key) {
        FardKey.FAJR -> rawFajrMillis
        FardKey.DHUHR -> rawDhuhrMillis
        FardKey.ASR -> rawAsrMillis
        FardKey.MAGHRIB -> rawMaghribMillis
        FardKey.ISHA -> rawIshaMillis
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
        CityLocation("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6111, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("jeddah", "جدة", "السعودية", 21.4858, 39.1925, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("dammam", "الدمام", "السعودية", 26.4207, 50.0888, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("abha", "أبها", "السعودية", 18.2164, 42.5053, "Asia/Riyadh", CalculationMethod.UMM_AL_QURA, "SA"),
        CityLocation("aden", "عدن", "اليمن", 12.7855, 45.0187, "Asia/Aden", CalculationMethod.UMM_AL_QURA, "YE"),
        CityLocation("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, "Asia/Aden", CalculationMethod.UMM_AL_QURA, "YE"),
        CityLocation("mukalla", "المكلا", "اليمن", 14.5425, 49.1242, "Asia/Aden", CalculationMethod.UMM_AL_QURA, "YE"),
        CityLocation("taiz", "تعز", "اليمن", 13.5795, 44.0209, "Asia/Aden", CalculationMethod.UMM_AL_QURA, "YE"),
        CityLocation("cairo", "القاهرة", "مصر", 30.0444, 31.2357, "Africa/Cairo", CalculationMethod.EGYPTIAN, "EG"),
        CityLocation("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, "Africa/Cairo", CalculationMethod.EGYPTIAN, "EG"),
        CityLocation("jerusalem", "القدس", "فلسطين", 31.7683, 35.2137, "Asia/Jerusalem", CalculationMethod.MWL, "PS"),
        CityLocation("amman", "عمّان", "الأردن", 31.9539, 35.9106, "Asia/Amman", CalculationMethod.MWL, "JO"),
        CityLocation("damascus", "دمشق", "سوريا", 33.5138, 36.2765, "Asia/Damascus", CalculationMethod.MWL, "SY"),
        CityLocation("beirut", "بيروت", "لبنان", 33.8938, 35.5018, "Asia/Beirut", CalculationMethod.MWL, "LB"),
        CityLocation("baghdad", "بغداد", "العراق", 33.3152, 44.3661, "Asia/Baghdad", CalculationMethod.MWL, "IQ"),
        CityLocation("kuwait", "الكويت", "الكويت", 29.3759, 47.9774, "Asia/Kuwait", CalculationMethod.KUWAIT, "KW"),
        CityLocation("doha", "الدوحة", "قطر", 25.2854, 51.5310, "Asia/Qatar", CalculationMethod.QATAR, "QA"),
        CityLocation("dubai", "دبي", "الإمارات", 25.2048, 55.2708, "Asia/Dubai", CalculationMethod.DUBAI, "AE"),
        CityLocation("abudhabi", "أبو ظبي", "الإمارات", 24.4539, 54.3773, "Asia/Dubai", CalculationMethod.DUBAI, "AE"),
        CityLocation("muscat", "مسقط", "عُمان", 23.5880, 58.3829, "Asia/Muscat", CalculationMethod.UMM_AL_QURA, "OM"),
        CityLocation("manama", "المنامة", "البحرين", 26.2285, 50.5860, "Asia/Bahrain", CalculationMethod.UMM_AL_QURA, "BH"),
        CityLocation("casablanca", "الدار البيضاء", "المغرب", 33.5731, -7.5898, "Africa/Casablanca", CalculationMethod.MWL, "MA"),
        CityLocation("rabat", "الرباط", "المغرب", 34.0209, -6.8416, "Africa/Casablanca", CalculationMethod.MWL, "MA"),
        CityLocation("tunis", "تونس", "تونس", 36.8065, 10.1815, "Africa/Tunis", CalculationMethod.MWL, "TN"),
        CityLocation("algiers", "الجزائر", "الجزائر", 36.7538, 3.0588, "Africa/Algiers", CalculationMethod.MWL, "DZ"),
        CityLocation("tripoli", "طرابلس", "ليبيا", 32.8872, 13.1913, "Africa/Tripoli", CalculationMethod.EGYPTIAN, "LY"),
        CityLocation("khartoum", "الخرطوم", "السودان", 15.5007, 32.5599, "Africa/Khartoum", CalculationMethod.EGYPTIAN, "SD"),
        CityLocation("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, "Europe/Istanbul", CalculationMethod.TURKEY, "TR"),
        CityLocation("ankara", "أنقرة", "تركيا", 39.9334, 32.8597, "Europe/Istanbul", CalculationMethod.TURKEY, "TR"),
        CityLocation("karachi", "كراتشي", "باكستان", 24.8607, 67.0011, "Asia/Karachi", CalculationMethod.KARACHI, "PK"),
        CityLocation("islamabad", "إسلام آباد", "باكستان", 33.6844, 73.0479, "Asia/Karachi", CalculationMethod.KARACHI, "PK"),
        CityLocation("kualalumpur", "كوالالمبور", "ماليزيا", 3.1390, 101.6869, "Asia/Kuala_Lumpur", CalculationMethod.SINGAPORE, "MY"),
        CityLocation("singapore", "سنغافورة", "سنغافورة", 1.3521, 103.8198, "Asia/Singapore", CalculationMethod.SINGAPORE, "SG"),
        CityLocation("jakarta", "جاكرتا", "إندونيسيا", -6.2088, 106.8456, "Asia/Jakarta", CalculationMethod.SINGAPORE, "ID"),
        CityLocation("london", "لندن", "المملكة المتحدة", 51.5072, -0.1276, "Europe/London", CalculationMethod.MOONSIGHTING_COMMITTEE, "GB"),
        CityLocation("paris", "باريس", "فرنسا", 48.8566, 2.3522, "Europe/Paris", CalculationMethod.MWL, "FR"),
        CityLocation("berlin", "برلين", "ألمانيا", 52.5200, 13.4050, "Europe/Berlin", CalculationMethod.MWL, "DE"),
        CityLocation("oslo", "أوسلو", "النرويج", 59.9139, 10.7522, "Europe/Oslo", CalculationMethod.MWL, "NO"),
        CityLocation("newyork", "نيويورك", "الولايات المتحدة", 40.7128, -74.0060, "America/New_York", CalculationMethod.ISNA, "US"),
        CityLocation("chicago", "شيكاغو", "الولايات المتحدة", 41.8781, -87.6298, "America/Chicago", CalculationMethod.ISNA, "US"),
        CityLocation("losangeles", "لوس أنجلوس", "الولايات المتحدة", 34.0522, -118.2437, "America/Los_Angeles", CalculationMethod.ISNA, "US"),
        CityLocation("toronto", "تورونتو", "كندا", 43.6532, -79.3832, "America/Toronto", CalculationMethod.ISNA, "CA"),
        CityLocation("sydney", "سيدني", "أستراليا", -33.8688, 151.2093, "Australia/Sydney", CalculationMethod.MWL, "AU"),
        CityLocation("tokyo", "طوكيو", "اليابان", 35.6762, 139.6503, "Asia/Tokyo", CalculationMethod.MWL, "JP")
    )

    val supportedIanaTimeZones: List<Pair<String, String>> = listOf(
        "Asia/Riyadh" to "مكة المكرمة / الرياض (Asia/Riyadh)",
        "Asia/Aden" to "عدن / صنعاء — اليمن (Asia/Aden)",
        "Africa/Cairo" to "القاهرة — مصر (Africa/Cairo)",
        "Asia/Jerusalem" to "القدس — فلسطين (Asia/Jerusalem)",
        "Asia/Amman" to "عمّان — الأردن (Asia/Amman)",
        "Asia/Damascus" to "دمشق — سوريا (Asia/Damascus)",
        "Asia/Beirut" to "بيروت — لبنان (Asia/Beirut)",
        "Asia/Baghdad" to "بغداد — العراق (Asia/Baghdad)",
        "Asia/Kuwait" to "الكويت (Asia/Kuwait)",
        "Asia/Qatar" to "الدوحة — قطر (Asia/Qatar)",
        "Asia/Dubai" to "دبي / أبو ظبي — الإمارات (Asia/Dubai)",
        "Asia/Muscat" to "مسقط — عُمان (Asia/Muscat)",
        "Asia/Bahrain" to "المنامة — البحرين (Asia/Bahrain)",
        "Africa/Casablanca" to "الدار البيضاء / الرباط — المغرب (Africa/Casablanca)",
        "Africa/Tunis" to "تونس (Africa/Tunis)",
        "Africa/Algiers" to "الجزائر (Africa/Algiers)",
        "Africa/Tripoli" to "طرابلس — ليبيا (Africa/Tripoli)",
        "Africa/Khartoum" to "الخرطوم — السودان (Africa/Khartoum)",
        "Europe/Istanbul" to "إسطنبول / أنقرة — تركيا (Europe/Istanbul)",
        "Asia/Karachi" to "كراتشي / إسلام آباد — باكستان (Asia/Karachi)",
        "Asia/Kuala_Lumpur" to "كوالالمبور — ماليزيا (Asia/Kuala_Lumpur)",
        "Asia/Singapore" to "سنغافورة (Asia/Singapore)",
        "Asia/Jakarta" to "جاكرتا — إندونيسيا (Asia/Jakarta)",
        "Europe/London" to "لندن — المملكة المتحدة (Europe/London)",
        "Europe/Paris" to "باريس — فرنسا (Europe/Paris)",
        "Europe/Berlin" to "برلين — ألمانيا (Europe/Berlin)",
        "Europe/Oslo" to "أوسلو — النرويج (Europe/Oslo)",
        "America/New_York" to "نيويورك — شرق أمريكا (America/New_York)",
        "America/Chicago" to "شيكاغو — وسط أمريكا (America/Chicago)",
        "America/Los_Angeles" to "لوس أنجلوس — غرب أمريكا (America/Los_Angeles)",
        "America/Toronto" to "تورونتو — كندا (America/Toronto)",
        "Australia/Sydney" to "سيدني — أستراليا (Australia/Sydney)",
        "Asia/Tokyo" to "طوكيو — اليابان (Asia/Tokyo)",
        "UTC" to "التوقيت العالمي المنسق (UTC)"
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
    return "%04d-%02d-%02d".format(Locale.US, y, m, d)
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
