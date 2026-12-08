package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.LibraryItemUi
import com.example.ui.LibraryUiState
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.PrayerCategoryCircleBadge
import com.example.ui.components.RafiqCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TourAnchorIds
import com.example.ui.components.recordTypeArabicLabel
import com.example.ui.components.tourAnchor
import com.example.ui.theme.EngravedPrayerTitleStyle
import com.example.ui.theme.EngravedSectionHeaderStyle
import com.example.ui.theme.rafiqColors

private data class CategoryChipSpec(val id: String, val label: String)

private val LIBRARY_CATEGORIES = listOf(
    CategoryChipSpec("all", "الكل"),
    CategoryChipSpec("fard", "الفروض"),
    CategoryChipSpec("sunnah_rawatib", "السنن الراتبة"),
    CategoryChipSpec("nawafil", "النوافل"),
    CategoryChipSpec("causal", "ذات الأسباب"),
    CategoryChipSpec("other", "أقسام أخرى")
)

@Composable
fun PrayerLibraryScreen(
    uiState: LibraryUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleInMyList: (prayerId: String, inList: Boolean) -> Unit,
    onOpenPrayerDetails: (prayerId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Header + Search + Category Filter Chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EngravedCalligraphyText(
                        text = stringResource(R.string.library_screen_title),
                        style = EngravedSectionHeaderStyle,
                        useGoldenIvoryBrush = false,
                        primaryColor = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.items.size} من ${uiState.totalCount} سجل",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tourAnchor(TourAnchorIds.LIBRARY_SEARCH)
                        .testTag("library_search_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_prayers_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "مسح البحث",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LIBRARY_CATEGORIES.forEach { cat ->
                        val selected = uiState.selectedCategory == cat.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat.id) },
                            modifier = Modifier.testTag("library_filter_${cat.id}"),
                            label = {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.rafiqColors.solidActionBg,
                                selectedLabelColor = MaterialTheme.rafiqColors.solidActionContent,
                                containerColor = MaterialTheme.rafiqColors.softAccentBg,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = null
                        )
                    }
                }
            }

            if (uiState.items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_empty_state),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(136.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Text(
                        text = "لا توجد نتائج مطابقة للبحث. جرّب كلمة أو مرادفاً آخر مثل «الصبح» أو «الإشراق».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val showTimeGrouped = uiState.selectedCategory == "all" && uiState.searchQuery.isBlank()
                val groupedSections = remember(uiState.items, showTimeGrouped) {
                    if (showTimeGrouped) buildLibraryTimeSections(uiState.items) else emptyList()
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showTimeGrouped) {
                        groupedSections.forEach { section ->
                            item(key = "section_header_${section.key}") {
                                LibrarySectionHeader(
                                    title = section.title,
                                    count = section.items.size
                                )
                            }
                            items(
                                items = section.items,
                                key = { "${section.key}_${it.prayer.record.id}" }
                            ) { item ->
                                LibraryPrayerCard(
                                    item = item,
                                    onToggleInMyList = { checked ->
                                        onToggleInMyList(item.prayer.record.id, checked)
                                    },
                                    onClick = { onOpenPrayerDetails(item.prayer.record.id) }
                                )
                            }
                        }
                    } else {
                        items(items = uiState.items, key = { it.prayer.record.id }) { item ->
                            LibraryPrayerCard(
                                item = item,
                                onToggleInMyList = { checked ->
                                    onToggleInMyList(item.prayer.record.id, checked)
                                },
                                onClick = { onOpenPrayerDetails(item.prayer.record.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class LibraryTimeSection(
    val key: String,
    val title: String,
    val items: List<LibraryItemUi>
)

private fun buildLibraryTimeSections(items: List<LibraryItemUi>): List<LibraryTimeSection> {
    val fajr = mutableListOf<LibraryItemUi>()
    val dhuhr = mutableListOf<LibraryItemUi>()
    val asr = mutableListOf<LibraryItemUi>()
    val maghrib = mutableListOf<LibraryItemUi>()
    val isha = mutableListOf<LibraryItemUi>()
    val other = mutableListOf<LibraryItemUi>()

    for (item in items) {
        val rec = item.prayer.record
        val linked = rec.linkedFardKey.uppercase()
        when {
            linked == "FAJR" -> fajr.add(item)
            linked == "DHUHR" || rec.id == "fard_jumuah" -> dhuhr.add(item)
            linked == "ASR" -> asr.add(item)
            linked == "MAGHRIB" -> maghrib.add(item)
            linked == "ISHA" -> isha.add(item)
            else -> other.add(item)
        }
    }

    return listOf(
        LibraryTimeSection("fajr", "الفجر", fajr),
        LibraryTimeSection("dhuhr", "الظهر والجمعة", dhuhr),
        LibraryTimeSection("asr", "العصر", asr),
        LibraryTimeSection("maghrib", "المغرب", maghrib),
        LibraryTimeSection("isha", "العشاء", isha),
        LibraryTimeSection("other", "صلوات وأقسام أخرى", other)
    ).filter { it.items.isNotEmpty() }
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryPrayerCard(
    item: LibraryItemUi,
    onToggleInMyList: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val rec = item.prayer.record
    val isStandaloneOrWeekly = rec.recordType == "standalone_prayer" ||
        rec.recordType == "weekly_obligatory_replacement"

    RafiqCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_card_${rec.id}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PrayerCategoryCircleBadge(
                category = rec.category,
                prayerId = rec.id,
                size = 46.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = rec.name,
                    style = EngravedPrayerTitleStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPillBadge(
                        text = rec.rulingLabel.ifBlank { rec.categoryLabel },
                        tone = rec.rulingStatus
                    )
                    if (!isStandaloneOrWeekly) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = recordTypeArabicLabel(rec.recordType),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val subLine = buildString {
                    if (rec.rakahs.isNotBlank()) append(rec.rakahs)
                    if (!item.displayTimeText.isNullOrBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(item.displayTimeText)
                    } else if (!isStandaloneOrWeekly) {
                        if (isNotEmpty()) append(" • ")
                        append("مرجع شرعي")
                    }
                }
                if (subLine.isNotBlank()) {
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Only show the quick "add to My List" switch for schedulable prayers —
            // never mislead users into scheduling prostrations, groups, concessions, or disputed items as daily alarms!
            if (item.prayer.canScheduleReminder) {
                Switch(
                    checked = item.prayer.isInMyList,
                    onCheckedChange = onToggleInMyList,
                    modifier = Modifier.testTag("library_switch_${rec.id}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.rafiqColors.solidActionContent,
                        checkedTrackColor = MaterialTheme.rafiqColors.solidActionBg
                    )
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "عرض التفاصيل",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
