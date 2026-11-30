package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.settings.UserSettings
import com.example.domain.BuiltInCities
import com.example.domain.CityLocation
import com.example.domain.DailyPrayerSchedule
import com.example.domain.IqamahDurations
import com.example.domain.LocationProfile
import com.example.domain.PrayerMinuteAdjustments
import com.example.scheduler.DevicePermissionStatus
import com.example.ui.theme.rafiqColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun CityPickerDialog(
    currentCityId: String,
    onSelect: (CityLocation) -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(filter) {
        if (filter.isBlank()) BuiltInCities.cities
        else BuiltInCities.cities.filter {
            it.nameAr.contains(filter.trim()) ||
                it.countryAr.contains(filter.trim()) ||
                it.timeZoneId.contains(filter.trim(), ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر المدينة (دون إنترنت • ${BuiltInCities.cities.size} مدينة)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("ابحث عن مدينة أو دولة أو منطقة زمنية…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(290.dp)) {
                    items(filtered, key = { it.id }) { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(city) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = city.id == currentCityId,
                                onClick = { onSelect(city) }
                            )
                            Column {
                                Text(
                                    text = "${city.nameAr} — ${city.countryAr}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${city.timeZoneId} • (${String.format(Locale.US, "%.4f, %.4f", city.latitude, city.longitude)})",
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
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualWorldLocationDialog(
    initialName: String,
    initialCountry: String,
    initialLatitude: Double,
    initialLongitude: Double,
    initialTimeZoneId: String,
    onSave: (nameAr: String, countryAr: String, latitude: Double, longitude: Double, timeZoneId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameAr by remember { mutableStateOf(initialName) }
    var countryAr by remember { mutableStateOf(initialCountry) }
    var latText by remember { mutableStateOf(String.format(Locale.US, "%.4f", initialLatitude)) }
    var lonText by remember { mutableStateOf(String.format(Locale.US, "%.4f", initialLongitude)) }
    var selectedTz by remember { mutableStateOf(initialTimeZoneId.ifBlank { "Asia/Aden" }) }
    var tzFilter by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableTimeZones = remember(tzFilter) {
        val base = BuiltInCities.supportedIanaTimeZones
        if (tzFilter.isBlank()) base
        else base.filter { (id, label) ->
            id.contains(tzFilter.trim(), ignoreCase = true) ||
                label.contains(tzFilter.trim(), ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديد أي موقع في العالم يدوياً") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "أدخل إحداثيات أي مدينة أو موقع في العالم مع اختيار المنطقة الزمنية الرسمية (IANA TimeZone) لضبط المؤقت بدقة دون الاعتماد على توقيت الجهاز.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    OutlinedTextField(
                        value = nameAr,
                        onValueChange = { nameAr = it },
                        label = { Text("اسم الموقع أو المدينة") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_loc_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = countryAr,
                        onValueChange = { countryAr = it },
                        label = { Text("الدولة أو الإقليم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = {
                                latText = it
                                validationError = null
                            },
                            label = { Text("خط العرض (-90..90)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_loc_lat_input")
                        )
                        OutlinedTextField(
                            value = lonText,
                            onValueChange = {
                                lonText = it
                                validationError = null
                            },
                            label = { Text("خط الطول (-180..180)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_loc_lon_input")
                        )
                    }
                }
                if (validationError != null) {
                    item {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                item {
                    Text(
                        text = "المنطقة الزمنية الرسمية المختارة: $selectedTz",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    OutlinedTextField(
                        value = tzFilter,
                        onValueChange = { tzFilter = it },
                        label = { Text("ابحث عن المنطقة الزمنية (مثال: Asia/Aden أو Europe/London)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableTimeZones.forEach { (tzId, tzLabel) ->
                            FilterChip(
                                selected = selectedTz == tzId,
                                onClick = { selectedTz = tzId },
                                label = {
                                    Text(
                                        text = tzLabel,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.rafiqColors.softAccentBg,
                                    selectedLabelColor = MaterialTheme.rafiqColors.softAccentText
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.trim().toDoubleOrNull()
                    val lon = lonText.trim().toDoubleOrNull()
                    if (lat == null || lon == null || !LocationProfile.isValidCoordinates(lat, lon)) {
                        validationError = "يرجى إدخال خط عرض صحيح بين -90 و 90 وخط طول بين -180 و 180 (وليس 0,0)"
                    } else {
                        onSave(nameAr, countryAr, lat, lon, selectedTz)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.rafiqColors.solidActionBg,
                    contentColor = MaterialTheme.rafiqColors.solidActionContent
                ),
                modifier = Modifier.testTag("manual_loc_save_button")
            ) {
                Text("تثبيت الموقع والمؤقت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun IqamahDurationsDialog(
    initial: IqamahDurations,
    onSave: (IqamahDurations) -> Unit,
    onDismiss: () -> Unit
) {
    var dur by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مدة انتظار الإقامة لكل صلاة (بالدقائق)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "تبدأ مدة الانتظار فور دخول وقت الأذان، ويظهر شريط التقدم الهادئ في الشاشة الرئيسية حتى اكتمال الوقت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AdjustmentStepperRow("صلاة الفجر", dur.fajrMinutes, minVal = 0, maxVal = 120) {
                    dur = dur.copy(fajrMinutes = it)
                }
                AdjustmentStepperRow("صلاة الظهر", dur.dhuhrMinutes, minVal = 0, maxVal = 120) {
                    dur = dur.copy(dhuhrMinutes = it)
                }
                AdjustmentStepperRow("صلاة العصر", dur.asrMinutes, minVal = 0, maxVal = 120) {
                    dur = dur.copy(asrMinutes = it)
                }
                AdjustmentStepperRow("صلاة المغرب", dur.maghribMinutes, minVal = 0, maxVal = 120) {
                    dur = dur.copy(maghribMinutes = it)
                }
                AdjustmentStepperRow("صلاة العشاء", dur.ishaMinutes, minVal = 0, maxVal = 120) {
                    dur = dur.copy(ishaMinutes = it)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(dur) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.rafiqColors.solidActionBg,
                    contentColor = MaterialTheme.rafiqColors.solidActionContent
                )
            ) { Text("حفظ مدد الإقامة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun MinuteAdjustmentsDialog(
    initial: PrayerMinuteAdjustments,
    onSave: (PrayerMinuteAdjustments) -> Unit,
    onDismiss: () -> Unit
) {
    var adj by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فروق الدقائق لكل صلاة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdjustmentStepperRow("الفجر", adj.fajr) { adj = adj.copy(fajr = it) }
                AdjustmentStepperRow("الشروق", adj.sunrise) { adj = adj.copy(sunrise = it) }
                AdjustmentStepperRow("الظهر", adj.dhuhr) { adj = adj.copy(dhuhr = it) }
                AdjustmentStepperRow("العصر", adj.asr) { adj = adj.copy(asr = it) }
                AdjustmentStepperRow("المغرب", adj.maghrib) { adj = adj.copy(maghrib = it) }
                AdjustmentStepperRow("العشاء", adj.isha) { adj = adj.copy(isha = it) }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(adj) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.rafiqColors.solidActionBg,
                    contentColor = MaterialTheme.rafiqColors.solidActionContent
                )
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun PrayerDiagnosticsDialog(
    settings: UserSettings,
    todaySchedule: DailyPrayerSchedule?,
    permissionStatus: DevicePermissionStatus,
    scheduledCount: Int,
    onDismiss: () -> Unit
) {
    val tz = remember(settings.timeZoneId) { TimeZone.getTimeZone(settings.timeZoneId) }
    val localFormatter = remember(settings.timeZoneId) {
        SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = tz }
    }
    val utcFormatter = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }
    fun fmtLocal(ms: Long): String = if (ms > 0L) localFormatter.format(Date(ms)) else "--:--:--"
    fun fmtUtc(ms: Long): String = if (ms > 0L) utcFormatter.format(Date(ms)) else "--"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تشخيص محرك المواقيت والمنبهات") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .height(410.dp)
                    .testTag("diagnostics_dialog_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    DiagnosticSectionBox(
                        title = "١. الموقع الجغرافي والمنطقة الزمنية",
                        lines = listOf(
                            "الموقع: ${settings.cityName} (${settings.countryName})",
                            "مصدر الموقع: ${settings.locationSource.labelAr}",
                            "الإحداثيات: lat=${String.format(Locale.US, "%.5f", settings.latitude)}, lon=${String.format(Locale.US, "%.5f", settings.longitude)}",
                            "المنطقة الزمنية (IANA): ${settings.timeZoneId}",
                            "اتجاه القبلة: ${String.format(Locale.US, "%.2f° من الشمال الحقيقي", todaySchedule?.qiblaDirectionDegrees ?: 0.0)}"
                        )
                    )
                }
                item {
                    val ishaRuleText = settings.calculationMethod.ishaMinutesAfterMaghrib?.let { "$it دقيقة بعد المغرب" }
                        ?: "${settings.calculationMethod.ishaAngle}°"
                    DiagnosticSectionBox(
                        title = "٢. إعدادات الحساب الشرعي (أهل السنة والجماعة)",
                        lines = listOf(
                            "الطريقة: ${settings.calculationMethod.labelAr}",
                            "الجهة المرجعية: ${settings.calculationMethod.referenceAuthorityAr}",
                            "زاوية الفجر: ${settings.calculationMethod.fajrAngle}° • العشاء: $ishaRuleText",
                            "مذهب العصر: ${settings.asrMadhhab.labelAr}",
                            "خطوط العرض العليا: ${settings.highLatitudeRule.labelAr}",
                            "التاريخ المحلي: ${todaySchedule?.dateKey ?: "--"}"
                        )
                    )
                }
                if (todaySchedule != null) {
                    item {
                        DiagnosticSectionBox(
                            title = "٣. المواقيت الفلكية الخام مقابل النهائية (بالتوقيت المحلي و UTC)",
                            lines = listOf(
                                "الفجر: خام ${fmtLocal(todaySchedule.rawFajrMillis)} | نهائي ${fmtLocal(todaySchedule.fajrMillis)} (${fmtUtc(todaySchedule.fajrMillis)})",
                                "الشروق: خام ${fmtLocal(todaySchedule.rawSunriseMillis)} | نهائي ${fmtLocal(todaySchedule.sunriseMillis)}",
                                "صلاة الإشراق (+${todaySchedule.ishraqOffsetMinutes} د): ${fmtLocal(todaySchedule.ishraqMillis)}",
                                "الظهر: خام ${fmtLocal(todaySchedule.rawDhuhrMillis)} | نهائي ${fmtLocal(todaySchedule.dhuhrMillis)} (${fmtUtc(todaySchedule.dhuhrMillis)})",
                                "العصر: خام ${fmtLocal(todaySchedule.rawAsrMillis)} | نهائي ${fmtLocal(todaySchedule.asrMillis)} (${fmtUtc(todaySchedule.asrMillis)})",
                                "المغرب: خام ${fmtLocal(todaySchedule.rawMaghribMillis)} | نهائي ${fmtLocal(todaySchedule.maghribMillis)} (${fmtUtc(todaySchedule.maghribMillis)})",
                                "العشاء: خام ${fmtLocal(todaySchedule.rawIshaMillis)} | نهائي ${fmtLocal(todaySchedule.ishaMillis)} (${fmtUtc(todaySchedule.ishaMillis)})",
                                "منتصف الليل الشرعي: ${fmtLocal(todaySchedule.middleOfTheNightMillis)}",
                                "الثلث الأخير من الليل: ${fmtLocal(todaySchedule.lastThirdOfNightMillis)}"
                            )
                        )
                    }
                }
                item {
                    DiagnosticSectionBox(
                        title = "٤. حالة الإقامة والمنبهات والصلاحيات",
                        lines = listOf(
                            "شريط الإقامة: ${if (settings.iqamahEnabled) "مفعّل" else "متوقف"} • صوت الإقامة: ${if (settings.iqamahSoundEnabled) "مفعّل" else "متوقف"}",
                            "مدد الإقامة (د): فجر ${settings.iqamahDurations.fajrMinutes} • ظهر ${settings.iqamahDurations.dhuhrMinutes} • عصر ${settings.iqamahDurations.asrMinutes} • مغرب ${settings.iqamahDurations.maghribMinutes} • عشاء ${settings.iqamahDurations.ishaMinutes}",
                            "المنبهات المجدولة حالياً في AlarmManager: $scheduledCount",
                            "صلاحية المنبهات الدقيقة: ${if (permissionStatus.canScheduleExactAlarms) "ممنوحة (setAlarmClock)" else "قياسية"}",
                            "صلاحية الإشعارات: ${if (permissionStatus.canPostNotifications) "ممنوحة" else "غير ممنوحة"}",
                            "استثناء البطارية: ${if (permissionStatus.isIgnoringBatteryOptimizations) "مفعّل" else "غير مفعّل"}"
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun DiagnosticSectionBox(
    title: String,
    lines: List<String>
) {
    val ext = MaterialTheme.rafiqColors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.softAccentBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ext.softAccentText
            )
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            lines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun AdjustmentStepperRow(
    label: String,
    value: Int,
    minVal: Int = -30,
    maxVal: Int = 30,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onChange((value - 1).coerceIn(minVal, maxVal)) }) { Text("-") }
            Text("$value د", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { onChange((value + 1).coerceIn(minVal, maxVal)) }) { Text("+") }
        }
    }
}
