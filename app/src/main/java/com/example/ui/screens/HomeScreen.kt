package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.IqamahPhase
import com.example.domain.IqamahUiState
import com.example.ui.HomeFardRow
import com.example.ui.HomeUiState
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.IsolatedCountdownTicker
import com.example.ui.components.RafiqCard
import com.example.ui.theme.EngravedHomeBannerGreetingStyle
import com.example.ui.theme.EngravedSectionHeaderStyle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealPrimaryDark
import com.example.ui.theme.rafiqColors

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onToggleFardReminder: (prayerId: String, enabled: Boolean) -> Unit,
    onToggleSunriseReminder: (enabled: Boolean) -> Unit,
    onOpenPrayerDetails: (prayerId: String) -> Unit,
    onOpenMuezzinSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenQiblaCompass: () -> Unit = {},
    onOpenMonthlyTimetable: () -> Unit = {},
    modifier: Modifier = Modifier
) {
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
            // 0: Serene modern Islamic prayer-time panoramic banner with engraved personal greeting
            item(key = "home_banner") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .testTag("home_header_banner")
                        .clickable(onClick = onOpenLocationSettings),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.9.dp, MaterialTheme.rafiqColors.goldAccent.copy(alpha = 0.5f)),
                    color = MaterialTheme.rafiqColors.softAccentBg
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(R.drawable.img_prayer_time_banner),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0x88041F1B),
                                            Color(0x33041F1B),
                                            Color(0x77041F1B)
                                        )
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                EngravedCalligraphyText(
                                    text = if (uiState.userName.isNotBlank()) {
                                        "مرحباً يا ${uiState.userName}"
                                    } else {
                                        "مرحباً بك في رفيق الصلاة"
                                    },
                                    style = EngravedHomeBannerGreetingStyle,
                                    slantDegrees = -3f,
                                    useGoldenIvoryBrush = true,
                                    modifier = Modifier.testTag("home_user_greeting_text")
                                )
                                Text(
                                    text = "حافظ على صلاتك وسننك الرواتب في وقتها",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White.copy(alpha = 0.92f)
                                    ),
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }
                }
            }

            // 1, 2, 3: City & Location + Hijri/Gregorian Dates + Current Live Time
            item(key = "home_header") {
                HomeHeaderSection(
                    cityName = uiState.cityName,
                    locationSourceLabel = uiState.locationSourceLabel,
                    timeZoneId = uiState.timeZoneId,
                    hijriDate = uiState.hijriDateText,
                    gregorianDate = uiState.gregorianDateText,
                    currentTime = uiState.currentTimeText,
                    onClickCity = onOpenLocationSettings
                )
            }

            // 4, 5, 6, 7: Next Prayer Hero Card with Real Entry Time & Isolated Live Countdown
            item(key = "next_prayer_hero") {
                NextPrayerHeroCard(
                    prayerName = uiState.nextPrayerName,
                    entryTime = uiState.nextPrayerTimeText,
                    targetEpochMillis = uiState.nextPrayerTargetMillis,
                    countdownFallback = uiState.countdownText,
                    isTomorrow = uiState.nextPrayerIsTomorrow,
                    onClick = { onOpenPrayerDetails(uiState.nextPrayerId) }
                )
            }

            // Quick Access Bar: Interactive Qibla Compass & Monthly Timetable / Imsakiya
            item(key = "quick_tools_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RafiqCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_qibla_compass_card")
                            .clickable(onClick = onOpenQiblaCompass),
                        containerColor = MaterialTheme.rafiqColors.softAccentBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Explore,
                                    contentDescription = "بوصلة القبلة",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بوصلة القبلة",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = uiState.qiblaDirectionText.ifBlank { "تحديد الاتجاه والمعايرة" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    RafiqCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_monthly_timetable_card")
                            .clickable(onClick = onOpenMonthlyTimetable),
                        containerColor = MaterialTheme.rafiqColors.softAccentBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = "جدول المواقيت والإمساكية",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "جدول الشهر والإمساكية",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "مواقيت الشهر والإمساك",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Calm Iqamah Countdown & Progress Banner (visible only during active Adhan/Iqamah window)
            if (uiState.iqamahState.isVisibleOnHome) {
                item(key = "iqamah_countdown_banner") {
                    IqamahCountdownBanner(
                        iqamahState = uiState.iqamahState,
                        onClick = {
                            uiState.iqamahState.fardKey?.prayerId?.let(onOpenPrayerDetails)
                        }
                    )
                }
            }

            // 8 & 9: Five Daily Prayer Times with Individual Notification Bell Toggles
            item(key = "today_prayers") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.today_prayer_times),
                            style = EngravedSectionHeaderStyle,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = uiState.calculationMethodLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    RafiqCard(modifier = Modifier.fillMaxWidth()) {
                        uiState.fardRows.forEachIndexed { index, row ->
                            FardPrayerTimeRow(
                                row = row,
                                onToggleBell = { onToggleFardReminder(row.prayerId, !row.isReminderEnabled) },
                                onOpenDetails = { onOpenPrayerDetails(row.prayerId) }
                            )
                            if (index < uiState.fardRows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.6.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }

            // Sunrise & Ishraq (+15m configurable) + Astronomical Sunnah Windows Strip + Qibla
            item(key = "sunnah_windows_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RafiqCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_sunrise_card"),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WbTwilight,
                                    contentDescription = null,
                                    tint = MaterialTheme.rafiqColors.goldAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "شروق الشمس: ${uiState.sunriseTimeText}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "وقت صلاة الإشراق (+${uiState.ishraqOffsetMinutes} د): ${uiState.ishraqTimeText}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (uiState.sunriseReminderEnabled) {
                                            "التنبيه مفعّل عند وقت الإشراق (إعلان صوتي دون أذان)"
                                        } else {
                                            "ينتهي بالشروق وقت الفجر وتبدأ صلاة الإشراق بعده بـ ${uiState.ishraqOffsetMinutes} د"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleSunriseReminder(!uiState.sunriseReminderEnabled) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_sunrise_toggle")
                            ) {
                                Icon(
                                    imageVector = if (uiState.sunriseReminderEnabled) {
                                        Icons.Filled.NotificationsActive
                                    } else {
                                        Icons.Outlined.NotificationsOff
                                    },
                                    contentDescription = stringResource(
                                        if (uiState.sunriseReminderEnabled) R.string.cd_bell_enabled else R.string.cd_bell_disabled
                                    ),
                                    tint = if (uiState.sunriseReminderEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AstronomicalWindowChip(
                            title = "نافذة صلاة الضحى",
                            timeValue = uiState.duhaWindowText,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenPrayerDetails("nafilah_duha") }
                        )
                        AstronomicalWindowChip(
                            title = "الثلث الأخير من الليل",
                            timeValue = uiState.lastThirdText,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenPrayerDetails("nafilah_qiyam") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AstronomicalWindowChip(
                            title = "منتصف الليل الشرعي",
                            timeValue = uiState.middleOfNightText,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenPrayerDetails("nafilah_witr") }
                        )
                        AstronomicalWindowChip(
                            title = "اتجاه القبلة",
                            timeValue = uiState.qiblaDirectionText,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenQiblaCompass)
                        )
                    }
                }
            }

            // 10: Muezzin Selector Card
            item(key = "muezzin_card") {
                RafiqCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_muezzin_card")
                        .clickable(onClick = onOpenMuezzinSettings)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = stringResource(R.string.muezzin_voice_label),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.muezzin_voice_label),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = uiState.selectedMuezzinLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun IqamahCountdownBanner(
    iqamahState: IqamahUiState,
    onClick: () -> Unit
) {
    val isReached = iqamahState.phase == IqamahPhase.IQAMAH_TIME_REACHED
    val ext = MaterialTheme.rafiqColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_iqamah_banner")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isReached) ext.softAccentBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isReached) MaterialTheme.colorScheme.primary else ext.goldAccent.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isReached) Icons.Filled.CheckCircle else Icons.Filled.AccessTime,
                        contentDescription = null,
                        tint = if (isReached) MaterialTheme.colorScheme.primary else ext.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isReached) {
                                "إقامة ${iqamahState.prayerNameAr} — اكتمل وقت الانتظار"
                            } else {
                                "العد التنازلي لإقامة ${iqamahState.prayerNameAr}"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isReached) {
                                "حان الآن موعد إقامة الصلاة (حسب مدة الانتظار المضبوطة: ${iqamahState.configuredMinutes} د)"
                            } else {
                                "مدة الانتظار بعد الأذان: ${iqamahState.configuredMinutes} دقيقة"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!isReached) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.softAccentBg
                    ) {
                        Text(
                            text = iqamahState.formattedRemaining,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.softAccentText,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("home_iqamah_remaining_time")
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { iqamahState.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .testTag("home_iqamah_progress"),
                color = if (isReached) MaterialTheme.colorScheme.primary else ext.goldAccent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun HomeHeaderSection(
    cityName: String,
    locationSourceLabel: String,
    timeZoneId: String,
    hijriDate: String,
    gregorianDate: String,
    currentTime: String,
    onClickCity: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = hijriDate,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = gregorianDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    modifier = Modifier
                        .testTag("home_city_chip")
                        .clickable(onClick = onClickCity),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = stringResource(R.string.cd_location_pin),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = cityName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = "$locationSourceLabel • $timeZoneId",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, end = 4.dp)
                )
            }
        }

        Text(
            text = currentTime,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("home_current_time")
        )
    }
}

@Composable
private fun NextPrayerHeroCard(
    prayerName: String,
    entryTime: String,
    targetEpochMillis: Long,
    countdownFallback: String,
    isTomorrow: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(TealPrimary, TealPrimaryDark)
                )
            )
            .clickable(onClick = onClick)
            .padding(18.dp)
            .testTag("next_prayer_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTomorrow) "الصلاة القادمة (غداً)" else stringResource(R.string.next_prayer_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = prayerName,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.testTag("next_prayer_name")
                    )
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbTwilight,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Inner light strip displaying isolated countdown and entry time (rock-solid 60/120 FPS)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF4F8F6),
                contentColor = Color(0xFF1A2421),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.remaining_prefix),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = TealPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IsolatedCountdownTicker(
                            targetTimeMillis = targetEpochMillis,
                            fallbackText = countdownFallback,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            color = Color(0xFF1A2421),
                            modifier = Modifier.testTag("next_prayer_countdown")
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = entryTime,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A2421),
                            modifier = Modifier.testTag("next_prayer_entry_time")
                        )
                        Text(
                            text = stringResource(R.string.entry_time_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4A5D57)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FardPrayerTimeRow(
    row: HomeFardRow,
    onToggleBell: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val bgColor = if (row.isNext) MaterialTheme.rafiqColors.softAccentBg else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onOpenDetails)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("home_fard_row_${row.key.id.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = row.nameAr,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (row.isNext) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (row.isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (row.isNext) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "القادمة",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = row.formattedTime,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onToggleBell,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_bell_toggle_${row.key.id.lowercase()}")
            ) {
                Icon(
                    imageVector = if (row.isReminderEnabled) {
                        Icons.Filled.NotificationsActive
                    } else {
                        Icons.Outlined.NotificationsOff
                    },
                    contentDescription = stringResource(
                        if (row.isReminderEnabled) R.string.cd_bell_enabled else R.string.cd_bell_disabled
                    ),
                    tint = if (row.isReminderEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    }
                )
            }
        }
    }
}

@Composable
private fun AstronomicalWindowChip(
    title: String,
    timeValue: String,
    modifier: Modifier = Modifier
) {
    RafiqCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeValue,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
