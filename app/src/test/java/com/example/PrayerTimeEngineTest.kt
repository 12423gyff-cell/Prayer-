package com.example

import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.FardKey
import com.example.domain.HighLatitudeRule
import com.example.domain.IqamahDurations
import com.example.domain.IqamahPhase
import com.example.domain.LocationProfile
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
        val aden = BuiltInCities.findById("aden")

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
        val sAden = engine.calculateDailySchedule(
            2026, 3, 21, aden.latitude, aden.longitude,
            TimeZone.getTimeZone(aden.timeZoneId), CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD
        )

        listOf(sMakkah, sCairo, sLondon, sAden).forEach { s ->
            assertTrue("Fajr < Sunrise", s.fajrMillis < s.sunriseMillis)
            assertTrue("Sunrise < Ishraq", s.sunriseMillis < s.ishraqMillis)
            assertTrue("Sunrise < DuhaStart", s.sunriseMillis < s.duhaStartMillis)
            assertTrue("DuhaStart < DuhaEnd", s.duhaStartMillis < s.duhaEndMillis)
            assertTrue("DuhaEnd < Dhuhr", s.duhaEndMillis < s.dhuhrMillis)
            assertTrue("Dhuhr < Asr", s.dhuhrMillis < s.asrMillis)
            assertTrue("Asr < Maghrib", s.asrMillis < s.maghribMillis)
            assertTrue("Maghrib < Isha", s.maghribMillis < s.ishaMillis)
            assertTrue("Maghrib < MiddleOfNight", s.maghribMillis < s.middleOfNightMillis)
            assertTrue("MiddleOfNight < LastThird", s.middleOfNightMillis < s.lastThirdOfNightMillis)
            assertTrue("Isha < LastThird", s.ishaMillis < s.lastThirdOfNightMillis)
        }

        val makkahDhuhr = engine.formatTime(sMakkah.dhuhrMillis, TimeZone.getTimeZone(makkah.timeZoneId), true)
        val cairoDhuhr = engine.formatTime(sCairo.dhuhrMillis, TimeZone.getTimeZone(cairo.timeZoneId), true)
        val londonDhuhr = engine.formatTime(sLondon.dhuhrMillis, TimeZone.getTimeZone(london.timeZoneId), true)
        val adenDhuhr = engine.formatTime(sAden.dhuhrMillis, TimeZone.getTimeZone(aden.timeZoneId), true)

        assertNotEquals("Makkah and Cairo Fajr millis differ", sMakkah.fajrMillis, sCairo.fajrMillis)
        assertNotEquals("Makkah and London Dhuhr millis differ", sMakkah.dhuhrMillis, sLondon.dhuhrMillis)
        assertTrue("Makkah Dhuhr expected ~12:20-12:35, got $makkahDhuhr", makkahDhuhr.startsWith("12:"))
        assertTrue("Cairo Dhuhr expected ~12:00-12:15, got $cairoDhuhr", cairoDhuhr.startsWith("12:"))
        assertTrue("London Dhuhr expected ~12:00-12:15, got $londonDhuhr", londonDhuhr.startsWith("12:"))
        assertTrue("Aden Dhuhr expected ~12:00-12:15, got $adenDhuhr", adenDhuhr.startsWith("12:"))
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

    private fun assertTimeWithinMinutes(
        label: String,
        expectedHHmm: String,
        actualMillis: Long,
        timeZone: TimeZone,
        maxDiffMinutes: Int = 1
    ) {
        val actual = engine.formatTime(actualMillis, timeZone, true)
        val expParts = expectedHHmm.split(":")
        val actParts = actual.split(":")
        val expMin = expParts[0].toInt() * 60 + expParts[1].toInt()
        val actMin = actParts[0].toInt() * 60 + actParts[1].toInt()
        val diff = kotlin.math.abs(actMin - expMin)
        assertTrue(
            "$label: expected $expectedHHmm (±${maxDiffMinutes}m) but got $actual (diff=${diff}m)",
            diff <= maxDiffMinutes
        )
    }

    @Test
    fun `matches official Batoul Apps reference timings for Makkah Dubai Doha Kuwait and London`() {
        // 1. Makkah (Umm Al-Qura, Shafi, Asia/Riyadh) — 2016-01-05 (exact 0-minute match)
        val riyadhTz = TimeZone.getTimeZone("Asia/Riyadh")
        val makkahWinter = engine.calculateDailySchedule(
            2016, 1, 5, 21.427009, 39.828685, riyadhTz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD, ramadanIshaPlus30 = false
        )
        assertTimeWithinMinutes("Makkah Fajr", "05:38", makkahWinter.fajrMillis, riyadhTz, 0)
        assertTimeWithinMinutes("Makkah Sunrise", "07:00", makkahWinter.sunriseMillis, riyadhTz, 0)
        assertTimeWithinMinutes("Makkah Dhuhr", "12:26", makkahWinter.dhuhrMillis, riyadhTz, 0)
        assertTimeWithinMinutes("Makkah Asr", "15:31", makkahWinter.asrMillis, riyadhTz, 0)
        assertTimeWithinMinutes("Makkah Maghrib", "17:52", makkahWinter.maghribMillis, riyadhTz, 0)
        assertTimeWithinMinutes("Makkah Isha", "19:22", makkahWinter.ishaMillis, riyadhTz, 0)

        // 2. Dubai (Dubai, Shafi, Asia/Dubai) — 2016-01-01 (official variance = 1m)
        val dubaiTz = TimeZone.getTimeZone("Asia/Dubai")
        val dubai = engine.calculateDailySchedule(
            2016, 1, 1, 25.263056, 55.297222, dubaiTz,
            CalculationMethod.DUBAI, AsrMadhhab.STANDARD
        )
        assertTimeWithinMinutes("Dubai Fajr", "05:42", dubai.fajrMillis, dubaiTz, 1)
        assertTimeWithinMinutes("Dubai Sunrise", "07:01", dubai.sunriseMillis, dubaiTz, 1)
        assertTimeWithinMinutes("Dubai Dhuhr", "12:25", dubai.dhuhrMillis, dubaiTz, 1)
        assertTimeWithinMinutes("Dubai Asr", "15:24", dubai.asrMillis, dubaiTz, 1)
        assertTimeWithinMinutes("Dubai Maghrib", "17:44", dubai.maghribMillis, dubaiTz, 1)
        assertTimeWithinMinutes("Dubai Isha", "19:03", dubai.ishaMillis, dubaiTz, 1)

        // 3. Doha (Qatar, Shafi, Asia/Riyadh) — 2016-01-01 (official variance = 1m)
        val doha = engine.calculateDailySchedule(
            2016, 1, 1, 25.283897, 51.52877, riyadhTz,
            CalculationMethod.QATAR, AsrMadhhab.STANDARD
        )
        assertTimeWithinMinutes("Doha Fajr", "04:58", doha.fajrMillis, riyadhTz, 1)
        assertTimeWithinMinutes("Doha Sunrise", "06:19", doha.sunriseMillis, riyadhTz, 1)
        assertTimeWithinMinutes("Doha Dhuhr", "11:37", doha.dhuhrMillis, riyadhTz, 1)
        assertTimeWithinMinutes("Doha Asr", "14:35", doha.asrMillis, riyadhTz, 1)
        assertTimeWithinMinutes("Doha Maghrib", "16:55", doha.maghribMillis, riyadhTz, 1)
        assertTimeWithinMinutes("Doha Isha", "18:25", doha.ishaMillis, riyadhTz, 1)

        // 4. Kuwait (Kuwait, Shafi, Asia/Kuwait) — 2016-01-01 (official variance = 1m)
        val kuwaitTz = TimeZone.getTimeZone("Asia/Kuwait")
        val kuwait = engine.calculateDailySchedule(
            2016, 1, 1, 29.370865, 47.979139, kuwaitTz,
            CalculationMethod.KUWAIT, AsrMadhhab.STANDARD
        )
        assertTimeWithinMinutes("Kuwait Fajr", "05:18", kuwait.fajrMillis, kuwaitTz, 1)
        assertTimeWithinMinutes("Kuwait Sunrise", "06:42", kuwait.sunriseMillis, kuwaitTz, 1)
        assertTimeWithinMinutes("Kuwait Dhuhr", "11:51", kuwait.dhuhrMillis, kuwaitTz, 1)
        assertTimeWithinMinutes("Kuwait Asr", "14:42", kuwait.asrMillis, kuwaitTz, 1)
        assertTimeWithinMinutes("Kuwait Maghrib", "17:01", kuwait.maghribMillis, kuwaitTz, 1)
        assertTimeWithinMinutes("Kuwait Isha", "18:23", kuwait.ishaMillis, kuwaitTz, 1)

        // 5. London (Moonsighting Committee, Hanafi, Europe/London) — 2016-01-01 & 2016-07-01
        val londonTz = TimeZone.getTimeZone("Europe/London")
        val londonWinter = engine.calculateDailySchedule(
            2016, 1, 1, 51.507194, -0.116711, londonTz,
            CalculationMethod.MOONSIGHTING_COMMITTEE, AsrMadhhab.HANAFI
        )
        assertTimeWithinMinutes("London Winter Fajr", "06:25", londonWinter.fajrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Winter Sunrise", "08:06", londonWinter.sunriseMillis, londonTz, 2)
        assertTimeWithinMinutes("London Winter Dhuhr", "12:09", londonWinter.dhuhrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Winter Asr", "14:15", londonWinter.asrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Winter Maghrib", "16:05", londonWinter.maghribMillis, londonTz, 2)
        assertTimeWithinMinutes("London Winter Isha", "17:38", londonWinter.ishaMillis, londonTz, 2)

        val londonSummer = engine.calculateDailySchedule(
            2016, 7, 1, 51.507194, -0.116711, londonTz,
            CalculationMethod.MOONSIGHTING_COMMITTEE, AsrMadhhab.HANAFI
        )
        assertTimeWithinMinutes("London Summer Fajr", "02:51", londonSummer.fajrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Summer Sunrise", "04:48", londonSummer.sunriseMillis, londonTz, 2)
        assertTimeWithinMinutes("London Summer Dhuhr", "13:09", londonSummer.dhuhrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Summer Asr", "18:40", londonSummer.asrMillis, londonTz, 2)
        assertTimeWithinMinutes("London Summer Maghrib", "21:24", londonSummer.maghribMillis, londonTz, 2)
        assertTimeWithinMinutes("London Summer Isha", "22:38", londonSummer.ishaMillis, londonTz, 2)
    }

    @Test
    fun `extreme polar latitude falls back safely without crashing`() {
        val osloTz = TimeZone.getTimeZone("Europe/Oslo")
        // Tromso, Norway (69.65°N) during midnight sun
        val polar = engine.calculateDailySchedule(
            2026, 6, 21, 69.6492, 18.9553, osloTz,
            CalculationMethod.MWL, AsrMadhhab.STANDARD
        )
        assertTrue(polar.fajrMillis < polar.sunriseMillis)
        assertTrue(polar.sunriseMillis < polar.dhuhrMillis)
        assertTrue(polar.dhuhrMillis < polar.asrMillis)
        assertTrue(polar.dhuhrMillis < polar.asrMillis)
        assertTrue(polar.asrMillis < polar.maghribMillis)
        assertTrue(polar.maghribMillis < polar.ishaMillis)
    }

    @Test
    fun `leap year day 2024-02-29 and DST transitions compute valid schedules`() {
        val nyTz = TimeZone.getTimeZone("America/New_York")
        val leapDay = engine.calculateDailySchedule(
            2024, 2, 29, 40.7128, -74.0060, nyTz,
            CalculationMethod.ISNA, AsrMadhhab.STANDARD
        )
        assertEquals("2024-02-29", leapDay.dateKey)
        assertTrue(leapDay.fajrMillis < leapDay.sunriseMillis)
        assertTrue(leapDay.dhuhrMillis < leapDay.asrMillis)

        // US Spring-Forward DST transition: 2026-03-08 vs 2026-03-07
        val beforeDst = engine.calculateDailySchedule(
            2026, 3, 7, 40.7128, -74.0060, nyTz,
            CalculationMethod.ISNA, AsrMadhhab.STANDARD
        )
        val afterDst = engine.calculateDailySchedule(
            2026, 3, 8, 40.7128, -74.0060, nyTz,
            CalculationMethod.ISNA, AsrMadhhab.STANDARD
        )
        val dhuhrBefore = engine.formatTime(beforeDst.dhuhrMillis, nyTz, true)
        val dhuhrAfter = engine.formatTime(afterDst.dhuhrMillis, nyTz, true)
        // Before DST solar noon in NYC is ~12:07 EST; after DST spring-forward it shifts to ~13:07 EDT
        assertTrue("NYC Dhuhr before DST expected 12:xx, got $dhuhrBefore", dhuhrBefore.startsWith("12:"))
        assertTrue("NYC Dhuhr after DST expected 13:xx, got $dhuhrAfter", dhuhrAfter.startsWith("13:"))
    }

    @Test
    fun `qibla direction and ishraq offset and coordinate validation work accurately`() {
        // Coordinate validation rejects invalid ranges and (0,0) null-island default
        assertFalse(LocationProfile.isValidCoordinates(0.0, 0.0))
        assertFalse(LocationProfile.isValidCoordinates(95.0, 45.0))
        assertFalse(LocationProfile.isValidCoordinates(21.0, 185.0))
        assertTrue(LocationProfile.isValidCoordinates(12.7855, 45.0187)) // Aden

        val adenTz = TimeZone.getTimeZone("Asia/Aden")
        val s15 = engine.calculateDailySchedule(
            2026, 5, 10, 12.7855, 45.0187, adenTz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD,
            ishraqOffsetMinutes = 15
        )
        val s20 = engine.calculateDailySchedule(
            2026, 5, 10, 12.7855, 45.0187, adenTz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD,
            ishraqOffsetMinutes = 20
        )

        assertEquals(15L, (s15.ishraqMillis - s15.sunriseMillis) / 60_000L)
        assertEquals(20L, (s20.ishraqMillis - s20.sunriseMillis) / 60_000L)
        // Qibla from Aden (south-east of Makkah) is North-West (~330°-335°)
        assertTrue("Aden Qibla expected 325..340 deg, got ${s15.qiblaDirectionDegrees}", s15.qiblaDirectionDegrees in 325.0..340.0)
    }

    @Test
    fun `iqamah state machine resolves phases and persists across app reopen via timestamps`() {
        val aden = BuiltInCities.findById("aden")
        val tz = TimeZone.getTimeZone(aden.timeZoneId)
        val today = engine.calculateDailySchedule(
            2026, 4, 15, aden.latitude, aden.longitude, tz,
            CalculationMethod.UMM_AL_QURA, AsrMadhhab.STANDARD,
            locationId = aden.id
        )
        val durations = IqamahDurations(
            fajrMinutes = 20,
            dhuhrMinutes = 15,
            asrMinutes = 15,
            maghribMinutes = 10,
            ishaMinutes = 15
        )

        // 1. 10 minutes before Fajr -> IDLE (no prayer has entered today yet)
        val beforeFajr = engine.resolveIqamahState(today.fajrMillis - 600_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.IDLE, beforeFajr.phase)

        // 1b. 5 minutes before Dhuhr -> Fajr Iqamah has already EXPIRED
        val beforeDhuhr = engine.resolveIqamahState(today.dhuhrMillis - 300_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.EXPIRED, beforeDhuhr.phase)

        // 2. 10 seconds after Dhuhr Adhan -> ADHAN_DUE
        val atDhuhrAdhan = engine.resolveIqamahState(today.dhuhrMillis + 10_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.ADHAN_DUE, atDhuhrAdhan.phase)
        assertEquals(FardKey.DHUHR, atDhuhrAdhan.fardKey)

        // 3. 7 minutes (420s) after Dhuhr Adhan (simulating app closed and reopened mid-wait) -> WAITING_FOR_IQAMAH with 08:00 left
        val midWait = engine.resolveIqamahState(today.dhuhrMillis + 420_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.WAITING_FOR_IQAMAH, midWait.phase)
        assertEquals(480L, midWait.remainingSeconds)
        assertEquals("08:00", midWait.formattedRemaining)

        // 4. Exactly at 15 minutes (900s) after Dhuhr Adhan -> IQAMAH_TIME_REACHED with dedupKey
        val reached = engine.resolveIqamahState(today.dhuhrMillis + 900_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.IQAMAH_TIME_REACHED, reached.phase)
        assertEquals("00:00", reached.formattedRemaining)
        assertTrue(reached.dedupKey.contains("DHUHR"))

        // 5. 10 minutes after Iqamah completion -> EXPIRED (hidden from Home)
        val expired = engine.resolveIqamahState(today.dhuhrMillis + 900_000L + 600_000L, today, iqamahDurations = durations, iqamahEnabled = true)
        assertEquals(IqamahPhase.EXPIRED, expired.phase)
        assertFalse(expired.isVisibleOnHome)
    }
}
