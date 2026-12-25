package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alert.PrayerAlertActivity
import com.example.audio.AudioKind
import com.example.audio.AudioManifestState
import com.example.audio.AudioPlaybackPhase
import com.example.audio.AudioPlaybackUiState
import com.example.audio.AudioSourceStorage
import com.example.audio.AudioTrackEntry
import com.example.audio.VoiceReminderClip
import com.example.audio.VoiceReminderUiState
import com.example.data.settings.UserSettings
import com.example.domain.AsrMadhhab
import com.example.domain.CalculationMethod
import com.example.domain.CityLocation
import com.example.domain.DailyPrayerSchedule
import com.example.domain.DetailedLocationResolver
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.IqamahDurations
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.PrayerTimeEngine
import com.example.scheduler.DevicePermissionStatus
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PermissionStatusChecker
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.IslamicIcons
import com.example.ui.components.IslamicMedallionIconBadge
import com.example.ui.components.RafiqCard
import com.example.ui.components.TourAnchorIds
import com.example.ui.components.VoiceReminderSettingsCard
import com.example.ui.components.tourAnchor
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.rafiqColors
import java.util.Locale
import java.util.TimeZone

enum class SettingsSubPage(val titleAr: String) {
    HUB("الإعدادات"),
    ADHAN_SOUNDS("أصوات الأذان والمؤذنين"),
    CALCULATION_METHOD("طريقة الحساب والمذهب"),
    ADJUST_PRAYER_TIMES("تعديل أوقات الصلاة"),
    IQAMAH_AND_ISHRAQ("العد التنازلي للإقامة والإشراق"),
    VOICE_REMINDERS("التذكير الصوتي الذكي"),
    LOCATION("الموقع الجغرافي والمنطقة الزمنية"),
    ADHAN_HEALTH("فحص التنبيهات والأذونات"),
    APPEARANCE_AND_ABOUT("المظهر والترحيب وعن التطبيق")
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    todaySchedule: DailyPrayerSchedule?,
    audioManifest: AudioManifestState,
    audioPlayback: AudioPlaybackUiState,
    permissionStatus: DevicePermissionStatus,
    scheduledCount: Int,
    totalDatabaseRecords: Int,
    onSelectCity: (CityLocation) -> Unit,
    onSetManualLocation: (nameAr: String, countryAr: String, latitude: Double, longitude: Double, timeZoneId: String) -> Unit,
    onDetectGpsLocation: () -> Unit,
    onDetectGpsLocationAfterEnable: () -> Unit = onDetectGpsLocation,
    onSelectCalculationMethod: (CalculationMethod) -> Unit,
    onSelectAsrMadhhab: (AsrMadhhab) -> Unit,
    onSaveMinuteAdjustments: (PrayerMinuteAdjustments) -> Unit,
    onSetIshraqOffsetMinutes: (Int) -> Unit,
    onSetIqamahEnabled: (Boolean) -> Unit,
    onSetIqamahSoundEnabled: (Boolean) -> Unit,
    onSaveIqamahDurations: (IqamahDurations) -> Unit,
    onPreviewIqamahSound: () -> Unit,
    onSelectHighLatitudeRule: (HighLatitudeRule) -> Unit,
    onSetRamadanIshaPlus30: (Boolean) -> Unit,
    onSelectMuezzin: (String) -> Unit,
    onSetAdhanEnabled: (Boolean) -> Unit,
    onSetAnnouncementsEnabled: (Boolean) -> Unit,
    onSetPostAdhanDuaEnabled: (Boolean) -> Unit,
    onSetSunriseReminderEnabled: (Boolean) -> Unit,
    onPreviewAudio: (AudioTrackEntry) -> Unit,
    onStopAudio: () -> Unit,
    onImportAudio: (Uri, String, AudioKind, String) -> Unit,
    onRemoveImportedAudio: (String) -> Unit,
    onImportDatabaseJson: (Uri) -> Unit,
    onSetUse24Hour: (Boolean) -> Unit,
    onSetHijriAdjustment: (Int) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetUserName: (String) -> Unit,
    onReplayWelcomeIntro: () -> Unit,
    onReplayOnboardingTour: () -> Unit = {},
    onOpenPermissionsChecklist: () -> Unit = {},
    onRefreshPermissions: () -> Unit,
    onRescheduleNow: () -> Unit,
    onScheduleLiveTestAlarm: (Boolean) -> Unit,
    voiceReminderUiState: VoiceReminderUiState = VoiceReminderUiState(),
    onSetVoiceRemindersEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderScreenUnlockEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderBackgroundKeeperEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderIntervalMinutes: (Int) -> Unit = {},
    onSetVoiceReminderQuietHoursEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderQuietHours: (Int, Int) -> Unit = { _, _ -> },
    onSetVoiceReminderOnlyWhenScreenOn: (Boolean) -> Unit = {},
    onPreviewVoiceReminderClip: (VoiceReminderClip) -> Unit = {},
    onTestVoiceReminderNow: () -> Unit = {},
    onOpenQiblaCompass: () -> Unit = {},
    onOpenMonthlyTimetable: () -> Unit = {},
    onOpenFastingSettings: () -> Unit = {},
    onOpenWidgetStudio: () -> Unit = {},
    initialSubPage: SettingsSubPage = SettingsSubPage.HUB,
    forcedSubPage: SettingsSubPage? = null,
    onConsumeInitialSubPage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSubPage by rememberSaveable { mutableStateOf(initialSubPage) }

    LaunchedEffect(initialSubPage) {
        if (initialSubPage != SettingsSubPage.HUB) {
            activeSubPage = initialSubPage
            onConsumeInitialSubPage()
        }
    }

    LaunchedEffect(forcedSubPage) {
        if (forcedSubPage != null) {
            activeSubPage = forcedSubPage
        }
    }

    BackHandler(enabled = activeSubPage != SettingsSubPage.HUB) {
        activeSubPage = SettingsSubPage.HUB
    }

    var showCityDialog by remember { mutableStateOf(false) }
    var showManualLocationDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showHighLatDialog by remember { mutableStateOf(false) }
    var showAdjustmentsDialog by remember { mutableStateOf(false) }
    var showIqamahDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showUserNameDialog by remember { mutableStateOf(false) }

    // Pending SAF audio import state
    var pendingImportKind by remember { mutableStateOf(AudioKind.ADHAN) }
    var pendingImportTargetPrayer by remember { mutableStateOf("") }
    var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAudioName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefreshPermissions()
    }

    val locationSettingsResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onRefreshPermissions()
        if (result.resultCode == Activity.RESULT_OK ||
            DetailedLocationResolver.isLocationServicesEnabled(context)
        ) {
            onDetectGpsLocationAfterEnable()
        }
    }

    val locationSourceSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshPermissions()
        if (DetailedLocationResolver.isLocationServicesEnabled(context)) {
            onDetectGpsLocationAfterEnable()
        }
    }

    fun checkSystemLocationAndDetect() {
        DetailedLocationResolver.checkDeviceLocationSettingsForGps(
            context = context,
            onReady = { onDetectGpsLocation() },
            onResolvableFailure = { resolvable ->
                runCatching {
                    val req = IntentSenderRequest.Builder(resolvable.resolution).build()
                    locationSettingsResolutionLauncher.launch(req)
                }.onFailure {
                    runCatching {
                        locationSourceSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                }
            },
            onUnavailable = {
                if (DetailedLocationResolver.isLocationServicesEnabled(context)) {
                    onDetectGpsLocation()
                } else {
                    runCatching {
                        locationSourceSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }.onFailure {
                        onDetectGpsLocation()
                    }
                }
            }
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRefreshPermissions()
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            checkSystemLocationAndDetect()
        }
    }

    fun triggerGpsWithAutoEnable() {
        if (permissionStatus.hasCoarseLocation || permissionStatus.hasFineLocation) {
            checkSystemLocationAndDetect()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingAudioUri = uri
            pendingAudioName = ""
        }
    }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDatabaseJson(uri)
        }
    }

    val selectedMuezzinName = remember(audioManifest, settings.selectedMuezzinId, settings.adhanEnabled) {
        if (!settings.adhanEnabled) "الأذان متوقف"
        else audioManifest.findEffectiveMuezzin(settings.selectedMuezzinId)?.displayName ?: "المؤذن الافتراضي"
    }

    val healthyPermissionsCount = listOf(
        permissionStatus.canPostNotifications,
        permissionStatus.canScheduleExactAlarms,
        permissionStatus.isIgnoringBatteryOptimizations
    ).count { it }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header (with Back arrow when inside a sub-page — no wrapping text button)
            item(key = "settings_header_${activeSubPage.name}") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeSubPage != SettingsSubPage.HUB) {
                        IconButton(
                            onClick = { activeSubPage = SettingsSubPage.HUB },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_subpage_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "رجوع",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    EngravedCalligraphyText(
                        text = activeSubPage.titleAr,
                        fontSize = 25.sp,
                        lineHeight = 38.sp,
                        solidColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_page_title")
                    )
                }
            }

            when (activeSubPage) {
                SettingsSubPage.HUB -> {
                    // Clean, Ultra-Fast Hub Cards with Bespoke Islamic Iconography
                    item(key = "hub_quick_tools") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HubQuickShortcutCard(
                                icon = IslamicIcons.Kaaba,
                                title = "بوصلة القبلة",
                                subtitle = "الاتجاه والمعايرة",
                                onClick = onOpenQiblaCompass,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_hub_qibla_shortcut")
                            )
                            HubQuickShortcutCard(
                                icon = IslamicIcons.HijriCalendar,
                                title = "جدول المواقيت",
                                subtitle = "الإمساكية الشهرية",
                                onClick = onOpenMonthlyTimetable,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_hub_timetable_shortcut")
                            )
                        }
                    }

                    item(key = "hub_main_navigation_list") {
                        RafiqCard(modifier = Modifier.fillMaxWidth()) {
                            SettingsHubNavRow(
                                icon = IslamicIcons.AdhanSpeaker,
                                title = "صوت الأذان والمؤذنين",
                                valuePreview = "$selectedMuezzinName • ${audioManifest.muezzins.size} مؤذناً",
                                testTag = "hub_row_adhan_sounds",
                                modifier = Modifier.tourAnchor(TourAnchorIds.SETTINGS_ADHAN),
                                onClick = { activeSubPage = SettingsSubPage.ADHAN_SOUNDS }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.RubElHizb,
                                title = "طريقة الحساب والمذهب الفقهي",
                                valuePreview = "${settings.calculationMethod.labelAr} • ${settings.asrMadhhab.labelAr}",
                                testTag = "hub_row_calculation",
                                onClick = { activeSubPage = SettingsSubPage.CALCULATION_METHOD }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.Hilal,
                                title = "تعديل أوقات الصلاة والتاريخ الهجري",
                                valuePreview = "فروق الدقائق (±60 د) • الهجري (${if (settings.hijriAdjustmentDays >= 0) "+${settings.hijriAdjustmentDays}" else "${settings.hijriAdjustmentDays}"} يوم)",
                                testTag = "hub_row_adjust_times",
                                onClick = { activeSubPage = SettingsSubPage.ADJUST_PRAYER_TIMES }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.Mosque,
                                title = "العد التنازلي للإقامة وصلاة الإشراق",
                                valuePreview = if (settings.iqamahEnabled) "شريط وصوت الإقامة مفعّل • الإشراق +${settings.ishraqOffsetMinutes} د" else "الإقامة متوقفة",
                                testTag = "hub_row_iqamah",
                                onClick = { activeSubPage = SettingsSubPage.IQAMAH_AND_ISHRAQ }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.DuaHands,
                                title = "التذكير الصوتي الذكي والتنبيه المسبق",
                                valuePreview = if (voiceReminderUiState.enabled) "مفعّل (مع حارس الصلاة وعند فتح الشاشة)" else "اضغط لتفعيل الأذكار الصوتية الذكية",
                                testTag = "hub_row_voice_reminders",
                                modifier = Modifier.tourAnchor(TourAnchorIds.SETTINGS_VOICE_REMINDERS),
                                onClick = { activeSubPage = SettingsSubPage.VOICE_REMINDERS }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.QiblaCompass,
                                title = "الموقع الجغرافي التفصيلي والمنطقة الزمنية",
                                valuePreview = "${settings.cityName} — ${settings.countryName} (\u2066${settings.timeZoneId}\u2069)",
                                testTag = "hub_row_location",
                                onClick = { activeSubPage = SettingsSubPage.LOCATION }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = Icons.Filled.HealthAndSafety,
                                title = "فحص التنبيهات والأذونات (لوحة الصحة)",
                                valuePreview = "جاهزية النظام ($healthyPermissionsCount/3) • $scheduledCount منبهاً مجدولاً",
                                testTag = "hub_row_adhan_health",
                                statusTone = if (healthyPermissionsCount == 3) "green" else if (healthyPermissionsCount == 2) "amber" else "red",
                                modifier = Modifier.tourAnchor(TourAnchorIds.SETTINGS_HEALTH),
                                onClick = { activeSubPage = SettingsSubPage.ADHAN_HEALTH }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.HijriCalendar,
                                title = "تذكيرات الصيام المسنون والسحور",
                                valuePreview = if (settings.fastingRemindersEnabled) "مفعّلة • الإثنين والخميس والأيام البيض والمواسم" else "متوقفة",
                                testTag = "hub_row_fasting_reminders",
                                onClick = onOpenFastingSettings
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = Icons.Filled.Palette,
                                title = "استوديو أدوات الشاشة الرئيسية (Widgets)",
                                valuePreview = "تخصيص الخطوط، الثيمات العاجية والليلية، والشفافية",
                                testTag = "hub_row_widget_studio",
                                onClick = onOpenWidgetStudio
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            SettingsHubNavRow(
                                icon = IslamicIcons.Lantern,
                                title = "المظهر والترحيب وعن التطبيق",
                                valuePreview = if (settings.darkThemeEnabled) "الوضع الليلي الزمردي • ${settings.userName.ifBlank { "بدون اسم" }}" else "الوضع الفاتح الزمردي • ${settings.userName.ifBlank { "بدون اسم" }}",
                                testTag = "hub_row_appearance",
                                onClick = { activeSubPage = SettingsSubPage.APPEARANCE_AND_ABOUT }
                            )
                        }
                    }

                    // Direct Quick Action Card for Location & GPS so existing tests and quick users can also access immediately
                    item(key = "hub_quick_location_card") {
                        SettingsGroupCard(title = "الوصول السريع للموقع وفحص الأذان") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { triggerGpsWithAutoEnable() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_gps_button")
                                ) {
                                    Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تحديد GPS", maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.primary)
                                }
                                OutlinedButton(
                                    onClick = { showCityDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_city_button")
                                ) {
                                    Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("قائمة المدن", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showMethodDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_method_button")
                                ) {
                                    Text("طريقة الحساب", color = MaterialTheme.colorScheme.primary)
                                }
                                OutlinedButton(
                                    onClick = { showDiagnosticsDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_diagnostics_button")
                                ) {
                                    Text("تشخيص المحرك", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.ADHAN_SOUNDS -> {
                    item(key = "subpage_adhan_sounds") {
                        AdhanSoundsSubScreen(
                            context = context,
                            settings = settings,
                            audioManifest = audioManifest,
                            audioPlayback = audioPlayback,
                            onSelectMuezzin = onSelectMuezzin,
                            onSetAdhanEnabled = onSetAdhanEnabled,
                            onSetAnnouncementsEnabled = onSetAnnouncementsEnabled,
                            onSetPostAdhanDuaEnabled = onSetPostAdhanDuaEnabled,
                            onPreviewAudio = onPreviewAudio,
                            onStopAudio = onStopAudio,
                            onRemoveImportedAudio = onRemoveImportedAudio,
                            onRequestImportAdhan = {
                                pendingImportKind = AudioKind.ADHAN
                                pendingImportTargetPrayer = ""
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            }
                        )
                    }
                }

                SettingsSubPage.CALCULATION_METHOD -> {
                    item(key = "subpage_calculation") {
                        SettingsGroupCard(
                            title = "طريقة الحساب ومذهب العصر",
                            icon = Icons.Filled.Calculate
                        ) {
                            SettingsActionRow(
                                title = "طريقة حساب المواقيت المعتمدة",
                                subtitle = "${settings.calculationMethod.labelAr}\n${settings.calculationMethod.referenceAuthorityAr}",
                                trailingText = "تعديل",
                                testTag = "settings_method_button",
                                icon = Icons.Filled.Public,
                                onClick = { showMethodDialog = true }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "حساب وقت العصر (المذاهب الأربعة)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                AsrMadhhab.entries.forEach { madhhab ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectAsrMadhhab(madhhab) }
                                            .padding(vertical = 2.dp)
                                            .testTag("settings_madhhab_${madhhab.id.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = settings.asrMadhhab == madhhab,
                                            onClick = { onSelectAsrMadhhab(madhhab) }
                                        )
                                        Text(
                                            text = madhhab.labelAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                title = "قاعدة خطوط العرض العليا",
                                subtitle = settings.highLatitudeRule.labelAr,
                                trailingText = "تغيير",
                                testTag = "settings_high_lat_button",
                                icon = Icons.Filled.Explore,
                                onClick = { showHighLatDialog = true }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsSwitchRow(
                                title = "زيادة عشاء رمضان (+30 دقيقة)",
                                subtitle = "يُطبَّق تلقائياً مع تقويم أم القرى في شهر رمضان",
                                checked = settings.ramadanIshaPlus30,
                                testTag = "settings_ramadan_isha_switch",
                                icon = Icons.Filled.CalendarMonth,
                                onCheckedChange = onSetRamadanIshaPlus30
                            )
                        }
                    }
                }

                SettingsSubPage.ADJUST_PRAYER_TIMES -> {
                    item(key = "subpage_adjust_times") {
                        AdjustPrayerTimesSubScreen(
                            settings = settings,
                            todaySchedule = todaySchedule,
                            onSaveMinuteAdjustments = onSaveMinuteAdjustments,
                            onSetHijriAdjustment = onSetHijriAdjustment
                        )
                    }
                }

                SettingsSubPage.IQAMAH_AND_ISHRAQ -> {
                    item(key = "subpage_iqamah") {
                        SettingsGroupCard(
                            title = "نظام الإقامة ووقت صلاة الإشراق",
                            icon = Icons.Filled.AccessTime
                        ) {
                            SettingsSwitchRow(
                                title = "شريط العد التنازلي للإقامة بعد الأذان",
                                subtitle = "يعرض الوقت المتبقي للإقامة في الشاشة الرئيسية",
                                checked = settings.iqamahEnabled,
                                testTag = "settings_iqamah_enabled_switch",
                                icon = Icons.Filled.AccessTime,
                                onCheckedChange = onSetIqamahEnabled
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsSwitchRow(
                                title = "تنبيه صوتي عند حلول الإقامة",
                                subtitle = "تشغيل نداء «حان الآن موعد إقامة الصلاة» عند انتهاء العد",
                                checked = settings.iqamahSoundEnabled,
                                testTag = "settings_iqamah_sound_switch",
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                onCheckedChange = onSetIqamahSoundEnabled
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsActionRow(
                                title = "مدد انتظار الإقامة للصلوات الخمس",
                                subtitle = "فجر ${settings.iqamahDurations.fajrMinutes} د • ظهر ${settings.iqamahDurations.dhuhrMinutes} د • عصر ${settings.iqamahDurations.asrMinutes} د • مغرب ${settings.iqamahDurations.maghribMinutes} د • عشاء ${settings.iqamahDurations.ishaMinutes} د",
                                trailingText = "تخصيص",
                                testTag = "settings_iqamah_durations_button",
                                icon = Icons.Filled.Tune,
                                onClick = { showIqamahDialog = true }
                            )
                            OutlinedButton(
                                onClick = onPreviewIqamahSound,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_preview_iqamah_sound_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("معاينة صوت تنبيه إقامة الصلاة", color = MaterialTheme.colorScheme.primary)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            SettingsSwitchRow(
                                title = "تنبيه وقت الشروق وصلاة الإشراق (+${settings.ishraqOffsetMinutes} د)",
                                subtitle = "تشغيل نداء «حان الآن وقت الشروق» دون أذان",
                                checked = settings.sunriseReminderEnabled,
                                testTag = "settings_sunrise_switch",
                                icon = Icons.Filled.NotificationsActive,
                                onCheckedChange = onSetSunriseReminderEnabled
                            )

                            Text(
                                text = "فارق صلاة الإشراق بعد الشروق",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(10, 15, 20).forEach { mins ->
                                    FilterChip(
                                        selected = settings.ishraqOffsetMinutes == mins,
                                        onClick = { onSetIshraqOffsetMinutes(mins) },
                                        label = { Text("+ $mins دقيقة") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.rafiqColors.softAccentBg,
                                            selectedLabelColor = MaterialTheme.rafiqColors.softAccentText
                                        ),
                                        modifier = Modifier.testTag("settings_ishraq_chip_$mins")
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.VOICE_REMINDERS -> {
                    item(key = "subpage_voice_reminders") {
                        VoiceReminderSettingsCard(
                            uiState = voiceReminderUiState,
                            audioPlayback = audioPlayback,
                            onSetEnabled = onSetVoiceRemindersEnabled,
                            onSetScreenUnlockEnabled = onSetVoiceReminderScreenUnlockEnabled,
                            onSetBackgroundKeeperEnabled = onSetVoiceReminderBackgroundKeeperEnabled,
                            onSetIntervalMinutes = onSetVoiceReminderIntervalMinutes,
                            onSetQuietHoursEnabled = onSetVoiceReminderQuietHoursEnabled,
                            onSetQuietHours = onSetVoiceReminderQuietHours,
                            onSetOnlyWhenScreenOn = onSetVoiceReminderOnlyWhenScreenOn,
                            onPreviewClip = onPreviewVoiceReminderClip,
                            onStopAudio = onStopAudio,
                            onTestVoiceReminder = onTestVoiceReminderNow,
                            modifier = Modifier.tourAnchor(TourAnchorIds.SETTINGS_VOICE_REMINDERS)
                        )
                    }
                    if (!permissionStatus.isIgnoringBatteryOptimizations ||
                        !permissionStatus.canPostNotifications ||
                        !permissionStatus.canScheduleExactAlarms
                    ) {
                        item(key = "voice_background_readiness_card") {
                            SettingsGroupCard(
                                title = "ضمان استمرار التذكير الصوتي وفتح الشاشة",
                                icon = Icons.Filled.HealthAndSafety
                            ) {
                                Text(
                                    text = "لضمان وصول إشعار وصوت الصلاة على النبي ﷺ عند فتح الشاشة وكل فترة دون أن يوقفهما النظام في الخلفية:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!permissionStatus.canPostNotifications) {
                                    OutlinedButton(
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                context.startActivity(PermissionStatusChecker.appNotificationSettingsIntent(context))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("تفعيل إذن الإشعارات العلوية")
                                    }
                                }
                                if (!permissionStatus.canScheduleExactAlarms) {
                                    OutlinedButton(
                                        onClick = {
                                            context.startActivity(PermissionStatusChecker.exactAlarmSettingsIntent(context))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("السماح بالتنبيهات الدقيقة في الخلفية")
                                    }
                                }
                                if (!permissionStatus.isIgnoringBatteryOptimizations) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(PermissionStatusChecker.batteryOptimizationSettingsIntent())
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.rafiqColors.solidActionBg,
                                            contentColor = MaterialTheme.rafiqColors.solidActionContent
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("استثناء التطبيق من توفير البطارية")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(PermissionStatusChecker.oemAutoStartIntent(context))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("السماح بالتشغيل التلقائي في الخلفية")
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.LOCATION -> {
                    item(key = "subpage_location") {
                        SettingsGroupCard(
                            title = "الموقع الجغرافي والمنطقة الزمنية",
                            icon = Icons.Filled.LocationOn
                        ) {
                            SettingsActionRow(
                                title = "${settings.cityName} — ${settings.countryName}",
                                subtitle = "المصدر: ${settings.locationSource.labelAr}\n" +
                                    "الإحداثيات: \u2066${String.format(Locale.US, "%.4f, %.4f", settings.latitude, settings.longitude)}\u2069\n" +
                                    "المنطقة الزمنية: \u2066${settings.timeZoneId}\u2069",
                                trailingText = "تغيير",
                                testTag = "settings_city_button",
                                icon = Icons.Filled.LocationOn,
                                onClick = { showCityDialog = true }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { triggerGpsWithAutoEnable() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.rafiqColors.solidActionBg,
                                        contentColor = MaterialTheme.rafiqColors.solidActionContent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_gps_button")
                                ) {
                                    Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تحديد GPS", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { showCityDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("قائمة المدن", color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                                }
                            }
                            OutlinedButton(
                                onClick = { showManualLocationDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_manual_location_button")
                            ) {
                                Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إدخال موقع يدوي (إحداثيات + منطقة زمنية)",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                SettingsSubPage.ADHAN_HEALTH -> {
                    item(key = "subpage_adhan_health") {
                        AdhanHealthDashboardSubScreen(
                            context = context,
                            permissionStatus = permissionStatus,
                            scheduledCount = scheduledCount,
                            onOpenPermissionsChecklist = onOpenPermissionsChecklist,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    PermissionStatusChecker.launchSafely(
                                        context,
                                        PermissionStatusChecker.appNotificationSettingsIntent(context)
                                    )
                                }
                            },
                            onRescheduleNow = onRescheduleNow,
                            onOpenDiagnostics = { showDiagnosticsDialog = true },
                            onScheduleLiveTestAlarm = onScheduleLiveTestAlarm
                        )
                    }
                }

                SettingsSubPage.APPEARANCE_AND_ABOUT -> {
                    item(key = "subpage_appearance") {
                        SettingsGroupCard(
                            title = "الترحيب الشخصي والمظهر والتاريخ",
                            icon = Icons.Filled.Palette
                        ) {
                            SettingsActionRow(
                                title = "الاسم في شاشة الترحيب",
                                subtitle = if (settings.userName.isNotBlank()) {
                                    "يظهر: «مرحباً يا ${settings.userName}» في شاشة البداية والرئيسية"
                                } else {
                                    "لم يُحدد اسم بعد — اضغط لإضافة اسمك"
                                },
                                trailingText = if (settings.userName.isNotBlank()) "تعديل" else "إضافة",
                                testTag = "settings_user_name_button",
                                icon = Icons.Filled.Edit,
                                onClick = { showUserNameDialog = true }
                            )
                            OutlinedButton(
                                onClick = onReplayWelcomeIntro,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_replay_intro_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("معاينة فيديو الترحيب الآن", color = MaterialTheme.colorScheme.primary)
                            }
                            OutlinedButton(
                                onClick = onReplayOnboardingTour,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_replay_tour_button")
                            ) {
                                Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعادة الجولة الإرشادية للتطبيق", color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsSwitchRow(
                                title = "تنسيق 24 ساعة",
                                subtitle = if (settings.use24HourFormat) "مثال: 18:16" else "مثال: 06:16 م",
                                checked = settings.use24HourFormat,
                                testTag = "settings_24h_switch",
                                icon = Icons.Filled.AccessTime,
                                onCheckedChange = onSetUse24Hour
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsSwitchRow(
                                title = "الوضع الليلي الزمردي",
                                subtitle = "ألوان ليلية مريحة للعين وعالية التباين",
                                checked = settings.darkThemeEnabled,
                                testTag = "settings_dark_theme_switch",
                                icon = Icons.Filled.Palette,
                                onCheckedChange = onSetDarkTheme
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            OutlinedButton(
                                onClick = {
                                    com.example.scheduler.PrayerAlertForegroundService.startAlert(
                                        context = context,
                                        prayerId = FardKey.FAJR.prayerId,
                                        prayerName = "صلاة الفجر",
                                        isFard = true,
                                        formattedTime = "04:10 ص",
                                        subtitle = "حي على الصلاة",
                                        dateKey = "preview_${System.currentTimeMillis()}",
                                        isTestAlarm = true
                                    )
                                    val previewIntent = Intent(context, PrayerAlertActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        putExtra(NotificationHelper.EXTRA_PRAYER_ID, FardKey.FAJR.prayerId)
                                        putExtra(NotificationHelper.EXTRA_PRAYER_NAME, "صلاة الفجر")
                                        putExtra(NotificationHelper.EXTRA_IS_FARD, true)
                                        putExtra(NotificationHelper.EXTRA_FORMATTED_TIME, "04:10 ص")
                                        putExtra(NotificationHelper.EXTRA_SUBTITLE, "حي على الصلاة")
                                    }
                                    context.startActivity(previewIntent)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_preview_alert_button")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("معاينة شاشة الأذان الكاملة", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    item(key = "subpage_database_about") {
                        SettingsGroupCard(
                            title = "عن التطبيق وقاعدة البيانات الشرعية",
                            icon = Icons.Filled.Info
                        ) {
                            Text(
                                text = "رفيق الصلاة والسنن — الإصدار v2.1",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "المصدر الحالي: ${settings.databaseSourceLabel} ($totalDatabaseRecords سجلاً موثقاً بالأحاديث الصحيحة).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_import_json_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("استيراد أو تحديث قاعدة بيانات JSON", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showUserNameDialog) {
        var nameInput by remember(settings.userName) { mutableStateOf(settings.userName) }
        AlertDialog(
            onDismissRequest = { showUserNameDialog = false },
            title = { Text("الاسم الشخصي في رسالة الترحيب", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "سيُحفظ اسمك في ذاكرة التطبيق الدائمة ويظهر بالخط العربي المنقوش المائل «مرحباً يا ...» عند فتح التطبيق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 30) nameInput = it },
                        label = { Text("اسمك الكريم") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_user_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetUserName(nameInput.trim())
                        showUserNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.rafiqColors.solidActionBg,
                        contentColor = MaterialTheme.rafiqColors.solidActionContent
                    ),
                    modifier = Modifier.testTag("settings_user_name_save_button")
                ) {
                    Text("حفظ الاسم")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUserNameDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showCityDialog) {
        CityPickerDialog(
            currentCityId = settings.cityId,
            onSelect = {
                onSelectCity(it)
                showCityDialog = false
            },
            onDismiss = { showCityDialog = false }
        )
    }

    if (showManualLocationDialog) {
        ManualWorldLocationDialog(
            initialName = settings.cityName,
            initialCountry = settings.countryName,
            initialLatitude = settings.latitude,
            initialLongitude = settings.longitude,
            initialTimeZoneId = settings.timeZoneId,
            onSave = { nameAr, countryAr, lat, lon, tzId ->
                onSetManualLocation(nameAr, countryAr, lat, lon, tzId)
                showManualLocationDialog = false
            },
            onDismiss = { showManualLocationDialog = false }
        )
    }

    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("اختر طريقة حساب المواقيت (أهل السنة والجماعة)") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(CalculationMethod.entries.size) { idx ->
                        val method = CalculationMethod.entries[idx]
                        val ishaDesc = method.ishaMinutesAfterMaghrib?.let { "${it} د بعد المغرب" }
                            ?: "زاوية العشاء ${method.ishaAngle}°"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCalculationMethod(method)
                                    showMethodDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.calculationMethod == method,
                                onClick = {
                                    onSelectCalculationMethod(method)
                                    showMethodDialog = false
                                }
                            )
                            Column {
                                Text(
                                    text = method.labelAr,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "زاوية الفجر ${method.fajrAngle}° • $ishaDesc",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (method.referenceAuthorityAr.isNotBlank()) {
                                    Text(
                                        text = method.referenceAuthorityAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMethodDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showHighLatDialog) {
        AlertDialog(
            onDismissRequest = { showHighLatDialog = false },
            title = { Text("قاعدة خطوط العرض العليا") },
            text = {
                Column {
                    HighLatitudeRule.entries.forEach { rule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectHighLatitudeRule(rule)
                                    showHighLatDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.highLatitudeRule == rule,
                                onClick = {
                                    onSelectHighLatitudeRule(rule)
                                    showHighLatDialog = false
                                }
                            )
                            Text(
                                text = rule.labelAr,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHighLatDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showIqamahDialog) {
        IqamahDurationsDialog(
            initial = settings.iqamahDurations,
            onSave = {
                onSaveIqamahDurations(it)
                showIqamahDialog = false
            },
            onDismiss = { showIqamahDialog = false }
        )
    }

    if (showAdjustmentsDialog) {
        MinuteAdjustmentsDialog(
            initial = settings.adjustments,
            onSave = {
                onSaveMinuteAdjustments(it)
                showAdjustmentsDialog = false
            },
            onDismiss = { showAdjustmentsDialog = false }
        )
    }

    if (showDiagnosticsDialog) {
        PrayerDiagnosticsDialog(
            settings = settings,
            todaySchedule = todaySchedule,
            permissionStatus = permissionStatus,
            scheduledCount = scheduledCount,
            onDismiss = { showDiagnosticsDialog = false }
        )
    }

    pendingAudioUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingAudioUri = null },
            title = {
                Text(
                    if (pendingImportKind == AudioKind.ADHAN) "تسمية المؤذن المستورد"
                    else "تسمية الإعلان الصوتي المستورد"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pendingAudioName,
                        onValueChange = { pendingAudioName = it },
                        label = { Text("الاسم المعروض في التطبيق") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = pendingAudioName.trim().ifBlank {
                            if (pendingImportKind == AudioKind.ADHAN) "مؤذن مخصص" else "إعلان صوتي مخصص"
                        }
                        onImportAudio(uri, finalName, pendingImportKind, pendingImportTargetPrayer)
                        pendingAudioUri = null
                    }
                ) { Text("حفظ واستيراد") }
            },
            dismissButton = {
                TextButton(onClick = { pendingAudioUri = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun HubQuickShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MaterialTheme.rafiqColors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = ext.softAccentBg.copy(alpha = 0.94f),
        border = BorderStroke(0.9.dp, ext.goldAccent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IslamicMedallionIconBadge(
                icon = icon,
                size = 42.dp,
                isHighlighted = true
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsHubNavRow(
    icon: ImageVector,
    title: String,
    valuePreview: String,
    testTag: String,
    statusTone: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            IslamicMedallionIconBadge(
                icon = icon,
                size = 44.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = valuePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (statusTone) {
                        "green" -> MaterialTheme.colorScheme.primary
                        "amber" -> ext.warningText
                        "red" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "فتح",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * شاشة أصوات الأذان والمؤذنين المطابقة للصورة المرجعية (1796071937664):
 * - ترويسة زمردية + تبويبان (الأذانات المحملة | المزيد والاستيراد)
 * - بطاقات نظيفة لكل مؤذن مع زر تشغيل على اليمين واختيار على اليسار
 * - شريط مستوى صوت المنبه/الأذان الفعلي في أسفل الشاشة.
 */
@Composable
private fun AdhanSoundsSubScreen(
    context: Context,
    settings: UserSettings,
    audioManifest: AudioManifestState,
    audioPlayback: AudioPlaybackUiState,
    onSelectMuezzin: (String) -> Unit,
    onSetAdhanEnabled: (Boolean) -> Unit,
    onSetAnnouncementsEnabled: (Boolean) -> Unit,
    onSetPostAdhanDuaEnabled: (Boolean) -> Unit,
    onPreviewAudio: (AudioTrackEntry) -> Unit,
    onStopAudio: () -> Unit,
    onRemoveImportedAudio: (String) -> Unit,
    onRequestImportAdhan: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    var selectedTab by remember { mutableIntStateOf(0) }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxAlarmVol = remember { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7).coerceAtLeast(1) }
    val initialAlarmVol = remember { audioManager?.getStreamVolume(AudioManager.STREAM_ALARM) ?: maxAlarmVol }
    var alarmVolumeFraction by remember {
        mutableFloatStateOf((initialAlarmVol.toFloat() / maxAlarmVol.toFloat()).coerceIn(0.1f, 1f))
    }

    val effectiveMuezzinId = audioManifest.findEffectiveMuezzin(settings.selectedMuezzinId)?.id

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Emerald Header Banner with Tabs (الأذانات المحملة | المزيد)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TealPrimary,
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تشغيل صوت الأذان للفرائض والجمعة",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "صوت نقي وقوي عبر قناة المنبه مع الدعاء بعد الأذان",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        )
                    }
                    Switch(
                        checked = settings.adhanEnabled,
                        onCheckedChange = onSetAdhanEnabled,
                        modifier = Modifier.testTag("settings_adhan_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TealPrimary,
                            checkedTrackColor = GoldAccent
                        )
                    )
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0x26FFFFFF),
                    contentColor = Color.White,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = GoldAccent
                            )
                        }
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = "المؤذنون (${audioManifest.muezzins.size})",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "المزيد والنداءات",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            // Clean white Muezzin cards
            audioManifest.muezzins.forEach { track ->
                val isSelected = effectiveMuezzinId == track.id
                val isPlaying = audioPlayback.activeTrackId == track.id &&
                    audioPlayback.phase != AudioPlaybackPhase.IDLE

                RafiqCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMuezzin(track.id) }
                        .testTag("muezzin_row_${track.id}"),
                    containerColor = if (isSelected) ext.softAccentBg else MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                onClick = { if (isPlaying) onStopAudio() else onPreviewAudio(track) },
                                shape = CircleShape,
                                color = if (isPlaying) GoldAccent else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.cd_audio_stop else R.string.cd_audio_preview
                                        ),
                                        tint = Color.White
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = track.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatAudioMeta(track),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (track.storage == AudioSourceStorage.INTERNAL_FILE) {
                                IconButton(onClick = { onRemoveImportedAudio(track.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "حذف التسجيل",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectMuezzin(track.id) }
                            )
                        }
                    }
                }
            }
        } else {
            // Tab 1: Import additional Muezzin + Announcements & Post-Adhan Dua toggles
            SettingsGroupCard(title = "إضافة مؤذن والنداءات الصوتية") {
                OutlinedButton(
                    onClick = onRequestImportAdhan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_import_adhan_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استيراد مؤذن إضافي من الجهاز (MP3/OGG/WAV)", color = MaterialTheme.colorScheme.primary)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                SettingsSwitchRow(
                    title = "تشغيل النداء الصوتي قبل الأذان وعند دخول السنن",
                    subtitle = "يُشغّل نداء كل فريضة قبل الأذان تلقائياً، ونداء كل سنة بصوتها المخصص",
                    checked = settings.announcementsEnabled,
                    testTag = "settings_announcements_switch",
                    onCheckedChange = onSetAnnouncementsEnabled
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                SettingsSwitchRow(
                    title = "تشغيل الدعاء بعد الأذان تلقائياً",
                    subtitle = "يبدأ تلقائياً بعد انتهاء الأذان في الفرائض والجمعة",
                    checked = settings.postAdhanDuaEnabled,
                    testTag = "settings_post_adhan_dua_switch",
                    onCheckedChange = onSetPostAdhanDuaEnabled
                )

                audioManifest.postAdhanDua?.let { duaTrack ->
                    val isDuaPlaying = audioPlayback.activeTrackId == duaTrack.id &&
                        audioPlayback.phase != AudioPlaybackPhase.IDLE
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = duaTrack.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatAudioMeta(duaTrack),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { if (isDuaPlaying) onStopAudio() else onPreviewAudio(duaTrack) },
                            modifier = Modifier.testTag("settings_preview_dua_button")
                        ) {
                            Icon(
                                imageVector = if (isDuaPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = "معاينة الدعاء",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Alarm Volume Slider Card at Bottom (Matching Reference Image 1796071937664)
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "مستوى صوت الأذان والمنبه",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${(alarmVolumeFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = alarmVolumeFraction,
                    onValueChange = { newVal ->
                        alarmVolumeFraction = newVal
                        runCatching {
                            val targetStreamVol = (newVal * maxAlarmVol).toInt().coerceIn(1, maxAlarmVol)
                            audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, targetStreamVol, 0)
                        }
                    },
                    valueRange = 0.1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("adhan_volume_slider")
                )
            }
        }
    }
}

/**
 * شاشة تعديل أوقات الصلاة (Manual Offsets ±60 د) المطابقة للصورة المرجعية (1796071948434):
 * - بطاقة مستقلة لكل صلاة (الفجر، الشروق، الظهر، العصر، المغرب، العشاء)
 * - أزرار دائرية زمردية (+ و -) لتعديل الدقائق (±60 دقيقة) ومعاينة الوقت المعدل لحظياً
 * - زر «إعادة التعيين» لتصفير الفروق.
 */
@Composable
private fun AdjustPrayerTimesSubScreen(
    settings: UserSettings,
    todaySchedule: DailyPrayerSchedule?,
    onSaveMinuteAdjustments: (PrayerMinuteAdjustments) -> Unit,
    onSetHijriAdjustment: (Int) -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    val engine = remember { PrayerTimeEngine() }
    val tz = remember(settings.timeZoneId) { TimeZone.getTimeZone(settings.timeZoneId) }
    var draftAdj by remember(settings.adjustments) { mutableStateOf(settings.adjustments) }

    fun previewAdjustedTime(rawMillis: Long?, offsetMin: Int): String {
        if (rawMillis == null || rawMillis <= 0L) return "--:--"
        return engine.formatTime(rawMillis + offsetMin * 60_000L, tz, settings.use24HourFormat)
    }

    val rows = listOf(
        Triple("صلاة الفجر", draftAdj.fajr, previewAdjustedTime(todaySchedule?.rawFajrMillis, draftAdj.fajr)) to { v: Int ->
            val updated = draftAdj.copy(fajr = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        },
        Triple("شروق الشمس", draftAdj.sunrise, previewAdjustedTime(todaySchedule?.rawSunriseMillis, draftAdj.sunrise)) to { v: Int ->
            val updated = draftAdj.copy(sunrise = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        },
        Triple("صلاة الظهر", draftAdj.dhuhr, previewAdjustedTime(todaySchedule?.rawDhuhrMillis, draftAdj.dhuhr)) to { v: Int ->
            val updated = draftAdj.copy(dhuhr = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        },
        Triple("صلاة العصر", draftAdj.asr, previewAdjustedTime(todaySchedule?.rawAsrMillis, draftAdj.asr)) to { v: Int ->
            val updated = draftAdj.copy(asr = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        },
        Triple("صلاة المغرب", draftAdj.maghrib, previewAdjustedTime(todaySchedule?.rawMaghribMillis, draftAdj.maghrib)) to { v: Int ->
            val updated = draftAdj.copy(maghrib = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        },
        Triple("صلاة العشاء", draftAdj.isha, previewAdjustedTime(todaySchedule?.rawIshaMillis, draftAdj.isha)) to { v: Int ->
            val updated = draftAdj.copy(isha = v.coerceIn(-60, 60))
            draftAdj = updated
            onSaveMinuteAdjustments(updated)
        }
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "يمكنك تقديم أو تأخير كل صلاة يدوياً حتى ±60 دقيقة لمطابقة تقويم مسجدك المحلي، ويُحفظ التعديل ويعيد جدولة المنبهات فوراً.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        rows.forEachIndexed { idx, (info, onUpdate) ->
            val (prayerTitle, offsetMin, liveTimeText) = info
            val isModified = offsetMin != 0

            RafiqCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adjust_prayer_card_$idx"),
                containerColor = if (isModified) ext.softAccentBg else MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = prayerTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isModified) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ext.goldSoftBg
                                ) {
                                    Text(
                                        text = "معدّل",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ext.goldSoftText,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "الوقت بعد التعديل: $liveTimeText",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { onUpdate(offsetMin - 1) },
                            shape = CircleShape,
                            color = ext.softAccentBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("adjust_minus_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "إنقاص دقيقة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "${if (offsetMin > 0) "+$offsetMin" else "$offsetMin"} د",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.widthIn(min = 46.dp)
                        )

                        Surface(
                            onClick = { onUpdate(offsetMin + 1) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("adjust_plus_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "زيادة دقيقة",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hijri Date Adjustment Card (-2 to +2 days)
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "تعديل التاريخ الهجري (رؤية الهلال)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "الفارق الحالي: ${if (settings.hijriAdjustmentDays >= 0) "+${settings.hijriAdjustmentDays}" else "${settings.hijriAdjustmentDays}"} يوم",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSetHijriAdjustment(settings.hijriAdjustmentDays - 1) },
                        enabled = settings.hijriAdjustmentDays > -2
                    ) { Text("-1") }
                    OutlinedButton(
                        onClick = { onSetHijriAdjustment(settings.hijriAdjustmentDays + 1) },
                        enabled = settings.hijriAdjustmentDays < 2
                    ) { Text("+1") }
                }
            }
        }

        // Reset All Offsets Button
        OutlinedButton(
            onClick = {
                val zero = PrayerMinuteAdjustments()
                draftAdj = zero
                onSaveMinuteAdjustments(zero)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("adjust_reset_all_button")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "إعادة التعيين (تصفير جميع الفروق)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * لوحة إشارات وفحص التنبيهات التفاعلية (Adhan Health Dashboard):
 * بطاقات حالة واضحة عالية التباين بنظام إشارات ثلاثي (أخضر: مكتمل | كهرماني: يحتاج انتباهاً | أحمر: معطّل)
 * مع زر «إصلاح فوري» بضغطة واحدة وإرشاد مخصص للشركة المصنّعة (Xiaomi/Samsung/Oppo/Huawei).
 */
@Composable
private fun AdhanHealthDashboardSubScreen(
    context: Context,
    permissionStatus: DevicePermissionStatus,
    scheduledCount: Int,
    onOpenPermissionsChecklist: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRescheduleNow: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onScheduleLiveTestAlarm: (Boolean) -> Unit
) {
    val ext = MaterialTheme.rafiqColors

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Prominent shortcut to full HyperOS/MIUI Permissions Activation Checklist screen
        Button(
            onClick = onOpenPermissionsChecklist,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ext.solidActionBg,
                contentColor = ext.solidActionContent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("settings_open_permissions_checklist_button")
        ) {
            Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "فتح قائمة تفعيل الصلاحيات الشاملة (HyperOS / MIUI)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        // 1. Notifications Permission Signal Card
        HealthSignalCard(
            title = "١. إذن الإشعارات والتنبيهات (POST_NOTIFICATIONS)",
            statusLabel = if (permissionStatus.canPostNotifications) "مكتمل ونشط" else "معطّل — يجب التفعيل",
            tone = if (permissionStatus.canPostNotifications) "green" else "red",
            description = "مطلوب لإظهار إشعارات دخول وقت الصلاة والشعار العلوي للأذكار.",
            actionLabel = if (permissionStatus.canPostNotifications) "مفعّل" else "إصلاح فوري",
            onAction = onRequestNotificationPermission
        )

        // 2. Exact Alarm Permission Signal Card
        HealthSignalCard(
            title = "٢. إذن المنبه الدقيق بالثانية (Exact Alarms)",
            statusLabel = if (permissionStatus.canScheduleExactAlarms) "مكتمل (دقة بالثانية)" else "يحتاج انتباهاً",
            tone = if (permissionStatus.canScheduleExactAlarms) "green" else "amber",
            description = "يضمن انطلاق الأذان في الثانية المحددة حتى أثناء قفل الهاتف ووضع السكون (Doze Mode).",
            actionLabel = if (permissionStatus.canScheduleExactAlarms) "فحص" else "إصلاح فوري",
            onAction = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.exactAlarmSettingsIntent(context)
                )
            }
        )

        // 3. Battery Optimization Exemption Signal Card
        HealthSignalCard(
            title = "٣. الاستثناء من تقييد وتحسين البطارية",
            statusLabel = if (permissionStatus.isIgnoringBatteryOptimizations) "مكتمل (بلا قيود)" else "يحتاج انتباهاً",
            tone = if (permissionStatus.isIgnoringBatteryOptimizations) "green" else "amber",
            description = "يمنع النظام من إيقاف منبهات الصلوات أو تأخير الأذان في الخلفية.",
            actionLabel = if (permissionStatus.isIgnoringBatteryOptimizations) "فحص" else "إصلاح فوري",
            onAction = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.batterySaverForAppIntent(context)
                )
            }
        )

        // 4. Full-Screen Lockscreen Alert Permission
        HealthSignalCard(
            title = "٤. شاشة الأذان فوق القفل (Full-Screen Alert)",
            statusLabel = if (permissionStatus.canUseFullScreenIntent) "مكتمل" else "يحتاج انتباهاً",
            tone = if (permissionStatus.canUseFullScreenIntent) "green" else "amber",
            description = "يسمح بظهور بطاقة الأذان كاملة فوق شاشة القفل عند حلول وقت الفريضة.",
            actionLabel = if (permissionStatus.canUseFullScreenIntent) "فحص" else "إصلاح فوري",
            onAction = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.fullScreenIntentSettingsIntent(context)
                )
            }
        )

        // 5. Manufacturer-Specific AutoStart Guidance Card (Xiaomi / Samsung / Oppo / Huawei)
        RafiqCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = ext.softAccentBg
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "إرشاد التشغيل التلقائي لجهازك (${permissionStatus.manufacturerName.ifBlank { "Android" }})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = PermissionStatusChecker.oemBatteryGuideArabic(permissionStatus.manufacturerName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = {
                        PermissionStatusChecker.launchSafely(
                            context,
                            PermissionStatusChecker.oemAutoStartIntent(context)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "فتح إعدادات التشغيل التلقائي والبطارية للجهاز",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // 6. Live Adhan & Schedule Test Controls
        SettingsGroupCard(title = "اختبار صوت الأذان وإعادة الجدولة الفورية") {
            Button(
                onClick = onRescheduleNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_reschedule_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.solidActionBg,
                    contentColor = ext.solidActionContent
                )
            ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("إعادة جدولة التنبيهات الآن (المجدول حالياً: $scheduledCount)")
            }

            OutlinedButton(
                onClick = { onScheduleLiveTestAlarm(true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_test_fard_alarm_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "اختبار صوت الأذان الآن (منبه فريضة بعد 5 ثوانٍ)",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = { onScheduleLiveTestAlarm(false) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_test_sunnah_alarm_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "اختبار منبه سنة بعد 5 ثوانٍ (نداء فقط دون أذان)",
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onOpenDiagnostics,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_diagnostics_button")
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "فتح شاشة تشخيص المواقيت الفلكية والمنبهات",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HealthSignalCard(
    title: String,
    statusLabel: String,
    tone: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    val (badgeBg, badgeFg, iconVec) = when (tone) {
        "green" -> Triple(ext.successBg, ext.successText, Icons.Filled.CheckCircle)
        "amber" -> Triple(ext.warningBg, ext.warningText, Icons.Filled.Warning)
        else -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error, Icons.Filled.Error)
    }

    RafiqCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = iconVec,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (tone == "green") {
                    TextButton(onClick = onAction) {
                        Text(actionLabel, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.solidActionBg,
                            contentColor = ext.solidActionContent
                        )
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

private fun formatAudioMeta(track: AudioTrackEntry): String {
    val totalSec = (track.durationMs / 1000L).coerceAtLeast(1L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val durationFormatted = if (mins > 0L) {
        String.format(Locale.US, "%d:%02d د", mins, secs)
    } else {
        "${secs} ث"
    }
    val srcLabel = if (track.storage == AudioSourceStorage.ASSET) "صوت مدمج نقي" else "محفوظ محلياً"
    return "$durationFormatted • $srcLabel"
}

@Composable
internal fun SettingsGroupCard(
    title: String,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    RafiqCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.rafiqColors.softAccentBg,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
internal fun SettingsActionRow(
    title: String,
    subtitle: String,
    trailingText: String,
    testTag: String,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.rafiqColors.softAccentBg,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.rafiqColors.softAccentBg
        ) {
            Text(
                text = trailingText,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    icon: ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.rafiqColors.softAccentBg,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.rafiqColors.solidActionContent,
                checkedTrackColor = MaterialTheme.rafiqColors.solidActionBg
            )
        )
    }
}
