package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioManifestState
import com.example.data.local.PrayerDatabaseParser
import com.example.data.local.PrayerRecordEntity
import com.example.data.repository.PrayerWithUserState
import com.example.domain.ReminderRuleResolver
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.PrayerCategoryCircleBadge
import com.example.ui.components.RafiqCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.recordTypeArabicLabel
import com.example.ui.theme.EngravedSectionHeaderStyle
import com.example.ui.theme.HadithArabicTextStyle
import com.example.ui.theme.HadithHeaderTextStyle
import com.example.ui.theme.rafiqColors
import java.util.Locale

private data class PrayerPostureGuideItem(
    val stepNumber: Int,
    val titleAr: String,
    val subtitleAr: String,
    val descriptionAr: String,
    val drawableRes: Int,
    val contentDescAr: String
)

private val standardPrayerPostures = listOf(
    PrayerPostureGuideItem(
        stepNumber = 1,
        titleAr = "١. القيام وتكبيرة الإحرام",
        subtitleAr = "استقبال القبلة ووضع اليمنى على اليسرى على الصدر",
        descriptionAr = "يقف المصلي مستقبلاً القبلة بخشوع، ويرفع يديه حذو منكبيه أو أذنيه قائلاً «الله أكبر»، ثم يضع يده اليمنى على اليسرى على صدره ويقرأ دعاء الاستفتاح ثم الفاتحة وما تيسر من القرآن.",
        drawableRes = R.drawable.img_posture_qiyam,
        contentDescAr = "رسم توضيحي لهيئة القيام ووضع اليد اليمنى على اليسرى في الصلاة"
    ),
    PrayerPostureGuideItem(
        stepNumber = 2,
        titleAr = "٢. الركوع باطمئنان واستواء الظهر",
        subtitleAr = "تمكين اليدين من الركبتين مع تسوية الظهر والرأس",
        descriptionAr = "يكبّر ويركع ممكّناً كفيه من ركبتيه مفرّجتي الأصابع، ويمدّ ظهره مستوياً ويجعل رأسه حيال ظهره دون خفض ولا رفع، ويقول: «سبحان ربي العظيم» ثلاثاً أو أكثر باطمئنان، ثم يرفع قائلاً «سمع الله لمن حمده، ربنا ولك الحمد».",
        drawableRes = R.drawable.img_posture_ruku,
        contentDescAr = "رسم توضيحي لهيئة الركوع الصحيح واستواء الظهر في الصلاة"
    ),
    PrayerPostureGuideItem(
        stepNumber = 3,
        titleAr = "٣. السجود على الأعضاء السبعة",
        subtitleAr = "الجبهة مع الأنف، والكفان، والركبتان، وأطراف القدمين",
        descriptionAr = "يكبّر ويسجد على الأعضاء السبعة كما صحّ في السنة: الجبهة مع الأنف، والكفين، والركبتين، وأطراف القدمين، مع مجافاة العضدين عن الجنبين وعدم افتراش الذراعين، ويقول: «سبحان ربي الأعلى» ويكثر من الدعاء.",
        drawableRes = R.drawable.img_posture_sujud,
        contentDescAr = "رسم توضيحي لهيئة السجود على الأعضاء السبعة في الصلاة"
    ),
    PrayerPostureGuideItem(
        stepNumber = 4,
        titleAr = "٤. الجلوس للتشهد والسلام",
        subtitleAr = "الجلوس باطمئنان والإشارة بالسبابة عند التوحيد والدعاء",
        descriptionAr = "يجلس بين السجدتين قائلاً «رب اغفر لي»، وفي التشهد يضع كفه اليسرى على فخذه أو ركبته اليسرى، واليمنى على اليمنى مشيراً بسبابته عند التشهد والدعاء، ويقرأ التحيات والصلاة الإبراهيمية ثم يسلّم يميناً وشمالاً.",
        drawableRes = R.drawable.img_posture_tashahhud,
        contentDescAr = "رسم توضيحي لهيئة الجلوس للتشهد والإشارة بالسبابة في الصلاة"
    )
)

@Composable
fun PrayerDetailScreen(
    prayer: PrayerWithUserState?,
    allPrayers: List<PrayerWithUserState>,
    audioManifest: AudioManifestState,
    defaultMuezzinId: String,
    onNavigateBack: () -> Unit,
    onOpenRelatedPrayer: (String) -> Unit,
    onToggleInMyList: (String, Boolean) -> Unit,
    onSaveReminderConfig: (
        prayerId: String,
        isInMyList: Boolean,
        isReminderEnabled: Boolean,
        ruleType: String,
        linkedFardKey: String,
        offsetMinutes: Int,
        fixedHour: Int,
        fixedMinute: Int,
        selectedAudioId: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    if (prayer == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text("جارٍ تحميل تفاصيل الصلاة…", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val rec = prayer.record
    val state = prayer.userState
    var selectedTab by remember(rec.id) { mutableIntStateOf(0) }

    // Editable reminder form state (syncs whenever DB state changes)
    var reminderEnabled by remember(rec.id) { mutableStateOf(state.isReminderEnabled) }
    var ruleType by remember(rec.id) { mutableStateOf(state.reminderRuleType) }
    var offsetMinutes by remember(rec.id) { mutableIntStateOf(state.offsetMinutes) }
    var fixedHour by remember(rec.id) { mutableIntStateOf(state.fixedHour) }
    var fixedMinute by remember(rec.id) { mutableIntStateOf(state.fixedMinute) }
    var selectedAudioId by remember(rec.id) { mutableStateOf(state.selectedAudioId) }

    LaunchedEffect(state) {
        reminderEnabled = state.isReminderEnabled
        ruleType = state.reminderRuleType
        offsetMinutes = state.offsetMinutes
        fixedHour = state.fixedHour
        fixedMinute = state.fixedMinute
        selectedAudioId = state.selectedAudioId
    }

    val tabs = listOf(
        stringResource(R.string.tab_details),
        stringResource(R.string.tab_how_to),
        stringResource(R.string.tab_reminder)
    )

    @OptIn(ExperimentalLayoutApi::class)
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Top Detail Header — clean, spacious, zero collision between long rakah chips and My List switch
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        PrayerCategoryCircleBadge(
                            category = rec.category,
                            prayerId = rec.id,
                            size = 42.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        EngravedCalligraphyText(
                            text = rec.name,
                            style = EngravedSectionHeaderStyle,
                            useGoldenIvoryBrush = false,
                            primaryColor = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Row 2: Ruling & Rakahs chips in a clean FlowRow that wraps gracefully
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPillBadge(
                        text = rec.rulingLabel.ifBlank { rec.categoryLabel },
                        tone = rec.rulingStatus
                    )
                    if (rec.rakahs.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.rafiqColors.softAccentBg,
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.rafiqColors.softAccentText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = rec.rakahs,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.rafiqColors.softAccentText
                                )
                            }
                        }
                    }
                }

                // Row 3: Dedicated My List Toggle Bar so long rakahs never collide with the switch
                if (prayer.canScheduleReminder) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (prayer.isInMyList) "مضافة في قائمتي اليومية" else "إضافة هذه الصلاة إلى قائمتي",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (prayer.isInMyList) "في قائمتي" else "غير مضافة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (prayer.isInMyList) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = prayer.isInMyList,
                                    onCheckedChange = { onToggleInMyList(rec.id, it) },
                                    modifier = Modifier.testTag("detail_mylist_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.rafiqColors.solidActionContent,
                                        checkedTrackColor = MaterialTheme.rafiqColors.solidActionBg
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3 Real Interactive Single-Line Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.testTag("detail_tab_$index"),
                        text = {
                            Text(
                                text = title,
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    )
                }
            }

            // Tab Body
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item(key = "tab_details_body") {
                            DetailsTabContent(
                                prayer = prayer,
                                allPrayers = allPrayers,
                                onOpenRelatedPrayer = onOpenRelatedPrayer
                            )
                        }
                    }
                    1 -> {
                        item(key = "tab_howto_body") {
                            HowToTabContent(prayer = prayer)
                        }
                    }
                    2 -> {
                        item(key = "tab_reminder_body") {
                            ReminderSettingsTabContent(
                                prayer = prayer,
                                audioManifest = audioManifest,
                                defaultMuezzinId = defaultMuezzinId,
                                reminderEnabled = reminderEnabled,
                                onReminderEnabledChange = { reminderEnabled = it },
                                ruleType = ruleType,
                                onRuleTypeChange = { ruleType = it },
                                offsetMinutes = offsetMinutes,
                                onOffsetChange = { offsetMinutes = it },
                                fixedHour = fixedHour,
                                fixedMinute = fixedMinute,
                                onFixedTimeChange = { h, m ->
                                    fixedHour = h
                                    fixedMinute = m
                                },
                                selectedAudioId = selectedAudioId,
                                onSelectedAudioIdChange = { selectedAudioId = it },
                                onSave = {
                                    onSaveReminderConfig(
                                        rec.id,
                                        prayer.isInMyList || reminderEnabled,
                                        reminderEnabled,
                                        ruleType,
                                        rec.linkedFardKey,
                                        offsetMinutes,
                                        fixedHour,
                                        fixedMinute,
                                        selectedAudioId
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsTabContent(
    prayer: PrayerWithUserState,
    allPrayers: List<PrayerWithUserState>,
    onOpenRelatedPrayer: (String) -> Unit
) {
    val rec = prayer.record
    var extraExpanded by remember(rec.id) { mutableStateOf(false) }
    val altNames = remember(rec.alternativeNamesJson) {
        PrayerDatabaseParser.parseStringArray(rec.alternativeNamesJson)
    }
    val relatedIds = remember(rec.relatedIdsJson) {
        PrayerDatabaseParser.parseStringArray(rec.relatedIdsJson)
    }
    val relatedPrayers = remember(relatedIds, allPrayers) {
        val map = allPrayers.associateBy { it.record.id }
        relatedIds.mapNotNull { map[it] }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // RANK #1 (TOP OF PAGE): Authentic Prophetic Hadith Card with Amiri Typography
        if (rec.evidenceSummary.isNotBlank() || rec.source.isNotBlank()) {
            PrimaryHadithEvidenceCard(rec = rec)
        }

        // RANK #2: Virtue & Short Summary (separated from the sacred Hadith text)
        if (rec.shortSummary.isNotBlank()) {
            DetailInfoCard(
                icon = Icons.Filled.Info,
                title = "فضل الصلاة ونبذة عنها",
                body = rec.shortSummary
            )
        }

        // RANK #3: Sharia Ruling & Classification
        DetailInfoCard(
            icon = Icons.Filled.Verified,
            title = "الحكم الشرعي والتصنيف",
            body = "${rec.rulingLabel} • ${rec.categoryLabel} (${recordTypeArabicLabel(rec.recordType)})"
        )

        // RANK #4: Performance Time & Best Time
        if (rec.performanceTime.isNotBlank()) {
            DetailInfoCard(
                icon = Icons.Filled.Schedule,
                title = "وقت الأداء الشرعي",
                body = buildString {
                    append(rec.performanceTime)
                    if (rec.bestTime.isNotBlank()) {
                        append("\nالوقت الأفضل: ")
                        append(rec.bestTime)
                    }
                }
            )
        }

        // RANK #5: Number of Rakahs
        if (rec.rakahs.isNotBlank()) {
            DetailInfoCard(
                icon = Icons.Filled.Book,
                title = "عدد الركعات",
                body = rec.rakahs
            )
        }

        // RANK #6: Expandable "معلومات إضافية" section
        RafiqCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_extra_info_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { extraExpanded = !extraExpanded }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.extra_info_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (extraExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = extraExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rec.fiqhNotes.isNotBlank()) {
                        Text(
                            text = "ملاحظات فقهية (وفق منهج أهل السنة والجماعة):\n${rec.fiqhNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (rec.additionalEvidences.isNotBlank()) {
                        Text(
                            text = "أدلة وشواهد إضافية:\n${rec.additionalEvidences}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (altNames.isNotEmpty()) {
                        Text(
                            text = "الأسماء والمرادفات البديلة: ${altNames.joinToString(" • ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (relatedPrayers.isNotEmpty()) {
                        Text(
                            text = "صلوات ذات صلة:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            relatedPrayers.forEach { rel ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onOpenRelatedPrayer(rel.record.id) },
                                    label = { Text(rel.record.name, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.rafiqColors.softAccentBg,
                                        labelColor = MaterialTheme.rafiqColors.softAccentText
                                    )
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
private fun PrimaryHadithEvidenceCard(rec: PrayerRecordEntity) {
    val ext = MaterialTheme.rafiqColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_hadith_primary_card"),
        shape = RoundedCornerShape(18.dp),
        color = ext.softAccentBg,
        border = BorderStroke(1.2.dp, ext.goldAccent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Title with weight(1f) + single-line non-wrapping Grade Badge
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
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = ext.softAccentText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الحديث النبوي الشريف",
                        style = HadithHeaderTextStyle,
                        maxLines = 1,
                        color = ext.softAccentText
                    )
                }

                if (rec.grade.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ext.solidActionBg
                    ) {
                        Text(
                            text = rec.grade,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.solidActionContent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Sacred Hadith Text Frame with Amiri Font & Generous Line Height
            if (rec.evidenceSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, ext.goldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = rec.evidenceSummary,
                        style = HadithArabicTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .testTag("detail_hadith_text")
                    )
                }
            }

            // Clean Icon-Led Attribution Footer
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (rec.source.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Book,
                                contentDescription = null,
                                tint = ext.softAccentText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "المصدر: ${rec.source}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ext.softAccentText
                            )
                        }
                    }
                    if (rec.reference.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "التخريج: ${rec.reference}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HowToTabContent(prayer: PrayerWithUserState) {
    val rec = prayer.record
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DetailInfoCard(
            icon = Icons.Filled.Book,
            title = "طريقة الأداء المفصلة",
            body = rec.howToPerform.ifBlank {
                "تؤدى ركعات هذه الصلاة بخشوع وطمأنينة وفق صفة صلاة النبي ﷺ."
            }
        )
        if (rec.rakahs.isNotBlank()) {
            DetailInfoCard(
                icon = Icons.Filled.AccessTime,
                title = "عدد الركعات والهيئة",
                body = rec.rakahs
            )
        }

        // Visual Prayer Postures Guide (Qiyam, Ruku, Sujud, Tashahhud)
        RafiqCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("detail_postures_gallery_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "الدليل المصور لهيئات الصلاة الصحيحة",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "صفة القيام والركوع والسجود والتشهد كما ثبت في السنة النبوية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                standardPrayerPostures.forEach { posture ->
                    PrayerPostureCard(posture = posture)
                }
            }
        }

        if (rec.fiqhNotes.isNotBlank()) {
            DetailInfoCard(
                icon = Icons.Filled.Info,
                title = "تنبيهات فقهية مرتبطة بالأداء",
                body = rec.fiqhNotes
            )
        }
    }
}

@Composable
private fun PrayerPostureCard(posture: PrayerPostureGuideItem) {
    val ext = MaterialTheme.rafiqColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("posture_card_${posture.stepNumber}"),
        shape = RoundedCornerShape(14.dp),
        color = ext.softAccentBg,
        border = BorderStroke(0.8.dp, ext.goldAccent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    color = Color.White,
                    border = BorderStroke(0.75.dp, ext.goldAccent.copy(alpha = 0.4f))
                ) {
                    Image(
                        painter = painterResource(posture.drawableRes),
                        contentDescription = posture.contentDescAr,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = posture.titleAr,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.softAccentText
                    )
                    Text(
                        text = posture.subtitleAr,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = posture.descriptionAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReminderSettingsTabContent(
    prayer: PrayerWithUserState,
    audioManifest: AudioManifestState,
    defaultMuezzinId: String,
    reminderEnabled: Boolean,
    onReminderEnabledChange: (Boolean) -> Unit,
    ruleType: String,
    onRuleTypeChange: (String) -> Unit,
    offsetMinutes: Int,
    onOffsetChange: (Int) -> Unit,
    fixedHour: Int,
    fixedMinute: Int,
    onFixedTimeChange: (Int, Int) -> Unit,
    selectedAudioId: String,
    onSelectedAudioIdChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val rec = prayer.record
    val availableRules = remember(rec.id) { ReminderRuleResolver.availableRulesFor(rec) }
    val ext = MaterialTheme.rafiqColors

    if (!prayer.canScheduleReminder) {
        RafiqCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = ext.softAccentBg
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "هذا السجل غير قابل لجدولة تنبيه يومي تلقائي",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ext.softAccentText
                )
                Text(
                    text = "نوع السجل: ${recordTypeArabicLabel(rec.recordType)}. حفاظاً على الدقة الشرعية، لا تُجدول المجموعات أو عبادات السجود أو الرخص أو المسائل المختلف فيها كصلوات يومية مستقلة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Master Reminder Enable Switch
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "تفعيل التذكير",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (reminderEnabled) "سيُجدول التنبيه تلقائياً" else "التذكير متوقف حالياً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { checked ->
                        onReminderEnabledChange(checked)
                        if (checked && ruleType == ReminderRuleResolver.RULE_MANUAL_ONLY) {
                            availableRules.firstOrNull { it.first != ReminderRuleResolver.RULE_MANUAL_ONLY }
                                ?.let { onRuleTypeChange(it.first) }
                        }
                    },
                    modifier = Modifier.testTag("detail_reminder_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ext.solidActionContent,
                        checkedTrackColor = ext.solidActionBg
                    )
                )
            }
        }

        // Rule Type Selection
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "قاعدة وقت التذكير",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                availableRules.forEach { (rId, rLabel) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRuleTypeChange(rId) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = ruleType == rId,
                            onClick = { onRuleTypeChange(rId) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = rLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Offset adjuster for Relative / Duha / Friday rules
                if (ruleType == ReminderRuleResolver.RULE_RELATIVE_TO_FARD ||
                    ruleType == ReminderRuleResolver.RULE_DUHA_WINDOW ||
                    ruleType == ReminderRuleResolver.RULE_WEEKLY_FRIDAY
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val offsetText = when {
                        ruleType == ReminderRuleResolver.RULE_WEEKLY_FRIDAY -> "قبل أذان الظهر بـ ${(-offsetMinutes).coerceAtLeast(15)} دقيقة"
                        ruleType == ReminderRuleResolver.RULE_DUHA_WINDOW -> "بعد بداية الضحى بـ ${offsetMinutes.coerceAtLeast(0)} دقيقة"
                        offsetMinutes == 0 -> "عند وقت الفريضة تماماً"
                        offsetMinutes > 0 -> "بعد الفريضة بـ $offsetMinutes دقيقة"
                        else -> "قبل الفريضة بـ ${-offsetMinutes} دقيقة"
                    }
                    Text(
                        text = "التوقيت المضبوط: $offsetText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (offsetMinutes - 5).coerceIn(-120, 180)
                                onOffsetChange(next)
                            },
                            modifier = Modifier.testTag("detail_offset_minus")
                        ) {
                            Text("- 5 د")
                        }
                        OutlinedButton(
                            onClick = {
                                val next = (offsetMinutes + 5).coerceIn(-120, 180)
                                onOffsetChange(next)
                            },
                            modifier = Modifier.testTag("detail_offset_plus")
                        ) {
                            Text("+ 5 د")
                        }
                    }
                }

                // Fixed Time adjuster
                if (ruleType == ReminderRuleResolver.RULE_FIXED_TIME) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "الوقت المحدد: %02d:%02d".format(Locale.US, fixedHour, fixedMinute),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { onFixedTimeChange((fixedHour + 1) % 24, fixedMinute) }) {
                            Text("+ ساعة")
                        }
                        OutlinedButton(onClick = { onFixedTimeChange((fixedHour + 23) % 24, fixedMinute) }) {
                            Text("- ساعة")
                        }
                        OutlinedButton(onClick = { onFixedTimeChange(fixedHour, (fixedMinute + 15) % 60) }) {
                            Text("+ 15 د")
                        }
                    }
                }
            }
        }

        // Sound Selection (Fard & Jumuah play Announcement -> Adhan -> Dua; Sunnah strictly plays Announcement ONLY)
        RafiqCard(modifier = Modifier.fillMaxWidth()) {
            val supportsAdhan = prayer.isFardDaily || rec.id == "fard_jumuah"
            var showCustomMuezzinList by remember(rec.id) { mutableStateOf(false) }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "صوت التنبيه",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (supportsAdhan) {
                    val defaultMuezzinName = audioManifest.findEffectiveMuezzin(defaultMuezzinId)?.displayName
                        ?: "الافتراضي (صوت النظام عند غياب ملفات أذان)"
                    val customSelectedName = if (selectedAudioId.isNotBlank()) {
                        audioManifest.findMuezzinById(selectedAudioId)?.displayName
                    } else null

                    Text(
                        text = "التسلسل الصوتي: إعلان الصلاة ← الأذان ← الدعاء بعد الأذان (إن كان مفعّلاً).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectedAudioIdChange("") },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedAudioId.isBlank(),
                            onClick = { onSelectedAudioIdChange("") }
                        )
                        Text(
                            text = "استخدام المؤذن الافتراضي: $defaultMuezzinName",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (customSelectedName != null) {
                        Text(
                            text = "المؤذن المخصص لهذه الصلاة: $customSelectedName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (audioManifest.muezzins.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showCustomMuezzinList = !showCustomMuezzinList },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (showCustomMuezzinList) "إخفاء قائمة المؤذنين (${audioManifest.muezzins.size})"
                                else "تخصيص مؤذن لهذه الصلاة (${audioManifest.muezzins.size} مؤذناً)"
                            )
                        }
                        AnimatedVisibility(visible = showCustomMuezzinList) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                audioManifest.muezzins.forEach { m ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectedAudioIdChange(m.id) },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = selectedAudioId == m.id,
                                            onClick = { onSelectedAudioIdChange(m.id) }
                                        )
                                        Text(
                                            text = m.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val ann = audioManifest.findAnnouncementForPrayer(rec.id, isFard = false)
                    Text(
                        text = if (ann != null) {
                            "الصوت المعتمد: «${ann.displayName}» فقط (لا يُشغّل الأذان أو الدعاء بعد الأذان مع السنن والنوافل)."
                        } else {
                            "السنن والنوافل تستخدم إعلانها الصوتي فقط دون الأذان أو الدعاء بعد الأذان."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("detail_save_reminder_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ext.solidActionBg,
                contentColor = ext.solidActionContent
            )
        ) {
            Text(
                text = stringResource(R.string.save_changes),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun DetailInfoCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    RafiqCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
