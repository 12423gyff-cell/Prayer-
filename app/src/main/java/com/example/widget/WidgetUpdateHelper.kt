package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.RafiqApplication
import com.example.data.settings.UserSettings
import com.example.domain.HijriFastingEngine
import com.example.domain.PrayerTimeEngine
import com.example.scheduler.NotificationHelper
import kotlinx.coroutines.runBlocking
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * مساعد مركزي متطور لتحديث جميع أدوات الشاشة الرئيسية (Widgets):
 * - يقرأ الأبعاد الحقيقية للخلية على جميع اللانشرات (بما في ذلك Xiaomi HyperOS / MIUI).
 * - على أندرويد 12+ (API 31+) يستخدم OPTION_APPWIDGET_SIZES لتوفير Bitmap دقيق بنسبة العرض والارتفاع الحقيقية
 *   دون أي تمطط أو تشويه.
 * - على الإصدارات الأقدم يولّد نسختين (عمودي وأفقي) عبر RemoteViews(landscape, portrait).
 * - يحدّث الساعة كل دقيقة بدقة عبر AlarmManager دون استنزاف البطارية.
 */
object WidgetUpdateHelper {

    const val ACTION_WIDGET_TICK = "com.example.widget.ACTION_WIDGET_TICK"
    private const val REQ_MINUTE_TICK = 88_900

    fun hasAnyActiveWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return providerClasses().any { cls ->
            manager.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty()
        }
    }

    fun providerClasses(): List<Class<*>> = listOf(
        HijriFastingWheelWidgetProvider::class.java,
        PrayerTimesWidgetProvider::class.java,
        QiblaWidgetProvider::class.java,
        DhikrAudioWidgetProvider::class.java,
        HijriMilestoneWidgetProvider::class.java
    )

    fun updateAllWidgets(context: Context) {
        val app = context.applicationContext as? RafiqApplication
        val settings = if (app != null) {
            runBlocking { app.container.settingsRepository.getSettingsOnce() }
        } else {
            UserSettings()
        }
        val engine = app?.container?.prayerTimeEngine ?: PrayerTimeEngine()
        val manager = AppWidgetManager.getInstance(context)

        updateHijriWheelWidgets(context, manager, manager.getAppWidgetIds(ComponentName(context, HijriFastingWheelWidgetProvider::class.java)), settings, engine)
        updatePrayerTimesWidgets(context, manager, manager.getAppWidgetIds(ComponentName(context, PrayerTimesWidgetProvider::class.java)), settings, engine)
        updateQiblaWidgets(context, manager, manager.getAppWidgetIds(ComponentName(context, QiblaWidgetProvider::class.java)), settings, engine)
        updateDhikrAudioWidgets(context, manager, manager.getAppWidgetIds(ComponentName(context, DhikrAudioWidgetProvider::class.java)), settings, engine)
        updateHijriMilestoneWidgets(context, manager, manager.getAppWidgetIds(ComponentName(context, HijriMilestoneWidgetProvider::class.java)), settings, engine)

        if (hasAnyActiveWidget(context)) {
            scheduleNextMinuteTick(context)
        } else {
            cancelMinuteTick(context)
        }
    }

    fun updateSingleHijriWheelWidget(context: Context, appWidgetId: Int) {
        val app = context.applicationContext as? RafiqApplication
        val settings = if (app != null) {
            runBlocking { app.container.settingsRepository.getSettingsOnce() }
        } else {
            UserSettings()
        }
        val engine = app?.container?.prayerTimeEngine ?: PrayerTimeEngine()
        val manager = AppWidgetManager.getInstance(context)
        updateHijriWheelWidgets(context, manager, intArrayOf(appWidgetId), settings, engine)
    }

    fun updateHijriWheelWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        settings: UserSettings,
        engine: PrayerTimeEngine
    ) {
        if (widgetIds.isEmpty()) return
        val store = WidgetConfigStore(context)
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = computeTodaySchedule(engine, settings, now, tz)
        val tomorrow = computeTomorrowSchedule(engine, settings, now, tz)
        val nextPrayer = engine.resolveNextPrayer(now, today, tomorrow)

        widgetIds.forEach { appWidgetId ->
            val config = store.loadForWidget(appWidgetId)
            val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
            val views = buildAdaptiveRemoteViews(
                context = context,
                options = manager.getAppWidgetOptions(appWidgetId),
                defaultWidthDp = 328f,
                defaultHeightDp = 160f,
                maxWidthPx = 960,
                maxHeightPx = 540
            ) { wPx, hPx ->
                val bitmap = WidgetBitmapRenderer.renderFlagshipHijriWheel(
                    context = context,
                    widthPx = wPx,
                    heightPx = hPx,
                    config = config,
                    palette = palette,
                    nowMillis = now,
                    timeZone = tz,
                    hijriAdjustmentDays = settings.hijriAdjustmentDays,
                    use24HourAppSetting = settings.use24HourFormat,
                    includeMonThu = settings.fastingMonThuEnabled,
                    includeWhiteDays = settings.fastingWhiteDaysEnabled,
                    includeSeasonal = settings.fastingSeasonalEnabled,
                    nextPrayer = nextPrayer,
                    prayerEngine = engine
                )
                RemoteViews(context.packageName, R.layout.widget_hijri_fasting_wheel).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                    setOnClickPendingIntent(
                        R.id.widget_hit_wheel_up,
                        broadcastPendingIntent(
                            context = context,
                            action = HijriFastingWheelWidgetProvider.ACTION_STEP_UP,
                            cls = HijriFastingWheelWidgetProvider::class.java,
                            requestCode = appWidgetId * 10 + 1,
                            appWidgetId = appWidgetId
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_hit_wheel_down,
                        broadcastPendingIntent(
                            context = context,
                            action = HijriFastingWheelWidgetProvider.ACTION_STEP_DOWN,
                            cls = HijriFastingWheelWidgetProvider::class.java,
                            requestCode = appWidgetId * 10 + 2,
                            appWidgetId = appWidgetId
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_hit_open_month_wheel,
                        activityPendingIntent(
                            context = context,
                            requestCode = appWidgetId * 10 + 3,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(NotificationHelper.EXTRA_OPEN_MONTH_WHEEL, true)
                            }
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_hit_open_app,
                        activityPendingIntent(
                            context = context,
                            requestCode = appWidgetId * 10 + 5,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                    )
                }
            }
            manager.updateAppWidget(appWidgetId, views)
        }
    }

    fun updatePrayerTimesWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        settings: UserSettings,
        engine: PrayerTimeEngine
    ) {
        if (widgetIds.isEmpty()) return
        val store = WidgetConfigStore(context)
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = computeTodaySchedule(engine, settings, now, tz)
        val tomorrow = computeTomorrowSchedule(engine, settings, now, tz)
        val nextPrayer = engine.resolveNextPrayer(now, today, tomorrow)

        widgetIds.forEach { id ->
            val config = store.loadForWidget(id)
            val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
            val views = buildAdaptiveRemoteViews(
                context = context,
                options = manager.getAppWidgetOptions(id),
                defaultWidthDp = 328f,
                defaultHeightDp = 156f,
                maxWidthPx = 960,
                maxHeightPx = 540
            ) { wPx, hPx ->
                val bitmap = WidgetBitmapRenderer.renderPrayerTimesWidget(
                    context = context,
                    widthPx = wPx,
                    heightPx = hPx,
                    config = config,
                    palette = palette,
                    nowMillis = now,
                    cityName = settings.cityName,
                    todaySchedule = today,
                    nextPrayer = nextPrayer,
                    timeZone = tz,
                    use24HourAppSetting = settings.use24HourFormat,
                    prayerEngine = engine
                )
                RemoteViews(context.packageName, R.layout.widget_single_canvas).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                    setOnClickPendingIntent(
                        R.id.widget_root,
                        activityPendingIntent(
                            context = context,
                            requestCode = id * 10 + 6,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                    )
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateQiblaWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        settings: UserSettings,
        engine: PrayerTimeEngine
    ) {
        if (widgetIds.isEmpty()) return
        val store = WidgetConfigStore(context)
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = computeTodaySchedule(engine, settings, now, tz)
        val degrees = engine.calculateQiblaDirection(settings.latitude, settings.longitude)

        widgetIds.forEach { id ->
            val config = store.loadForWidget(id)
            val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
            val views = buildAdaptiveRemoteViews(
                context = context,
                options = manager.getAppWidgetOptions(id),
                defaultWidthDp = 160f,
                defaultHeightDp = 160f,
                maxWidthPx = 620,
                maxHeightPx = 620
            ) { wPx, hPx ->
                val bitmap = WidgetBitmapRenderer.renderQiblaWidget(
                    context = context,
                    widthPx = wPx,
                    heightPx = hPx,
                    config = config,
                    palette = palette,
                    cityName = settings.cityName,
                    qiblaDegrees = degrees
                )
                RemoteViews(context.packageName, R.layout.widget_single_canvas).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                    setOnClickPendingIntent(
                        R.id.widget_root,
                        activityPendingIntent(
                            context = context,
                            requestCode = id * 10 + 7,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(NotificationHelper.EXTRA_OPEN_ROUTE, "qibla_compass")
                            }
                        )
                    )
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateDhikrAudioWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        settings: UserSettings,
        engine: PrayerTimeEngine
    ) {
        if (widgetIds.isEmpty()) return
        val store = WidgetConfigStore(context)
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = computeTodaySchedule(engine, settings, now, tz)
        val app = context.applicationContext as? RafiqApplication
        val clip = app?.container?.voiceReminderRepository?.getCatalogSync()?.verifiedClips
            ?.firstOrNull { it.id == "salawat_short_continuous" }
            ?: app?.container?.voiceReminderRepository?.getCatalogSync()?.verifiedClips?.firstOrNull()
        val dhikrText = clip?.titleAr ?: "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ"
        val sub = clip?.timeContext?.labelAr ?: "الصلاة على النبي ﷺ"

        widgetIds.forEach { id ->
            val config = store.loadForWidget(id)
            val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
            val views = buildAdaptiveRemoteViews(
                context = context,
                options = manager.getAppWidgetOptions(id),
                defaultWidthDp = 328f,
                defaultHeightDp = 78f,
                maxWidthPx = 960,
                maxHeightPx = 320
            ) { wPx, hPx ->
                val bitmap = WidgetBitmapRenderer.renderDhikrAudioWidget(
                    context = context,
                    widthPx = wPx,
                    heightPx = hPx,
                    config = config,
                    palette = palette,
                    dhikrText = dhikrText,
                    subtitleAr = sub
                )
                RemoteViews(context.packageName, R.layout.widget_dhikr_audio).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                    setOnClickPendingIntent(
                        R.id.widget_hit_play_dhikr,
                        broadcastPendingIntent(
                            context = context,
                            action = DhikrAudioWidgetProvider.ACTION_PLAY_DHIKR,
                            cls = DhikrAudioWidgetProvider::class.java,
                            requestCode = id * 10 + 8,
                            appWidgetId = id
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_hit_open_app,
                        activityPendingIntent(
                            context = context,
                            requestCode = id * 10 + 9,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                    )
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateHijriMilestoneWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        settings: UserSettings,
        engine: PrayerTimeEngine
    ) {
        if (widgetIds.isEmpty()) return
        val store = WidgetConfigStore(context)
        val now = System.currentTimeMillis()
        val tz = TimeZone.getTimeZone(settings.timeZoneId)
        val today = computeTodaySchedule(engine, settings, now, tz)
        val nearest = HijriFastingEngine.buildAnnualHijriMilestones(
            nowMillis = now,
            timeZone = tz,
            hijriAdjustmentDays = settings.hijriAdjustmentDays
        ).firstOrNull() ?: return

        widgetIds.forEach { id ->
            val config = store.loadForWidget(id)
            val palette = WidgetPalette.resolve(config.themeMode, context, now, today)
            val views = buildAdaptiveRemoteViews(
                context = context,
                options = manager.getAppWidgetOptions(id),
                defaultWidthDp = 160f,
                defaultHeightDp = 160f,
                maxWidthPx = 620,
                maxHeightPx = 620
            ) { wPx, hPx ->
                val bitmap = WidgetBitmapRenderer.renderHijriMilestoneWidget(
                    context = context,
                    widthPx = wPx,
                    heightPx = hPx,
                    config = config,
                    palette = palette,
                    milestone = nearest
                )
                RemoteViews(context.packageName, R.layout.widget_single_canvas).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                    setOnClickPendingIntent(
                        R.id.widget_root,
                        activityPendingIntent(
                            context = context,
                            requestCode = id * 10 + 10,
                            intent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(NotificationHelper.EXTRA_OPEN_ROUTE, "monthly_timetable")
                            }
                        )
                    )
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    /**
     * يبني RemoteViews متجاوبة تماماً مع أبعاد الخلية الفعلية:
     * - API 31+: يقرأ OPTION_APPWIDGET_SIZES ويولّد Bitmap لكل مقاس (حد أقصى 3 مقاسات للحفاظ على Binder limit).
     * - API 24-30: يولّد زوجاً (أفقي / عمودي) باستخدام minWidth/maxHeight و maxWidth/minHeight.
     */
    private fun buildAdaptiveRemoteViews(
        context: Context,
        options: Bundle?,
        defaultWidthDp: Float,
        defaultHeightDp: Float,
        maxWidthPx: Int,
        maxHeightPx: Int,
        buildForSizePx: (widthPx: Int, heightPx: Int) -> RemoteViews
    ): RemoteViews {
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.0f)

        fun dpToBoundedPx(wDp: Float, hDp: Float): Pair<Int, Int> {
            val safeW = wDp.coerceAtLeast(80f)
            val safeH = hDp.coerceAtLeast(56f)
            var wPx = safeW * density
            var hPx = safeH * density
            val scaleFactor = minOf(1f, maxWidthPx / wPx, maxHeightPx / hPx)
            wPx *= scaleFactor
            hPx *= scaleFactor
            return wPx.roundToInt().coerceAtLeast(180) to hPx.roundToInt().coerceAtLeast(80)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            val sizes = options?.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            if (!sizes.isNullOrEmpty()) {
                val capped = sizes.take(3)
                val mapping = LinkedHashMap<SizeF, RemoteViews>(capped.size)
                capped.forEach { sz ->
                    val (wPx, hPx) = dpToBoundedPx(sz.width, sz.height)
                    mapping[sz] = buildForSizePx(wPx, hPx)
                }
                if (mapping.isNotEmpty()) {
                    return RemoteViews(mapping)
                }
            }
        }

        val minW = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0).toFloat()
        val maxW = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0).toFloat()
        val minH = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0).toFloat()
        val maxH = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0).toFloat()

        val portraitWDp = if (minW > 0f) minW else defaultWidthDp
        val portraitHDp = if (maxH > 0f) maxH else defaultHeightDp
        val landscapeWDp = if (maxW > 0f) maxW else portraitWDp
        val landscapeHDp = if (minH > 0f) minH else portraitHDp

        val (pW, pH) = dpToBoundedPx(portraitWDp, portraitHDp)
        val portraitView = buildForSizePx(pW, pH)

        return if (landscapeWDp != portraitWDp || landscapeHDp != portraitHDp) {
            val (lW, lH) = dpToBoundedPx(landscapeWDp, landscapeHDp)
            val landscapeView = buildForSizePx(lW, lH)
            RemoteViews(landscapeView, portraitView)
        } else {
            portraitView
        }
    }

    fun scheduleNextMinuteTick(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val nextMinute = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_MINUTE_TICK,
                Intent(context, HijriFastingWheelWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_TICK
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else true
            if (canExact) {
                am.setExact(AlarmManager.RTC, nextMinute, pi)
            } else {
                am.set(AlarmManager.RTC, nextMinute, pi)
            }
        }
    }

    fun cancelMinuteTick(context: Context) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_MINUTE_TICK,
                Intent(context, HijriFastingWheelWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_TICK
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        }
    }

    private fun computeTodaySchedule(engine: PrayerTimeEngine, s: UserSettings, now: Long, tz: TimeZone) =
        engine.calculateForMillis(
            epochMillis = now,
            latitude = s.latitude,
            longitude = s.longitude,
            timeZone = tz,
            method = s.calculationMethod,
            madhhab = s.asrMadhhab,
            adjustments = s.adjustments,
            highLatitudeRule = s.highLatitudeRule,
            ramadanIshaPlus30 = s.ramadanIshaPlus30,
            ishraqOffsetMinutes = s.ishraqOffsetMinutes,
            locationId = s.cityId
        )

    private fun computeTomorrowSchedule(engine: PrayerTimeEngine, s: UserSettings, now: Long, tz: TimeZone) =
        engine.calculateNextLocalDaySchedule(
            epochMillis = now,
            latitude = s.latitude,
            longitude = s.longitude,
            timeZone = tz,
            method = s.calculationMethod,
            madhhab = s.asrMadhhab,
            adjustments = s.adjustments,
            highLatitudeRule = s.highLatitudeRule,
            ramadanIshaPlus30 = s.ramadanIshaPlus30,
            ishraqOffsetMinutes = s.ishraqOffsetMinutes,
            locationId = s.cityId
        )

    private fun broadcastPendingIntent(
        context: Context,
        action: String,
        cls: Class<*>,
        requestCode: Int,
        appWidgetId: Int
    ): PendingIntent {
        val intent = Intent(context, cls).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun activityPendingIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
