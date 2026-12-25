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
import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceReminderCatalogState
import com.example.audio.VoiceReminderClip
import com.example.audio.VoiceReminderUiState
import com.example.data.local.DatabaseMetaEntity
import com.example.data.repository.PrayerWithUserState
import com.example.data.settings.UserSettings
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.CityLocation
import com.example.domain.DailyPrayerSchedule
import com.example.domain.DetailedLocationResolver
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.IqamahDurations
import com.example.domain.IqamahPhase
import com.example.domain.IqamahUiState
import com.example.domain.LocationProfile
import com.example.domain.LocationSource
import com.example.domain.NextPrayerInfo
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.ReminderRuleResolver
import com.example.domain.VoiceReminderPolicy
import com.example.domain.formatDateKey
import com.example.scheduler.DevicePermissionStatus
import com.example.scheduler.PermissionStatusChecker
import com.example.scheduler.VoiceReminderKeeperService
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
import java.util.Locale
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
    val userName: String = "",
    val cityName: String = BuiltInCities.defaultCity.nameAr,
    val countryName: String = BuiltInCities.defaultCity.countryAr,
    val useGps: Boolean = false,
    val locationSource: LocationSource = LocationSource.CITY_DATABASE,
    val locationSourceLabel: String = LocationSource.CITY_DATABASE.labelAr,
    val timeZoneId: String = BuiltInCities.defaultCity.timeZoneId,
    val latitude: Double = BuiltInCities.defaultCity.latitude,
    val longitude: Double = BuiltInCities.defaultCity.longitude,
    val hijriDateText: String = "",
    val gregorianDateText: String = "",
    val currentTimeText: String = "",
    val nextPrayerName: String = "",
    val nextPrayerId: String = FardKey.FAJR.prayerId,
    val nextPrayerTimeText: String = "",
    val nextPrayerTargetMillis: Long = 0L,
    val nextPrayerIsTomorrow: Boolean = false,
    val countdownText: String = "00:00:00",
    val sunriseTimeText: String = "",
    val ishraqTimeText: String = "",
    val ishraqOffsetMinutes: Int = 15,
    val sunriseReminderEnabled: Boolean = false,
    val duhaWindowText: String = "",
    val middleOfNightText: String = "",
    val lastThirdText: String = "",
    val qiblaDegrees: Double = 0.0,
    val qiblaDirectionText: String = "",
    val iqamahState: IqamahUiState = IqamahUiState(),
    val todaySchedule: DailyPrayerSchedule? = null,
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

data class UndoBannerEvent(
    val message: String,
    val actionLabel: String = "تراجع",
    val onUndo: () -> Unit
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
    private val voiceReminderRepo = container.voiceReminderRepository
    private val audioManager = container.audioManager
    private val scheduler = container.reminderScheduler
    private val voiceReminderScheduler = container.voiceReminderScheduler

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _currentDateKey = MutableStateFlow(
        formatDateKey(Calendar.getInstance(TimeZone.getTimeZone(BuiltInCities.defaultCity.timeZoneId)))
    )
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow("all")
    private val _permissionStatus = MutableStateFlow(PermissionStatusChecker.check(container.appContext))
    private val _scheduledCount = MutableStateFlow(0)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val _undoEvents = MutableSharedFlow<UndoBannerEvent>(extraBufferCapacity = 8)
    private var lastTriggeredIqamahDedupKey: String = ""

    val messages: SharedFlow<String> = _messages.asSharedFlow()
    val undoEvents: SharedFlow<UndoBannerEvent> = _undoEvents.asSharedFlow()
    val permissionStatus: StateFlow<DevicePermissionStatus> = _permissionStatus.asStateFlow()
    val scheduledCount: StateFlow<Int> = _scheduledCount.asStateFlow()
    val audioManifest: StateFlow<AudioManifestState> = audioManifestRepo.manifestState
    val voiceReminderCatalog: StateFlow<VoiceReminderCatalogState> = voiceReminderRepo.catalogState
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
            epochMillis = now,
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
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = now,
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
        ComputedSchedules(dateKey = dateKey, today = today, tomorrow = tomorrow, timeZone = tz)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        run {
            val s = UserSettings()
            val tz = TimeZone.getTimeZone(s.timeZoneId)
            val now = System.currentTimeMillis()
            val today = engine.calculateForMillis(
                epochMillis = now,
                latitude = s.latitude,
                longitude = s.longitude,
                timeZone = tz,
                method = s.calculationMethod,
                madhhab = s.asrMadhhab,
                adjustments = s.adjustments,
                highLatitudeRule = s.highLatitudeRule,
                ramadanIshaPlus30 = s.ramadanIshaPlus30,
                ishraqOffsetMinutes = s.ishraqOffsetMinutes,
                locationId = s.cityId
            )
            val tom = engine.calculateNextLocalDaySchedule(
                epochMillis = now,
                latitude = s.latitude,
                longitude = s.longitude,
                timeZone = tz,
                method = s.calculationMethod,
                madhhab = s.asrMadhhab,
                adjustments = s.adjustments,
                highLatitudeRule = s.highLatitudeRule,
                ramadanIshaPlus30 = s.ramadanIshaPlus30,
                ishraqOffsetMinutes = s.ishraqOffsetMinutes,
                locationId = s.cityId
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
        val ishraqStr = engine.formatTime(sched.today.ishraqMillis, tz, settings.use24HourFormat)
        val duhaStartStr = engine.formatTime(sched.today.duhaStartMillis, tz, settings.use24HourFormat)
        val duhaEndStr = engine.formatTime(sched.today.duhaEndMillis, tz, settings.use24HourFormat)
        val middleNightStr = engine.formatTime(sched.today.middleOfNightMillis, tz, settings.use24HourFormat)
        val lastThirdStr = engine.formatTime(sched.today.lastThirdOfNightMillis, tz, settings.use24HourFormat)

        val iqamahState = engine.resolveIqamahState(
            nowMillis = now,
            today = sched.today,
            iqamahDurations = settings.iqamahDurations,
            iqamahEnabled = settings.iqamahEnabled
        )

        val qiblaDeg = sched.today.qiblaDirectionDegrees
        val qiblaText = String.format(Locale.US, "%.1f° من الشمال الحقيقي", qiblaDeg)

        HomeUiState(
            userName = settings.userName,
            cityName = settings.cityName,
            countryName = settings.countryName,
            useGps = settings.useGpsLocation,
            locationSource = settings.locationSource,
            locationSourceLabel = settings.locationSource.labelAr,
            timeZoneId = settings.timeZoneId,
            latitude = settings.latitude,
            longitude = settings.longitude,
            hijriDateText = engine.formatHijriArabicDate(now, tz, settings.hijriAdjustmentDays),
            gregorianDateText = engine.formatGregorianArabicDate(now, tz),
            currentTimeText = engine.formatTime(now, tz, settings.use24HourFormat),
            nextPrayerName = next.displayName,
            nextPrayerId = next.prayerId,
            nextPrayerTimeText = engine.formatTime(next.triggerTimeMillis, tz, settings.use24HourFormat),
            nextPrayerTargetMillis = next.triggerTimeMillis,
            nextPrayerIsTomorrow = next.isTomorrow,
            countdownText = engine.formatCountdown(next.triggerTimeMillis, now),
            sunriseTimeText = sunriseStr,
            ishraqTimeText = ishraqStr,
            ishraqOffsetMinutes = settings.ishraqOffsetMinutes,
            sunriseReminderEnabled = settings.sunriseReminderEnabled,
            duhaWindowText = "$duhaStartStr – $duhaEndStr",
            middleOfNightText = middleNightStr,
            lastThirdText = lastThirdStr,
            qiblaDegrees = qiblaDeg,
            qiblaDirectionText = qiblaText,
            iqamahState = iqamahState,
            todaySchedule = sched.today,
            fardRows = fardRows,
            selectedMuezzinLabel = muezzinLabel,
            hasVerifiedMuezzins = manifest.muezzins.isNotEmpty(),
            calculationMethodLabel = settings.calculationMethod.labelAr
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    val voiceReminderUiState: StateFlow<VoiceReminderUiState> = combine(
        userSettings,
        computedSchedules,
        voiceReminderCatalog,
        voiceReminderScheduler.nextTriggerMillis,
        _nowMillis
    ) { settings, sched, catalog, scheduledMs, now ->
        val guardEval = VoiceReminderPolicy.evaluateTimeGuard(
            epochMillis = now,
            todaySchedule = sched.today,
            tomorrowSchedule = sched.tomorrow,
            timeZone = sched.timeZone,
            quietHoursEnabled = settings.voiceReminderQuietHoursEnabled,
            quietStartHour = settings.voiceReminderQuietStartHour,
            quietEndHour = settings.voiceReminderQuietEndHour
        )
        val effectiveNextMs = if (settings.voiceRemindersEnabled) {
            if (scheduledMs > now) {
                scheduledMs
            } else {
                VoiceReminderPolicy.computeNextSafeTriggerMillis(
                    nowMillis = now,
                    intervalMinutes = settings.voiceReminderIntervalMinutes,
                    todaySchedule = sched.today,
                    tomorrowSchedule = sched.tomorrow,
                    timeZone = sched.timeZone,
                    quietHoursEnabled = settings.voiceReminderQuietHoursEnabled,
                    quietStartHour = settings.voiceReminderQuietStartHour,
                    quietEndHour = settings.voiceReminderQuietEndHour
                )
            }
        } else {
            0L
        }
        val nextText = if (effectiveNextMs > 0L) {
            engine.formatTime(effectiveNextMs, sched.timeZone, settings.use24HourFormat)
        } else {
            ""
        }
        VoiceReminderUiState(
            enabled = settings.voiceRemindersEnabled,
            screenUnlockEnabled = settings.voiceReminderScreenUnlockEnabled,
            backgroundKeeperEnabled = settings.voiceReminderBackgroundKeeperEnabled,
            intervalMinutes = settings.voiceReminderIntervalMinutes,
            quietHoursEnabled = settings.voiceReminderQuietHoursEnabled,
            quietStartHour = settings.voiceReminderQuietStartHour,
            quietEndHour = settings.voiceReminderQuietEndHour,
            onlyWhenScreenOn = settings.voiceReminderOnlyWhenScreenOn,
            catalog = catalog,
            currentGuardStatus = guardEval,
            nextSafeTriggerText = nextText,
            nextSafeTriggerMillis = effectiveNextMs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VoiceReminderUiState())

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
            settingsRepo.ensureDefaultVoiceRemindersActivated()
            prayerRepo.ensureSeededFromAssets()
            audioManifestRepo.refresh()
            voiceReminderRepo.refresh()
            val report = scheduler.rescheduleAll()
            _scheduledCount.value = report.scheduledCount
            voiceReminderScheduler.ensureActiveSchedule()
            VoiceReminderKeeperService.syncWithSettings(
                context = container.appContext,
                settings = settingsRepo.getSettingsOnce()
            )
        }
        startLightweightClockTicker()
    }

    private fun startLightweightClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val prevNow = _nowMillis.value
                val currentHome = homeUiState.value
                val minuteChanged = (now / 60_000L) != (prevNow / 60_000L)
                val targetReached = currentHome.nextPrayerTargetMillis in 1..now
                val iqamahActive = currentHome.iqamahState.isVisibleOnHome

                // Anti-Jank: Only emit _nowMillis to trigger StateFlow combine when minute changes,
                // prayer boundary is reached, or Iqamah countdown banner is actively visible.
                // Per-second next-prayer countdown is isolated inside IsolatedCountdownTicker!
                if (minuteChanged || targetReached || iqamahActive) {
                    _nowMillis.value = now
                }

                val currentSettings = userSettings.value
                val tz = TimeZone.getTimeZone(currentSettings.timeZoneId)
                val todayKey = formatDateKey(Calendar.getInstance(tz).apply { timeInMillis = now })
                if (todayKey != _currentDateKey.value) {
                    _currentDateKey.value = todayKey
                }

                // Trigger Iqamah completion sound outside pure Flow combine transformation (once per dedupKey)
                val iqamah = homeUiState.value.iqamahState
                if (iqamah.phase == IqamahPhase.IQAMAH_TIME_REACHED &&
                    currentSettings.iqamahSoundEnabled &&
                    iqamah.dedupKey.isNotBlank() &&
                    iqamah.dedupKey != lastTriggeredIqamahDedupKey &&
                    !audioManager.isPlayingPrayerAlert()
                ) {
                    lastTriggeredIqamahDedupKey = iqamah.dedupKey
                    val manifest = audioManifest.value
                    val iqamahTrack = manifest.announcements.firstOrNull { it.id == "ann_general_sunnah" }
                        ?: manifest.announcements.firstOrNull()
                    if (iqamahTrack != null) {
                        audioManager.playPrayerAlertSequence(
                            isFard = false,
                            announcementsEnabled = true,
                            adhanEnabled = false,
                            postAdhanDuaEnabled = false,
                            announcementTrack = iqamahTrack,
                            adhanTrack = null,
                            postAdhanDuaTrack = null
                        )
                    }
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
            val existing = prayerRepo.getPrayerWithStateOnce(prayerId)
            prayerRepo.setReminderEnabled(prayerId, enabled)
            rescheduleInternal()
            val label = existing?.record?.name ?: "الصلاة"
            if (!enabled) {
                _undoEvents.tryEmit(
                    UndoBannerEvent(
                        message = "تم إيقاف تنبيه $label مؤقتاً",
                        onUndo = { setReminderEnabled(prayerId, true) }
                    )
                )
            } else {
                _messages.tryEmit("تم تفعيل تنبيه $label وتحديث الجدولة")
            }
        }
    }

    fun setInMyList(prayerId: String, inList: Boolean) {
        if (!inList) {
            removeFromMyListWithUndo(prayerId)
            return
        }
        viewModelScope.launch {
            val existing = prayerRepo.getPrayerWithStateOnce(prayerId)
            prayerRepo.setInMyList(prayerId, true)
            rescheduleInternal()
            val label = existing?.record?.name ?: "الصلاة"
            _messages.tryEmit("تمت إضافة $label إلى قائمتي")
        }
    }

    fun removeFromMyListWithUndo(prayerId: String) {
        viewModelScope.launch {
            val existing = prayerRepo.getPrayerWithStateOnce(prayerId) ?: return@launch
            val wasReminderEnabled = existing.isReminderEnabled
            val wasInMyList = existing.isInMyList
            prayerRepo.setInMyList(prayerId, false)
            rescheduleInternal()
            if (wasInMyList) {
                _undoEvents.tryEmit(
                    UndoBannerEvent(
                        message = "تمت إزالة ${existing.record.name} من قائمتي",
                        onUndo = {
                            viewModelScope.launch {
                                prayerRepo.setInMyList(prayerId, true)
                                if (wasReminderEnabled) {
                                    prayerRepo.setReminderEnabled(prayerId, true)
                                }
                                rescheduleInternal()
                            }
                        }
                    )
                )
            }
        }
    }

    fun setReminderEnabled(prayerId: String, enabled: Boolean) {
        viewModelScope.launch {
            val existing = prayerRepo.getPrayerWithStateOnce(prayerId)
            prayerRepo.setReminderEnabled(prayerId, enabled)
            rescheduleInternal()
            val label = existing?.record?.name ?: "الصلاة"
            if (!enabled) {
                _undoEvents.tryEmit(
                    UndoBannerEvent(
                        message = "تم إيقاف تنبيه $label مؤقتاً",
                        onUndo = { setReminderEnabled(prayerId, true) }
                    )
                )
            } else {
                _messages.tryEmit("تم تفعيل تنبيه $label وتحديث الجدولة")
            }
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

    fun setUserName(name: String) {
        viewModelScope.launch {
            val clean = name.trim()
            settingsRepo.setUserName(clean)
            if (clean.isNotBlank()) {
                _messages.tryEmit("مرحباً يا $clean — تم حفظ اسمك في ذاكرة التطبيق")
            }
        }
    }

    fun selectCity(city: CityLocation) {
        viewModelScope.launch {
            settingsRepo.selectCity(city, fromGps = false)
            rescheduleInternal()
            _messages.tryEmit("تم تحديث المدينة إلى ${city.nameAr} (${city.timeZoneId})")
        }
    }

    fun setManualLocation(
        nameAr: String,
        countryAr: String,
        latitude: Double,
        longitude: Double,
        timeZoneId: String
    ) {
        viewModelScope.launch {
            if (!LocationProfile.isValidCoordinates(latitude, longitude)) {
                _messages.tryEmit("إحداثيات غير صالحة: يجب أن يكون خط العرض بين -90 و 90 وخط الطول بين -180 و 180")
                return@launch
            }
            val ok = settingsRepo.setManualLocation(nameAr, countryAr, latitude, longitude, timeZoneId)
            if (ok) {
                rescheduleInternal()
                _messages.tryEmit("تم تثبيت الموقع اليدوي ($nameAr) والمنطقة الزمنية ($timeZoneId)")
            }
        }
    }

    private var detectLocationJob: kotlinx.coroutines.Job? = null

    @SuppressLint("MissingPermission")
    fun detectLocationFromDevice(afterSettingsResolution: Boolean = false) {
        detectLocationJob?.cancel()
        detectLocationJob = viewModelScope.launch {
            val status = PermissionStatusChecker.check(container.appContext)
            _permissionStatus.value = status
            if (!status.hasCoarseLocation && !status.hasFineLocation) {
                _messages.tryEmit("لم يُمنح إذن الموقع؛ يرجى السماح بإذن الموقع لتحديد موقعك التفصيلي")
                return@launch
            }
            _messages.tryEmit("جارٍ تحديد موقعك الدقيق عبر GPS والشبكة...")
            val resolved = DetailedLocationResolver.resolveLiveLocation(
                context = container.appContext,
                afterSettingsResolution = afterSettingsResolution
            )
            if (resolved != null && LocationProfile.isValidCoordinates(resolved.latitude, resolved.longitude)) {
                settingsRepo.setGpsCoordinates(
                    latitude = resolved.latitude,
                    longitude = resolved.longitude,
                    nearestCity = resolved.nearestBuiltInCity,
                    timeZoneId = resolved.timeZoneId,
                    detailedCityNameAr = resolved.detailedAreaNameAr,
                    detailedCountryNameAr = resolved.countryNameAr
                )
                rescheduleInternal()
                _messages.tryEmit("تم تحديد موقعك الدقيق: ${resolved.detailedAreaNameAr} — ${resolved.countryNameAr}")
            } else {
                val servicesEnabled = DetailedLocationResolver.isLocationServicesEnabled(container.appContext)
                if (!servicesEnabled) {
                    _messages.tryEmit("خدمة الموقع (GPS) مغلقة في الهاتف؛ يرجى تشغيلها ثم المحاولة")
                } else {
                    _messages.tryEmit("تعذر التقاط إشارة الموقع داخل المكان الحالي؛ يرجى الاقتراب من نافذة أو تفعيل دقة الموقع أو اختيار مدينتك من القائمة")
                }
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

    fun setIshraqOffsetMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setIshraqOffsetMinutes(minutes)
            rescheduleInternal()
            _messages.tryEmit("تم ضبط وقت صلاة الإشراق بعد الشروق بـ $minutes دقيقة")
        }
    }

    fun setIqamahEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setIqamahEnabled(enabled)
            _messages.tryEmit(if (enabled) "تم تفعيل شريط العد التنازلي للإقامة" else "تم إيقاف شريط الإقامة")
        }
    }

    fun setIqamahSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setIqamahSoundEnabled(enabled)
            _messages.tryEmit(
                if (enabled) "تم تفعيل صوت (حان الآن موعد إقامة الصلاة) عند اكتمال الانتظار"
                else "تم إيقاف صوت تنبيه الإقامة"
            )
        }
    }

    fun setIqamahDurations(durations: IqamahDurations) {
        viewModelScope.launch {
            settingsRepo.setIqamahDurations(durations)
            _messages.tryEmit("تم حفظ مدد انتظار الإقامة للصلوات الخمس")
        }
    }

    fun previewIqamahSound() {
        val track = audioManifest.value.announcements.firstOrNull { it.id == "ann_general_sunnah" }
            ?: audioManifest.value.announcements.firstOrNull()
        if (track != null) {
            audioManager.previewTrack(track)
            _messages.tryEmit("جارٍ معاينة صوت تنبيه الإقامة: ${track.displayName}")
        } else {
            _messages.tryEmit("ملف صوت الإقامة غير متوفر")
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
                if (enabled) "تم تفعيل تنبيه وقت صلاة الإشراق" else "تم إيقاف تنبيه صلاة الإشراق"
            )
        }
    }

    fun previewAudio(track: AudioTrackEntry) {
        audioManager.previewTrack(track)
    }

    fun previewVoiceReminderClip(clip: VoiceReminderClip) {
        audioManager.previewTrack(clip.toAudioTrackEntry())
    }

    fun setVoiceRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVoiceRemindersEnabled(enabled)
            val nextMs = voiceReminderScheduler.reschedule()
            val settings = settingsRepo.getSettingsOnce()
            VoiceReminderKeeperService.syncWithSettings(container.appContext, settings)
            if (enabled) {
                val tz = TimeZone.getTimeZone(settings.timeZoneId)
                val formatted = if (nextMs > 0L) engine.formatTime(nextMs, tz, settings.use24HourFormat) else ""
                _messages.tryEmit(
                    if (formatted.isNotBlank()) {
                        "تم تفعيل التذكير الصوتي التلقائي (الموعد الآمن القادم: $formatted)"
                    } else {
                        "تم تفعيل التذكير الصوتي التلقائي"
                    }
                )
                testVoiceReminderNow()
            } else {
                _messages.tryEmit("تم إيقاف التذكير الصوتي التلقائي وإلغاء مواعيده")
            }
        }
    }

    fun setVoiceReminderIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderIntervalMinutes(minutes)
            voiceReminderScheduler.reschedule()
            val label = when (minutes) {
                60 -> "كل ساعة"
                120 -> "كل ساعتين"
                180 -> "كل 3 ساعات"
                else -> "كل $minutes دقيقة"
            }
            _messages.tryEmit("تم تحديث وتيرة التذكير الصوتي إلى: $label")
        }
    }

    fun setVoiceReminderQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderQuietHoursEnabled(enabled)
            voiceReminderScheduler.reschedule()
            _messages.tryEmit(
                if (enabled) "تم تفعيل فترة الهدوء الليلي" else "تم إيقاف فترة الهدوء الليلي"
            )
        }
    }

    fun setVoiceReminderQuietHours(startHour: Int, endHour: Int) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderQuietHours(startHour, endHour)
            voiceReminderScheduler.reschedule()
            _messages.tryEmit(
                "تم ضبط الهدوء الليلي من ${VoiceReminderPolicy.formatArabicHour(startHour)} حتى ${VoiceReminderPolicy.formatArabicHour(endHour)}"
            )
        }
    }

    fun setVoiceReminderScreenUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderScreenUnlockEnabled(enabled)
            VoiceReminderKeeperService.syncWithSettings(
                context = container.appContext,
                settings = settingsRepo.getSettingsOnce()
            )
            _messages.tryEmit(
                if (enabled) "تم تفعيل الصلاة على النبي ﷺ عند فتح شاشة القفل (بفاصل دقيقتين)"
                else "تم إيقاف التذكير عند فتح شاشة القفل"
            )
        }
    }

    fun setVoiceReminderBackgroundKeeperEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderBackgroundKeeperEnabled(enabled)
            val updated = settingsRepo.getSettingsOnce()
            VoiceReminderKeeperService.syncWithSettings(container.appContext, updated)
            _messages.tryEmit(
                if (enabled) "تم تفعيل الحارس الخلفي الخفيف لدقة التذكيرات وفتح شاشة القفل"
                else "تم إيقاف الحارس الخلفي الخفيف"
            )
        }
    }

    fun completeOnboardingTour() {
        viewModelScope.launch {
            settingsRepo.setHasCompletedOnboardingTour(true)
        }
    }

    fun resetOnboardingTour() {
        viewModelScope.launch {
            settingsRepo.setHasCompletedOnboardingTour(false)
        }
    }

    fun completePermissionsOnboarding() {
        viewModelScope.launch {
            settingsRepo.setHasCompletedPermissionsOnboarding(true)
            com.example.scheduler.AlarmWatchdogWorker.schedulePeriodic(container.appContext)
            rescheduleInternal()
        }
    }

    fun setManualPermissionStepConfirmed(stepId: String, confirmed: Boolean) {
        viewModelScope.launch {
            settingsRepo.setManualPermissionStepConfirmed(stepId, confirmed)
        }
    }

    fun setVoiceReminderOnlyWhenScreenOn(onlyWhenScreenOn: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVoiceReminderOnlyWhenScreenOn(onlyWhenScreenOn)
            _messages.tryEmit(
                if (onlyWhenScreenOn) "سيعمل التذكير الصوتي فقط أثناء استخدام الهاتف"
                else "سيعمل التذكير الصوتي بالخلفية مع احترام الوضع الصامت"
            )
        }
    }

    fun testVoiceReminderNow() {
        viewModelScope.launch {
            val catalog = voiceReminderRepo.refresh()
            val guardState = voiceReminderUiState.value.currentGuardStatus
            if (!catalog.hasVerifiedClips) {
                val guardInfo = when (guardState.reason) {
                    VoiceGuardBlockReason.PRAYER_GUARD_WINDOW ->
                        "حارس الصلاة نشط الآن (${guardState.blockingPrayerNameAr})"
                    VoiceGuardBlockReason.NIGHT_QUIET_HOURS ->
                        "فترة الهدوء الليلي نشطة الآن"
                    else ->
                        "الوقت الحالي آمن للتشغيل"
                }
                _messages.tryEmit("النظام جاهز ($guardInfo) — أرسل تسجيلاتك الصوتية ليتم دمجها وتشغيلها تلقائياً")
                return@launch
            }
            val now = System.currentTimeMillis()
            val settings = settingsRepo.getSettingsOnce()
            val clip = voiceReminderScheduler.selectContextualClipForMoment(
                nowMillis = now,
                isScreenUnlock = false
            ) ?: voiceReminderRepo.pickNextClip(settings.lastPlayedVoiceClipId) ?: return@launch

            voiceReminderScheduler.recordReminderPlayed(clip.id, now)
            val categoryTitle = if (clip.id in com.example.domain.HijriFastingEngine.FASTING_CLIP_IDS) {
                "تذكير بصيام النافلة"
            } else {
                clip.timeContext.labelAr
            }
            container.notificationHelper.showVoiceReminderBanner(
                clipTitle = clip.titleAr,
                categoryLabel = categoryTitle,
                timeoutMs = 0L
            )
            val played = audioManager.playVoiceReminderClip(
                track = clip.toAudioTrackEntry(),
                bypassSilentCheck = true,
                onFinished = {}
            )
            if (played) {
                _messages.tryEmit("$categoryTitle: ${clip.titleAr}")
            } else {
                _messages.tryEmit("$categoryTitle: ${clip.titleAr} (ظهر الإشعار في قائمة الإشعارات)")
            }
        }
    }

    fun previewFastingVoiceClip(clipId: String, bannerTitleAr: String = "تذكير بصيام النافلة") {
        viewModelScope.launch {
            val catalog = voiceReminderRepo.refresh()
            val clip = catalog.verifiedClips.firstOrNull { it.id == clipId }
                ?: catalog.verifiedClips.firstOrNull { it.id in com.example.domain.HijriFastingEngine.FASTING_CLIP_IDS }
                ?: return@launch

            container.notificationHelper.showVoiceReminderBanner(
                clipTitle = clip.titleAr,
                categoryLabel = bannerTitleAr,
                timeoutMs = 0L
            )
            val played = audioManager.playVoiceReminderClip(
                track = clip.toAudioTrackEntry(),
                bypassSilentCheck = true,
                onFinished = {}
            )
            if (played) {
                _messages.tryEmit("$bannerTitleAr: ${clip.titleAr}")
            } else {
                _messages.tryEmit("$bannerTitleAr: ${clip.titleAr} (ظهر الشعار العلوي)")
            }
        }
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
                val maxJsonBytes = 5 * 1024 * 1024 // 5 MB safety limit
                val jsonText = container.appContext.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size > maxJsonBytes) {
                        error("حجم ملف JSON يتجاوز الحد الأقصى المسموح به (5 ميجابايت)")
                    }
                    bytes.toString(Charsets.UTF_8)
                } ?: error("تعذر قراءة الملف المختار")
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
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
        }
    }

    fun setFastingRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFastingRemindersEnabled(enabled)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
        }
    }

    fun setFastingMonThuEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFastingMonThuEnabled(enabled)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
        }
    }

    fun setFastingWhiteDaysEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFastingWhiteDaysEnabled(enabled)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
        }
    }

    fun setFastingSeasonalEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFastingSeasonalEnabled(enabled)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
        }
    }

    fun setFastingTriggerMode(mode: String) {
        viewModelScope.launch {
            settingsRepo.setFastingTriggerMode(mode)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
        }
    }

    fun setFastingTriggerOffsetMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setFastingTriggerOffsetMinutes(minutes)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
        }
    }

    fun setFastingCustomTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepo.setFastingCustomTime(hour, minute)
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
        }
    }

    fun setSuhoorLeadMinutesBeforeFajr(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setSuhoorLeadMinutesBeforeFajr(minutes)
        }
    }

    fun setPlayFastingVoiceWithNotification(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setPlayFastingVoiceWithNotification(enabled)
        }
    }

    fun sendTestFastingNotification() {
        viewModelScope.launch {
            val s = settingsRepo.getSettingsOnce()
            container.fastingReminderScheduler.sendTestFastingNotification(s)
            _messages.tryEmit("تم إرسال إشعار معاينة لتذكير الصيام والسحور")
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

    fun ensureVoiceRemindersScheduled() {
        viewModelScope.launch {
            container.reminderScheduler.ensureRollingSchedule()
            container.voiceReminderScheduler.ensureActiveSchedule()
            container.fastingReminderScheduler.rescheduleNextFastingReminder()
            com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
            com.example.scheduler.AlarmWatchdogWorker.schedulePeriodic(container.appContext)
        }
    }

    private suspend fun rescheduleInternal() = scheduler.rescheduleAll().also {
        _scheduledCount.value = it.scheduledCount
        voiceReminderScheduler.reschedule()
        container.fastingReminderScheduler.rescheduleNextFastingReminder()
        com.example.widget.WidgetUpdateHelper.updateAllWidgets(container.appContext)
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
