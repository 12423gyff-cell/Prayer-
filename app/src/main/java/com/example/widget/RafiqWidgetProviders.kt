package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.RafiqApplication
import com.example.scheduler.VoiceReminderPlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 1. مزوّد الأداة الرئيسية الفاخرة: التاريخ الهجري والساعة وبكرة الصيام التفاعلية.
 */
class HijriFastingWheelWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        WidgetUpdateHelper.updateSingleHijriWheelWidget(context, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            ACTION_STEP_UP -> if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetConfigStore(context).stepWheelDayOffset(appWidgetId, -1)
                WidgetUpdateHelper.updateSingleHijriWheelWidget(context, appWidgetId)
            }
            ACTION_STEP_DOWN -> if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetConfigStore(context).stepWheelDayOffset(appWidgetId, +1)
                WidgetUpdateHelper.updateSingleHijriWheelWidget(context, appWidgetId)
            }
            ACTION_RESET_TODAY -> if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetConfigStore(context).resetWheelDayOffset(appWidgetId)
                WidgetUpdateHelper.updateSingleHijriWheelWidget(context, appWidgetId)
            }
            WidgetUpdateHelper.ACTION_WIDGET_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                WidgetUpdateHelper.updateAllWidgets(context)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.deleteForWidget(it) }
    }

    override fun onDisabled(context: Context) {
        if (!WidgetUpdateHelper.hasAnyActiveWidget(context)) {
            WidgetUpdateHelper.cancelMinuteTick(context)
        }
    }

    companion object {
        const val ACTION_STEP_UP = "com.example.widget.ACTION_WHEEL_STEP_UP"
        const val ACTION_STEP_DOWN = "com.example.widget.ACTION_WHEEL_STEP_DOWN"
        const val ACTION_RESET_TODAY = "com.example.widget.ACTION_WHEEL_RESET_TODAY"
    }
}

/**
 * 2. مزوّد أداة الصلاة القادمة ومواقيت الفروض الخمسة.
 */
class PrayerTimesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.deleteForWidget(it) }
    }
}

/**
 * 3. مزوّد أداة اتجاه وزاوية القبلة السريعة.
 */
class QiblaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.deleteForWidget(it) }
    }
}

/**
 * 4. مزوّد أداة الذكر اليومي والصلاة على النبي ﷺ مع تشغيل صوتي مباشر.
 */
class DhikrAudioWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_PLAY_DHIKR) {
            val app = context.applicationContext as? RafiqApplication ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    VoiceReminderPlaybackService.startVoiceReminderSuspending(
                        context = context,
                        isManualTest = true
                    )
                } finally {
                    pending.finish()
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.deleteForWidget(it) }
    }

    companion object {
        const val ACTION_PLAY_DHIKR = "com.example.widget.ACTION_PLAY_DHIKR"
    }
}

/**
 * 5. مزوّد أداة عداد أقرب موسم هجري (رمضان / عرفة / عاشوراء / الأيام البيض).
 */
class HijriMilestoneWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        WidgetUpdateHelper.updateAllWidgets(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.deleteForWidget(it) }
    }
}
