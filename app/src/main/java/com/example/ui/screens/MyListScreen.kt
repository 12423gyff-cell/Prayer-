package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MyListItemUi
import com.example.ui.MyListUiState
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.components.PrayerCategoryCircleBadge
import com.example.ui.components.RafiqCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TourAnchorIds
import com.example.ui.components.tourAnchor
import com.example.ui.theme.EngravedPrayerTitleStyle
import com.example.ui.theme.EngravedSectionHeaderStyle
import com.example.ui.theme.rafiqColors

@Composable
fun MyListScreen(
    uiState: MyListUiState,
    onOpenPrayerDetails: (String) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onRemoveFromMyList: (String) -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingFardRemoval by remember { mutableStateOf<MyListItemUi?>(null) }

    pendingFardRemoval?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingFardRemoval = null },
            title = {
                Text(
                    text = "إزالة ${target.prayer.record.name} من قائمتي؟",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "سيؤدي ذلك إلى إيقاف أذان هذه الفريضة اليومي مؤقتاً، مع بقاء وقتها ظاهراً في الشاشة الرئيسية وإمكانية إعادتها في أي وقت من مكتبة الصلوات.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingFardRemoval = null
                        onRemoveFromMyList(target.prayer.record.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("mylist_confirm_remove_fard_button")
                ) {
                    Text("إزالة وإيقاف الأذان")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingFardRemoval = null },
                    modifier = Modifier.testTag("mylist_cancel_remove_fard_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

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
            item(key = "mylist_header") {
                RafiqCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tourAnchor(TourAnchorIds.MY_LIST_HEADER),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        EngravedCalligraphyText(
                            text = stringResource(R.string.nav_my_list),
                            style = EngravedSectionHeaderStyle,
                            useGoldenIvoryBrush = false,
                            primaryColor = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${uiState.items.size} صلوات في قائمتي • ${uiState.activeReminderCount} تذكير مفعّل",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.items.isEmpty()) {
                item(key = "mylist_empty") {
                    RafiqCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = "لا توجد صلوات مضافة في قائمتك حالياً",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "اختر الفروض والسنن التي تريد متابعتها من مكتبة الصلوات.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(items = uiState.items, key = { it.prayer.record.id }) { item ->
                    MyListPrayerCard(
                        item = item,
                        onOpenDetails = { onOpenPrayerDetails(item.prayer.record.id) },
                        onToggleReminder = {
                            onToggleReminder(item.prayer.record.id, !item.prayer.isReminderEnabled)
                        },
                        onRemove = {
                            if (item.prayer.isFardDaily) {
                                pendingFardRemoval = item
                            } else {
                                onRemoveFromMyList(item.prayer.record.id)
                            }
                        }
                    )
                }
            }

            // Bottom "تفعيل المزيد من الصلوات" soft mint CTA card
            item(key = "enable_more_prayers_cta") {
                val ext = MaterialTheme.rafiqColors
                RafiqCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mylist_add_more_button")
                        .clickable(onClick = onGoToLibrary),
                    containerColor = ext.softAccentBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ext.solidActionBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.enable_more_prayers),
                                tint = ext.solidActionContent
                            )
                        }
                        Text(
                            text = stringResource(R.string.enable_more_prayers),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.from_prayer_library),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyListPrayerCard(
    item: MyListItemUi,
    onOpenDetails: () -> Unit,
    onToggleReminder: () -> Unit,
    onRemove: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val rec = item.prayer.record
    val state = item.prayer.userState

    RafiqCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mylist_card_${rec.id}")
            .clickable(onClick = onOpenDetails)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrayerCategoryCircleBadge(
                        category = rec.category,
                        prayerId = rec.id,
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = rec.name,
                            style = EngravedPrayerTitleStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!item.displayTimeText.isNullOrBlank()) {
                                Text(
                                    text = item.displayTimeText,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = item.ruleSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isReminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {

                if (item.prayer.canScheduleReminder) {
                    IconButton(
                        onClick = onToggleReminder,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mylist_bell_${rec.id}")
                    ) {
                        Icon(
                            imageVector = if (state.isReminderEnabled) {
                                Icons.Filled.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationsOff
                            },
                            contentDescription = stringResource(
                                if (state.isReminderEnabled) R.string.cd_bell_enabled else R.string.cd_bell_disabled
                            ),
                            tint = if (state.isReminderEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            }
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("تعديل إعدادات التذكير") },
                            onClick = {
                                menuExpanded = false
                                onOpenDetails()
                            }
                        )
                        if (item.prayer.canScheduleReminder) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (state.isReminderEnabled) "إيقاف التذكير (تبقى في قائمتي)"
                                        else "تشغيل التذكير"
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleReminder()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "إزالة من قائمتي",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 54.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPillBadge(
                    text = rec.rulingLabel.ifBlank { rec.categoryLabel },
                    tone = rec.rulingStatus
                )
                if (rec.rakahs.isNotBlank()) {
                    Text(
                        text = rec.rakahs,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
}
