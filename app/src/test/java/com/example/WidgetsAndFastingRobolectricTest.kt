package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.settings.UserSettings
import com.example.domain.HijriDateComponents
import com.example.domain.HijriFastingEngine
import com.example.domain.PrayerTimeEngine
import com.example.domain.SunnahFastingKind
import com.example.widget.WidgetBitmapRenderer
import com.example.widget.WidgetConfigStore
import com.example.widget.WidgetFontChoice
import com.example.widget.WidgetNumeralStyle
import com.example.widget.WidgetPalette
import com.example.widget.WidgetThemeMode
import com.example.widget.WidgetVisualConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetsAndFastingRobolectricTest {

    @Test
    fun `hijri fasting engine classifies annual prophetic fasting days and excludes eid`() {
        val arafah = HijriDateComponents(1447, 12, 9, "ذو الحجة", "الثلاثاء", Calendar.TUESDAY)
        val evalArafah = HijriFastingEngine.evaluateHijriDay(arafah)
        assertTrue(evalArafah.isFastingDay)
        assertEquals(SunnahFastingKind.ARAFAH, evalArafah.kind)

        val ashura = HijriDateComponents(1448, 1, 10, "محرم", "الجمعة", Calendar.FRIDAY)
        val evalAshura = HijriFastingEngine.evaluateHijriDay(ashura)
        assertTrue(evalAshura.isFastingDay)
        assertEquals(SunnahFastingKind.ASHURA, evalAshura.kind)

        val tasua = HijriDateComponents(1448, 1, 9, "محرم", "الخميس", Calendar.THURSDAY)
        val evalTasua = HijriFastingEngine.evaluateHijriDay(tasua)
        assertTrue(evalTasua.isFastingDay)
        assertEquals(SunnahFastingKind.TASUA, evalTasua.kind)

        val whiteMonday = HijriDateComponents(1448, 7, 14, "رجب", "الإثنين", Calendar.MONDAY)
        val evalWhite = HijriFastingEngine.evaluateHijriDay(whiteMonday)
        assertTrue(evalWhite.isFastingDay)
        assertEquals(SunnahFastingKind.BOTH_WHITE_AND_WEEKDAY, evalWhite.kind)
        assertEquals("أيام بيض • صيام", evalWhite.badgeLabelAr)

        val eidFitr = HijriDateComponents(1447, 10, 1, "شوال", "الإثنين", Calendar.MONDAY)
        val evalEid = HijriFastingEngine.evaluateHijriDay(eidFitr)
        assertFalse(evalEid.isFastingDay)
        assertTrue(evalEid.isForbiddenDay)

        val tashreeq = HijriDateComponents(1447, 12, 12, "ذو الحجة", "الجمعة", Calendar.FRIDAY)
        val evalTashreeq = HijriFastingEngine.evaluateHijriDay(tashreeq)
        assertFalse(evalTashreeq.isFastingDay)
        assertTrue(evalTashreeq.isForbiddenDay)
    }

    @Test
    fun `hijri month wheel returns 29 or 30 ordered days with today marked and digit conversion`() {
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val now = System.currentTimeMillis()
        val days = HijriFastingEngine.getHijriMonthWheelDays(now, tz, 0)
        assertTrue("Month wheel should have 29 or 30 days, got ${days.size}", days.size in 29..30)
        assertEquals(1, days.count { it.isToday })
        assertEquals(days.map { it.hijri.dayOfMonth }.sorted(), days.map { it.hijri.dayOfMonth })

        assertEquals("١٢:٣٤ ص", HijriFastingEngine.formatDigits("12:34 ص", true))
        assertEquals("12:34 ص", HijriFastingEngine.formatDigits("12:34 ص", false))
    }

    @Test
    fun `fasting reminder scheduler finds upcoming trigger and schedules suhoor alarm`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val scheduler = app.container.fastingReminderScheduler
        val settings = UserSettings(
            fastingRemindersEnabled = true,
            fastingMonThuEnabled = true,
            fastingWhiteDaysEnabled = true,
            fastingSeasonalEnabled = true,
            fastingTriggerMode = "AFTER_MAGHRIB",
            fastingTriggerOffsetMinutes = 30
        )
        val now = System.currentTimeMillis()
        val next = scheduler.findNextNightBeforeTrigger(settings, now)
        assertNotNull("Expected an upcoming Sunnah fasting night trigger within 14 days", next)
        assertTrue(next!!.triggerMillis > now)
        assertTrue(next.fastingDayFajrMillis > next.triggerMillis)

        val suhoorAt = scheduler.scheduleSuhoorForFajr(next.fastingDayFajrMillis, 45)
        assertTrue(suhoorAt <= next.fastingDayFajrMillis)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadow = Shadows.shadowOf(alarmManager)
        assertTrue("Expected scheduled alarms after Suhoor scheduling", shadow.scheduledAlarms.isNotEmpty())
    }

    @Test
    fun `widget config store persists global and per widget preferences and wheel stepping`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetConfigStore(context)
        val cfg = WidgetVisualConfig(
            themeMode = WidgetThemeMode.NIGHT_OBSIDIAN,
            fontChoice = WidgetFontChoice.NASKH,
            numeralStyle = WidgetNumeralStyle.ARABIC_INDIC,
            clockSizeScale = 1.15f,
            backgroundOpacity = 0.85f,
            showNextPrayerBar = true
        )
        store.saveForWidget(42, cfg)
        val loaded = store.loadForWidget(42)
        assertEquals(WidgetThemeMode.NIGHT_OBSIDIAN, loaded.themeMode)
        assertEquals(WidgetFontChoice.NASKH, loaded.fontChoice)
        assertEquals(1.15f, loaded.clockSizeScale, 0.01f)

        assertEquals(1, store.stepWheelDayOffset(42, 1))
        assertEquals(2, store.stepWheelDayOffset(42, 1))
        store.resetWheelDayOffset(42)
        assertEquals(0, store.loadForWidget(42).wheelDayOffset)
        store.deleteForWidget(42)
    }

    @Test
    fun `widget bitmap renderer creates crisp bitmaps for all 5 widgets in day and night modes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = PrayerTimeEngine()
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val now = System.currentTimeMillis()
        val settings = UserSettings()
        val today = engine.calculateForMillis(
            now, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            now, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab
        )
        val nextPrayer = engine.resolveNextPrayer(now, today, tomorrow)
        val milestone = HijriFastingEngine.buildAnnualHijriMilestones(now, tz, 0).first()

        val configs = listOf(
            WidgetVisualConfig(themeMode = WidgetThemeMode.DAY_IVORY, fontChoice = WidgetFontChoice.NASKH),
            WidgetVisualConfig(themeMode = WidgetThemeMode.NIGHT_OBSIDIAN, fontChoice = WidgetFontChoice.RUQAA)
        )
        for (cfg in configs) {
            val palette = WidgetPalette.resolve(cfg.themeMode, context, now, today)
            val flagship = WidgetBitmapRenderer.renderFlagshipHijriWheel(
                context, 800, 400, cfg, palette, now, tz, 0, false, true, true, true, nextPrayer, engine
            )
            assertEquals(800, flagship.width)
            assertEquals(400, flagship.height)

            val times = WidgetBitmapRenderer.renderPrayerTimesWidget(
                context, 800, 400, cfg, palette, now, settings.cityName, today, nextPrayer, tz, false, engine
            )
            assertEquals(800, times.width)

            val qibla = WidgetBitmapRenderer.renderQiblaWidget(context, 420, cfg, palette, settings.cityName, 240.5)
            assertEquals(420, qibla.width)

            val dhikr = WidgetBitmapRenderer.renderDhikrAudioWidget(
                context, 800, 200, cfg, palette, "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ", "الصلاة على النبي ﷺ"
            )
            assertEquals(800, dhikr.width)

            val season = WidgetBitmapRenderer.renderHijriMilestoneWidget(context, 420, cfg, palette, milestone)
            assertEquals(420, season.width)
        }
    }

    @Test
    fun `dual signature font is default and non square widget sizes render without clipping or errors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetConfigStore(context)
        val fresh = store.loadGlobal()
        assertEquals(WidgetFontChoice.DUAL_SIGNATURE, fresh.fontChoice)
        assertEquals(R.font.urdu_typesetting_bold, fresh.fontChoice.textFontRes)
        assertEquals(R.font.khalid_art_bold, fresh.fontChoice.numericFontRes)

        val engine = PrayerTimeEngine()
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val now = System.currentTimeMillis()
        val settings = UserSettings()
        val today = engine.calculateForMillis(
            now, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            now, settings.latitude, settings.longitude, tz,
            settings.calculationMethod, settings.asrMadhhab
        )
        val nextPrayer = engine.resolveNextPrayer(now, today, tomorrow)
        val milestone = HijriFastingEngine.buildAnnualHijriMilestones(now, tz, 0).first()

        val paletteDay = WidgetPalette.resolve(WidgetThemeMode.DAY_IVORY, context, now, today)
        val wideWheel = WidgetBitmapRenderer.renderFlagshipHijriWheel(
            context, 960, 380, fresh, paletteDay, now, tz, 0, false, true, true, true, nextPrayer, engine
        )
        assertEquals(960, wideWheel.width)
        assertEquals(380, wideWheel.height)

        val tallQibla = WidgetBitmapRenderer.renderQiblaWidget(
            context, 380, 460, fresh, paletteDay, settings.cityName, 240.5
        )
        assertEquals(380, tallQibla.width)
        assertEquals(460, tallQibla.height)

        val wideMilestone = WidgetBitmapRenderer.renderHijriMilestoneWidget(
            context, 460, 340, fresh, paletteDay, milestone
        )
        assertEquals(460, wideMilestone.width)
        assertEquals(340, wideMilestone.height)
    }
}
