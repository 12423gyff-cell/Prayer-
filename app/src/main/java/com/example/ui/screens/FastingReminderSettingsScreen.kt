package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.UserSettings
import com.example.domain.HijriFastingEngine
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.RafiqCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.rafiqColors
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FastingReminderSettingsScreen(
    settings: UserSettings,
    onSetFastingRemindersEnabled: (Boolean) -> Unit,
    onSetMonThuEnabled: (Boolean) -> Unit,
    onSetWhiteDaysEnabled: (Boolean) -> Unit,
    onSetSeasonalEnabled: (Boolean) -> Unit,
    onSetTriggerMode: (String) -> Unit,
    onSetTriggerOffsetMinutes: (Int) -> Unit,
    onSetCustomTime: (hour: Int, minute: Int) -> Unit,
    onSetSuhoorLeadMinutes: (Int) -> Unit,
    onSetPlayVoiceWithNotification: (Boolean) -> Unit,
    onSetHijriAdjustment: (Int) -> Unit,
    onPreviewFastingClip: (clipId: String, titleAr: String) -> Unit,
    onSendTestNotification: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val ext = MaterialTheme.rafiqColors

    val todayHijri = remember(settings.timeZoneId, settings.hijriAdjustmentDays) {
        HijriFastingEngine.resolveHijriDate(
            epochMillis = System.currentTimeMillis(),
            timeZone = TimeZone.getTimeZone(settings.timeZoneId),
            hijriAdjustmentDays = settings.hijriAdjustmentDays
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("fasting_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "رجوع",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    EngravedCalligraphyText(
                        text = "إعدادات تذكير الصيام والسحور",
                        fontSize = 23.sp,
                        lineHeight = 36.sp,
                        solidColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "master_toggle") {
                RafiqCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = ext.softAccentBg
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تذكير الليلة السابقة لصيام الغد",
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "تنبيه دقيق بالحديث النبوي مع زر «نويت الصيام — ذكّرني بالسحور» وتأجيل ساعة",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.fastingRemindersEnabled,
                            onCheckedChange = onSetFastingRemindersEnabled,
                            modifier = Modifier.testTag("fasting_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item(key = "categories") {
                RafiqCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "أيام الصيام المسنون المفعّلة",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FastingToggleRow(
                            title = "صيام الإثنين والخميس",
                            subtitle = "تُعرض الأعمال يوم الإثنين والخميس",
                            checked = settings.fastingMonThuEnabled,
                            enabled = settings.fastingRemindersEnabled,
                            testTag = "fasting_toggle_mon_thu",
                            onCheckedChange = onSetMonThuEnabled
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FastingToggleRow(
                            title = "الأيام البيض (١٣ و١٤ و١٥ هـ)",
                            subtitle = "صيام ثلاثة أيام من كل شهر هجري",
                            checked = settings.fastingWhiteDaysEnabled,
                            enabled = settings.fastingRemindersEnabled,
                            testTag = "fasting_toggle_white_days",
                            onCheckedChange = onSetWhiteDaysEnabled
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FastingToggleRow(
                            title = "المواسم السنوية (عرفة وعاشوراء وتاسوعاء)",
                            subtitle = "تاسوعاء وعاشوراء وعرفة والعشر من ذي الحجة وست من شوال",
                            checked = settings.fastingSeasonalEnabled,
                            enabled = settings.fastingRemindersEnabled,
                            testTag = "fasting_toggle_seasonal",
                            onCheckedChange = onSetSeasonalEnabled
                        )
                    }
                }
            }

            item(key = "timing_mode") {
                RafiqCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "وقت تنبيه الليلة السابقة",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val modes = listOf(
                                "AFTER_MAGHRIB" to "بعد المغرب",
                                "AFTER_ISHA" to "بعد العشاء",
                                "CUSTOM_HOUR" to "ساعة مخصصة"
                            )
                            modes.forEach { (id, label) ->
                                FilterChip(
                                    selected = settings.fastingTriggerMode == id,
                                    onClick = { onSetTriggerMode(id) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("fasting_mode_$id"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.softAccentBg,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }

                        if (settings.fastingTriggerMode == "CUSTOM_HOUR") {
                            val formattedHour = String.format(
                                Locale.US,
                                "%02d:%02d",
                                settings.fastingCustomHour,
                                settings.fastingCustomMinute
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الساعة المختارة مساءً", style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val total = (settings.fastingCustomHour * 60 + settings.fastingCustomMinute - 15)
                                                .coerceIn(17 * 60, 23 * 60 + 45)
                                            onSetCustomTime(total / 60, total % 60)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "تقليل 15 دقيقة")
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.goldSoftBg,
                                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = formattedHour,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.goldSoftText
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val total = (settings.fastingCustomHour * 60 + settings.fastingCustomMinute + 15)
                                                .coerceIn(17 * 60, 23 * 60 + 45)
                                            onSetCustomTime(total / 60, total % 60)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "زيادة 15 دقيقة")
                                    }
                                }
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(15, 30, 45, 60).forEach { mins ->
                                    FilterChip(
                                        selected = settings.fastingTriggerOffsetMinutes == mins,
                                        onClick = { onSetTriggerOffsetMinutes(mins) },
                                        label = { Text("بعدها بـ $mins د") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "suhoor_lead") {
                RafiqCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "توقيت منبه السحور (عند نية الصيام)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(30, 45, 60, 90).forEach { mins ->
                                FilterChip(
                                    selected = settings.suhoorLeadMinutesBeforeFajr == mins,
                                    onClick = { onSetSuhoorLeadMinutes(mins) },
                                    label = { Text("قبل الفجر بـ $mins د") },
                                    modifier = Modifier.testTag("suhoor_lead_$mins"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.goldSoftBg,
                                        selectedLabelColor = ext.goldSoftText
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item(key = "hijri_calibration") {
                RafiqCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "معايرة التاريخ الهجري للرؤية",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.textPrimary
                            )
                            Text(
                                text = todayHijri.formattedFullAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSetHijriAdjustment((settings.hijriAdjustmentDays - 1).coerceIn(-2, 2)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("fasting_hijri_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "إنقاص يوم هجري")
                            }
                            Text(
                                text = if (settings.hijriAdjustmentDays >= 0) "+${settings.hijriAdjustmentDays}" else "${settings.hijriAdjustmentDays}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { onSetHijriAdjustment((settings.hijriAdjustmentDays + 1).coerceIn(-2, 2)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("fasting_hijri_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "زيادة يوم هجري")
                            }
                        }
                    }
                }
            }

            item(key = "voice_clips_and_test") {
                RafiqCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FastingToggleRow(
                            title = "تشغيل التذكير الصوتي مع الإشعار المسائي",
                            subtitle = "يُشغّل حديث الأيام البيض أو الإثنين والخميس المدمج محلياً",
                            checked = settings.playFastingVoiceWithNotification,
                            enabled = settings.fastingRemindersEnabled,
                            testTag = "fasting_toggle_voice",
                            onCheckedChange = onSetPlayVoiceWithNotification
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewFastingClip(HijriFastingEngine.CLIP_WHITE_DAYS_ID, "الأيام البيض") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("الأيام البيض", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onPreviewFastingClip(HijriFastingEngine.CLIP_MON_THU_HADITH_ID, "الإثنين والخميس") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("الحديث", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onPreviewFastingClip(HijriFastingEngine.CLIP_MON_THU_REMINDER_ID, "تذكير سريع") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تذكير", fontSize = 12.sp, maxLines = 1)
                            }
                        }

                        Button(
                            onClick = onSendTestNotification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fasting_test_notification_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختبار إشعار تذكير الصيام الآن")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FastingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = ext.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}
