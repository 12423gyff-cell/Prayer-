package com.example

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PrayerDatabaseParser
import com.example.domain.AsrMadhhab
import com.example.domain.CalculationMethod
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.ReminderRuleResolver
import com.example.scheduler.BootRescheduleReceiver
import com.example.scheduler.PrayerAlarmReceiver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class PrayerDatabaseAndSchedulerRobolectricTest {

    @Test
    fun `json catalog imports completely with diacritics synonyms metadata and strict record types`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val repo = app.container.prayerRepository
        val dao = app.container.database.prayerDao()

        val rawJson = context.assets.open("prayers_database.json").bufferedReader().use { it.readText() }
        val parsed = PrayerDatabaseParser.parse(rawJson)
        val report = repo.importFromJsonString(rawJson, seedInitialDefaults = true)

        assertEquals("Imported record count matches JSON exactly", parsed.records.size, report.recordCount)
        assertTrue("Database must have >= 25 baseline structured records", report.recordCount >= 25)
        assertTrue("Synonyms from name_index imported", report.synonymCount > 20)

        // Verify top-level metadata sections preserved
        assertNotNull(dao.getMetaOnce("core_sources"))
        assertNotNull(dao.getMetaOnce("name_index"))
        assertNotNull(dao.getMetaOnce("record_type_guide"))
        assertNotNull(dao.getMetaOnce("status_legend"))
        assertNotNull(dao.getMetaOnce("ai_answer_contract"))

        // Verify diacritics preserved in display name
        val fajr = dao.getRecordByIdOnce("fard_fajr")!!
        assertTrue("Diacritics must be preserved in display name", fajr.name.contains('\u064E'))

        // Verify synonym search "الصبح" returns original Fajr record without duplication
        val subhResults = repo.searchPrayersWithState("الصبح").first()
        assertTrue(subhResults.any { it.record.id == "fard_fajr" })
        assertEquals(1, subhResults.count { it.record.id == "fard_fajr" })

        // Verify "الإشراق" links to Duha without duplicating a separate scheduled record
        val ishraqResults = repo.searchPrayersWithState("الإشراق").first()
        assertEquals(listOf("nafilah_duha"), ishraqResults.map { it.record.id })

        // Verify My List initially contains ONLY the 5 obligatory daily prayers, NOT the full library
        val allWithState = repo.getAllPrayersWithStateOnce()
        val myListIds = allWithState.filter { it.isInMyList }.map { it.record.id }.toSet()
        assertEquals(
            setOf("fard_fajr", "fard_dhuhr", "fard_asr", "fard_maghrib", "fard_isha"),
            myListIds
        )

        // Verify non-daily / non-prayer record types are NOT schedulable daily
        val prostration = dao.getRecordByIdOnce("prostration_tilawah")!!
        val group = dao.getRecordByIdOnce("group_sunan_rawatib")!!
        val disputed = dao.getRecordByIdOnce("disputed_tasabih")!!
        assertEquals("NONE", prostration.scheduleCapability)
        assertEquals("NONE", group.scheduleCapability)
        assertEquals("NONE", disputed.scheduleCapability)

        // Verify Jumuah resolves ONLY to a Friday
        val jumuah = allWithState.first { it.record.id == "fard_jumuah" }
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val wednesday = Calendar.getInstance(tz).apply { set(2026, Calendar.MARCH, 18, 10, 0, 0) }
        val fridayTrigger = ReminderRuleResolver.resolveNextTrigger(
            record = jumuah.record,
            state = jumuah.userState.copy(isReminderEnabled = true),
            nowMillis = wednesday.timeInMillis,
            engine = app.container.prayerTimeEngine,
            latitude = 21.4225,
            longitude = 39.8262,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            adjustments = PrayerMinuteAdjustments(),
            use24Hour = true
        )
        assertNotNull(fridayTrigger)
        val triggerCal = Calendar.getInstance(tz).apply { timeInMillis = fridayTrigger!!.triggerTimeMillis }
        assertEquals("Jumuah must schedule on Friday only", Calendar.FRIDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun `audio manifest loads 25 verified muezzins 8 announcements and post-adhan dua with sunnah fallback`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val manifest = app.container.audioManifestRepository.refresh()

        assertEquals("Exactly 25 unique verified Muezzin recordings must be loaded", 25, manifest.muezzins.size)
        assertTrue("Every Muezzin track must be verified with non-zero file size", manifest.muezzins.all { it.verified && it.fileSizeBytes > 0L })
        assertTrue("Clean Muezzin names must contain zero URLs", manifest.muezzins.none { it.displayName.contains("http") || it.displayName.contains("www.") })

        assertEquals("Exactly 8 verified announcements (5 fard + jumuah + sunrise + general sunnah)", 8, manifest.announcements.size)
        assertNotNull("Fajr announcement exists", manifest.findAnnouncementForPrayer("fard_fajr", isFard = true))
        assertNotNull("Jumuah announcement exists", manifest.findAnnouncementForPrayer("fard_jumuah", isFard = true))
        assertEquals("ann_sunrise", manifest.findAnnouncementForPrayer("sunrise", isFard = false)?.id)

        // General Sunnah fallback must resolve for any Sunnah/Nawafil prayer without its own dedicated recording
        assertEquals("ann_general_sunnah", manifest.findAnnouncementForPrayer("sunnah_fajr_before", isFard = false)?.id)
        assertEquals("ann_general_sunnah", manifest.findAnnouncementForPrayer("nafilah_duha", isFard = false)?.id)
        assertEquals("ann_general_sunnah", manifest.findAnnouncementForPrayer("nafilah_qiyam", isFard = false)?.id)

        // Post-Adhan Dua must be verified
        val dua = manifest.postAdhanDua
        assertNotNull("Post-Adhan Dua must be loaded", dua)
        assertTrue(dua!!.verified && dua.fileSizeBytes > 0L)

        // Effective default Muezzin fallback when no user selection has been saved yet
        assertNotNull(manifest.findEffectiveMuezzin(""))
    }

    @Test
    fun `scheduler schedules alarms optional sunrise prevents duplicates and boot receiver reschedules`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        app.container.prayerRepository.ensureSeededFromAssets()

        val report = app.container.reminderScheduler.rescheduleAll()
        assertTrue("At least 5 fard prayers scheduled", report.scheduledCount >= 5)
        assertFalse("Sunrise disabled by default", report.scheduledItems.any { it.prayerId == "sunrise" })

        // Enable optional Sunrise reminder and reschedule
        app.container.settingsRepository.setSunriseReminderEnabled(true)
        val reportWithSunrise = app.container.reminderScheduler.rescheduleAll()
        assertTrue("Sunrise must be scheduled when enabled", reportWithSunrise.scheduledItems.any { it.prayerId == "sunrise" })

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        assertTrue("AlarmManager has scheduled alarms", shadowAlarmManager.scheduledAlarms.size >= 6)

        // Unique request codes across different dates
        val codeDay1 = com.example.scheduler.ReminderScheduler.buildUniqueRequestCode("fard_fajr", "2026-11-28")
        val codeDay2 = com.example.scheduler.ReminderScheduler.buildUniqueRequestCode("fard_fajr", "2026-11-29")
        assertNotEquals("Different days must have distinct request codes", codeDay1, codeDay2)

        // Duplicate prevention + ForegroundService dispatch test in PrayerAlarmReceiver
        val receiver = PrayerAlarmReceiver()
        val firstFire = receiver.handleAlarmFired(
            context = context,
            container = app.container,
            prayerId = "fard_fajr",
            prayerName = "صلاة الفجر",
            isFard = true,
            formattedTime = "05:15 ص",
            subtitle = "حيّ على الصلاة",
            dateKey = "2026-11-28"
        )
        val duplicateFire = receiver.handleAlarmFired(
            context = context,
            container = app.container,
            prayerId = "fard_fajr",
            prayerName = "صلاة الفجر",
            isFard = true,
            formattedTime = "05:15 ص",
            subtitle = "حيّ على الصلاة",
            dateKey = "2026-11-28"
        )
        assertTrue("First alarm fire for date should execute", firstFire)
        assertFalse("Second alarm fire for same prayer & date must be blocked", duplicateFire)

        val startedService = Shadows.shadowOf(app).nextStartedService
        assertNotNull("PrayerAlertForegroundService must be started on alarm fire", startedService)
        assertEquals(
            com.example.scheduler.PrayerAlertForegroundService::class.java.name,
            startedService.component?.className
        )
        assertEquals(
            com.example.scheduler.PrayerAlertForegroundService.ACTION_START_ALERT,
            startedService.action
        )

        // Live 5-second test alarm schedules via AlarmManager and bypasses daily duplicate suppression
        val triggerAt = app.container.reminderScheduler.scheduleLiveTestAlarm(isFard = true, delaySeconds = 5)
        assertTrue("Live test alarm must schedule in the future", triggerAt > System.currentTimeMillis())
        val testFire1 = receiver.handleAlarmFired(
            context = context,
            container = app.container,
            prayerId = "fard_fajr",
            prayerName = "صلاة الفجر",
            isFard = true,
            formattedTime = "05:15 ص",
            subtitle = "اختبار",
            dateKey = "2026-11-28",
            isTestAlarm = true
        )
        val testFire2 = receiver.handleAlarmFired(
            context = context,
            container = app.container,
            prayerId = "fard_fajr",
            prayerName = "صلاة الفجر",
            isFard = true,
            formattedTime = "05:15 ص",
            subtitle = "اختبار",
            dateKey = "2026-11-28",
            isTestAlarm = true
        )
        assertTrue("First test alarm must execute", testFire1)
        assertTrue("Second test alarm must NOT be blocked by daily duplicate guard", testFire2)

        // BootRescheduleReceiver supports all required system actions
        assertTrue(Intent.ACTION_BOOT_COMPLETED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
        assertTrue(Intent.ACTION_TIMEZONE_CHANGED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
        assertTrue(Intent.ACTION_TIME_CHANGED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
        assertTrue(Intent.ACTION_DATE_CHANGED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
        assertTrue(Intent.ACTION_MY_PACKAGE_REPLACED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
    }
}
