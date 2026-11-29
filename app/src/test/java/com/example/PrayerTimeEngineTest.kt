package com.example

import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.PrayerMinuteAdjustments
import com.example.domain.PrayerTimeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class PrayerTimeEngineTest {

    private val engine = PrayerTimeEngine()

    @Test
    fun `different cities produce distinct valid chronological schedules`() {
        val makkah = BuiltInCities.findById("makkah")
        val cairo = BuiltInCities.findById("cairo")
        val london = BuiltInCities.findById("london")

        val sMakkah = engine.calculateDailySchedule(
            2026, 3, 21, makkah.latitude, makkah.longitude,
            TimeZone.getTimeZone(makkah.timeZoneId), CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )
        val sCairo = engine.calculateDailySchedule(
            2026, 3, 21, cairo.latitude, cairo.longitude,
            TimeZone.getTimeZone(cairo.timeZoneId), CalculationMethod.EGYPTIAN, AsrMadhhab.STANDARD
        )
        val sLondon = engine.calculateDailySchedule(
            2026, 3, 21, london.latitude, london.longitude,
            TimeZone.getTimeZone(london.timeZoneId), CalculationMethod.MWL, AsrMadhhab.STANDARD
        )

        listOf(sMakkah, sCairo, sLondon).forEach { s ->
            assertTrue("Fajr < Sunrise", s.fajrMillis < s.sunriseMillis)
            assertTrue("Sunrise < DuhaStart", s.sunriseMillis < s.duhaStartMillis)
            assertTrue("DuhaStart < DuhaEnd", s.duhaStartMillis < s.duhaEndMillis)
            assertTrue("DuhaEnd < Dhuhr", s.duhaEndMillis < s.dhuhrMillis)
            assertTrue("Dhuhr < Asr", s.dhuhrMillis < s.asrMillis)
            assertTrue("Asr < Maghrib", s.asrMillis < s.maghribMillis)
            assertTrue("Maghrib < Isha", s.maghribMillis < s.ishaMillis)
            assertTrue("Isha < LastThird", s.ishaMillis < s.lastThirdOfNightMillis)
        }

        val makkahDhuhr = engine.formatTime(sMakkah.dhuhrMillis, TimeZone.getTimeZone(makkah.timeZoneId), true)
        val cairoDhuhr = engine.formatTime(sCairo.dhuhrMillis, TimeZone.getTimeZone(cairo.timeZoneId), true)
        val londonDhuhr = engine.formatTime(sLondon.dhuhrMillis, TimeZone.getTimeZone(london.timeZoneId), true)

        assertNotEquals("Makkah and Cairo Fajr millis differ", sMakkah.fajrMillis, sCairo.fajrMillis)
        assertNotEquals("Makkah and London Dhuhr millis differ", sMakkah.dhuhrMillis, sLondon.dhuhrMillis)
        // Sanity check equinox solar noon near 12:00-12:35 local time
        assertTrue("Makkah Dhuhr expected ~12:20-12:35, got $makkahDhuhr", makkahDhuhr.startsWith("12:"))
        assertTrue("Cairo Dhuhr expected ~12:00-12:15, got $cairoDhuhr", cairoDhuhr.startsWith("12:"))
        assertTrue("London Dhuhr expected ~12:00-12:15, got $londonDhuhr", londonDhuhr.startsWith("12:"))
    }

    @Test
    fun `hanafi asr is significantly later than standard asr`() {
        val riyadh = BuiltInCities.findById("riyadh")
        val tz = TimeZone.getTimeZone(riyadh.timeZoneId)

        val standard = engine.calculateDailySchedule(
            2026, 6, 15, riyadh.latitude, riyadh.longitude, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )
        val hanafi = engine.calculateDailySchedule(
            2026, 6, 15, riyadh.latitude, riyadh.longitude, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.HANAFI
        )

        val diffMinutes = (hanafi.asrMillis - standard.asrMillis) / 60_000L
        assertTrue("Hanafi Asr should be 45-90 minutes later than Standard, got $diffMinutes min", diffMinutes in 45..90)
        assertEquals("Dhuhr unchanged between Asr madhhabs", standard.dhuhrMillis, hanafi.dhuhrMillis)
    }

    @Test
    fun `next prayer transitions cleanly to tomorrow fajr after isha`() {
        val makkah = BuiltInCities.findById("makkah")
        val tz = TimeZone.getTimeZone(makkah.timeZoneId)

        val today = engine.calculateDailySchedule(
            2026, 11, 28, makkah.latitude, makkah.longitude, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )
        val tomorrow = engine.calculateDailySchedule(
            2026, 11, 29, makkah.latitude, makkah.longitude, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )

        // 10 minutes before Maghrib -> Next should be Maghrib today
        val beforeMaghrib = engine.resolveNextPrayer(today.maghribMillis - 600_000L, today, tomorrow)
        assertEquals(FardKey.MAGHRIB, beforeMaghrib.key)
        assertFalse(beforeMaghrib.isTomorrow)
        assertEquals("00:10:00", engine.formatCountdown(beforeMaghrib.triggerTimeMillis, today.maghribMillis - 600_000L))

        // 15 minutes after Isha -> Next must roll over to tomorrow's Fajr
        val afterIsha = engine.resolveNextPrayer(today.ishaMillis + 900_000L, today, tomorrow)
        assertEquals(FardKey.FAJR, afterIsha.key)
        assertTrue("Must roll over to tomorrow Fajr after Isha", afterIsha.isTomorrow)
        assertEquals(tomorrow.fajrMillis, afterIsha.triggerTimeMillis)
    }

    @Test
    fun `calculation methods produce expected fajr and isha differences`() {
        val cairo = BuiltInCities.findById("cairo")
        val tz = TimeZone.getTimeZone(cairo.timeZoneId)

        val egyptian = engine.calculateDailySchedule(
            2026, 3, 21, cairo.latitude, cairo.longitude, tz,
            CalculationMethod.EGYPTIAN, AsrMadhhab.STANDARD
        )
        val isna = engine.calculateDailySchedule(
            2026, 3, 21, cairo.latitude, cairo.longitude, tz,
            CalculationMethod.ISNA, AsrMadhhab.STANDARD
        )

        // Egyptian uses 19.5 deg Fajr vs ISNA 15.0 deg -> Egyptian Fajr must be earlier
        assertTrue("Egyptian Fajr should be earlier than ISNA Fajr", egyptian.fajrMillis < isna.fajrMillis)
        assertTrue("Egyptian Isha should be later than ISNA Isha", egyptian.ishaMillis > isna.ishaMillis)
    }

    @Test
    fun `high latitude summer solstice in London resolves valid monotonic fajr and isha`() {
        val london = BuiltInCities.findById("london")
        val tz = TimeZone.getTimeZone(london.timeZoneId)

        listOf(
            HighLatitudeRule.AUTO_ANGLE_BASED,
            HighLatitudeRule.ONE_SEVENTH,
            HighLatitudeRule.MIDDLE_OF_NIGHT
        ).forEach { rule ->
            val s = engine.calculateDailySchedule(
                year = 2026,
                month1Based = 6,
                day = 21,
                latitude = london.latitude,
                longitude = london.longitude,
                timeZone = tz,
                method = CalculationMethod.MWL,
                madhhab = AsrMadhhab.STANDARD,
                adjustments = PrayerMinuteAdjustments(),
                highLatitudeRule = rule
            )
            assertTrue("[$rule] Fajr < Sunrise", s.fajrMillis < s.sunriseMillis)
            assertTrue("[$rule] Sunrise < Dhuhr", s.sunriseMillis < s.dhuhrMillis)
            assertTrue("[$rule] Dhuhr < Asr", s.dhuhrMillis < s.asrMillis)
            assertTrue("[$rule] Asr < Maghrib", s.asrMillis < s.maghribMillis)
            assertTrue("[$rule] Maghrib < Isha", s.maghribMillis < s.ishaMillis)
            assertTrue("[$rule] Maghrib < LastThird", s.maghribMillis < s.lastThirdOfNightMillis)
            if (rule != HighLatitudeRule.MIDDLE_OF_NIGHT) {
                assertTrue("[$rule] Isha < LastThird", s.ishaMillis < s.lastThirdOfNightMillis)
            }
        }
    }

    @Test
    fun `umm al qura ramadan isha adds 30 minutes when enabled`() {
        val makkah = BuiltInCities.findById("makkah")
        val tz = TimeZone.getTimeZone(makkah.timeZoneId)

        // March 1, 2026 falls in Ramadan 1447 AH
        val withRamadan = engine.calculateDailySchedule(
            year = 2026,
            month1Based = 3,
            day = 1,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            ramadanIshaPlus30 = true
        )
        val withoutRamadan = engine.calculateDailySchedule(
            year = 2026,
            month1Based = 3,
            day = 1,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD,
            ramadanIshaPlus30 = false
        )

        val diffMinutes = (withRamadan.ishaMillis - withoutRamadan.ishaMillis) / 60_000L
        assertEquals("Umm Al-Qura Ramadan Isha should be +30 minutes later", 30L, diffMinutes)
        assertEquals("Maghrib-to-Isha interval in Ramadan is 120 minutes", 120L, (withRamadan.ishaMillis - withRamadan.maghribMillis) / 60_000L)
    }
}
