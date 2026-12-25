package com.example.scheduler

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class DevicePermissionStatus(
    val canPostNotifications: Boolean,
    val canScheduleExactAlarms: Boolean,
    val canUseFullScreenIntent: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val hasCoarseLocation: Boolean,
    val hasFineLocation: Boolean = false,
    val manufacturerName: String = Build.MANUFACTURER.orEmpty()
)

object PermissionStatusChecker {

    fun check(context: Context): DevicePermissionStatus {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }

        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val fullScreenIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notifManager?.canUseFullScreenIntent() == true
        } else {
            true
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

        val fineLoc = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseLoc = fineLoc || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return DevicePermissionStatus(
            canPostNotifications = notifGranted,
            canScheduleExactAlarms = exactAlarms,
            canUseFullScreenIntent = fullScreenIntent,
            isIgnoringBatteryOptimizations = batteryExempt,
            hasCoarseLocation = coarseLoc,
            hasFineLocation = fineLoc,
            manufacturerName = Build.MANUFACTURER.orEmpty()
        )
    }

    fun exactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appNotificationSettingsIntent(context)
        }
    }

    fun fullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appNotificationSettingsIntent(context)
        }
    }

    fun appNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun batteryOptimizationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }

    fun appDetailsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    /**
     * يفتح شاشة التشغيل التلقائي (AutoStart) الخاصة بأجهزة Xiaomi / Redmi / POCO / Oppo / Vivo / Huawei
     * أو يعود بأمان إلى إعدادات التطبيق التفصيلية.
     */
    fun oemAutoStartIntent(context: Context): Intent {
        val candidates = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
        )
        val pm = context.packageManager
        for (component in candidates) {
            val intent = Intent().setComponent(component)
            if (pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                return intent
            }
        }
        return appDetailsSettingsIntent(context)
    }

    fun isXiaomiDevice(manufacturer: String = Build.MANUFACTURER.orEmpty()): Boolean {
        val m = manufacturer.lowercase()
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
    }

    /**
     * يفتح صفحة «موفر البطارية ← بلا قيود» الخاصة بهذا التطبيق مباشرة في Xiaomi / HyperOS / MIUI
     * أو ينتقل بأمان إلى قائمة استثناء البطارية العامة في أندرويد.
     */
    fun batterySaverForAppIntent(context: Context): Intent {
        val pm = context.packageManager
        val miuiBatteryIntent = Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", context.packageName)
            putExtra(
                "package_label",
                runCatching {
                    context.applicationInfo.loadLabel(pm).toString()
                }.getOrDefault("رفيق الصلاة")
            )
        }
        if (pm.resolveActivity(miuiBatteryIntent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
            return miuiBatteryIntent
        }
        return batteryOptimizationSettingsIntent()
    }

    /**
     * يفتح محرر أذونات MIUI / HyperOS لتفعيل «عرض نوافذ منبثقة أثناء العمل في الخلفية»
     * و«العرض على شاشة القفل»، أو يعود بأمان إلى تفاصيل التطبيق.
     */
    fun oemPopupAndLockScreenIntent(context: Context): Intent {
        val pm = context.packageManager
        val candidates = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            },
            Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
            }
        )
        for (intent in candidates) {
            if (pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                return intent
            }
        }
        return appDetailsSettingsIntent(context)
    }

    /**
     * يفتح شاشة إلغاء «إيقاف نشاط التطبيق مؤقتاً إذا لم يُستخدم» (Auto-Revoke / Hibernation)
     * لمنع أندرويد وHyperOS من إيقاف الأذان والتذكيرات بعد أيام من عدم فتح التطبيق.
     */
    fun unusedAppRestrictionsIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val autoRevoke = Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            if (context.packageManager.resolveActivity(autoRevoke, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                return autoRevoke
            }
        }
        return appDetailsSettingsIntent(context)
    }

    fun launchSafely(context: Context, intent: Intent) {
        val launched = runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching {
                val fallback = appDetailsSettingsIntent(context).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
        }
    }

    fun oemBatteryGuideArabic(manufacturer: String = Build.MANUFACTURER.orEmpty()): String {
        val m = manufacturer.lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "جهاز Xiaomi/Redmi/POCO (HyperOS/MIUI): فعّل «التشغيل التلقائي»، واضبط البطارية على «بلا قيود»، وأوقف «إيقاف نشاط التطبيق مؤقتاً إذا لم يُستخدم»."
            m.contains("samsung") ->
                "جهاز Samsung OneUI: تأكد من عدم وضع التطبيق في «التطبيقات في وضع السكون العميق» وتفعيل استثناء البطارية."
            m.contains("oppo") || m.contains("realme") || m.contains("oneplus") ->
                "جهاز Oppo/ColorOS: فعّل «السماح بالنشاط في الخلفية» و«التشغيل التلقائي» من إعدادات البطارية."
            m.contains("huawei") || m.contains("honor") ->
                "جهاز Huawei/Honor: أوقف «الإدارة التلقائية» للتطبيق وفعّل التشغيل في الخلفية."
            else ->
                "تأكد من منح استثناء تحسين البطارية والسماح للتطبيق بالعمل في الخلفية لضمان دقة مواقيت الأذان."
        }
    }
}
