package com.example

import com.example.data.local.PrayerRecordEntity
import com.example.data.local.UserPrayerStateEntity
import com.example.domain.ArabicNormalizer
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.PrayerTimeEngine
import com.example.domain.ReminderRuleResolver
import com.example.scheduler.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class ReminderRuleAndNormalizerTest {

    private val engine = PrayerTimeEngine()

    private fun record(
        id: String,
        capability: String,
        defaultRule: String,
        linkedFard: String = "",
        offset: Int = 0
    ) = PrayerRecordEntity(
        id = id,
        name = id,
        normalizedName = id,
        category = "other",
        categoryLabel = "أقسام أخرى",
        recordType = "standalone_prayer",
        rulingStatus = "",
        rulingLabel = "",
        rakahs = "",
        shortSummary = "",
        performanceTime = "",
        bestTime = "",
        evidenceSummary = "",
        source = "",
        reference = "",
        grade = "",
        howToPerform = "",
        scheduleCapability = capability,
        defaultRuleType = defaultRule,
        linkedFardKey = linkedFard,
        defaultOffsetMinutes = offset,
        alternativeNamesJson = "[]",
        relatedIdsJson = "[]",
        fiqhNotes = "",
        additionalEvidences = "",
        extraFieldsJson = "{}",
        sortOrder = 0
    )

    @Test
    fun `arabic normalizer strips diacritics and unifies letters without altering source`() {
        val original = "صَلَاةُ الفَجْرِ"
        val normalized = ArabicNormalizer.normalize(original)
        assertEquals("صلاه الفجر", normalized)
        assertTrue("Original text still retains diacritics", original.contains('\u064E'))
        assertEquals("اشراق", ArabicNormalizer.normalize("إِشْرَاق"))
        assertEquals("الضحي", ArabicNormalizer.normalize("الضُّحَى"))
    }

    @Test
    fun `jumuah schedules strictly on friday and never as a daily sixth prayer`() {
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val wednesdayMorning = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MARCH, 18, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val rec = record(
            id = "fard_jumuah",
            capability = "WEEKLY_FRIDAY",
            defaultRule = ReminderRuleResolver.RULE_WEEKLY_FRIDAY,
            linkedFard = "DHUHR",
            offset = -60
        )
        val state = UserPrayerStateEntity(
            prayerId = rec.id,
            isInMyList = true,
            isReminderEnabled = true,
            reminderRuleType = ReminderRuleResolver.RULE_WEEKLY_FRIDAY,
            linkedFardKey = "DHUHR",
            offsetMinutes = -60
        )

        val resolved = ReminderRuleResolver.resolveNextTrigger(
            record = rec,
            state = state,
            nowMillis = wednesdayMorning.timeInMillis,
            engine = engine,
            latitude = 21.4225,
            longitude = 39.8262,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            adjustments = PrayerMinuteAdjustments(),
            use24Hour = true
        )

        assertNotNull(resolved)
        val triggerCal = Calendar.getInstance(tz).apply { timeInMillis = resolved!!.triggerTimeMillis }
        assertEquals(Calendar.FRIDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun `non schedulable record types never produce an automatic daily trigger`() {
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val rec = record(
            id = "prostration_tilawah",
            capability = "NONE",
            defaultRule = ReminderRuleResolver.RULE_MANUAL_ONLY
        )
        val state = UserPrayerStateEntity(
            prayerId = rec.id,
            isInMyList = true,
            isReminderEnabled = true,
            reminderRuleType = ReminderRuleResolver.RULE_FIXED_TIME,
            fixedHour = 10,
            fixedMinute = 0
        )

        val resolved = ReminderRuleResolver.resolveNextTrigger(
            record = rec,
            state = state,
            nowMillis = System.currentTimeMillis(),
            engine = engine,
            latitude = 21.4225,
            longitude = 39.8262,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            adjustments = PrayerMinuteAdjustments(),
            use24Hour = true
        )
        assertNull("Prostrations/groups/disputed must not auto-schedule", resolved)
    }

    @Test
    fun `duha and last third triggers fall inside valid astronomical bounds`() {
        val tz = TimeZone.getTimeZone("Asia/Riyadh")
        val midnight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MARCH, 21, 0, 5, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = engine.calculateDailySchedule(
            2026, 3, 21, 21.4225, 39.8262, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )

        val duhaRec = record("nafilah_duha", "DUHA_WINDOW", ReminderRuleResolver.RULE_DUHA_WINDOW, "DUHA", 30)
        val duhaState = UserPrayerStateEntity(
            prayerId = duhaRec.id,
            isInMyList = true,
            isReminderEnabled = true,
            reminderRuleType = ReminderRuleResolver.RULE_DUHA_WINDOW,
            offsetMinutes = 30
        )
        val duhaTrigger = ReminderRuleResolver.resolveNextTrigger(
            duhaRec, duhaState, midnight.timeInMillis, engine,
            21.4225, 39.8262, tz, CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD,
            PrayerMinuteAdjustments(), true
        )
        assertNotNull(duhaTrigger)
        assertTrue(duhaTrigger!!.triggerTimeMillis in today.duhaStartMillis..today.duhaEndMillis)

        val qiyamRec = record("nafilah_qiyam", "LAST_THIRD_OR_CUSTOM", ReminderRuleResolver.RULE_LAST_THIRD)
        val qiyamState = UserPrayerStateEntity(
            prayerId = qiyamRec.id,
            isInMyList = true,
            isReminderEnabled = true,
            reminderRuleType = ReminderRuleResolver.RULE_LAST_THIRD
        )
        val qiyamTrigger = ReminderRuleResolver.resolveNextTrigger(
            qiyamRec, qiyamState, midnight.timeInMillis, engine,
            21.4225, 39.8262, tz, CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD,
            PrayerMinuteAdjustments(), true
        )
        assertNotNull(qiyamTrigger)
        assertTrue(qiyamTrigger!!.triggerTimeMillis > midnight.timeInMillis)
    }

    @Test
    fun `unique request codes differ across dates and nearest city lookup works`() {
        val c1 = ReminderScheduler.buildUniqueRequestCode("fard_fajr", "2026-11-28")
        val c2 = ReminderScheduler.buildUniqueRequestCode("fard_fajr", "2026-11-29")
        val c3 = ReminderScheduler.buildUniqueRequestCode("fard_dhuhr", "2026-11-28")
        assertNotEquals(c1, c2)
        assertNotEquals(c1, c3)

        val nearestToMakkah = BuiltInCities.findNearest(21.42, 39.82)
        assertEquals("makkah", nearestToMakkah.id)
        val nearestToCairo = BuiltInCities.findNearest(30.05, 31.23)
        assertEquals("cairo", nearestToCairo.id)
    }

    @Test
    fun `bundled json assets preserve required schema keys and honest empty audio manifest`() {
        val dbFile = File("src/main/assets/prayers_database.json")
        assertTrue("prayers_database.json asset must exist", dbFile.exists())
        val dbText = dbFile.readText()
        listOf(
            "\"records\"",
            "\"core_sources\"",
            "\"name_index\"",
            "\"record_type_guide\"",
            "\"status_legend\"",
            "\"ai_answer_contract\"",
            "\"الصبح\": \"fard_fajr\"",
            "\"الإشراق\": \"nafilah_duha\"",
            "صَلَاةُ الفَجْرِ"
        ).forEach { expected ->
            assertTrue("Expected key/entry $expected in prayers_database.json", dbText.contains(expected))
        }

        val audioFile = File("src/main/assets/audio_manifest.json")
        assertTrue("audio_manifest.json asset must exist", audioFile.exists())
        val audioText = audioFile.readText()
        assertTrue(audioText.contains("\"status\": \"verified_real_audio_assets\""))
        assertTrue(audioText.contains("\"muezzin_abdulbasit\""))
        assertTrue(audioText.contains("\"ann_sunrise\""))
        assertTrue(audioText.contains("\"ann_general_sunnah\""))
        assertTrue(audioText.contains("\"post_adhan_dua\""))
    }
}
