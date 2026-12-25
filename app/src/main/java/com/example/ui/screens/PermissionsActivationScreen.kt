package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.scheduler.DevicePermissionStatus
import com.example.scheduler.PermissionStatusChecker
import com.example.ui.components.RafiqBotanicalWatermarkBackground
import com.example.ui.components.RafiqCard
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.rafiqColors

object ManualPermissionStepIds {
    const val AUTOSTART = "manual_autostart"
    const val POPUP_LOCKSCREEN = "manual_popup_lockscreen"
    const val UNUSED_RESTRICTIONS = "manual_unused_restrictions"
}

private data class PermissionChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val isReady: Boolean,
    val isManualConfirmable: Boolean,
    val isOptional: Boolean = false,
    val actionLabel: String,
    val onOpenSettings: () -> Unit
)

/**
 * Full-screen emerald-and-gold Permissions Activation Checklist tailored for Xiaomi/Redmi/POCO
 * (HyperOS / MIUI) with safe Android fallbacks. Appears on first launch right after the welcome
 * intro and before the 12-step guided tour, and can be reopened anytime from Settings.
 */
@Composable
fun PermissionsActivationScreen(
    permissionStatus: DevicePermissionStatus,
    confirmedManualSteps: Set<String>,
    isOnboardingFlow: Boolean,
    darkTheme: Boolean = false,
    onRefreshPermissions: () -> Unit,
    onToggleManualStepConfirmed: (stepId: String, confirmed: Boolean) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = MaterialTheme.rafiqColors

    // Re-check native Android permissions automatically whenever returning from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!isOnboardingFlow) {
        BackHandler(onBack = onSkip)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissions()
    }

    val isXiaomi = remember(permissionStatus.manufacturerName) {
        PermissionStatusChecker.isXiaomiDevice(permissionStatus.manufacturerName)
    }

    val items = listOf(
        PermissionChecklistItem(
            id = "perm_notifications",
            title = "الإشعارات وأصوات التنبيه",
            subtitle = "ضروري لظهور إشعار دخول الصلاة وتذكيرات الأذكار الصوتية في شريط الإشعارات.",
            icon = Icons.Filled.NotificationsActive,
            isReady = permissionStatus.canPostNotifications,
            isManualConfirmable = false,
            actionLabel = if (permissionStatus.canPostNotifications) "فتح الضبط" else "تفعيل",
            onOpenSettings = {
                if (!permissionStatus.canPostNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    PermissionStatusChecker.launchSafely(
                        context,
                        PermissionStatusChecker.appNotificationSettingsIntent(context)
                    )
                }
            }
        ),
        PermissionChecklistItem(
            id = "perm_exact_alarms",
            title = "المنبهات والتذكيرات الدقيقة",
            subtitle = "يضمن انطلاق الأذان في وقته الفلكي بالثانية حتى مع قفل الهاتف ووضع السكون.",
            icon = Icons.Filled.Alarm,
            isReady = permissionStatus.canScheduleExactAlarms,
            isManualConfirmable = false,
            actionLabel = if (permissionStatus.canScheduleExactAlarms) "فتح الضبط" else "تفعيل",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.exactAlarmSettingsIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = "perm_fullscreen",
            title = "العرض بملء الشاشة فوق القفل",
            subtitle = "يُظهر بطاقة محراب الأذان كاملة عند حلول الفريضة والهاتف مقفل.",
            icon = Icons.Filled.Fullscreen,
            isReady = permissionStatus.canUseFullScreenIntent,
            isManualConfirmable = false,
            actionLabel = if (permissionStatus.canUseFullScreenIntent) "فتح الضبط" else "تفعيل",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.fullScreenIntentSettingsIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = "perm_battery",
            title = "البطارية: بلا قيود (No Restrictions)",
            subtitle = "أهم خطوة لمنع HyperOS وأندرويد من إيقاف الأذان والتذكيرات في الخلفية.",
            icon = Icons.Filled.BatterySaver,
            isReady = permissionStatus.isIgnoringBatteryOptimizations,
            isManualConfirmable = false,
            actionLabel = if (permissionStatus.isIgnoringBatteryOptimizations) "فتح الضبط" else "تفعيل",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.batterySaverForAppIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = ManualPermissionStepIds.AUTOSTART,
            title = "التشغيل التلقائي في الخلفية (Autostart)",
            subtitle = "يسمح للتطبيق بإعادة جدولة الأذان تلقائياً بعد إعادة التشغيل أو التحديث.",
            icon = Icons.Filled.RocketLaunch,
            isReady = ManualPermissionStepIds.AUTOSTART in confirmedManualSteps,
            isManualConfirmable = true,
            actionLabel = "فتح الضبط",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.oemAutoStartIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = ManualPermissionStepIds.POPUP_LOCKSCREEN,
            title = "النوافذ المنبثقة بالخلفية وشاشة القفل",
            subtitle = if (isXiaomi) {
                "في أذونات أخرى على HyperOS/MIUI: فعّل «عرض نوافذ منبثقة بالخلفية» و«العرض على شاشة القفل»."
            } else {
                "راجع أذونات التطبيق للتأكد من السماح بالظهور فوق شاشة القفل والتنبيهات المنبثقة."
            },
            icon = Icons.Filled.Smartphone,
            isReady = ManualPermissionStepIds.POPUP_LOCKSCREEN in confirmedManualSteps,
            isManualConfirmable = true,
            actionLabel = "فتح الضبط",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.oemPopupAndLockScreenIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = ManualPermissionStepIds.UNUSED_RESTRICTIONS,
            title = "منع إيقاف التطبيق إذا لم يُستخدم",
            subtitle = "أطفئ خيار «إيقاف نشاط التطبيق مؤقتاً إذا لم يُستخدم» حتى لا تتوقف التذكيرات بعد أسبوع.",
            icon = Icons.Filled.PauseCircleOutline,
            isReady = ManualPermissionStepIds.UNUSED_RESTRICTIONS in confirmedManualSteps,
            isManualConfirmable = true,
            actionLabel = "فتح الضبط",
            onOpenSettings = {
                PermissionStatusChecker.launchSafely(
                    context,
                    PermissionStatusChecker.unusedAppRestrictionsIntent(context)
                )
            }
        ),
        PermissionChecklistItem(
            id = "perm_location",
            title = "الموقع الجغرافي (اختياري)",
            subtitle = "لتحديد مدينتك ومواقيت الصلاة واتجاه القبلة تلقائياً بدقة.",
            icon = Icons.Filled.LocationOn,
            isReady = permissionStatus.hasCoarseLocation || permissionStatus.hasFineLocation,
            isManualConfirmable = false,
            isOptional = true,
            actionLabel = if (permissionStatus.hasCoarseLocation || permissionStatus.hasFineLocation) "فتح الضبط" else "تفعيل",
            onOpenSettings = {
                if (!permissionStatus.hasCoarseLocation && !permissionStatus.hasFineLocation) {
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                } else {
                    PermissionStatusChecker.launchSafely(
                        context,
                        PermissionStatusChecker.appDetailsSettingsIntent(context)
                    )
                }
            }
        )
    )

    val essentialItems = items.filter { !it.isOptional }
    val readyEssentialCount = essentialItems.count { it.isReady }
    val progressFraction = if (essentialItems.isNotEmpty()) {
        readyEssentialCount.toFloat() / essentialItems.size.toFloat()
    } else {
        1f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("permissions_activation_screen")
    ) {
        RafiqBotanicalWatermarkBackground(darkTheme = darkTheme)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Optional back row when opened from Settings
            if (!isOnboardingFlow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("permissions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "رجوع",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "إعدادات استمرارية الأذان",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Emerald-and-gold Hero Header with live readiness ring
                item(key = "permissions_hero") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, GoldAccent.copy(alpha = 0.72f)),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0A4738), TealPrimary, Color(0xFF0C5242))
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(66.dp)
                                ) {
                                    CircularProgressIndicator(
                                        progress = { progressFraction },
                                        modifier = Modifier.fillMaxSize(),
                                        color = GoldAccent,
                                        trackColor = Color.White.copy(alpha = 0.22f),
                                        strokeWidth = 5.dp
                                    )
                                    Text(
                                        text = "$readyEssentialCount/${essentialItems.size}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = GoldAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "تفعيل صلاحيات الاستمرارية",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                    Text(
                                        text = if (isXiaomi) {
                                            "خطوات سريعة مخصصة لـ ${permissionStatus.manufacturerName.ifBlank { "Xiaomi / HyperOS" }} حتى يستمر الأذان والتذكيرات دائماً دون توقف."
                                        } else {
                                            "خطوات سريعة لضمان عمل الأذان والتذكيرات دائماً حتى دون فتح التطبيق."
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = Color.White.copy(alpha = 0.9f),
                                            lineHeight = 19.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Checklist items
                items(items = items, key = { it.id }) { item ->
                    PermissionChecklistCard(
                        item = item,
                        onConfirmToggle = { confirmed ->
                            onToggleManualStepConfirmed(item.id, confirmed)
                        }
                    )
                }

                // Extra HyperOS Recents Lock tip
                item(key = "hyperos_recents_tip") {
                    RafiqCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = ext.goldSoftBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(GoldAccent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = ext.goldSoftText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "نصيحة مهمة لمستخدمي Xiaomi / HyperOS",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ext.goldSoftText
                                )
                                Text(
                                    text = "افتح قائمة التطبيقات الحديثة واضغط مطوّلاً على «رفيق الصلاة» ثم اختر رمز القفل لمنع زر تنظيف الذاكرة من إغلاقه. وبكل الأحوال يعمل التطبيق الآن بجدولة أسبوعية متجددة وفاحص تلقائي كل 6 ساعات.",
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            // Sticky bottom action bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onContinue,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.solidActionBg,
                            contentColor = ext.solidActionContent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("permissions_continue_button")
                    ) {
                        Text(
                            text = if (isOnboardingFlow) {
                                "متابعة إلى الجولة الإرشادية"
                            } else {
                                "حفظ والعودة"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (isOnboardingFlow) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("permissions_skip_button")
                        ) {
                            Text(
                                text = "تخطي مؤقتاً (يمكنك التفعيل من الإعدادات لاحقاً)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistCard(
    item: PermissionChecklistItem,
    onConfirmToggle: (Boolean) -> Unit
) {
    val ext = MaterialTheme.rafiqColors
    val badgeBg = if (item.isReady) ext.successBg else ext.warningBg
    val badgeFg = if (item.isReady) ext.successText else ext.warningText
    val badgeText = when {
        item.isReady && item.isManualConfirmable -> "تم التأكيد"
        item.isReady -> "مفعّل"
        item.isOptional -> "اختياري"
        item.isManualConfirmable -> "يتطلب ضبطك"
        else -> "غير مفعّل"
    }

    RafiqCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permission_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (item.isReady) ext.successBg else ext.softAccentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isReady) Icons.Filled.CheckCircle else item.icon,
                        contentDescription = null,
                        tint = if (item.isReady) ext.successText else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isManualConfirmable) {
                    OutlinedButton(
                        onClick = { onConfirmToggle(!item.isReady) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("permission_confirm_${item.id}")
                    ) {
                        Text(
                            text = if (item.isReady) "إلغاء التأكيد" else "تم تفعيله",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (item.isReady) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (item.isReady && !item.isManualConfirmable) {
                    TextButton(
                        onClick = item.onOpenSettings,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("permission_action_${item.id}")
                    ) {
                        Text(
                            text = item.actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Button(
                        onClick = item.onOpenSettings,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.solidActionBg,
                            contentColor = ext.solidActionContent
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("permission_action_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.actionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
