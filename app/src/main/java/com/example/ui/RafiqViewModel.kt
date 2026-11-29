package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.audio.AudioKind
import com.example.audio.AudioManifestState
import com.example.audio.AudioPlaybackUiState
import com.example.audio.AudioTrackEntry
import com.example.data.local.DatabaseMetaEntity
import com.example.data.repository.PrayerWithUserState
import com.example.data.settings.UserSettings
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.CityLocation
import com.example.domain.DailyPrayerSchedule
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.NextPrayerInfo
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.ReminderRuleResolver
import com.example.domain.formatDateKey
import com.example.scheduler.DevicePermissionStatus
import com.example.scheduler.PermissionStatusChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

data class HomeFardRow(
    val key: FardKey,
    val prayerId: String,
    val nameAr: String,
    val timeMillis: Long,
    val formattedTime: String,
    val isReminderEnabled: Boolean,
    val isNext: Boolean
)

data class HomeUiState(
    val cityName: String = BuiltInCities.defaultCity.nameAr,
    val countryName: String = BuiltInCities.defaultCity.countryAr,
    val useGps: Boolean = false,
    val hijriDateText: String = "",
    val gregorianDateText: String = "",
    val currentTimeText: String = "",
    val nextPrayerName: String = "",
    val nextPrayerId: String = FardKey.FAJR.prayerId,
    val nextPrayerTimeText: String = "",
    val nextPrayerIsTomorrow: Boolean = false,
    val countdownText: String = "00:00:00",
    val sunriseTimeText: String = "",
    val sunriseReminderEnabled: Boolean = false,
    val duhaWindowText: String = "",
    val lastThirdText: String = "",
    val fardRows: List<HomeFardRow> = emptyList(),
    val selectedMuezzinLabel: String = "",
    val hasVerifiedMuezzins: Boolean = false,
    val calculationMethodLabel: String = CalculationMethod.UMM_AL_QURA.labelAr
)

data class LibraryItemUi(
    val prayer: PrayerWithUserState,
    val ruleSummary: String,
    val displayTimeText: String?
)

data class LibraryUiState(
    val searchQuery: String = "",
    val selectedCategory: String = "all",
    val items: List<LibraryItemUi> = emptyList(),
    val totalCount: Int = 0
)

data class MyListItemUi(
    val prayer: PrayerWithUserState,
    val ruleSummary: String,
    val displayTimeText: String?
)

data class MyListUiState(
    val items: List<MyListItemUi> = emptyList(),
    val activeReminderCount: Int = 0
)

private data class ComputedSchedules(
    val dateKey: String,
    val today: DailyPrayerSchedule,
    val tomorrow: DailyPrayerSchedule,
    val timeZone: TimeZone
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class RafiqViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val engine = container.prayerTimeEngine
    private val prayerRepo = container.prayerRepository
    private val settingsRepo = container.settingsRepository
    private val audioManifestRepo = container.audioManifestRepository
    private val audioManager = container.audioManager
    private val scheduler = container.reminderScheduler

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _currentDateKey = MutableStateFlow(formatDateKey(Calendar.getInstance()))
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow("all")
    private val _permissionStatus = MutableStateFlow(PermissionStatusChecker.check(container.appContext))
    private val _scheduledCount = MutableStateFlow(0)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    val messages: SharedFlow<String> = _messages.asSharedFlow()
    val permissionStatus: StateFlow<DevicePermissionStatus> = _permissionStatus.asStateFlow()
    val scheduledCount: StateFlow<Int> = _scheduledCount.asStateFlow()
    val audioManifest: StateFlow<AudioManifestState> = audioManifestRepo.manifestState
    val audioPlayback: StateFlow<AudioPlaybackUiState> = audioManager.playbackState
    val databaseMeta: StateFlow<List<DatabaseMetaEntity>> = prayerRepo.allMeta
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userSettings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val allPrayers: StateFlow<List<PrayerWithUserState>> = prayerRepo.allPrayersWithState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Recomputes astronomical schedules ONLY when UserSettings or calendar dateKey changes,
     * NOT on every 1-second UI countdown tick.
     */
    private val computedSchedules: StateFlow<ComputedSchedules> = combine(
        userSettings,
        _currentDateKey
    ) { settings, dateKey ->
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val now = System.currentTimeMillis()
        val today = engine.calculateForMillis(
            now, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab, settings.adjustments,
            settings.highLatitudeRule, settings.ramadanIshaPlus30
        )
        val tomorrowCal = Calendar.getInstance(tz).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_MONTH, 1)
        }
        val tomorrow = engine.calculateForMillis(
            tomorrowCal.timeInMillis, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab, settings.adjustments,
            settings.highLatitudeRule, settings.ramadanIshaPlus30
        )
        ComputedSchedules(dateKey = dateKey, today = today, tomorrow = tomorrow, timeZone = tz)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        run {
            val s = UserSettings()
            val tz = TimeZone.getTimeZone(s.timeZoneId)
            val now = System.currentTimeMillis()
            val today = engine.calculateForMillis(
                now, s.latitude, s.longitude, tz, s.calculationMethod, s.asrMadhhab,
                s.adjustments, s.highLatitudeRule, s.ramadanIshaPlus30
            )
            val tom = engine.calculateForMillis(
                now + 86_400_000L, s.latitude, s.longitude, tz, s.calculationMethod, s.asrMadhhab,
                s.adjustments, s.highLatitudeRule, s.ramadanIshaPlus30
            )
            ComputedSchedules(today.dateKey, today, tom, tz)
        }
    )

    val homeUiState: StateFlow<HomeUiState> = combine(
        userSettings,
        computedSchedules,
        allPrayers,
        audioManifest,
        _nowMillis
    ) { settings, sched, prayers, manifest, now ->
        val tz = sched.timeZone
        val next: NextPrayerInfo = engine.resolveNextPrayer(now, sched.today, sched.tomorrow)
        val prayerMap = prayers.associateBy { it.record.id }

        val fardRows = sched.today.fiveFardEntries().map { (key, timeMs) ->
            val state = prayerMap[key.prayerId]
            HomeFardRow(
                key = key,
                prayerId = key.prayerId,
                nameAr = key.arabicName,
                timeMillis = timeMs,
                formattedTime = engine.formatTime(timeMs, tz, settings.use24HourFormat),
                isReminderEnabled = state?.isReminderEnabled ?: true,
                isNext = !next.isTomorrow && next.key == key
            )
        }

        val selectedMuezzin = manifest.findEffectiveMuezzin(settings.selectedMuezzinId)
        val muezzinLabel = when {
            !settings.adhanEnabled -> "الأذان متوقف"
            selectedMuezzin != null -> selectedMuezzin.displayName
            else -> "لم تُضف ملفات أذان بعد (صوت النظام)"
        }

        val sunriseStr = engine.formatTime(sched.today.sunriseMillis, tz, settings.use24HourFormat)
        val duhaStartStr = engine.formatTime(sched.today.duhaStartMillis, tz, settings.use24HourFormat)
        val duhaEndStr = engine.formatTime(sched.today.duhaEndMillis, tz, settings.use24HourFormat)

        HomeUiState(
            cityName = settings.cityName,
            countryName = settings.countryName,
            useGps = settings.useGpsLocation,
            hijriDateText = engine.formatHijriArabicDate(now, tz, settings.hijriAdjustmentDays),
            gregorianDateText = engine.formatGregorianArabicDate(now, tz),
            currentTimeText = engine.formatTime(now, tz, settings.use24HourFormat),
            nextPrayerName = next.displayName,
            nextPrayerId = next.prayerId,
            nextPrayerTimeText = engine.formatTime(next.triggerTimeMillis, tz, settings.use24HourFormat),
            nextPrayerIsTomorrow = next.isTomorrow,
            countdownText = engine.formatCountdown(next.triggerTimeMillis, now),
            sunriseTimeText = sunriseStr,
            sunriseReminderEnabled = settings.sunriseReminderEnabled,
            duhaWindowText = "$duhaStartStr – $duhaEndStr",
            lastThirdText = engine.formatTime(sched.today.lastThirdOfNightMillis, tz, settings.use24HourFormat),
            fardRows = fardRows,
            selectedMuezzinLabel = muezzinLabel,
            hasVerifiedMuezzins = manifest.muezzins.isNotEmpty(),
            calculationMethodLabel = settings.calculationMethod.labelAr
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private val searchedPrayers: StateFlow<List<PrayerWithUserState>> = _searchQuery
        .flatMapLatest { q -> prayerRepo.searchPrayersWithState(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val libraryUiState: StateFlow<LibraryUiState> = combine(
        _searchQuery,
        _selectedCategory,
        searchedPrayers,
        allPrayers,
        computedSchedules,
        userSettings
    ) { arr ->
        val query = arr[0] as String
        val category = arr[1] as String
        @Suppress("UNCHECKED_CAST")
        val searched = arr[2] as List<PrayerWithUserState>
        @Suppress("UNCHECKED_CAST")
        val all = arr[3] as List<PrayerWithUserState>
        val sched = arr[4] as ComputedSchedules
        val settings = arr[5] as UserSettings

        val filtered = if (category == "all") {
            searched
        } else {
            searched.filter { it.record.category == category }
        }

        val items = filtered.map { p ->
            LibraryItemUi(
                prayer = p,
                ruleSummary = ReminderRuleResolver.describeRule(
                    p.record, p.userState, engine, sched.today, sched.timeZone, settings.use24HourFormat
                ),
                displayTimeText = resolveDisplayTimeForPrayer(p, sched, settings)
            )
        }
        LibraryUiState(
            searchQuery = query,
            selectedCategory = category,
            items = items,
            totalCount = all.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    val myListUiState: StateFlow<MyListUiState> = combine(
        allPrayers,
        computedSchedules,
        userSettings
    ) { prayers, sched, settings ->
        val myItems = prayers
            .filter { it.isInMyList }
            .map { p ->
                MyListItemUi(
                    prayer = p,
                    ruleSummary = ReminderRuleResolver.describeRule(
                        p.record, p.userState, engine, sched.today, sched.timeZone, settings.use24HourFormat
                    ),
                    displayTimeText = resolveDisplayTimeForPrayer(p, sched, settings)
                )
            }
        MyListUiState(
            items = myItems,
            activeReminderCount = myItems.count { it.prayer.isReminderEnabled }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyListUiState())

    init {
        viewModelScope.launch {
            prayerRepo.ensureSeededFromAssets()
            audioManifestRepo.refresh()
            val report = scheduler.rescheduleAll()
            _scheduledCount.value = report.scheduledCount
        }
        startLightweightClockTicker()
    }

    private fun startLightweightClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                val tz = TimeZone.getTimeZone(userSettings.value.timeZoneId)
                val todayKey = formatDateKey(Calendar.getInstance(tz).apply { timeInMillis = now })
                if (todayKey != _currentDateKey.value) {
                    _currentDateKey.value = todayKey
                }
                delay(1_000L)
            }
        }
    }

    fun observePrayer(prayerId: String) = prayerRepo.observePrayerWithState(prayerId)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(category: String) {
        _selectedCategory.value = category
    }

    fun toggleFardReminder(prayerId: String, enabled: Boolean) {
        viewModelScope.launch {
            prayerRepo.setReminderEnabled(prayerId, enabled)
            rescheduleInternal()
        }
    }

    fun setInMyList(prayerId: String, inList: Boolean) {
        viewModelScope.launch {
            prayerRepo.setInMyList(prayerId, inList)
            rescheduleInternal()
        }
    }

    fun setReminderEnabled(prayerId: String, enabled: Boolean) {
        viewModelScope.launch {
            prayerRepo.setReminderEnabled(prayerId, enabled)
            rescheduleInternal()
        }
    }

    fun savePrayerReminderConfig(
        prayerId: String,
        isInMyList: Boolean,
        isReminderEnabled: Boolean,
        ruleType: String,
        linkedFardKey: String,
        offsetMinutes: Int,
        fixedHour: Int,
        fixedMinute: Int,
        selectedAudioId: String
    ) {
        viewModelScope.launch {
            prayerRepo.saveReminderConfig(
                prayerId = prayerId,
                isInMyList = isInMyList,
                isReminderEnabled = isReminderEnabled,
                ruleType = ruleType,
                linkedFardKey = linkedFardKey,
                offsetMinutes = offsetMinutes,
                fixedHour = fixedHour,
                fixedMinute = fixedMinute,
                selectedAudioId = selectedAudioId
            )
            rescheduleInternal()
            _messages.tryEmit("تم حفظ إعدادات التذكير وتحديث الجدولة")
        }
    }

    fun selectCity(city: CityLocation) {
        viewModelScope.launch {
            settingsRepo.selectCity(city, fromGps = false)
            rescheduleInternal()
            _messages.tryEmit("تم تحديث المدينة إلى ${city.nameAr}")
        }
    }

    @SuppressLint("MissingPermission")
    fun detectLocationFromDevice() {
        viewModelScope.launch {
            val status = PermissionStatusChecker.check(container.appContext)
            _permissionStatus.value = status
            if (!status.hasCoarseLocation) {
                _messages.tryEmit("لم يُمنح إذن الموقع؛ تم الإبقاء على المدينة المحفوظة")
                return@launch
            }
            val lm = container.appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = lm?.getProviders(true).orEmpty()
            var bestLoc: android.location.Location? = null
            for (provider in providers) {
                val loc = runCatching { lm?.getLastKnownLocation(provider) }.getOrNull() ?: continue
                if (bestLoc == null || loc.accuracy < bestLoc.accuracy) {
                    bestLoc = loc
                }
            }
            if (bestLoc != null) {
                val nearest = BuiltInCities.findNearest(bestLoc.latitude, bestLoc.longitude)
                val deviceTz = TimeZone.getDefault().id
                settingsRepo.setGpsCoordinates(
                    latitude = bestLoc.latitude,
                    longitude = bestLoc.longitude,
                    nearestCity = nearest,
                    timeZoneId = deviceTz
                )
                rescheduleInternal()
                _messages.tryEmit("تم تحديث الموقع تلقائياً (أقرب مدينة: ${nearest.nameAr})")
            } else {
                _messages.tryEmit("تعذر تحديد الإحداثيات حالياً؛ تم الإبقاء على المدينة المحفوظة")
            }
        }
    }

    fun setCalculationMethod(method: CalculationMethod) {
        viewModelScope.launch {
            settingsRepo.setCalculationMethod(method)
            rescheduleInternal()
            _messages.tryEmit("تم اعتماد طريقة الحساب: ${method.labelAr}")
        }
    }

    fun setAsrMadhhab(madhhab: AsrMadhhab) {
        viewModelScope.launch {
            settingsRepo.setAsrMadhhab(madhhab)
            rescheduleInternal()
            _messages.tryEmit("تم تحديث حساب العصر إلى ${madhhab.labelAr}")
        }
    }

    fun setMinuteAdjustments(adjustments: PrayerMinuteAdjustments) {
        viewModelScope.launch {
            settingsRepo.setMinuteAdjustments(adjustments)
            rescheduleInternal()
            _messages.tryEmit("تم حفظ فروق الدقائق وتحديث المواقيت")
        }
    }

    fun setHighLatitudeRule(rule: HighLatitudeRule) {
        viewModelScope.launch {
            settingsRepo.setHighLatitudeRule(rule)
            rescheduleInternal()
            _messages.tryEmit("تم تحديث قاعدة خطوط العرض العليا: ${rule.labelAr}")
        }
    }

    fun setRamadanIshaPlus30(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setRamadanIshaPlus30(enabled)
            rescheduleInternal()
            _messages.tryEmit(
                if (enabled) "تم تفعيل زيادة عشاء رمضان (+30 دقيقة لأم القرى)"
                else "تم إيقاف زيادة عشاء رمضان"
            )
        }
    }

    fun scheduleLiveTestAlarm(isFard: Boolean) {
        viewModelScope.launch {
            scheduler.scheduleLiveTestAlarm(isFard = isFard, delaySeconds = 5)
            val msg = if (isFard) {
                "تمت جدولة منبه اختبار فريضة بعد 5 ثوانٍ عبر AlarmManager (الإعلان ← الأذان ← الدعاء)"
            } else {
                "تمت جدولة منبه اختبار سنة بعد 5 ثوانٍ عبر AlarmManager (الإعلان فقط دون أذان)"
            }
            _messages.tryEmit(msg)
        }
    }

    fun selectMuezzin(muezzinId: String) {
        viewModelScope.launch {
            settingsRepo.setSelectedMuezzinId(muezzinId)
            _messages.tryEmit("تم حفظ اختيار المؤذن")
        }
    }

    fun setAdhanEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAdhanEnabled(enabled)
        }
    }

    fun setAnnouncementsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAnnouncementsEnabled(enabled)
        }
    }

    fun setPostAdhanDuaEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setPostAdhanDuaEnabled(enabled)
        }
    }

    fun setSunriseReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setSunriseReminderEnabled(enabled)
            rescheduleInternal()
            _messages.tryEmit(
                if (enabled) "تم تفعيل تنبيه وقت الشروق" else "تم إيقاف تنبيه وقت الشروق"
            )
        }
    }

    fun previewAudio(track: AudioTrackEntry) {
        audioManager.previewTrack(track)
    }

    fun stopAudio() {
        audioManager.stop()
    }

    fun importAudioFromUri(uri: Uri, displayName: String, kind: AudioKind, targetPrayerId: String) {
        viewModelScope.launch {
            val res = audioManifestRepo.importLocalAudio(uri, displayName, kind, targetPrayerId)
            res.onSuccess { entry ->
                if (kind == AudioKind.ADHAN && userSettings.value.selectedMuezzinId.isBlank()) {
                    settingsRepo.setSelectedMuezzinId(entry.id)
                }
                _messages.tryEmit("تمت إضافة التسجيل الصوتي بنجاح: ${entry.displayName}")
            }.onFailure { err ->
                _messages.tryEmit("تعذر استيراد الملف الصوتي: ${err.message}")
            }
        }
    }

    fun removeImportedAudio(trackId: String) {
        viewModelScope.launch {
            audioManager.stop()
            audioManifestRepo.removeImportedAudio(trackId)
            if (userSettings.value.selectedMuezzinId == trackId) {
                settingsRepo.setSelectedMuezzinId("")
            }
            _messages.tryEmit("تمت إزالة التسجيل الصوتي")
        }
    }

    fun importCustomDatabaseFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val jsonText = container.appContext.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: error("تعذر قراءة الملف المختار")
                val report = prayerRepo.importFromJsonString(jsonText, seedInitialDefaults = false)
                settingsRepo.setDatabaseSourceLabel("قاعدة مخصصة مستوردة (${report.recordCount} سجل)")
                rescheduleInternal()
                _messages.tryEmit("تم استيراد ${report.recordCount} سجلاً و${report.synonymCount} مرادفاً بنجاح")
            }.onFailure { err ->
                _messages.tryEmit("فشل استيراد ملف JSON: ${err.message}")
            }
        }
    }

    fun setUse24Hour(use24: Boolean) {
        viewModelScope.launch {
            settingsRepo.setUse24HourFormat(use24)
            rescheduleInternal()
        }
    }

    fun setHijriAdjustment(days: Int) {
        viewModelScope.launch {
            settingsRepo.setHijriAdjustmentDays(days)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setDarkThemeEnabled(enabled)
        }
    }

    fun refreshPermissionsAndReschedule() {
        viewModelScope.launch {
            _permissionStatus.value = PermissionStatusChecker.check(container.appContext)
            val report = rescheduleInternal()
            val modeText = if (report.usedExactAlarms) "منبه دقيق" else "منبه قياسي"
            _messages.tryEmit("تمت جدولة ${report.scheduledCount} تنبيهات ($modeText)")
        }
    }

    fun refreshPermissionStatus() {
        _permissionStatus.value = PermissionStatusChecker.check(container.appContext)
    }

    private suspend fun rescheduleInternal() = scheduler.rescheduleAll().also {
        _scheduledCount.value = it.scheduledCount
    }

    private fun resolveDisplayTimeForPrayer(
        p: PrayerWithUserState,
        sched: ComputedSchedules,
        settings: UserSettings
    ): String? {
        val tz = sched.timeZone
        val key = FardKey.fromId(p.userState.linkedFardKey.ifBlank { p.record.linkedFardKey })
        return when {
            p.isFardDaily && key != null ->
                engine.formatTime(sched.today.millisForFard(key), tz, settings.use24HourFormat)
            p.userState.reminderRuleType == ReminderRuleResolver.RULE_RELATIVE_TO_FARD && key != null ->
                engine.formatTime(
                    sched.today.millisForFard(key) + p.userState.offsetMinutes * 60_000L,
                    tz,
                    settings.use24HourFormat
                )
            p.record.scheduleCapability == "DUHA_WINDOW" ->
                engine.formatTime(
                    (sched.today.duhaStartMillis + p.userState.offsetMinutes.coerceAtLeast(0) * 60_000L)
                        .coerceAtMost(sched.today.duhaEndMillis),
                    tz,
                    settings.use24HourFormat
                )
            p.record.scheduleCapability == "LAST_THIRD_OR_CUSTOM" &&
                p.userState.reminderRuleType == ReminderRuleResolver.RULE_LAST_THIRD ->
                engine.formatTime(sched.today.lastThirdOfNightMillis, tz, settings.use24HourFormat)
            p.record.scheduleCapability == "WEEKLY_FRIDAY" ->
                engine.formatTime(sched.today.dhuhrMillis, tz, settings.use24HourFormat)
            p.userState.reminderRuleType == ReminderRuleResolver.RULE_FIXED_TIME && p.isReminderEnabled -> {
                val cal = Calendar.getInstance(tz).apply {
                    set(Calendar.HOUR_OF_DAY, p.userState.fixedHour)
                    set(Calendar.MINUTE, p.userState.fixedMinute)
                }
                engine.formatTime(cal.timeInMillis, tz, settings.use24HourFormat)
            }
            else -> null
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.stop()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RafiqViewModel(container) as T
        }
    }
}
