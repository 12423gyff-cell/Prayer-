package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.IqamahDurations
import com.example.domain.PrayerMinuteAdjustments
import com.example.scheduler.DevicePermissionStatus
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PermissionStatusChecker
import com.example.ui.components.RafiqCard
import com.example.ui.components.VoiceReminderSettingsCard
import com.example.ui.theme.rafiqColors
import java.util.Locale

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
    onRefreshPermissions: () -> Unit,
    onRescheduleNow: () -> Unit,
    onScheduleLiveTestAlarm: (Boolean) -> Unit,
    voiceReminderUiState: VoiceReminderUiState = VoiceReminderUiState(),
    onSetVoiceRemindersEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderScreenUnlockEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderIntervalMinutes: (Int) -> Unit = {},
    onSetVoiceReminderQuietHoursEnabled: (Boolean) -> Unit = {},
    onSetVoiceReminderQuietHours: (Int, Int) -> Unit = { _, _ -> },
    onSetVoiceReminderOnlyWhenScreenOn: (Boolean) -> Unit = {},
    onPreviewVoiceReminderClip: (VoiceReminderClip) -> Unit = {},
    onTestVoiceReminderNow: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCityDialog by remember { mutableStateOf(false) }
    var showManualLocationDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showHighLatDialog by remember { mutableStateOf(false) }
    var showAdjustmentsDialog by remember { mutableStateOf(false) }
    var showIqamahDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showUserNameDialog by remember { mutableStateOf(false) }
    var muezzinSearchQuery by remember { mutableStateOf("") }

    // Pending SAF audio import state
    var pendingImportKind by remember { mutableStateOf(AudioKind.ADHAN) }
    var pendingImportTargetPrayer by remember { mutableStateOf("") }
    var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAudioName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefreshPermissions()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) {
            onDetectGpsLocation()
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_title") {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 1. Location & Prayer Times (GPS + City DB + Manual World Coordinates & IANA TimeZone)
            item(key = "group_location") {
                SettingsGroupCard(title = "1. الموقع الجغرافي والمنطقة الزمنية") {
                    SettingsActionRow(
                        title = "الموقع الحالي (${settings.locationSource.labelAr})",
                        subtitle = "${settings.cityName} — ${settings.countryName}\n" +
                            "الإحداثيات: (${String.format(Locale.US, "%.4f, %.4f", settings.latitude, settings.longitude)}) • المنطقة الزمنية: ${settings.timeZoneId}",
                        trailingText = "تغيير",
                        testTag = "settings_city_button",
                        onClick = { showCityDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (permissionStatus.hasCoarseLocation) {
                                    onDetectGpsLocation()
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_gps_button")
                        ) {
                            Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تحديد GPS")
                        }
                        OutlinedButton(
                            onClick = { showCityDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("قائمة المدن")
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
                        Text("إدخال أي موقع في العالم يدوياً (إحداثيات + منطقة زمنية)")
                    }
                }
            }

            // 2. Calculation Method & Asr Madhhab (Ahlus Sunnah wal Jama'ah)
            item(key = "group_calculation") {
                SettingsGroupCard(title = "2. طريقة الحساب ومذهب العصر (أهل السنة والجماعة)") {
                    SettingsActionRow(
                        title = "طريقة حساب المواقيت المعتمدة",
                        subtitle = "${settings.calculationMethod.labelAr}\nالمرجع: ${settings.calculationMethod.referenceAuthorityAr}",
                        trailingText = "تعديل",
                        testTag = "settings_method_button",
                        onClick = { showMethodDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "حساب وقت العصر (المذاهب الأربعة)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AsrMadhhab.entries.forEach { madhhab ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectAsrMadhhab(madhhab) }
                                    .testTag("settings_madhhab_${madhhab.id.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.asrMadhhab == madhhab,
                                    onClick = { onSelectAsrMadhhab(madhhab) }
                                )
                                Text(text = madhhab.labelAr, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        title = "قاعدة خطوط العرض العليا",
                        subtitle = settings.highLatitudeRule.labelAr,
                        trailingText = "تغيير",
                        testTag = "settings_high_lat_button",
                        onClick = { showHighLatDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = "زيادة عشاء رمضان (+30 دقيقة)",
                        subtitle = "يُطبَّق تلقائياً مع تقويم أم القرى خلال شهر رمضان المبارك",
                        checked = settings.ramadanIshaPlus30,
                        testTag = "settings_ramadan_isha_switch",
                        onCheckedChange = onSetRamadanIshaPlus30
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        title = "تعديل فروق الدقائق",
                        subtitle = "فجر ${settings.adjustments.fajr} • شروق ${settings.adjustments.sunrise} • ظهر ${settings.adjustments.dhuhr} • عصر ${settings.adjustments.asr} • مغرب ${settings.adjustments.maghrib} • عشاء ${settings.adjustments.isha}",
                        trailingText = "ضبط",
                        testTag = "settings_adjustments_button",
                        onClick = { showAdjustmentsDialog = true }
                    )
                }
            }

            // 2.5. Iqamah System & Ishraq Offset Settings
            item(key = "group_iqamah_ishraq") {
                SettingsGroupCard(title = "3. نظام الإقامة ووقت صلاة الإشراق") {
                    SettingsSwitchRow(
                        title = "إظهار شريط العد التنازلي للإقامة بعد الأذان",
                        subtitle = "يظهر شريط تقدم هادئ في الرئيسية بعد دخول وقت الفريضة بالدقائق والثواني",
                        checked = settings.iqamahEnabled,
                        testTag = "settings_iqamah_enabled_switch",
                        onCheckedChange = onSetIqamahEnabled
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = "تشغيل صوت «حان الآن موعد إقامة الصلاة» عند الاكتمال",
                        subtitle = "يُشغّل تلقائياً مرة واحدة عند انتهاء وقت انتظار الإقامة",
                        checked = settings.iqamahSoundEnabled,
                        testTag = "settings_iqamah_sound_switch",
                        onCheckedChange = onSetIqamahSoundEnabled
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        title = "مدد انتظار الإقامة للصلوات الخمس",
                        subtitle = "فجر ${settings.iqamahDurations.fajrMinutes} د • ظهر ${settings.iqamahDurations.dhuhrMinutes} د • عصر ${settings.iqamahDurations.asrMinutes} د • مغرب ${settings.iqamahDurations.maghribMinutes} د • عشاء ${settings.iqamahDurations.ishaMinutes} د",
                        trailingText = "تخصيص",
                        testTag = "settings_iqamah_durations_button",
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
                        Text("معاينة صوت تنبيه إقامة الصلاة")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "فارق وقت صلاة الإشراق بعد شروق الشمس (ارتفاع الشمس قيد رمح)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "الشروق الفلكي ينتهي به وقت الفجر، وتبدأ صلاة الإشراق (أول الضحى) بعده بـ ${settings.ishraqOffsetMinutes} دقيقة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(10, 15, 20).forEach { mins ->
                            FilterChip(
                                selected = settings.ishraqOffsetMinutes == mins,
                                onClick = { onSetIshraqOffsetMinutes(mins) },
                                label = { Text("بعد الشروق بـ $mins د") },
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

            // 4. Adhan, Post-Adhan Dua & Unified Muezzins List
            item(key = "group_muezzins") {
                val effectiveMuezzinId = audioManifest.findEffectiveMuezzin(settings.selectedMuezzinId)?.id
                val filteredMuezzins = remember(audioManifest.muezzins, muezzinSearchQuery) {
                    val q = muezzinSearchQuery.trim()
                    if (q.isBlank()) audioManifest.muezzins
                    else audioManifest.muezzins.filter { it.displayName.contains(q, ignoreCase = true) }
                }

                SettingsGroupCard(title = "4. الأذان والمؤذنون (${audioManifest.muezzins.size} مؤذناً)") {
                    SettingsSwitchRow(
                        title = "تشغيل صوت الأذان للفرائض والجمعة",
                        subtitle = "يُشغّل بعد الإعلان بمجرى المنبه لصوت قوي وواضح، ولا يُشغّل مع السنن نهائياً",
                        checked = settings.adhanEnabled,
                        testTag = "settings_adhan_switch",
                        onCheckedChange = onSetAdhanEnabled
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsSwitchRow(
                        title = "تشغيل الدعاء بعد الأذان تلقائياً",
                        subtitle = "يبدأ تلقائياً بعد انتهاء الأذان في الفرائض والجمعة فقط",
                        checked = settings.postAdhanDuaEnabled,
                        testTag = "settings_post_adhan_dua_switch",
                        onCheckedChange = onSetPostAdhanDuaEnabled
                    )
                    audioManifest.postAdhanDua?.let { duaTrack ->
                        val isDuaPlaying = audioPlayback.activeTrackId == duaTrack.id &&
                            audioPlayback.phase != AudioPlaybackPhase.IDLE
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = duaTrack.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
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
                                    contentDescription = stringResource(
                                        if (isDuaPlaying) R.string.cd_audio_stop else R.string.cd_audio_preview
                                    ),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (audioManifest.muezzins.isEmpty()) {
                        Text(
                            text = "لا توجد تسجيلات مؤذنين مرفقة في فهرس audio_manifest.json حالياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        OutlinedTextField(
                            value = muezzinSearchQuery,
                            onValueChange = { muezzinSearchQuery = it },
                            label = { Text("ابحث باسم المؤذن…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_muezzin_search")
                        )

                        filteredMuezzins.forEach { track ->
                            val isSelected = effectiveMuezzinId == track.id
                            val isPlaying = audioPlayback.activeTrackId == track.id &&
                                audioPlayback.phase != AudioPlaybackPhase.IDLE
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMuezzin(track.id) }
                                    .padding(vertical = 3.dp)
                                    .testTag("muezzin_row_${track.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { onSelectMuezzin(track.id) }
                                    )
                                    Column {
                                        Text(
                                            text = track.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        )
                                        Text(
                                            text = formatAudioMeta(track),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            if (isPlaying) onStopAudio() else onPreviewAudio(track)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(
                                                if (isPlaying) R.string.cd_audio_stop else R.string.cd_audio_preview
                                            ),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (track.storage == AudioSourceStorage.INTERNAL_FILE) {
                                        IconButton(onClick = { onRemoveImportedAudio(track.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "حذف التسجيل",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            pendingImportKind = AudioKind.ADHAN
                            pendingImportTargetPrayer = ""
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_import_adhan_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استيراد مؤذن إضافي من الجهاز (MP3/OGG/WAV)")
                    }
                }
            }

            // 5. Voice Announcements & Optional Sunrise/Ishraq Alert (Internal bundled voices only — no track list or import UI shown)
            item(key = "group_announcements") {
                SettingsGroupCard(title = "5. النداء الصوتي للصلوات والسنن والشروق") {
                    SettingsSwitchRow(
                        title = "تشغيل النداء الصوتي قبل الأذان وعند دخول السنن",
                        subtitle = "يُشغّل نداء كل فريضة قبل الأذان تلقائياً، ونداء كل سنة أو نافلة بصوتها المخصص في الخلفية",
                        checked = settings.announcementsEnabled,
                        testTag = "settings_announcements_switch",
                        onCheckedChange = onSetAnnouncementsEnabled
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = "تنبيه وقت الشروق وصلاة الإشراق (بعد الشروق بـ ${settings.ishraqOffsetMinutes} د)",
                        subtitle = "يُشغّل نداء «حان الآن وقت الشروق» تلقائياً دون أذان أو دعاء",
                        checked = settings.sunriseReminderEnabled,
                        testTag = "settings_sunrise_switch",
                        onCheckedChange = onSetSunriseReminderEnabled
                    )
                }
            }

            // 6. Smart Offline Voice Reminders (Dhikr / Dua / Prayer Prep with Prayer-Time Quiet Guard)
            item(key = "group_voice_reminders") {
                VoiceReminderSettingsCard(
                    uiState = voiceReminderUiState,
                    audioPlayback = audioPlayback,
                    onSetEnabled = onSetVoiceRemindersEnabled,
                    onSetScreenUnlockEnabled = onSetVoiceReminderScreenUnlockEnabled,
                    onSetIntervalMinutes = onSetVoiceReminderIntervalMinutes,
                    onSetQuietHoursEnabled = onSetVoiceReminderQuietHoursEnabled,
                    onSetQuietHours = onSetVoiceReminderQuietHours,
                    onSetOnlyWhenScreenOn = onSetVoiceReminderOnlyWhenScreenOn,
                    onPreviewClip = onPreviewVoiceReminderClip,
                    onStopAudio = onStopAudio,
                    onTestVoiceReminder = onTestVoiceReminderNow
                )
            }

            // 7. Reminders, Permissions & Diagnostics
            item(key = "group_permissions") {
                SettingsGroupCard(title = "7. التذكيرات والصلاحيات وتشخيص المحرك") {
                    PermissionRow(
                        title = "صلاحية الإشعارات",
                        granted = permissionStatus.canPostNotifications,
                        fallbackNote = "مطلوبة لظهور تنبيهات أوقات الصلاة",
                        actionLabel = "تفعيل",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivity(PermissionStatusChecker.appNotificationSettingsIntent(context))
                            }
                        }
                    )
                    PermissionRow(
                        title = "المنبهات الدقيقة (Exact Alarms)",
                        granted = permissionStatus.canScheduleExactAlarms,
                        fallbackNote = "بديل متاح: جدولة قياسية قد تتأخر دقائق",
                        actionLabel = "إعدادات",
                        onAction = {
                            context.startActivity(PermissionStatusChecker.exactAlarmSettingsIntent(context))
                        }
                    )
                    PermissionRow(
                        title = "شاشة التنبيه فوق القفل",
                        granted = permissionStatus.canUseFullScreenIntent,
                        fallbackNote = "عند التعطيل يظهر إشعار عالي الأولوية كبديل آمن",
                        actionLabel = "إعدادات",
                        onAction = {
                            context.startActivity(PermissionStatusChecker.fullScreenIntentSettingsIntent(context))
                        }
                    )
                    PermissionRow(
                        title = "استثناء تحسين البطارية",
                        granted = permissionStatus.isIgnoringBatteryOptimizations,
                        fallbackNote = "يساعد على ثبات المنبهات في الخلفية",
                        actionLabel = "فتح",
                        onAction = {
                            runCatching {
                                context.startActivity(PermissionStatusChecker.batteryOptimizationSettingsIntent())
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onRescheduleNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reschedule_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.rafiqColors.solidActionBg,
                            contentColor = MaterialTheme.rafiqColors.solidActionContent
                        )
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إعادة جدولة التنبيهات الآن (المجدول حالياً: $scheduledCount)")
                    }

                    OutlinedButton(
                        onClick = { showDiagnosticsDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_diagnostics_button")
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فتح شاشة تشخيص المواقيت الفلكية والمنبهات")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "اختبار فعلي للجدولة عبر AlarmManager والخدمة الخلفية",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "يمكنك قفل الشاشة بعد الضغط للتحقق من تشغيل التسلسل الصوتي الكامل تلقائياً بعد 5 ثوانٍ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { onScheduleLiveTestAlarm(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_fard_alarm_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختبار منبه فريضة بعد 5 ثوانٍ (إعلان ← أذان ← دعاء)")
                    }
                    OutlinedButton(
                        onClick = { onScheduleLiveTestAlarm(false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_sunnah_alarm_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختبار منبه سنة بعد 5 ثوانٍ (إعلان فقط دون أذان)")
                    }
                }
            }

            // 8. Personal Greeting, Appearance & Date + Alert Preview
            item(key = "group_appearance") {
                SettingsGroupCard(title = "8. الترحيب الشخصي والمظهر والتاريخ") {
                    SettingsActionRow(
                        title = "الاسم المحفوظ في رسالة الترحيب المنقوشة",
                        subtitle = if (settings.userName.isNotBlank()) {
                            "يظهر: «مرحباً يا ${settings.userName}» في شاشة البداية وأعلى الرئيسية"
                        } else {
                            "لم يُحدد اسم بعد — اضغط لكتابة اسمك بالخط العربي المنقوش"
                        },
                        trailingText = if (settings.userName.isNotBlank()) "تعديل الاسم" else "إضافة اسم",
                        testTag = "settings_user_name_button",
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
                        Text("عرض فيديو الترحيب واللوحة المنقوشة الآن")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = "تنسيق 24 ساعة",
                        subtitle = if (settings.use24HourFormat) "مثال: 18:16" else "مثال: 06:16 م",
                        checked = settings.use24HourFormat,
                        testTag = "settings_24h_switch",
                        onCheckedChange = onSetUse24Hour
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("تعديل التاريخ الهجري", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "الفارق الحالي: ${settings.hijriAdjustmentDays} يوم",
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        title = "الوضع الداكن",
                        subtitle = "ألوان ليلية مريحة للعين",
                        checked = settings.darkThemeEnabled,
                        testTag = "settings_dark_theme_switch",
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
                        Text("معاينة شاشة تنبيه وقت الصلاة والأذان الآن")
                    }
                }
            }

            // 9. App Info & Database Import
            item(key = "group_app_info") {
                SettingsGroupCard(title = "9. معلومات التطبيق وقاعدة البيانات") {
                    Text(
                        text = "رفيق الصلاة والسنن — إصدار 2.0 (يعمل دون إنترنت بالكامل)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "مصدر البيانات الحالي: ${settings.databaseSourceLabel} ($totalDatabaseRecords سجل محمّل في Room)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "يمكنك استيراد ملف قاعدة_بيانات_الصلوات_للتطبيق.json المخصص مباشرة دون الحاجة لصلاحيات التخزين.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_import_json_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استيراد ملف قاعدة بيانات الصلوات (JSON)")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    // City Picker Dialog
    if (showCityDialog) {
        CityPickerDialog(
            currentCityId = settings.cityId,
            onSelect = { city ->
                onSelectCity(city)
                showCityDialog = false
            },
            onDismiss = { showCityDialog = false }
        )
    }

    // Manual World Location Dialog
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

    // Iqamah Durations Dialog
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

    // Prayer Diagnostics Dialog
    if (showDiagnosticsDialog) {
        PrayerDiagnosticsDialog(
            settings = settings,
            todaySchedule = todaySchedule,
            permissionStatus = permissionStatus,
            scheduledCount = scheduledCount,
            onDismiss = { showDiagnosticsDialog = false }
        )
    }

    // User Name Greeting Edit Dialog
    if (showUserNameDialog) {
        var draftUserName by remember(settings.userName) { mutableStateOf(settings.userName) }
        AlertDialog(
            onDismissRequest = { showUserNameDialog = false },
            title = { Text("الاسم الشخصي في رسالة الترحيب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "اكتب اسمك ليظهر بالخط العربي الأبيض المنقوش: «مرحباً يا [اسمك]» عند فتح التطبيق وفي أعلى الشاشة الرئيسية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draftUserName,
                        onValueChange = { if (it.length <= 30) draftUserName = it },
                        label = { Text("الاسم (مثال: محمد، علي...)") },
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
                        onSetUserName(draftUserName.trim())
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

    // Calculation Method Picker Dialog
    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("اختر طريقة الحساب المعتمدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CalculationMethod.entries.forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCalculationMethod(method)
                                    showMethodDialog = false
                                }
                                .padding(vertical = 6.dp),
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
                                Text(method.labelAr, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    method.referenceAuthorityAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

    // High-Latitude Rule Picker Dialog
    if (showHighLatDialog) {
        AlertDialog(
            onDismissRequest = { showHighLatDialog = false },
            title = { Text("قاعدة حساب خطوط العرض العليا") },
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
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.highLatitudeRule == rule,
                                onClick = {
                                    onSelectHighLatitudeRule(rule)
                                    showHighLatDialog = false
                                }
                            )
                            Text(rule.labelAr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHighLatDialog = false }) { Text("إغلاق") }
            }
        )
    }

    // Minute Adjustments Dialog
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

    // Name Prompt Dialog for Imported Audio File
    val uriToImport = pendingAudioUri
    if (uriToImport != null) {
        AlertDialog(
            onDismissRequest = { pendingAudioUri = null },
            title = {
                Text(
                    if (pendingImportKind == AudioKind.ADHAN) "اسم المؤذن للتسجيل"
                    else "اسم الإعلان الصوتي"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pendingAudioName,
                        onValueChange = { pendingAudioName = it },
                        label = { Text("الاسم المعروض") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pendingImportKind != AudioKind.ADHAN) {
                        val targets = if (pendingImportKind == AudioKind.ANNOUNCEMENT_FARD) {
                            FardKey.entries.map { it.prayerId to "صلاة ${it.arabicName}" }
                        } else {
                            listOf(
                                "sunnah_fajr_before" to "سنة الفجر",
                                "sunnah_dhuhr_before" to "سنة الظهر القبلية",
                                "nafilah_duha" to "صلاة الضحى",
                                "nafilah_qiyam" to "قيام الليل",
                                "nafilah_witr" to "صلاة الوتر"
                            )
                        }
                        Text("الصلاة المرتبطة بالإعلان:", style = MaterialTheme.typography.labelMedium)
                        targets.forEach { (pid, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pendingImportTargetPrayer = pid },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = pendingImportTargetPrayer == pid,
                                    onClick = { pendingImportTargetPrayer = pid }
                                )
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportAudio(
                            uriToImport,
                            pendingAudioName,
                            pendingImportKind,
                            pendingImportTargetPrayer
                        )
                        pendingAudioUri = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.rafiqColors.solidActionBg,
                        contentColor = MaterialTheme.rafiqColors.solidActionContent
                    )
                ) {
                    Text("اعتماد الملف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAudioUri = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    RafiqCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    trailingText: String,
    testTag: String,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = trailingText,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ext.solidActionContent,
                checkedTrackColor = ext.solidActionBg
            )
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    fallbackNote: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else ext.goldAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                Text(
                    text = if (granted) "مفعّلة وجاهزة" else fallbackNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun formatAudioMeta(track: AudioTrackEntry): String {
    val totalSec = (track.durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val durStr = if (mins > 0) "%d:%02d د".format(mins, secs) else "${secs} ث"
    val sizeKb = (track.fileSizeBytes / 1024L).coerceAtLeast(1L)
    val sizeStr = if (sizeKb >= 1024L) "%.1f MB".format(sizeKb / 1024.0) else "$sizeKb KB"
    return "${track.format.uppercase()} • $durStr • $sizeStr"
}
