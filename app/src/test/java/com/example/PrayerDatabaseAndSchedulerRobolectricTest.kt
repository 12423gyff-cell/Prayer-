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
    fun `audio manifest loads 23 ordered verified muezzins 18 announcements and post-adhan dua with dedicated sunnah voices`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val manifest = app.container.audioManifestRepository.refresh()

        assertEquals("Exactly 23 unique verified Muezzin recordings must be loaded", 23, manifest.muezzins.size)
        assertTrue("Every Muezzin track must be verified with non-zero file size", manifest.muezzins.all { it.verified && it.fileSizeBytes > 0L })
        assertTrue("Clean Muezzin names must contain zero URLs", manifest.muezzins.none { it.displayName.contains("http") || it.displayName.contains("www.") })

        // Turkish Adhans and removed duplicate/impersonator tracks must be completely absent
        assertEquals(null, manifest.findMuezzinById("muezzin_turkey_1"))
        assertEquals(null, manifest.findMuezzinById("muezzin_turkey_2"))
        assertEquals(null, manifest.findMuezzinById("muezzin_abdulbasit_fajr_egypt"))
        assertEquals(null, manifest.findMuezzinById("muezzin_almujallad_1"))
        assertEquals(null, manifest.findMuezzinById("muezzin_almujallad_2"))

        // Verified Muezzins must exist
        assertNotNull(manifest.findMuezzinById("muezzin_ahmad_alnafees"))
        assertNotNull(manifest.findMuezzinById("muezzin_ahmed_alkourdi"))
        assertNotNull(manifest.findMuezzinById("muezzin_fares_abdulghane"))

        // Muezzins must be ordered starting with the most famous & beautiful voices
        assertEquals(
            listOf(
                "muezzin_abdulbasit",
                "muezzin_abdulbasit_fajr",
                "muezzin_alafasy_2",
                "muezzin_alafasy_fajr_1",
                "muezzin_ahmad_alnafees",
                "muezzin_husary"
            ),
            manifest.muezzins.take(6).map { it.id }
        )

        assertEquals("Exactly 18 verified announcements (6 fard + sunrise + 10 dedicated sunnah/nawafil + general sunnah fallback)", 18, manifest.announcements.size)
        assertNotNull("Fajr announcement exists", manifest.findAnnouncementForPrayer("fard_fajr", isFard = true))
        assertNotNull("Jumuah announcement exists", manifest.findAnnouncementForPrayer("fard_jumuah", isFard = true))

        // Sunrise and dedicated Sunnah/Nawafil announcements must resolve to their specific new calm voice tracks
        val sunriseAnn = manifest.findAnnouncementForPrayer("sunrise", isFard = false)
        assertNotNull(sunriseAnn)
        assertEquals("ann_sunrise", sunriseAnn!!.id)
        assertEquals("حان الآن وقت الشروق", sunriseAnn.displayName)

        assertEquals("ann_sunnah_fajr_before", manifest.findAnnouncementForPrayer("sunnah_fajr_before", isFard = false)?.id)
        assertEquals("ann_sunnah_dhuhr_before", manifest.findAnnouncementForPrayer("sunnah_dhuhr_before", isFard = false)?.id)
        assertEquals("ann_sunnah_dhuhr_after", manifest.findAnnouncementForPrayer("sunnah_dhuhr_after", isFard = false)?.id)
        assertEquals("ann_sunnah_asr_before", manifest.findAnnouncementForPrayer("sunnah_asr_before", isFard = false)?.id)
        assertEquals("ann_sunnah_maghrib_before", manifest.findAnnouncementForPrayer("sunnah_maghrib_before", isFard = false)?.id)
        assertEquals("ann_sunnah_maghrib_after", manifest.findAnnouncementForPrayer("sunnah_maghrib_after", isFard = false)?.id)
        assertEquals("ann_nafilah_duha", manifest.findAnnouncementForPrayer("nafilah_duha", isFard = false)?.id)
        assertEquals("ann_nafilah_qiyam", manifest.findAnnouncementForPrayer("nafilah_qiyam", isFard = false)?.id)
        assertEquals("ann_nafilah_shaf", manifest.findAnnouncementForPrayer("nafilah_shaf", isFard = false)?.id)
        assertEquals("ann_nafilah_witr", manifest.findAnnouncementForPrayer("nafilah_witr", isFard = false)?.id)

        // General Sunnah fallback must still resolve for Sunnah prayers without a dedicated track (e.g. sunnah_isha_after)
        assertEquals("ann_general_sunnah", manifest.findAnnouncementForPrayer("sunnah_isha_after", isFard = false)?.id)

        // Post-Adhan Dua must be verified
        val dua = manifest.postAdhanDua
        assertNotNull("Post-Adhan Dua must be loaded", dua)
        assertTrue(dua!!.verified && dua.fileSizeBytes > 0L)

        // Effective default Muezzin fallback when no user selection has been saved yet
        assertNotNull(manifest.findEffectiveMuezzin(""))
    }

    @Test
    fun `light and dark theme color schemes and extended tokens guarantee high text-background contrast`() {
        fun contrastRatio(fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color): Double {
            fun lum(c: androidx.compose.ui.graphics.Color): Double {
                fun ch(v: Float): Double {
                    val d = v.toDouble()
                    return if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
                }
                return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
            }
            val l1 = lum(fg)
            val l2 = lum(bg)
            val brightest = maxOf(l1, l2)
            val darkest = minOf(l1, l2)
            return (brightest + 0.05) / (darkest + 0.05)
        }

        val light = com.example.ui.theme.RafiqLightColorScheme
        val dark = com.example.ui.theme.RafiqDarkColorScheme
        val lightExt = com.example.ui.theme.RafiqLightExtendedColors
        val darkExt = com.example.ui.theme.RafiqDarkExtendedColors

        // Primary surfaces and backgrounds in Light Mode
        assertTrue(contrastRatio(light.onBackground, light.background) >= 7.0)
        assertTrue(contrastRatio(light.onSurface, light.surface) >= 7.0)
        assertTrue(contrastRatio(light.onPrimary, light.primary) >= 4.5)
        assertTrue(contrastRatio(lightExt.softAccentText, lightExt.softAccentBg) >= 4.5)
        assertTrue(contrastRatio(light.onSurface, lightExt.softAccentBg) >= 7.0)
        assertTrue(contrastRatio(lightExt.goldSoftText, lightExt.goldSoftBg) >= 4.5)
        assertTrue(contrastRatio(lightExt.warningText, lightExt.warningBg) >= 4.5)
        assertTrue(contrastRatio(lightExt.solidActionContent, lightExt.solidActionBg) >= 4.5)

        // Primary surfaces, soft cards, badges, and buttons in Dark Mode (never white-on-light or dark-on-dark)
        assertTrue(contrastRatio(dark.onBackground, dark.background) >= 7.0)
        assertTrue(contrastRatio(dark.onSurface, dark.surface) >= 7.0)
        assertTrue(contrastRatio(dark.onPrimary, dark.primary) >= 4.5)
        assertTrue(contrastRatio(dark.primary, dark.surface) >= 4.5)
        assertTrue(contrastRatio(darkExt.softAccentText, darkExt.softAccentBg) >= 4.5)
        assertTrue(contrastRatio(dark.onSurface, darkExt.softAccentBg) >= 7.0)
        assertTrue(contrastRatio(darkExt.goldSoftText, darkExt.goldSoftBg) >= 4.5)
        assertTrue(contrastRatio(darkExt.warningText, darkExt.warningBg) >= 4.5)
        assertTrue(contrastRatio(darkExt.solidActionContent, darkExt.solidActionBg) >= 4.5)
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
        Shadows.shadowOf(app).clearStartedServices()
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

    @Test
    fun `welcome intro video final frame font and persistent arabic user name greeting work offline`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val settingsRepo = app.container.settingsRepository

        // Verify bundled intro video, final frame drawable, and engraved calligraphy font exist
        assertTrue("Intro video resource must exist", R.raw.intro_welcome_video != 0)
        assertTrue("Intro final frame drawable must exist", R.drawable.img_intro_final_frame != 0)
        assertTrue("Engraved Aref Ruqaa font resource must exist", R.font.aref_ruqaa != 0)

        // Verify userName defaults to empty and persists Arabic names ("محمد", "علي") in DataStore
        settingsRepo.setUserName("  محمد  ")
        assertEquals("محمد", settingsRepo.settingsFlow.first().userName)

        settingsRepo.setUserName("علي")
        assertEquals("علي", settingsRepo.settingsFlow.first().userName)
    }

    @Test
    fun `duha window reminder trigger honors custom ishraqOffsetMinutes across 10 15 and 20 minutes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        app.container.prayerRepository.ensureSeededFromAssets()

        val duhaWithState = app.container.prayerRepository.getPrayerWithStateOnce("nafilah_duha")!!
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val earlyMorning = Calendar.getInstance(tz).apply { set(2026, Calendar.MARCH, 20, 4, 0, 0) }.timeInMillis

        val trigger10 = ReminderRuleResolver.resolveNextTrigger(
            record = duhaWithState.record,
            state = duhaWithState.userState.copy(
                isReminderEnabled = true,
                reminderRuleType = ReminderRuleResolver.RULE_DUHA_WINDOW,
                offsetMinutes = 0
            ),
            nowMillis = earlyMorning,
            engine = app.container.prayerTimeEngine,
            latitude = 21.4225,
            longitude = 39.8262,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            adjustments = PrayerMinuteAdjustments(),
            use24Hour = true,
            ishraqOffsetMinutes = 10
        )!!

        val trigger20 = ReminderRuleResolver.resolveNextTrigger(
            record = duhaWithState.record,
            state = duhaWithState.userState.copy(
                isReminderEnabled = true,
                reminderRuleType = ReminderRuleResolver.RULE_DUHA_WINDOW,
                offsetMinutes = 0
            ),
            nowMillis = earlyMorning,
            engine = app.container.prayerTimeEngine,
            latitude = 21.4225,
            longitude = 39.8262,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            adjustments = PrayerMinuteAdjustments(),
            use24Hour = true,
            ishraqOffsetMinutes = 20
        )!!

        assertEquals(
            "Duha start trigger must shift by exactly 10 minutes when ishraqOffsetMinutes changes from 10 to 20",
            10L * 60_000L,
            trigger20.triggerTimeMillis - trigger10.triggerTimeMillis
        )
    }

    @Test
    fun `empty or invalid json import is rejected without erasing existing prayer catalog or user states`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val repo = app.container.prayerRepository
        repo.ensureSeededFromAssets()

        // Customize a user preference before attempting invalid import
        repo.setInMyList("nafilah_duha", true)
        val countBefore = repo.getAllPrayersWithStateOnce().size
        assertTrue(countBefore >= 25)

        val emptyJsonResult = runCatching {
            repo.importFromJsonString("""{"records": []}""", seedInitialDefaults = false)
        }
        assertTrue("Empty records JSON must be rejected", emptyJsonResult.isFailure)

        val afterList = repo.getAllPrayersWithStateOnce()
        assertEquals("Existing catalog count must remain intact after rejected import", countBefore, afterList.size)
        assertTrue(
            "User state for nafilah_duha must remain intact",
            afterList.first { it.record.id == "nafilah_duha" }.isInMyList
        )
    }

    @Test
    fun `security confinement blocks outside file deletion and verifies silk alert backdrop and benchmarks`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication

        // 1. Verify silk emerald alert backdrop and posture illustrations exist
        assertTrue(R.drawable.img_adhan_alert_backdrop != 0)
        assertTrue(R.drawable.img_posture_qiyam != 0)
        assertTrue(R.drawable.img_posture_ruku != 0)
        assertTrue(R.drawable.img_posture_sujud != 0)
        assertTrue(R.drawable.img_posture_tashahhud != 0)
        assertTrue(R.drawable.img_app_botanical_bg != 0)
        assertTrue(R.drawable.img_islamic_botanical_emblem != 0)

        val islamicIcons = listOf(
            com.example.ui.components.IslamicIcons.Kaaba,
            com.example.ui.components.IslamicIcons.Lantern,
            com.example.ui.components.IslamicIcons.Hilal,
            com.example.ui.components.IslamicIcons.Mosque,
            com.example.ui.components.IslamicIcons.QuranRehal,
            com.example.ui.components.IslamicIcons.DuaHands,
            com.example.ui.components.IslamicIcons.PrayerRug,
            com.example.ui.components.IslamicIcons.QiblaCompass,
            com.example.ui.components.IslamicIcons.HijriCalendar,
            com.example.ui.components.IslamicIcons.AdhanSpeaker,
            com.example.ui.components.IslamicIcons.RubElHizb,
            com.example.ui.components.IslamicIcons.PrayingPerson
        )
        assertEquals(12, islamicIcons.size)
        assertTrue(islamicIcons.all { it.name.startsWith("Islamic") })
        assertEquals(
            com.example.ui.components.IslamicIcons.Hilal,
            com.example.ui.components.prayerIslamicIcon("fard", "fard_fajr")
        )
        assertEquals(
            com.example.ui.components.IslamicIcons.Lantern,
            com.example.ui.components.prayerIslamicIcon("fard", "fard_maghrib")
        )

        // 2. Verify canonical path confinement in removeImportedAudio blocks deleting files outside imported_audio/
        val outsideFile = java.io.File(context.filesDir, "protected_outside_file.txt").apply {
            writeText("must_not_be_deleted")
        }
        val manifestFile = java.io.File(context.filesDir, "user_audio_manifest.json")
        manifestFile.writeText(
            """
            {
              "schema_version": "1.1",
              "muezzins": [
                {
                  "id": "malicious_track",
                  "display_name": "Traversal Test",
                  "file_name": "protected_outside_file.txt",
                  "path": "${outsideFile.absolutePath.replace("\\", "\\\\")}",
                  "type": "adhan"
                }
              ],
              "announcements": []
            }
            """.trimIndent()
        )
        app.container.audioManifestRepository.removeImportedAudio("malicious_track")
        assertTrue("Confinement guard must prevent deleting file outside imported_audio/", outsideFile.exists())
        outsideFile.delete()
        manifestFile.delete()

        // 3. Performance benchmark: 365 days of astronomical calculation + full rescheduling
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val startCalcNs = System.nanoTime()
        for (dayOffset in 1..365) {
            app.container.prayerTimeEngine.calculateDailySchedule(
                year = 2026,
                month1Based = ((dayOffset - 1) / 30).coerceIn(0, 11) + 1,
                day = ((dayOffset - 1) % 28) + 1,
                latitude = 21.4225,
                longitude = 39.8262,
                timeZone = tz,
                method = CalculationMethod.UMM_AL_QURA,
                madhhab = AsrMadhhab.STANDARD
            )
        }
        val calc365Ms = (System.nanoTime() - startCalcNs) / 1_000_000L
        assertTrue("365-day astronomical calculation must complete under 2000ms (actual: ${calc365Ms}ms)", calc365Ms < 2_000L)

        val startSchedNs = System.nanoTime()
        app.container.reminderScheduler.rescheduleAll()
        val schedMs = (System.nanoTime() - startSchedNs) / 1_000_000L
        assertTrue("Full alarm rescheduling must complete under 2000ms (actual: ${schedMs}ms)", schedMs < 2_000L)
    }

    @Test
    fun `rolling 7-day alarm horizon schedules unique daily triggers for fard sunrise and 2 fridays for jumuah`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        app.container.prayerRepository.ensureSeededFromAssets()
        app.container.settingsRepository.setSunriseReminderEnabled(true)
        try {
            val report = app.container.reminderScheduler.rescheduleAll()
            val fajrItems = report.scheduledItems.filter { it.prayerId == "fard_fajr" }
            val sunriseItems = report.scheduledItems.filter { it.prayerId == "sunrise" }
            assertEquals("Fajr must schedule 7 rolling days ahead", 7, fajrItems.size)
            assertEquals("Sunrise must schedule 7 rolling days ahead when enabled", 7, sunriseItems.size)
            assertEquals("Every Fajr trigger must have a unique requestCode", 7, fajrItems.map { it.requestCode }.toSet().size)
            assertEquals("Every Fajr trigger must have a unique dateKey", 7, fajrItems.map { it.dateKey }.toSet().size)
        } finally {
            app.container.settingsRepository.setSunriseReminderEnabled(false)
        }

        // Verify Jumuah returns 2 upcoming Fridays
        val jumuah = app.container.prayerRepository.getPrayerWithStateOnce("fard_jumuah")!!
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val wednesday = Calendar.getInstance(tz).apply { set(2026, Calendar.MARCH, 18, 10, 0, 0) }
        val jumuahTriggers = ReminderRuleResolver.resolveUpcomingTriggers(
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
            use24Hour = true,
            daysAhead = 7
        )
        assertEquals("Jumuah must pre-schedule 2 upcoming Fridays", 2, jumuahTriggers.size)
        assertTrue(
            "Both Jumuah triggers must fall on Friday",
            jumuahTriggers.all {
                Calendar.getInstance(tz).apply { timeInMillis = it.triggerTimeMillis }.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
            }
        )

        // Verify USER_UNLOCKED is supported in BootRescheduleReceiver
        assertTrue(Intent.ACTION_USER_UNLOCKED in BootRescheduleReceiver.SUPPORTED_ACTIONS)
    }

    @Test
    fun `permissions onboarding checklist state and xiaomi hyperos helpers persist and resolve safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as RafiqApplication
        val settingsRepo = app.container.settingsRepository

        assertFalse(settingsRepo.getSettingsOnce().hasCompletedPermissionsOnboarding)
        settingsRepo.setManualPermissionStepConfirmed(
            com.example.ui.screens.ManualPermissionStepIds.AUTOSTART,
            true
        )
        settingsRepo.setManualPermissionStepConfirmed(
            com.example.ui.screens.ManualPermissionStepIds.UNUSED_RESTRICTIONS,
            true
        )
        settingsRepo.setHasCompletedPermissionsOnboarding(true)

        val updated = settingsRepo.getSettingsOnce()
        assertTrue(updated.hasCompletedPermissionsOnboarding)
        assertTrue(com.example.ui.screens.ManualPermissionStepIds.AUTOSTART in updated.confirmedManualPermissionSteps)
        assertTrue(com.example.ui.screens.ManualPermissionStepIds.UNUSED_RESTRICTIONS in updated.confirmedManualPermissionSteps)

        assertTrue(com.example.scheduler.PermissionStatusChecker.isXiaomiDevice("Xiaomi"))
        assertTrue(com.example.scheduler.PermissionStatusChecker.isXiaomiDevice("Redmi"))
        assertTrue(com.example.scheduler.PermissionStatusChecker.isXiaomiDevice("POCO"))
        assertFalse(com.example.scheduler.PermissionStatusChecker.isXiaomiDevice("Samsung"))

        assertNotNull(com.example.scheduler.PermissionStatusChecker.batterySaverForAppIntent(context))
        assertNotNull(com.example.scheduler.PermissionStatusChecker.oemPopupAndLockScreenIntent(context))
        assertNotNull(com.example.scheduler.PermissionStatusChecker.unusedAppRestrictionsIntent(context))
    }
}
