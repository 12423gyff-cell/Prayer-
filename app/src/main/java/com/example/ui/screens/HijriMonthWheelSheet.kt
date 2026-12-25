package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.UserSettings
import com.example.domain.HijriFastingEngine
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.rafiqColors
import java.util.TimeZone
import kotlin.math.abs

/**
 * ورقة بكرة الشهر الهجري الكاملة (Snap Fling Wheel):
 * تُفتح عند النقر على البطاقة الوسطى في أداة الشاشة الرئيسية أو من شاشة المؤقت الهجري،
 * وتعرض أيام الشهر الهجري الكامل (29/30 يوماً) بتأثير عمق بصري وتحديد شارات الصيام المسنون.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HijriMonthWheelSheet(
    settings: UserSettings,
    onPreviewFastingClip: (clipId: String, titleAr: String) -> Unit,
    onOpenFastingSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val days = remember(
        settings.timeZoneId,
        settings.hijriAdjustmentDays,
        settings.fastingMonThuEnabled,
        settings.fastingWhiteDaysEnabled,
        settings.fastingSeasonalEnabled
    ) {
        HijriFastingEngine.getHijriMonthWheelDays(
            todayEpochMillis = System.currentTimeMillis(),
            timeZone = TimeZone.getTimeZone(settings.timeZoneId),
            hijriAdjustmentDays = settings.hijriAdjustmentDays,
            includeMonThu = settings.fastingMonThuEnabled,
            includeWhiteDays = settings.fastingWhiteDaysEnabled,
            includeSeasonal = settings.fastingSeasonalEnabled
        )
    }

    val initialIndex = remember(days) { days.indexOfFirst { it.isToday }.coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val focusedIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - center) }?.index
                ?: initialIndex
        }
    }
    val focusedDay = days.getOrNull(focusedIndex) ?: days.firstOrNull()

    LaunchedEffect(initialIndex) {
        if (days.isNotEmpty()) {
            listState.scrollToItem((initialIndex - 1).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "بكرة الشهر الهجري والصيام المسنون",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (focusedDay != null) {
                        Text(
                            text = "${focusedDay.hijri.monthNameAr} ${focusedDay.hijri.year} هـ",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("month_wheel_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                }
            }

            // Smooth Snap Fling Wheel Container
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
                shape = RoundedCornerShape(20.dp),
                color = ext.softAccentBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
            ) {
                LazyColumn(
                    state = listState,
                    flingBehavior = snapBehavior,
                    contentPadding = PaddingValues(vertical = 76.dp, horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(days, key = { _, d -> d.hijri.dayOfMonth }) { index, day ->
                        val distance = abs(index - focusedIndex)
                        val isCenter = distance == 0
                        val itemAlpha = when (distance) {
                            0 -> 1.0f
                            1 -> 0.55f
                            else -> 0.30f
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(itemAlpha),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCenter) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                            border = if (isCenter) BorderStroke(1.2.dp, GoldAccent) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${day.hijri.weekdayNameAr} ${day.hijri.dayOfMonth} ${day.hijri.monthNameAr}",
                                        style = if (isCenter) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                        color = ext.textPrimary
                                    )
                                    Text(
                                        text = day.gregorianShortAr + if (day.isToday) " • اليوم" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textSecondary
                                    )
                                }
                                if (day.evaluation.isFastingDay || day.evaluation.isForbiddenDay) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (day.evaluation.isForbiddenDay) ext.warningBg else ext.goldSoftBg,
                                        border = BorderStroke(0.8.dp, GoldAccent.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = day.evaluation.badgeLabelAr,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            fontSize = 11.sp,
                                            color = if (day.evaluation.isForbiddenDay) ext.warningText else ext.goldSoftText,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (focusedDay != null && focusedDay.evaluation.isFastingDay && focusedDay.evaluation.hadithTextAr.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = ext.goldSoftBg,
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = focusedDay.evaluation.hadithTitleAr,
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.goldSoftText
                        )
                        Text(
                            text = focusedDay.evaluation.hadithTextAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary,
                            textAlign = TextAlign.Start
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (focusedDay.evaluation.audioClipId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        onPreviewFastingClip(
                                            focusedDay.evaluation.audioClipId,
                                            focusedDay.evaluation.hadithTitleAr
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("استماع للتذكير", maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenFastingSettings()
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إعدادات الصيام", maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenFastingSettings()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إدارة تذكيرات الصيام والسحور")
                }
            }
        }
    }
}
