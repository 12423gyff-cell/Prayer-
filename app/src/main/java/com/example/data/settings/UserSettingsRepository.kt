package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.CityLocation
import com.example.domain.HighLatitudeRule
import com.example.domain.IqamahDurations
import com.example.domain.LocationProfile
import com.example.domain.LocationSource
import com.example.domain.PrayerMinuteAdjustments
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.rafiqDataStore: DataStore<Preferences> by preferencesDataStore(name = "rafiq_settings")

data class UserSettings(
    val userName: String = "",
    val cityId: String = BuiltInCities.defaultCity.id,
    val cityName: String = BuiltInCities.defaultCity.nameAr,
    val countryName: String = BuiltInCities.defaultCity.countryAr,
    val latitude: Double = BuiltInCities.defaultCity.latitude,
    val longitude: Double = BuiltInCities.defaultCity.longitude,
    val timeZoneId: String = BuiltInCities.defaultCity.timeZoneId,
    val useGpsLocation: Boolean = false,
    val locationSource: LocationSource = LocationSource.CITY_DATABASE,
    val calculationMethod: CalculationMethod = CalculationMethod.UMM_AL_QURA,
    val asrMadhhab: AsrMadhhab = AsrMadhhab.STANDARD,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.AUTO_ANGLE_BASED,
    val ramadanIshaPlus30: Boolean = true,
    val adjustments: PrayerMinuteAdjustments = PrayerMinuteAdjustments(),
    val ishraqOffsetMinutes: Int = 15,
    val iqamahEnabled: Boolean = true,
    val iqamahSoundEnabled: Boolean = true,
    val iqamahDurations: IqamahDurations = IqamahDurations(),
    val selectedMuezzinId: String = "",
    val adhanEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val postAdhanDuaEnabled: Boolean = true,
    val sunriseReminderEnabled: Boolean = false,
    val use24HourFormat: Boolean = false,
    val hijriAdjustmentDays: Int = 0,
    val darkThemeEnabled: Boolean = false,
    val databaseSourceLabel: String = "القاعدة المدمجة المهيكلة",
    val voiceRemindersEnabled: Boolean = true,
    val voiceReminderScreenUnlockEnabled: Boolean = true,
    val voiceReminderIntervalMinutes: Int = 15,
    val voiceReminderQuietHoursEnabled: Boolean = true,
    val voiceReminderQuietStartHour: Int = 23,
    val voiceReminderQuietEndHour: Int = 5,
    val voiceReminderOnlyWhenScreenOn: Boolean = false,
    val voiceReminderBackgroundKeeperEnabled: Boolean = true,
    val hasCompletedOnboardingTour: Boolean = false,
    val hasCompletedPermissionsOnboarding: Boolean = false,
    val confirmedManualPermissionSteps: Set<String> = emptySet(),
    val lastPlayedVoiceClipId: String = "",
    val fastingRemindersEnabled: Boolean = true,
    val fastingMonThuEnabled: Boolean = true,
    val fastingWhiteDaysEnabled: Boolean = true,
    val fastingSeasonalEnabled: Boolean = true,
    val fastingTriggerMode: String = "AFTER_MAGHRIB",
    val fastingTriggerOffsetMinutes: Int = 30,
    val fastingCustomHour: Int = 20,
    val fastingCustomMinute: Int = 30,
    val suhoorLeadMinutesBeforeFajr: Int = 45,
    val playFastingVoiceWithNotification: Boolean = true
)

class UserSettingsRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val CITY_ID = stringPreferencesKey("city_id")
        val CITY_NAME = stringPreferencesKey("city_name")
        val COUNTRY_NAME = stringPreferencesKey("country_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val USE_GPS = booleanPreferencesKey("use_gps")
        val LOCATION_SOURCE = stringPreferencesKey("location_source")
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
        val ISHRAQ_OFFSET_MINUTES = intPreferencesKey("ishraq_offset_minutes")
        val IQAMAH_ENABLED = booleanPreferencesKey("iqamah_enabled")
        val IQAMAH_SOUND_ENABLED = booleanPreferencesKey("iqamah_sound_enabled")
        val IQAMAH_FAJR = intPreferencesKey("iqamah_fajr")
        val IQAMAH_DHUHR = intPreferencesKey("iqamah_dhuhr")
        val IQAMAH_ASR = intPreferencesKey("iqamah_asr")
        val IQAMAH_MAGHRIB = intPreferencesKey("iqamah_maghrib")
        val IQAMAH_ISHA = intPreferencesKey("iqamah_isha")
        val SELECTED_MUEZZIN_ID = stringPreferencesKey("selected_muezzin_id")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val ANNOUNCEMENTS_ENABLED = booleanPreferencesKey("announcements_enabled")
        val POST_ADHAN_DUA_ENABLED = booleanPreferencesKey("post_adhan_dua_enabled")
        val SUNRISE_REMINDER_ENABLED = booleanPreferencesKey("sunrise_reminder_enabled")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val HIJRI_ADJUSTMENT = intPreferencesKey("hijri_adjustment")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DB_SOURCE_LABEL = stringPreferencesKey("db_source_label")
        val VOICE_REMINDERS_ENABLED = booleanPreferencesKey("voice_reminders_enabled")
        val VOICE_REMINDER_SCREEN_UNLOCK_ENABLED = booleanPreferencesKey("voice_reminder_screen_unlock_enabled")
        val VOICE_REMINDER_INTERVAL_MINUTES = intPreferencesKey("voice_reminder_interval_minutes")
        val VOICE_REMINDER_QUIET_HOURS_ENABLED = booleanPreferencesKey("voice_reminder_quiet_hours_enabled")
        val VOICE_REMINDER_QUIET_START_HOUR = intPreferencesKey("voice_reminder_quiet_start_hour")
        val VOICE_REMINDER_QUIET_END_HOUR = intPreferencesKey("voice_reminder_quiet_end_hour")
        val VOICE_REMINDER_ONLY_WHEN_SCREEN_ON = booleanPreferencesKey("voice_reminder_only_when_screen_on")
        val VOICE_REMINDER_BACKGROUND_KEEPER_ENABLED = booleanPreferencesKey("voice_reminder_background_keeper_enabled")
        val HAS_COMPLETED_ONBOARDING_TOUR = booleanPreferencesKey("has_completed_onboarding_tour")
        val HAS_COMPLETED_PERMISSIONS_ONBOARDING = booleanPreferencesKey("has_completed_permissions_onboarding")
        val CONFIRMED_MANUAL_PERMISSION_STEPS = stringSetPreferencesKey("confirmed_manual_permission_steps")
        val LAST_PLAYED_VOICE_CLIP_ID = stringPreferencesKey("last_played_voice_clip_id")
        val FASTING_REMINDERS_ENABLED = booleanPreferencesKey("fasting_reminders_enabled")
        val FASTING_MON_THU_ENABLED = booleanPreferencesKey("fasting_mon_thu_enabled")
        val FASTING_WHITE_DAYS_ENABLED = booleanPreferencesKey("fasting_white_days_enabled")
        val FASTING_SEASONAL_ENABLED = booleanPreferencesKey("fasting_seasonal_enabled")
        val FASTING_TRIGGER_MODE = stringPreferencesKey("fasting_trigger_mode")
        val FASTING_TRIGGER_OFFSET_MINUTES = intPreferencesKey("fasting_trigger_offset_minutes")
        val FASTING_CUSTOM_HOUR = intPreferencesKey("fasting_custom_hour")
        val FASTING_CUSTOM_MINUTE = intPreferencesKey("fasting_custom_minute")
        val SUHOOR_LEAD_MINUTES = intPreferencesKey("suhoor_lead_minutes")
        val FASTING_PLAY_VOICE = booleanPreferencesKey("fasting_play_voice")
    }

    val settingsFlow: Flow<UserSettings> = context.rafiqDataStore.data.map { prefs ->
        val defaultCity = BuiltInCities.defaultCity
        val useGps = prefs[Keys.USE_GPS] ?: false
        val savedSource = prefs[Keys.LOCATION_SOURCE]
        val resolvedSource = when {
            savedSource != null -> LocationSource.fromId(savedSource)
            useGps -> LocationSource.GPS
            else -> LocationSource.CITY_DATABASE
        }
        UserSettings(
            userName = prefs[Keys.USER_NAME]?.trim().orEmpty(),
            cityId = prefs[Keys.CITY_ID] ?: defaultCity.id,
            cityName = prefs[Keys.CITY_NAME] ?: defaultCity.nameAr,
            countryName = prefs[Keys.COUNTRY_NAME] ?: defaultCity.countryAr,
            latitude = prefs[Keys.LATITUDE] ?: defaultCity.latitude,
            longitude = prefs[Keys.LONGITUDE] ?: defaultCity.longitude,
            timeZoneId = prefs[Keys.TIMEZONE_ID] ?: defaultCity.timeZoneId,
            useGpsLocation = useGps,
            locationSource = resolvedSource,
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
            ishraqOffsetMinutes = (prefs[Keys.ISHRAQ_OFFSET_MINUTES] ?: 15).coerceIn(10, 45),
            iqamahEnabled = prefs[Keys.IQAMAH_ENABLED] ?: true,
            iqamahSoundEnabled = prefs[Keys.IQAMAH_SOUND_ENABLED] ?: true,
            iqamahDurations = IqamahDurations(
                fajrMinutes = (prefs[Keys.IQAMAH_FAJR] ?: 20).coerceIn(0, 120),
                dhuhrMinutes = (prefs[Keys.IQAMAH_DHUHR] ?: 15).coerceIn(0, 120),
                asrMinutes = (prefs[Keys.IQAMAH_ASR] ?: 15).coerceIn(0, 120),
                maghribMinutes = (prefs[Keys.IQAMAH_MAGHRIB] ?: 10).coerceIn(0, 120),
                ishaMinutes = (prefs[Keys.IQAMAH_ISHA] ?: 15).coerceIn(0, 120)
            ),
            selectedMuezzinId = prefs[Keys.SELECTED_MUEZZIN_ID] ?: "",
            adhanEnabled = prefs[Keys.ADHAN_ENABLED] ?: true,
            announcementsEnabled = prefs[Keys.ANNOUNCEMENTS_ENABLED] ?: true,
            postAdhanDuaEnabled = prefs[Keys.POST_ADHAN_DUA_ENABLED] ?: true,
            sunriseReminderEnabled = prefs[Keys.SUNRISE_REMINDER_ENABLED] ?: false,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            hijriAdjustmentDays = (prefs[Keys.HIJRI_ADJUSTMENT] ?: 0).coerceIn(-2, 2),
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            databaseSourceLabel = prefs[Keys.DB_SOURCE_LABEL] ?: "القاعدة المدمجة المهيكلة",
            voiceRemindersEnabled = prefs[Keys.VOICE_REMINDERS_ENABLED] ?: true,
            voiceReminderScreenUnlockEnabled = prefs[Keys.VOICE_REMINDER_SCREEN_UNLOCK_ENABLED] ?: true,
            voiceReminderIntervalMinutes = (prefs[Keys.VOICE_REMINDER_INTERVAL_MINUTES] ?: 15).coerceIn(15, 360),
            voiceReminderQuietHoursEnabled = prefs[Keys.VOICE_REMINDER_QUIET_HOURS_ENABLED] ?: true,
            voiceReminderQuietStartHour = (prefs[Keys.VOICE_REMINDER_QUIET_START_HOUR] ?: 23).coerceIn(0, 23),
            voiceReminderQuietEndHour = (prefs[Keys.VOICE_REMINDER_QUIET_END_HOUR] ?: 5).coerceIn(0, 23),
            voiceReminderOnlyWhenScreenOn = prefs[Keys.VOICE_REMINDER_ONLY_WHEN_SCREEN_ON] ?: false,
            voiceReminderBackgroundKeeperEnabled = prefs[Keys.VOICE_REMINDER_BACKGROUND_KEEPER_ENABLED] ?: true,
            hasCompletedOnboardingTour = prefs[Keys.HAS_COMPLETED_ONBOARDING_TOUR] ?: false,
            hasCompletedPermissionsOnboarding = prefs[Keys.HAS_COMPLETED_PERMISSIONS_ONBOARDING] ?: false,
            confirmedManualPermissionSteps = prefs[Keys.CONFIRMED_MANUAL_PERMISSION_STEPS].orEmpty(),
            lastPlayedVoiceClipId = prefs[Keys.LAST_PLAYED_VOICE_CLIP_ID].orEmpty(),
            fastingRemindersEnabled = prefs[Keys.FASTING_REMINDERS_ENABLED] ?: true,
            fastingMonThuEnabled = prefs[Keys.FASTING_MON_THU_ENABLED] ?: true,
            fastingWhiteDaysEnabled = prefs[Keys.FASTING_WHITE_DAYS_ENABLED] ?: true,
            fastingSeasonalEnabled = prefs[Keys.FASTING_SEASONAL_ENABLED] ?: true,
            fastingTriggerMode = prefs[Keys.FASTING_TRIGGER_MODE] ?: "AFTER_MAGHRIB",
            fastingTriggerOffsetMinutes = (prefs[Keys.FASTING_TRIGGER_OFFSET_MINUTES] ?: 30).coerceIn(5, 180),
            fastingCustomHour = (prefs[Keys.FASTING_CUSTOM_HOUR] ?: 20).coerceIn(17, 23),
            fastingCustomMinute = (prefs[Keys.FASTING_CUSTOM_MINUTE] ?: 30).coerceIn(0, 59),
            suhoorLeadMinutesBeforeFajr = (prefs[Keys.SUHOOR_LEAD_MINUTES] ?: 45).coerceIn(15, 120),
            playFastingVoiceWithNotification = prefs[Keys.FASTING_PLAY_VOICE] ?: true
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun ensureDefaultVoiceRemindersActivated() {
        val migratedKey = booleanPreferencesKey("voice_reminders_v3_15min_default_activated")
        context.rafiqDataStore.edit { prefs ->
            if (prefs[migratedKey] != true) {
                prefs[Keys.VOICE_REMINDERS_ENABLED] = true
                prefs[Keys.VOICE_REMINDER_SCREEN_UNLOCK_ENABLED] = true
                prefs[Keys.VOICE_REMINDER_INTERVAL_MINUTES] = 15
                prefs[migratedKey] = true
            }
        }
    }

    suspend fun setUserName(name: String) {
        val clean = name.trim().take(40)
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = clean
        }
    }

    suspend fun selectCity(city: CityLocation, fromGps: Boolean = false) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = city.id
            prefs[Keys.CITY_NAME] = city.nameAr
            prefs[Keys.COUNTRY_NAME] = city.countryAr
            prefs[Keys.LATITUDE] = city.latitude
            prefs[Keys.LONGITUDE] = city.longitude
            prefs[Keys.TIMEZONE_ID] = city.timeZoneId
            prefs[Keys.USE_GPS] = fromGps
            prefs[Keys.LOCATION_SOURCE] = if (fromGps) LocationSource.GPS.id else LocationSource.CITY_DATABASE.id
        }
    }

    suspend fun setGpsCoordinates(
        latitude: Double,
        longitude: Double,
        nearestCity: CityLocation,
        timeZoneId: String,
        detailedCityNameAr: String = nearestCity.nameAr,
        detailedCountryNameAr: String = nearestCity.countryAr
    ) {
        if (!LocationProfile.isValidCoordinates(latitude, longitude)) return
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = "gps_${nearestCity.id}"
            prefs[Keys.CITY_NAME] = detailedCityNameAr.ifBlank { nearestCity.nameAr }
            prefs[Keys.COUNTRY_NAME] = detailedCountryNameAr.ifBlank { nearestCity.countryAr }
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.TIMEZONE_ID] = timeZoneId
            prefs[Keys.USE_GPS] = true
            prefs[Keys.LOCATION_SOURCE] = LocationSource.GPS.id
        }
    }

    suspend fun setManualLocation(
        nameAr: String,
        countryAr: String,
        latitude: Double,
        longitude: Double,
        timeZoneId: String
    ): Boolean {
        if (!LocationProfile.isValidCoordinates(latitude, longitude)) return false
        val safeName = nameAr.trim().ifBlank { "موقع يدوي مخصص" }
        val safeCountry = countryAr.trim().ifBlank { "إحداثيات عالمية" }
        val safeTz = timeZoneId.trim().ifBlank { "UTC" }
        val customId = "manual_${latitude}_${longitude}_$safeTz".replace("[^a-zA-Z0-9_.-]".toRegex(), "_")
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.CITY_ID] = customId
            prefs[Keys.CITY_NAME] = safeName
            prefs[Keys.COUNTRY_NAME] = safeCountry
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
            prefs[Keys.TIMEZONE_ID] = safeTz
            prefs[Keys.USE_GPS] = false
            prefs[Keys.LOCATION_SOURCE] = LocationSource.MANUAL.id
        }
        return true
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
            prefs[Keys.ADJ_FAJR] = adjustments.fajr.coerceIn(-60, 60)
            prefs[Keys.ADJ_SUNRISE] = adjustments.sunrise.coerceIn(-60, 60)
            prefs[Keys.ADJ_DHUHR] = adjustments.dhuhr.coerceIn(-60, 60)
            prefs[Keys.ADJ_ASR] = adjustments.asr.coerceIn(-60, 60)
            prefs[Keys.ADJ_MAGHRIB] = adjustments.maghrib.coerceIn(-60, 60)
            prefs[Keys.ADJ_ISHA] = adjustments.isha.coerceIn(-60, 60)
        }
    }

    suspend fun setIshraqOffsetMinutes(minutes: Int) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.ISHRAQ_OFFSET_MINUTES] = minutes.coerceIn(10, 45)
        }
    }

    suspend fun setIqamahEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.IQAMAH_ENABLED] = enabled }
    }

    suspend fun setIqamahSoundEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.IQAMAH_SOUND_ENABLED] = enabled }
    }

    suspend fun setIqamahDurations(durations: IqamahDurations) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.IQAMAH_FAJR] = durations.fajrMinutes.coerceIn(0, 120)
            prefs[Keys.IQAMAH_DHUHR] = durations.dhuhrMinutes.coerceIn(0, 120)
            prefs[Keys.IQAMAH_ASR] = durations.asrMinutes.coerceIn(0, 120)
            prefs[Keys.IQAMAH_MAGHRIB] = durations.maghribMinutes.coerceIn(0, 120)
            prefs[Keys.IQAMAH_ISHA] = durations.ishaMinutes.coerceIn(0, 120)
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

    suspend fun setVoiceRemindersEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.VOICE_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setVoiceReminderScreenUnlockEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.VOICE_REMINDER_SCREEN_UNLOCK_ENABLED] = enabled }
    }

    suspend fun setVoiceReminderIntervalMinutes(minutes: Int) {
        context.rafiqDataStore.edit {
            it[Keys.VOICE_REMINDER_INTERVAL_MINUTES] = minutes.coerceIn(15, 360)
        }
    }

    suspend fun setVoiceReminderQuietHoursEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.VOICE_REMINDER_QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setVoiceReminderQuietHours(startHour: Int, endHour: Int) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.VOICE_REMINDER_QUIET_START_HOUR] = startHour.coerceIn(0, 23)
            prefs[Keys.VOICE_REMINDER_QUIET_END_HOUR] = endHour.coerceIn(0, 23)
        }
    }

    suspend fun setVoiceReminderOnlyWhenScreenOn(onlyWhenScreenOn: Boolean) {
        context.rafiqDataStore.edit { it[Keys.VOICE_REMINDER_ONLY_WHEN_SCREEN_ON] = onlyWhenScreenOn }
    }

    suspend fun setVoiceReminderBackgroundKeeperEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.VOICE_REMINDER_BACKGROUND_KEEPER_ENABLED] = enabled }
    }

    suspend fun setHasCompletedOnboardingTour(completed: Boolean) {
        context.rafiqDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING_TOUR] = completed }
    }

    suspend fun setHasCompletedPermissionsOnboarding(completed: Boolean) {
        context.rafiqDataStore.edit { it[Keys.HAS_COMPLETED_PERMISSIONS_ONBOARDING] = completed }
    }

    suspend fun setManualPermissionStepConfirmed(stepId: String, confirmed: Boolean) {
        context.rafiqDataStore.edit { prefs ->
            val current = prefs[Keys.CONFIRMED_MANUAL_PERMISSION_STEPS].orEmpty().toMutableSet()
            if (confirmed) current.add(stepId) else current.remove(stepId)
            prefs[Keys.CONFIRMED_MANUAL_PERMISSION_STEPS] = current
        }
    }

    suspend fun setLastPlayedVoiceClipId(clipId: String) {
        context.rafiqDataStore.edit { it[Keys.LAST_PLAYED_VOICE_CLIP_ID] = clipId }
    }

    suspend fun setFastingRemindersEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.FASTING_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setFastingMonThuEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.FASTING_MON_THU_ENABLED] = enabled }
    }

    suspend fun setFastingWhiteDaysEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.FASTING_WHITE_DAYS_ENABLED] = enabled }
    }

    suspend fun setFastingSeasonalEnabled(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.FASTING_SEASONAL_ENABLED] = enabled }
    }

    suspend fun setFastingTriggerMode(mode: String) {
        val safe = if (mode in setOf("AFTER_MAGHRIB", "AFTER_ISHA", "CUSTOM_HOUR")) mode else "AFTER_MAGHRIB"
        context.rafiqDataStore.edit { it[Keys.FASTING_TRIGGER_MODE] = safe }
    }

    suspend fun setFastingTriggerOffsetMinutes(minutes: Int) {
        context.rafiqDataStore.edit { it[Keys.FASTING_TRIGGER_OFFSET_MINUTES] = minutes.coerceIn(5, 180) }
    }

    suspend fun setFastingCustomTime(hour: Int, minute: Int) {
        context.rafiqDataStore.edit { prefs ->
            prefs[Keys.FASTING_CUSTOM_HOUR] = hour.coerceIn(17, 23)
            prefs[Keys.FASTING_CUSTOM_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSuhoorLeadMinutesBeforeFajr(minutes: Int) {
        context.rafiqDataStore.edit { it[Keys.SUHOOR_LEAD_MINUTES] = minutes.coerceIn(15, 120) }
    }

    suspend fun setPlayFastingVoiceWithNotification(enabled: Boolean) {
        context.rafiqDataStore.edit { it[Keys.FASTING_PLAY_VOICE] = enabled }
    }
}
