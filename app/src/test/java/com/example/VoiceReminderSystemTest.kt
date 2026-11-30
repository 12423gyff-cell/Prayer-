package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioKind
import com.example.audio.AudioPlaybackBackend
import com.example.audio.AudioPlaybackPhase
import com.example.audio.AudioSourceStorage
import com.example.audio.AudioTrackEntry
import com.example.audio.PrayerAudioManager
import com.example.audio.VoiceGuardBlockReason
import com.example.audio.VoiceReminderCatalogState
import com.example.audio.VoiceReminderCategory
import com.example.audio.VoiceReminderClip
import com.example.audio.VoiceReminderRepository
import com.example.data.settings.UserSettingsRepository
import com.example.domain.AsrMadhhab
import com.example.domain.BuiltInCities
import com.example.domain.CalculationMethod
import com.example.domain.PrayerTimeEngine
import com.example.domain.VoiceReminderPolicy
import com.example.scheduler.NotificationHelper
import com.example.scheduler.VoiceReminderScheduler
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceReminderSystemTest {

    private val engine = PrayerTimeEngine()
    private val makkah = BuiltInCities.defaultCity
    private val tz = TimeZone.getTimeZone(makkah.timeZoneId)

    private fun middayMillis(): Long = Calendar.getInstance(tz).apply {
        set(2026, Calendar.MARCH, 15, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `prayer guard strictly blocks minus 5 min to plus 30 min around all five fard prayers`() {
        val base = middayMillis()
        val today = engine.calculateForMillis(
            epochMillis = base,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = base,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )

        for ((key, fardMs) in today.fiveFardEntries()) {
            // 6 minutes BEFORE Adhan -> ALLOWED (outside -5m guard)
            val beforeSafe = VoiceReminderPolicy.evaluateTimeGuard(
                epochMillis = fardMs - 6 * 60_000L,
                todaySchedule = today,
                tomorrowSchedule = tomorrow,
                timeZone = tz,
                quietHoursEnabled = false,
                quietStartHour = 23,
                quietEndHour = 5
            )
            assertTrue("Expected safe 6m before ${key.arabicName}", beforeSafe.allowed)

            // -5m, 0m, +15m, +30m -> STRICTLY BLOCKED
            for (offsetMin in listOf(-5, 0, 15, 30)) {
                val blocked = VoiceReminderPolicy.evaluateTimeGuard(
                    epochMillis = fardMs + offsetMin * 60_000L,
                    todaySchedule = today,
                    tomorrowSchedule = tomorrow,
                    timeZone = tz,
                    quietHoursEnabled = false,
                    quietStartHour = 23,
                    quietEndHour = 5
                )
                assertFalse("Expected blocked at ${offsetMin}m of ${key.arabicName}", blocked.allowed)
                assertEquals(VoiceGuardBlockReason.PRAYER_GUARD_WINDOW, blocked.reason)
                assertEquals(key.arabicName, blocked.blockingPrayerNameAr)
            }

            // 31 minutes AFTER Adhan -> ALLOWED
            val afterSafe = VoiceReminderPolicy.evaluateTimeGuard(
                epochMillis = fardMs + 31 * 60_000L,
                todaySchedule = today,
                tomorrowSchedule = tomorrow,
                timeZone = tz,
                quietHoursEnabled = false,
                quietStartHour = 23,
                quietEndHour = 5
            )
            assertTrue("Expected safe 31m after ${key.arabicName}", afterSafe.allowed)
        }
    }

    @Test
    fun `next safe trigger automatically shifts past dhuhr prayer guard window`() {
        val base = middayMillis()
        val today = engine.calculateForMillis(
            epochMillis = base,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = base,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )

        // Start 50 minutes before Dhuhr with 60-minute interval -> raw candidate lands at Dhuhr + 10m (DURING PRAYER!)
        val now = today.dhuhrMillis - 50 * 60_000L
        val nextSafe = VoiceReminderPolicy.computeNextSafeTriggerMillis(
            nowMillis = now,
            intervalMinutes = 60,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZone = tz,
            quietHoursEnabled = true,
            quietStartHour = 23,
            quietEndHour = 5
        )

        // Must be shifted to Dhuhr + 31 minutes (strictly outside the +30m guard)
        assertTrue(
            "Next safe trigger must be after Dhuhr + 30m guard",
            nextSafe >= today.dhuhrMillis + 31 * 60_000L
        )
        val verifyEval = VoiceReminderPolicy.evaluateTimeGuard(
            epochMillis = nextSafe,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZone = tz,
            quietHoursEnabled = true,
            quietStartHour = 23,
            quietEndHour = 5
        )
        assertTrue("Computed next trigger must itself pass guard evaluation", verifyEval.allowed)
    }

    @Test
    fun `night quiet hours wrap across midnight and also dodge fajr prayer guard`() {
        val lateNight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MARCH, 15, 22, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val today = engine.calculateForMillis(
            epochMillis = lateNight,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )
        val tomorrow = engine.calculateNextLocalDaySchedule(
            epochMillis = lateNight,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )

        // Raw candidate at 23:30 is inside 23:00 -> 05:00 quiet hours
        val nextSafe = VoiceReminderPolicy.computeNextSafeTriggerMillis(
            nowMillis = lateNight,
            intervalMinutes = 60,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZone = tz,
            quietHoursEnabled = true,
            quietStartHour = 23,
            quietEndHour = 5
        )

        val nextCal = Calendar.getInstance(tz).apply { timeInMillis = nextSafe }
        assertTrue("Must resume at or after 05:00 next morning", nextCal.get(Calendar.HOUR_OF_DAY) >= 5)

        val eval = VoiceReminderPolicy.evaluateTimeGuard(
            epochMillis = nextSafe,
            todaySchedule = today,
            tomorrowSchedule = tomorrow,
            timeZone = tz,
            quietHoursEnabled = true,
            quietStartHour = 23,
            quietEndHour = 5
        )
        assertTrue("Morning resume slot must pass both Night Quiet and Fajr Guard checks", eval.allowed)
    }

    @Test
    fun `clip rotation avoids immediate repeats and prioritizes prayer prep clips before prayer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceReminderRepository(context)
        val clips = listOf(
            VoiceReminderClip("c1", "سبحان الله", VoiceReminderCategory.DHIKR, "c1.mp3", "audio/voice_reminders/c1.mp3", 4000, 1000, true),
            VoiceReminderClip("c2", "اللهم اغفر لي", VoiceReminderCategory.DUA, "c2.mp3", "audio/voice_reminders/c2.mp3", 4000, 1000, true),
            VoiceReminderClip("c3", "استعد للصلاة", VoiceReminderCategory.PRAYER_PREP, "c3.mp3", "audio/voice_reminders/c3.mp3", 4000, 1000, true)
        )
        val catalog = VoiceReminderCatalogState(clips = clips)

        val first = repo.pickNextClip(lastPlayedClipId = "", preferPrayerPrep = false, catalog = catalog)
        assertNotNull(first)
        val second = repo.pickNextClip(lastPlayedClipId = first!!.id, preferPrayerPrep = false, catalog = catalog)
        assertNotNull(second)
        assertNotEquals("Should not repeat same clip consecutively", first.id, second!!.id)

        val prep = repo.pickNextClip(lastPlayedClipId = "c1", preferPrayerPrep = true, catalog = catalog)
        assertEquals("c3", prep?.id)
    }

    @Test
    fun `audio manager blocks voice reminder during adhan, silent mode, or active call`() {
        var silent = false
        var inCall = false
        var playedCount = 0
        var activeComplete: (() -> Unit)? = null

        val fakeBackend = object : AudioPlaybackBackend {
            override fun isDeviceSilentOrDnd(): Boolean = silent
            override fun isDeviceInActiveCall(): Boolean = inCall
            override fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean = true
            override fun abandonFocus() {}
            override fun playTrack(
                track: AudioTrackEntry,
                useAlarmStream: Boolean,
                onComplete: () -> Unit,
                onError: (String) -> Unit
            ) {
                playedCount++
                activeComplete = onComplete
            }
            override fun stopAndRelease() {
                activeComplete = null
            }
        }

        val manager = PrayerAudioManager(fakeBackend)
        val adhanTrack = AudioTrackEntry("adhan1", "أذان", "a.mp3", "audio/a.mp3", AudioSourceStorage.ASSET, AudioKind.ADHAN, "", "mp3", 60000, 1000, true)
        val voiceTrack = AudioTrackEntry("vr1", "ذكر", "v.mp3", "audio/v.mp3", AudioSourceStorage.ASSET, AudioKind.VOICE_REMINDER, "", "mp3", 5000, 500, true)

        // 1. Silent mode blocks automatic voice reminder
        silent = true
        assertFalse(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = false))
        assertEquals(0, playedCount)

        // 2. Active call blocks voice reminder even on bypassSilentCheck
        silent = false
        inCall = true
        assertFalse(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = true))
        assertEquals(0, playedCount)

        // 3. Active Adhan STRICTLY blocks voice reminder from interrupting
        inCall = false
        assertTrue(
            manager.playPrayerAlertSequence(
                isFard = true,
                announcementsEnabled = false,
                adhanEnabled = true,
                postAdhanDuaEnabled = false,
                announcementTrack = null,
                adhanTrack = adhanTrack
            )
        )
        assertTrue(manager.isPlayingPrayerAlert())
        assertFalse(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = true))
        assertEquals(1, playedCount) // only Adhan played

        // 4. Once Adhan completes, voice reminder plays cleanly
        activeComplete?.invoke()
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertTrue(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = false))
        assertEquals(AudioPlaybackPhase.PLAYING_VOICE_REMINDER, manager.playbackState.value.phase)
        assertEquals(2, playedCount)
    }

    @Test
    fun `settings persistence and scheduler roundtrip work end to end`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = UserSettingsRepository(context)
        val voiceRepo = VoiceReminderRepository(context)
        val notifHelper = NotificationHelper(context)
        val fakeBackend = object : AudioPlaybackBackend {
            override fun isDeviceSilentOrDnd(): Boolean = false
            override fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean = true
            override fun abandonFocus() {}
            override fun playTrack(track: AudioTrackEntry, useAlarmStream: Boolean, onComplete: () -> Unit, onError: (String) -> Unit) {}
            override fun stopAndRelease() {}
        }
        val scheduler = VoiceReminderScheduler(
            context = context,
            settingsRepository = settingsRepo,
            voiceReminderRepository = voiceRepo,
            engine = engine,
            audioManager = PrayerAudioManager(fakeBackend),
            notificationHelper = notifHelper
        )

        settingsRepo.setVoiceRemindersEnabled(true)
        settingsRepo.setVoiceReminderIntervalMinutes(120)
        settingsRepo.setVoiceReminderQuietHoursEnabled(true)
        settingsRepo.setVoiceReminderQuietHours(22, 6)
        settingsRepo.setVoiceReminderOnlyWhenScreenOn(true)

        val saved = settingsRepo.getSettingsOnce()
        assertTrue(saved.voiceRemindersEnabled)
        assertEquals(120, saved.voiceReminderIntervalMinutes)
        assertTrue(saved.voiceReminderQuietHoursEnabled)
        assertEquals(22, saved.voiceReminderQuietStartHour)
        assertEquals(6, saved.voiceReminderQuietEndHour)
        assertTrue(saved.voiceReminderOnlyWhenScreenOn)

        val scheduledAt = scheduler.reschedule(nowMillis = middayMillis())
        assertTrue("Enabled scheduler must produce a future safe trigger", scheduledAt > middayMillis())

        // Disabling cancels schedule cleanly
        settingsRepo.setVoiceRemindersEnabled(false)
        val afterDisable = scheduler.reschedule(nowMillis = middayMillis())
        assertEquals(0L, afterDisable)
    }
}
