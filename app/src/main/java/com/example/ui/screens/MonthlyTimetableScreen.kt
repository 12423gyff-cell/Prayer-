package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.UserSettings
import com.example.domain.HijriAnnualMilestone
import com.example.domain.HijriFastingEngine
import com.example.domain.PrayerTimeEngine
import com.example.domain.TomorrowFastingReminderInfo
import com.example.domain.UpcomingFastingDayItem
import com.example.domain.formatDateKey
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.IslamicIcons
import com.example.ui.components.IslamicMedallionIconBadge
import com.example.ui.components.RafiqCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealPrimaryDark
import com.example.ui.theme.rafiqColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class MonthlyTimetableRow(
    val dateKey: String,
    val dayOfMonth: Int,
    val hijriShortText: String,
    val imsakText: String,
    val fajrText: String,
    val sunriseText: String,
    val dhuhrText: String,
    val asrText: String,
    val maghribText: String,
    val ishaText: String,
    val isToday: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthlyTimetableScreen(
    settings: UserSettings,
    onSetHijriAdjustment: (Int) -> Unit,
    onPreviewFastingClip: (clipId: String, bannerTitleAr: String) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = MaterialTheme.rafiqColors
    val engine = remember { PrayerTimeEngine() }
    val listState = rememberLazyListState()

    // 0 = المؤقت الهجري السنوي وصيام السنن | 1 = إمساكية ومواقيت الشهر
    var activeTab by rememberSaveable { mutableIntStateOf(0) }

    var monthRows by remember { mutableStateOf<List<MonthlyTimetableRow>>(emptyList()) }
    var currentMonthHeaderHijri by remember { mutableStateOf("") }
    var currentMonthHeaderGregorian by remember { mutableStateOf("") }
    var tomorrowFastingInfo by remember { mutableStateOf<TomorrowFastingReminderInfo?>(null) }
    var upcomingFastingDays by remember { mutableStateOf<List<UpcomingFastingDayItem>>(emptyList()) }
    var annualMilestones by remember { mutableStateOf<List<HijriAnnualMilestone>>(emptyList()) }

    // Off-main-thread calculation on Dispatchers.Default for zero jank
    LaunchedEffect(
        settings.latitude,
        settings.longitude,
        settings.timeZoneId,
        settings.calculationMethod,
        settings.asrMadhhab,
        settings.adjustments,
        settings.highLatitudeRule,
        settings.ramadanIshaPlus30,
        settings.use24HourFormat,
        settings.hijriAdjustmentDays
    ) {
        val computed = withContext(Dispatchers.Default) {
            val tz = TimeZone.getTimeZone(settings.timeZoneId)
            val now = System.currentTimeMillis()
            val todayCal = Calendar.getInstance(tz).apply { timeInMillis = now }
            val todayKey = formatDateKey(todayCal)
            val year = todayCal.get(Calendar.YEAR)
            val month1Based = todayCal.get(Calendar.MONTH) + 1
            val daysInMonth = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            val hijriHeader = engine.formatHijriArabicDate(now, tz, settings.hijriAdjustmentDays)
            val gregHeader = engine.formatGregorianArabicDate(now, tz)

            val tmrFasting = HijriFastingEngine.evaluateTomorrowFasting(
                nowMillis = now,
                timeZone = tz,
                hijriAdjustmentDays = settings.hijriAdjustmentDays
            )
            val nextFasting = HijriFastingEngine.getUpcomingFastingDays(
                nowMillis = now,
                timeZone = tz,
                hijriAdjustmentDays = settings.hijriAdjustmentDays,
                limit = 8
            )
            val milestones = HijriFastingEngine.buildAnnualHijriMilestones(
                nowMillis = now,
                timeZone = tz,
                hijriAdjustmentDays = settings.hijriAdjustmentDays
            )

            val rows = (1..daysInMonth).map { day ->
                val sched = engine.calculateDailySchedule(
                    year = year,
                    month1Based = month1Based,
                    day = day,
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
                val imsakMillis = sched.fajrMillis - 10L * 60_000L
                val dayCal = Calendar.getInstance(tz).apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month1Based - 1)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                val hijriDayFull = engine.formatHijriArabicDate(
                    dayCal.timeInMillis,
                    tz,
                    settings.hijriAdjustmentDays
                )
                fun shortTime(ms: Long): String {
                    val c = Calendar.getInstance(tz).apply { timeInMillis = ms }
                    val h24 = c.get(Calendar.HOUR_OF_DAY)
                    val min = c.get(Calendar.MINUTE)
                    return if (settings.use24HourFormat) {
                        "%02d:%02d".format(Locale.US, h24, min)
                    } else {
                        val h12 = when (val h = h24 % 12) {
                            0 -> 12
                            else -> h
                        }
                        "%02d:%02d".format(Locale.US, h12, min)
                    }
                }

                MonthlyTimetableRow(
                    dateKey = sched.dateKey,
                    dayOfMonth = day,
                    hijriShortText = hijriDayFull.substringBeforeLast(" "),
                    imsakText = shortTime(imsakMillis),
                    fajrText = shortTime(sched.fajrMillis),
                    sunriseText = shortTime(sched.sunriseMillis),
                    dhuhrText = shortTime(sched.dhuhrMillis),
                    asrText = shortTime(sched.asrMillis),
                    maghribText = shortTime(sched.maghribMillis),
                    ishaText = shortTime(sched.ishaMillis),
                    isToday = sched.dateKey == todayKey
                )
            }
            listOf(hijriHeader, gregHeader, rows, tmrFasting, nextFasting, milestones)
        }
        currentMonthHeaderHijri = computed[0] as String
        currentMonthHeaderGregorian = computed[1] as String
        @Suppress("UNCHECKED_CAST")
        monthRows = computed[2] as List<MonthlyTimetableRow>
        tomorrowFastingInfo = computed[3] as TomorrowFastingReminderInfo
        @Suppress("UNCHECKED_CAST")
        upcomingFastingDays = computed[4] as List<UpcomingFastingDayItem>
        @Suppress("UNCHECKED_CAST")
        annualMilestones = computed[5] as List<HijriAnnualMilestone>
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            item(key = "timetable_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("timetable_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "رجوع",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        EngravedCalligraphyText(
                            text = "المؤقت الهجري والإمساكية",
                            fontSize = 20.sp,
                            lineHeight = 32.sp,
                            solidColor = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = {
                            val todayRow = monthRows.firstOrNull { it.isToday } ?: monthRows.firstOrNull()
                            if (todayRow != null) {
                                val shareText = buildString {
                                    appendLine("إمساكية ومواقيت الصلاة — ${settings.cityName} (${settings.countryName})")
                                    appendLine("$currentMonthHeaderHijri • $currentMonthHeaderGregorian")
                                    appendLine("الإمساك: ${todayRow.imsakText} | الفجر: ${todayRow.fajrText} | الشروق: ${todayRow.sunriseText}")
                                    appendLine("الظهر: ${todayRow.dhuhrText} | العصر: ${todayRow.asrText} | المغرب: ${todayRow.maghribText} | العشاء: ${todayRow.ishaText}")
                                    append("تطبيق رفيق الصلاة والسنن")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة إمساكية اليوم"))
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timetable_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "مشاركة الإمساكية",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Emerald Header Card with Crescent Icon & Hijri Adjustment (-2..+2)
            item(key = "timetable_hero_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timetable_hero_card"),
                    shape = RoundedCornerShape(22.dp),
                    color = TealPrimary,
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TealPrimary, TealPrimaryDark)
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${settings.cityName} — ${settings.countryName}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = GoldAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentMonthHeaderHijri,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        lineHeight = 28.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$currentMonthHeaderGregorian • ${settings.calculationMethod.labelAr}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.86f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0x26FFFFFF),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.NightsStay,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        // Hijri Date Adjustment Strip (-2 to +2 days)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x22FFFFFF),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تعديل التاريخ الهجري (${if (settings.hijriAdjustmentDays >= 0) "+${settings.hijriAdjustmentDays}" else "${settings.hijriAdjustmentDays}"} يوم)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            if (settings.hijriAdjustmentDays > -2) {
                                                onSetHijriAdjustment(settings.hijriAdjustmentDays - 1)
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color(0x33FFFFFF),
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("timetable_hijri_minus")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Remove,
                                                contentDescription = "إنقاص يوم هجري",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            if (settings.hijriAdjustmentDays < 2) {
                                                onSetHijriAdjustment(settings.hijriAdjustmentDays + 1)
                                            }
                                        },
                                        shape = CircleShape,
                                        color = GoldAccent,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("timetable_hijri_plus")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = "زيادة يوم هجري",
                                                tint = Color(0xFF0E2923),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clean Pill Segmented Tab Switcher (balanced single-line labels)
            item(key = "timetable_tab_switcher") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(0.9.dp, ext.goldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { activeTab = 0 },
                            shape = RoundedCornerShape(12.dp),
                            color = if (activeTab == 0) ext.solidActionBg else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tab_hijri_annual_fasting")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = "صيام السنن والهجري",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (activeTab == 0) ext.solidActionContent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Surface(
                            onClick = { activeTab = 1 },
                            shape = RoundedCornerShape(12.dp),
                            color = if (activeTab == 1) ext.solidActionBg else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tab_monthly_imsakiya")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = "إمساكية الشهر",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (activeTab == 1) ext.solidActionContent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == 0) {
                // Section A: Compact, Clean Fasting Reminder Card with 3 uniform quick-listen buttons
                item(key = "fasting_night_before_card") {
                    RafiqCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fasting_reminder_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IslamicMedallionIconBadge(
                                    icon = IslamicIcons.HijriCalendar,
                                    size = 38.dp,
                                    isHighlighted = true,
                                    contentDescription = "تذكير الصيام"
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "تذكير صيام السنن",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "تنبيه صوتي تلقائي ليلة الإثنين والخميس والأيام البيض",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val tmr = tomorrowFastingInfo
                            if (tmr != null && tmr.isFastingTomorrow) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.softAccentBg,
                                    border = BorderStroke(1.dp, ext.goldAccent.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = tmr.bannerTitleAr,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = tmr.bannerMessageAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )

                            Text(
                                text = "استماع سريع للتسجيلات:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // 3 compact, uniform quick-listen buttons arranged neatly in one row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onPreviewFastingClip(
                                            HijriFastingEngine.CLIP_WHITE_DAYS_ID,
                                            "تذكير صيام الأيام البيض (13 و14 و15 هـ)"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.solidActionBg,
                                        contentColor = ext.solidActionContent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("preview_fasting_white_days_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "الأيام البيض",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onPreviewFastingClip(
                                            HijriFastingEngine.CLIP_MON_THU_HADITH_ID,
                                            "حديث صيام الإثنين والخميس"
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("preview_fasting_mon_thu_1_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "حديث الصيام",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onPreviewFastingClip(
                                            HijriFastingEngine.CLIP_MON_THU_REMINDER_ID,
                                            "تذكير صيام الإثنين والخميس"
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("preview_fasting_mon_thu_2_btn")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "تذكير السنن",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Section B: Upcoming Fasting Days Schedule (Mondays, Thursdays, White Days 13-14-15)
                item(key = "upcoming_fasting_header") {
                    Text(
                        text = "أقرب أيام الصيام القادمة",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }

                items(
                    items = upcomingFastingDays,
                    key = { "fasting_${it.epochMillis}" }
                ) { item ->
                    val dayCountdown = when (item.daysFromToday) {
                        0 -> "اليوم"
                        1 -> "غداً (تذكير الليلة)"
                        2 -> "بعد يومين"
                        in 3..10 -> "بعد ${item.daysFromToday} أيام"
                        else -> "بعد ${item.daysFromToday} يوماً"
                    }
                    RafiqCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (item.daysFromToday <= 1) ext.softAccentBg else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IslamicMedallionIconBadge(
                                    icon = IslamicIcons.HijriCalendar,
                                    size = 38.dp,
                                    isHighlighted = item.daysFromToday <= 1,
                                    contentDescription = null
                                )
                                Column {
                                    Text(
                                        text = "${item.kind.labelAr} • ${item.hijriDate.weekdayNameAr}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${item.hijriDate.formattedShortAr} (الموافق ${item.gregorianShortAr})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    onPreviewFastingClip(item.audioClipId, "تذكير: ${item.kind.labelAr}")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = ext.solidActionBg,
                                contentColor = ext.solidActionContent
                            ) {
                                Text(
                                    text = dayCountdown,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Section C: Hijri Annual Timer & Seasonal Milestones (12 Hijri Months)
                item(key = "annual_hijri_timer_header") {
                    Text(
                        text = "المؤقت الهجري السنوي ومواسم الطاعات",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                    )
                }

                items(
                    items = annualMilestones,
                    key = { "milestone_${it.id}" }
                ) { milestone ->
                    RafiqCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hijri_milestone_${milestone.id}"),
                        containerColor = if (milestone.isActiveToday) ext.softAccentBg else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IslamicMedallionIconBadge(
                                    icon = IslamicIcons.RubElHizb,
                                    size = 38.dp,
                                    isHighlighted = milestone.daysRemaining <= 15,
                                    contentDescription = null
                                )
                                Column {
                                    Text(
                                        text = milestone.titleAr,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${milestone.targetHijriDateLabelAr} — ${milestone.subtitleAr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.softAccentBg,
                                border = BorderStroke(0.8.dp, ext.goldAccent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = milestone.badgeLabelAr,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Sticky Tabular Header (اليوم | إمساك | الفجر | الشروق | الظهر | العصر | المغرب | العشاء)
                stickyHeader(key = "timetable_sticky_header") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimetableHeaderCell("اليوم", Modifier.weight(0.9f))
                            TimetableHeaderCell("إمساك", Modifier.weight(1f))
                            TimetableHeaderCell("الفجر", Modifier.weight(1f))
                            TimetableHeaderCell("الشروق", Modifier.weight(1f))
                            TimetableHeaderCell("الظهر", Modifier.weight(1f))
                            TimetableHeaderCell("العصر", Modifier.weight(1f))
                            TimetableHeaderCell("المغرب", Modifier.weight(1f))
                            TimetableHeaderCell("العشاء", Modifier.weight(1f))
                        }
                    }
                }

                // Monthly Rows with stable dateKey
                items(
                    items = monthRows,
                    key = { it.dateKey }
                ) { row ->
                    val rowBg = if (row.isToday) ext.softAccentBg else MaterialTheme.colorScheme.surface
                    val borderStroke = if (row.isToday) {
                        BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = rowBg,
                        border = borderStroke,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timetable_row_${row.dayOfMonth}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${row.dayOfMonth}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (row.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.9f)
                                )
                                TimetableValueCell(row.imsakText, row.isToday, Modifier.weight(1f), highlight = false)
                                TimetableValueCell(row.fajrText, row.isToday, Modifier.weight(1f), highlight = true)
                                TimetableValueCell(row.sunriseText, row.isToday, Modifier.weight(1f), highlight = false)
                                TimetableValueCell(row.dhuhrText, row.isToday, Modifier.weight(1f), highlight = false)
                                TimetableValueCell(row.asrText, row.isToday, Modifier.weight(1f), highlight = false)
                                TimetableValueCell(row.maghribText, row.isToday, Modifier.weight(1f), highlight = true)
                                TimetableValueCell(row.ishaText, row.isToday, Modifier.weight(1f), highlight = false)
                            }

                            if (row.isToday) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "اليوم الحالي • ${row.hijriShortText}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableHeaderCell(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            color = Color.White
        ),
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun TimetableValueCell(
    text: String,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val textColor = when {
        isToday || highlight -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = if (isToday || highlight) FontWeight.Bold else FontWeight.SemiBold
        ),
        color = textColor,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
    )
}
