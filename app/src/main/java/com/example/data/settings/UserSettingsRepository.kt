package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.CityLocation
import com.example.domain.HighLatitudeRule
import com.example.domain.PrayerMinuteAdjustments
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.rafiqDataStore: DataStore<Preferences> by preferencesDataStore(name = "rafiq_settings")

data class UserSettings(
    val cityId: String = BuiltInCities.defaultCity.id,
    val cityName: String = BuiltInCities.defaultCity.nameAr,
    val countryName: String = BuiltInCities.defaultCity.countryAr,
    val latitude: Double = BuiltInCities.defaultCity.latitude,
    val longitude: Double = BuiltInCities.defaultCity.longitude,
    val timeZoneId: String = BuiltInCities.defaultCity.timeZoneId,
    val useGpsLocation: Boolean = false,
    val calculationMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA,
    val asrMadhhab: AsrMadhhab = AsrMadhhab.STANDARD,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.AUTO_ANGLE_BASED,
    val ramadanIshaPlus30: Boolean = true,
    val adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
    val selectedMuezzinId: String = "",
    val adhanEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val postAdhanDuaEnabled: Boolean = true,
    val sunriseReminderEnabled: Boolean = false,
    val use24HourFormat: Boolean = false,
    val hijriAdjustmentDays: Int = 0,
    val darkThemeEnabled: Boolean = false,
    val databaseSourceLabel: String = "القاعدة المدمجة المهيكلة"
)

class UserSettingsRepository(private val context: Context) {

    private object Keys {
        val CITY_ID = stringPreferencesKey("city_id")
        val CITY_NAME = stringPreferencesKey("city_name")
        val COUNTRY_NAME = stringPreferencesKey("country_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val USE_GPS = booleanPreferencesKey("use_gps")
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val ASR_MADHHAB = stringPreferencesKey("asr_madhhab")
        val HIGH_LATITUDE_RULE = stringPreferencesKey("high_latitude_rule")
        val RAMADAN_ISHA_PLUS_30 = booleanPreferencesKey("ramadan_isha_plus_30")
        val ADJ_FAJR = intPreferencesKey("adj_fajr")
        val ADJ_SUNRISE = intPreferencesKey("adj_sunrise")
        val ADJ_DHUHR = intPreferencesKey("adj_dhuhr")
        val ADJ_ASR = intPreferencesKey("adj_asr")
        val ADJ_MAGHRIB = intPreferencesKey("adj_maghrib")
        val ADJ_ISHA = intPreferencesKey("adj_isha")
        val SELECTED_MUEZZIN_ID = stringPreferencesKey("selected_muezzin_id")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val ANNOUNCEMENTS_ENABLED = booleanPreferencesKey("announcements_enabled")
        val POST_ADHAN_DUA_ENABLED = booleanPreferencesKey("post_adhan_dua_enabled")
        val SUNRISE_REMINDER_ENABLED = booleanPreferencesKey("sunrise_reminder_enabled")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val HIJRI_ADJUSTMENT = intPreferencesKey("hijri_adjustment")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DB_SOURCE_LABEL = stringPreferencesKey("db_source_label")
    }

    val settingsFlow: Flow<UserSettings> = context.rafiqDataStore.data.map { prefs ->
        val defaultCity = BuiltInCities.defaultCity
        UserSettings(
            cityId = prefs[Keys.CITY_ID] ?: defaultCity.id,
            cityName = prefs[Keys.CITY_NAME] ?: defaultCity.nameAr,
            countryName = prefs[Keys.COUNTRY_NAME] ?: defaultCity.countryAr,
            latitude = prefs[Keys.LATITUDE] ?: defaultCity.latitude,
            longitude = prefs[Keys.LONGITUDE] ?: defaultCity.longitude,
            timeZoneId = prefs[Keys.TIMEZONE_ID] ?: defaultCity.timeZoneId,
            useGpsLocation = prefs[Keys.USE_GPS] ?: false,
            calculationMethod = CalculationMethod.fromId(prefs[Keys.CALC_METHOD]),
            asrMadhhab = AsrMadhhab.fromId(prefs[Keys.ASR_MADHHAB]),
            highLatitudeRule = HighLatitudeRule.fromId(prefs[Keys.HIGH_LATITUDE_RULE]),
            ramadanIshaPlus30 = prefs[Keys.RAMADAN_ISHA_PLUS_30] ?: true,
            adjustments = PrayerMinuteAdjustments(
                fajr = prefs[Keys.ADJ_FAJR] ?: 0,
                sunrise = prefs[Keys.ADJ_SUNRISE] ?: 0,
                dhuhr = prefs[Keys.ADJ_DHUHR] ?: 0,
                asr = prefs[Keys.ADJ_ASR] ?: 0,
                maghrib = prefs[Keys.ADJ_MAGHRIB] ?: 0,
                isha = prefs[Keys.ADJ_ISHA] ?: 0
            ),
            selectedMuezzinId = prefs[Keys.SELECTED_MUEZZIN_ID] ?: "",
            adhanEnabled = prefs[Keys.ADHAN_ENABLED] ?: true,
            announcementsEnabled = prefs[Keys.ANNOUNCEMENTS_ENABLED] ?: true,
            postAdhanDuaEnabled = prefs[Keys.POST_ADHAN_DUA_ENABLED] ?: true,
            sunriseReminderEnabled = prefs[Keys.SUNRISE_REMINDER_ENABLED] ?: false,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            hijriAdjustmentDays = (prefs[Keys.HIJRI_ADJUSTMENT] ?: 0).coerceIn(-2, 2),
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            databaseSourceLabel = prefs[Keys.DB_SOURCE_LABEL] ?: "القاعدة المدمجة المهيكلة"
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun selectCity(city: CityLocation, fromGps: Boolean = false) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = city.id
            prefs[Keys.CITY_NAME] = city.nameAr
            prefs[Keys.COUNTRY_NAME] = city.countryAr
            prefs[Keys.LATITUDE] = city.latitude
            prefs[Keys.LONGITUDE] = city.longitude
            prefs[Keys.TIMEZONE_ID] = city.timeZoneId
            prefs[Keys.USE_GPS] = fromGps
        }
    }

    suspend fun setGpsCoordinates(
        latitude: Double,
        longitude: Double,
        nearestCity: CityLocation,
        timeZoneId: String
    ) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = "gps_${nearestCity.id}"
            prefs[Keys.CITY_NAME] = nearestCity.nameAr
            prefs[Keys.COUNTRY_NAME] = nearestCity.countryAr
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.TIMEZONE_ID] = timeZoneId
            prefs[Keys.USE_GPS] = true
        }
    }

    suspend fun setCalculationMethod(method: CalculationMethod) {
        context.rafiqDataStore.edit { it[Keys.CALC_METHOD] = method.id }
    }

    suspend fun setAsrMadhhab(madhhab: AsrMadhhab) {
        context.rafiqDataStore.edit { it[Keys.ASR_MADHHAB] = madhhab.id }
    }

    suspend fun setHighLatitudeRule(rule: HighLatitudeRule) {
        context.rafiqDataStore.edit { it[Keys.HIGH_LATITUDE_RULE] = rule.id }
    }

    suspend fun setRamadanIshaPlus30(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.RAMADAN_ISHA_PLUS_30] = enabled }
    }

    suspend fun setMinuteAdjustments(adjustments: PrayerMinuteAdjustments) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.ADJ_FAJR] = adjustments.fajr.coerceIn(-30, 30)
            prefs[Keys.ADJ_SUNRISE] = adjustments.sunrise.coerceIn(-30, 30)
            prefs[Keys.ADJ_DHUHR] = adjustments.dhuhr.coerceIn(-30, 30)
            prefs[Keys.ADJ_ASR] = adjustments.asr.coerceIn(-30, 30)
            prefs[Keys.ADJ_MAGHRIB] = adjustments.maghrib.coerceIn(-30, 30)
            prefs[Keys.ADJ_ISHA] = adjustments.isha.coerceIn(-30, 30)
        }
    }

    suspend fun setSelectedMuezzinId(muezzinId: String) {
        context.rafiqDataStore.edit { it[Keys.SELECTED_MUEZZIN_ID] = muezzinId }
    }

    suspend fun setAdhanEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.ADHAN_ENABLED] = enabled }
    }

    suspend fun setAnnouncementsEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.ANNOUNCEMENTS_ENABLED] = enabled }
    }

    suspend fun setPostAdhanDuaEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.POST_ADHAN_DUA_ENABLED] = enabled }
    }

    suspend fun setSunriseReminderEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.SUNRISE_REMINDER_ENABLED] = enabled }
    }

    suspend fun setUse24HourFormat(use24: Boolean) {
        context.rafiqDataStore.edit { it[Keys.USE_24_HOUR] = use24 }
    }

    suspend fun setHijriAdjustmentDays(days: Int) {
        context.rafiqDataStore.edit { it[Keys.HIJRI_ADJUSTMENT] = days.coerceIn(-2, 2) }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDatabaseSourceLabel(label: String) {
        context.rafiqDataStore.edit { it[Keys.DB_SOURCE_LABEL] = label }
    }
}
