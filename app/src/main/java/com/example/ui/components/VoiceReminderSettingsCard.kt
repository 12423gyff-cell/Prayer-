package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioPlaybackPhase
import com.example.audio.AudioPlaybackUiState
import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceReminderClip
import com.example.audio.VoiceReminderUiState
import com.example.domain.VoiceReminderPolicy
import com.example.ui.theme.rafiqColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceReminderSettingsCard(
    uiState: VoiceReminderUiState,
    audioPlayback: AudioPlaybackUiState,
    onSetEnabled: (Boolean) -> Unit,
    onSetIntervalMinutes: (Int) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHours: (startHour: Int, endHour: Int) -> Unit,
    onSetOnlyWhenScreenOn: (Boolean) -> Unit,
    onPreviewClip: (VoiceReminderClip) -> Unit,
    onStopAudio: () -> Unit,
    onTestVoiceReminder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MaterialTheme.rafiqColors
    RafiqCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_voice_reminders_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section Title + Master Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "6. التذكير التلقائي بالتسجيلات الصوتية",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "أذكار وأدعية وتحفيز للصلاة بصوت قصير وعفوي دون شاشة منبثقة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = uiState.enabled,
                    onCheckedChange = onSetEnabled,
                    modifier = Modifier.testTag("settings_voice_reminders_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ext.solidActionContent,
                        checkedTrackColor = ext.solidActionBg
                    )
                )
            }

            // Always-visible Prayer Guard Assurance Pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ext.softAccentBg,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = ext.softAccentText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "حماية تلقائية لأوقات الصلاة: يُمنع التشغيل قبل كل أذان بـ 5 دقائق وحتى بعده بـ 30 دقيقة، مع احترام الوضع الصامت والمكالمات.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Live Guard Status & Next Safe Trigger Slot
                    val guardEval = uiState.currentGuardStatus
                    val statusBg = if (guardEval.allowed) ext.softAccentBg else ext.warningBg
                    val statusTextColor = if (guardEval.allowed) ext.softAccentText else ext.warningText
                    val statusHeadline = when (guardEval.reason) {
                        VoiceGuardBlockReason.PRAYER_GUARD_WINDOW ->
                            "حارس الصلاة نشط الآن (فترة حماية ${guardEval.blockingPrayerNameAr})"
                        VoiceGuardBlockReason.NIGHT_QUIET_HOURS ->
                            "فترة الهدوء الليلي نشطة الآن (متوقف مؤقتاً)"
                        else ->
                            "الوقت الحالي آمن للتذكير بين الصلوات"
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_guard_status_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = statusBg
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = statusTextColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = statusHeadline,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = statusTextColor
                                )
                            }
                            if (uiState.nextSafeTriggerText.isNotBlank()) {
                                Text(
                                    text = "أقرب موعد آمن مجدول: ${uiState.nextSafeTriggerText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Cadence / Interval Selection
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "وتيرة التذكير خلال اليوم",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val intervals = listOf(
                            60 to "كل ساعة",
                            120 to "كل ساعتين",
                            180 to "كل 3 ساعات"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            intervals.forEach { (minutes, label) ->
                                val selected = uiState.intervalMinutes == minutes
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetIntervalMinutes(minutes) },
                                    label = { Text(label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_interval_$minutes"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.solidActionBg,
                                        selectedLabelColor = ext.solidActionContent
                                    )
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Night Quiet Hours
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = null,
                                tint = ext.goldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "فترة الهدوء الليلي",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (uiState.quietHoursEnabled) {
                                        "إيقاف تلقائي من ${VoiceReminderPolicy.formatArabicHour(uiState.quietStartHour)} حتى ${VoiceReminderPolicy.formatArabicHour(uiState.quietEndHour)}"
                                    } else {
                                        "معطّلة — التذكير متاح طوال اليوم خارج أوقات الصلاة"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = uiState.quietHoursEnabled,
                            onCheckedChange = onSetQuietHoursEnabled,
                            modifier = Modifier.testTag("voice_quiet_hours_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ext.solidActionContent,
                                checkedTrackColor = ext.solidActionBg
                            )
                        )
                    }

                    AnimatedVisibility(visible = uiState.quietHoursEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "بداية الهدوء الليلي",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(21, 22, 23, 0).forEach { startHour ->
                                    FilterChip(
                                        selected = uiState.quietStartHour == startHour,
                                        onClick = { onSetQuietHours(startHour, uiState.quietEndHour) },
                                        label = { Text(VoiceReminderPolicy.formatArabicHour(startHour)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.solidActionBg,
                                            selectedLabelColor = ext.solidActionContent
                                        )
                                    )
                                }
                            }
                            Text(
                                text = "نهاية الهدوء الليلي",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(4, 5, 6, 7).forEach { endHour ->
                                    FilterChip(
                                        selected = uiState.quietEndHour == endHour,
                                        onClick = { onSetQuietHours(uiState.quietStartHour, endHour) },
                                        label = { Text(VoiceReminderPolicy.formatArabicHour(endHour)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ext.solidActionBg,
                                            selectedLabelColor = ext.solidActionContent
                                        )
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Screen-On-Only smart option
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "التشغيل فقط عند استخدام الهاتف",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "عند تفعيله يُشغّل التسجيل فقط والشاشة مفتوحة، وعند إيقافه يعمل بالخلفية مع احترام الوضع الصامت",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.onlyWhenScreenOn,
                            onCheckedChange = onSetOnlyWhenScreenOn,
                            modifier = Modifier.testTag("voice_screen_only_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ext.solidActionContent,
                                checkedTrackColor = ext.solidActionBg
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Bundled Voice Clips Status / List (Bundled only, no file picker per user preference)
                    val verifiedClips = uiState.catalog.verifiedClips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "التسجيلات الصوتية المدمجة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPillBadge(
                                text = if (verifiedClips.isEmpty()) "جاهز للإضافة" else "${verifiedClips.size} مقطع جاهز",
                                tone = if (verifiedClips.isEmpty()) "gold" else "soft"
                            )
                        }

                        if (verifiedClips.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = ext.goldSoftBg
                            ) {
                                Text(
                                    text = "البنية الكاملة للجدولة وحماية أوقات الصلاة مفعّلة وجاهزة؛ بانتظار إضافة تسجيلاتك الصوتية المدمجة لتعمل تلقائياً بتدوير ذكي دون تكرار.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.goldSoftText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            verifiedClips.forEach { clip ->
                                val isPlaying = audioPlayback.activeTrackId == clip.id &&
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
                                            text = clip.titleAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = clip.category.labelAr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isPlaying) onStopAudio() else onPreviewClip(clip)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlaying) "إيقاف المعاينة" else "معاينة التسجيل",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = onTestVoiceReminder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_test_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تجربة التذكير الصوتي وفحص الحماية الآن")
                    }
                }
            }
        }
    }
}
