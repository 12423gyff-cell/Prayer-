package com.example

import android.app.Notification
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
import com.example.audio.VoiceReminderTimeContext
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
    fun `all 35 bundled sheikh dhikr, salawat, and fasting clips exist in assets and pass verification`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceReminderRepository(context)
        val catalog = repo.refresh()

        assertEquals("Expected all 35 Sheikh Dhikr, Salawat & Fasting clips in manifest", 35, catalog.clips.size)
        assertEquals("Expected all 35 Sheikh Dhikr, Salawat & Fasting clips to be verified", 35, catalog.verifiedClips.size)

        val shortSalawat = catalog.verifiedClips.firstOrNull { it.id == VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID }
        assertNotNull("Short continuous Salawat clip must be present", shortSalawat)
        assertEquals(VoiceReminderTimeContext.SALAWAT, shortSalawat!!.timeContext)

        val longSalawat31 = catalog.verifiedClips.firstOrNull { it.id == "dhikr_31" }
        assertNotNull("Long Salawat clip dhikr_31 must be present", longSalawat31)

        val whiteDaysClip = catalog.verifiedClips.firstOrNull { it.id == com.example.domain.HijriFastingEngine.CLIP_WHITE_DAYS_ID }
        assertNotNull("White Days fasting clip must be present", whiteDaysClip)
        val monThuHadithClip = catalog.verifiedClips.firstOrNull { it.id == com.example.domain.HijriFastingEngine.CLIP_MON_THU_HADITH_ID }
        assertNotNull("Monday/Thursday hadith fasting clip must be present", monThuHadithClip)
        val monThuReminderClip = catalog.verifiedClips.firstOrNull { it.id == com.example.domain.HijriFastingEngine.CLIP_MON_THU_REMINDER_ID }
        assertNotNull("Monday/Thursday reminder fasting clip must be present", monThuReminderClip)

        val contexts = catalog.verifiedClips.map { it.timeContext }.toSet()
        assertTrue(contexts.contains(VoiceReminderTimeContext.SALAWAT))
        assertTrue(contexts.contains(VoiceReminderTimeContext.MORNING))
        assertTrue(contexts.contains(VoiceReminderTimeContext.DUHA))
        assertTrue(contexts.contains(VoiceReminderTimeContext.EVENING))
        assertTrue(contexts.contains(VoiceReminderTimeContext.NIGHT_QIYAM))
        assertTrue(contexts.contains(VoiceReminderTimeContext.BEDTIME))
        assertTrue(contexts.contains(VoiceReminderTimeContext.PRAYER_PREP))
        assertTrue(contexts.contains(VoiceReminderTimeContext.ANYTIME))

        for (clip in catalog.verifiedClips) {
            assertTrue("Clip ${clip.id} must have positive duration", clip.durationMs in 2000L..15000L)
            assertTrue("Clip ${clip.id} must have non-zero size", clip.fileSizeBytes > 100_000L)
            assertTrue("Clip ${clip.id} must have Arabic title", clip.titleAr.isNotBlank())
        }

        // Verify Hijri Annual Timer milestones & Night-Before Fasting selection
        val milestones = com.example.domain.HijriFastingEngine.buildAnnualHijriMilestones(middayMillis(), tz, 0)
        assertTrue("Expected annual Hijri milestones to be non-empty", milestones.isNotEmpty())
        val upcomingFasting = com.example.domain.HijriFastingEngine.getUpcomingFastingDays(middayMillis(), tz, 0, 6)
        assertEquals(6, upcomingFasting.size)
    }

    @Test
    fun `time context window strictly separates morning, duha, evening, and night adhkar`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = VoiceReminderRepository(context)
        val catalog = repo.refresh()
        val base = middayMillis()
        val today = engine.calculateForMillis(
            epochMillis = base,
            latitude = makkah.latitude,
            longitude = makkah.longitude,
            timeZone = tz,
            method = CalculationMethod.UMM_AL_QURA,
            madhhab = AsrMadhhab.STANDARD
        )

        // 1. Morning window (Fajr + 40m): allows MORNING, forbids EVENING and BEDTIME
        val morningTime = today.fajrMillis + 40 * 60_000L
        val (morningPref, morningAllowed) = VoiceReminderPolicy.resolveTimeContextWindow(
            epochMillis = morningTime,
            todaySchedule = today,
            timeZone = tz,
            isScreenUnlock = false
        )
        assertTrue(morningPref.contains(VoiceReminderTimeContext.MORNING))
        assertTrue(morningAllowed.contains(VoiceReminderTimeContext.MORNING))
        assertFalse(morningAllowed.contains(VoiceReminderTimeContext.EVENING))
        assertFalse(morningAllowed.contains(VoiceReminderTimeContext.BEDTIME))

        val pickedMorning = repo.pickContextualClip(
            lastPlayedClipId = "",
            preferredContexts = morningPref,
            allowedContexts = morningAllowed,
            catalog = catalog
        )
        assertNotNull(pickedMorning)
        assertEquals(VoiceReminderTimeContext.MORNING, pickedMorning!!.timeContext)

        // 2. Evening window (Asr + 45m): allows EVENING, forbids MORNING and DUHA
        val eveningTime = today.asrMillis + 45 * 60_000L
        val (eveningPref, eveningAllowed) = VoiceReminderPolicy.resolveTimeContextWindow(
            epochMillis = eveningTime,
            todaySchedule = today,
            timeZone = tz,
            isScreenUnlock = false
        )
        assertTrue(eveningPref.contains(VoiceReminderTimeContext.EVENING))
        assertFalse(eveningAllowed.contains(VoiceReminderTimeContext.MORNING))
        assertFalse(eveningAllowed.contains(VoiceReminderTimeContext.DUHA))

        val pickedEvening = repo.pickContextualClip(
            lastPlayedClipId = "",
            preferredContexts = eveningPref,
            allowedContexts = eveningAllowed,
            catalog = catalog
        )
        assertNotNull(pickedEvening)
        assertEquals(VoiceReminderTimeContext.EVENING, pickedEvening!!.timeContext)

        // 3. Screen unlock at midday prioritizes Salawat upon the Prophet ﷺ
        val middaySafe = today.dhuhrMillis + 60 * 60_000L
        val (unlockPref, unlockAllowed) = VoiceReminderPolicy.resolveTimeContextWindow(
            epochMillis = middaySafe,
            todaySchedule = today,
            timeZone = tz,
            isScreenUnlock = true
        )
        assertTrue(unlockPref.contains(VoiceReminderTimeContext.SALAWAT))
        val pickedUnlock = repo.pickContextualClip(
            lastPlayedClipId = "",
            preferredContexts = unlockPref,
            allowedContexts = unlockAllowed,
            catalog = catalog
        )
        assertNotNull(pickedUnlock)
        assertEquals(VoiceReminderTimeContext.SALAWAT, pickedUnlock!!.timeContext)
    }

    @Test
    fun `screen unlock cooldown enforces deterministic 2 min gap with zero random skip`() {
        val now = middayMillis()
        val cooldownLow = VoiceReminderPolicy.computeRandomizedUnlockCooldownMillis(0)
        val cooldownHigh = VoiceReminderPolicy.computeRandomizedUnlockCooldownMillis(100)
        assertEquals(2 * 60_000L, cooldownLow)
        assertEquals(2 * 60_000L, cooldownHigh)

        // 1. Inside 2m cooldown -> strictly blocked with COOLDOWN_ACTIVE
        val blockedByCooldown = VoiceReminderPolicy.evaluateScreenUnlockCooldownAndProbability(
            nowMillis = now + 60_000L,
            lastReminderPlayedAtMillis = now,
            nextEligibleUnlockMillis = now + 2 * 60_000L,
            dailyPlayedCount = 1,
            randomRoll0To99 = 10
        )
        assertFalse(blockedByCooldown.allowed)
        assertEquals(VoiceGuardBlockReason.COOLDOWN_ACTIVE, blockedByCooldown.reason)

        // 2. Past 2m cooldown -> deterministically ALLOWED regardless of random roll (0% skip)
        val allowedHighRoll = VoiceReminderPolicy.evaluateScreenUnlockCooldownAndProbability(
            nowMillis = now + 3 * 60_000L,
            lastReminderPlayedAtMillis = now,
            nextEligibleUnlockMillis = now + 2 * 60_000L,
            dailyPlayedCount = 1,
            randomRoll0To99 = 99
        )
        assertTrue(allowedHighRoll.allowed)
        assertEquals(VoiceGuardBlockReason.ALLOWED, allowedHighRoll.reason)

        // 3. Past cooldown and low roll -> ALLOWED
        val allowed = VoiceReminderPolicy.evaluateScreenUnlockCooldownAndProbability(
            nowMillis = now + 3 * 60_000L,
            lastReminderPlayedAtMillis = now,
            nextEligibleUnlockMillis = now + 2 * 60_000L,
            dailyPlayedCount = 1,
            randomRoll0To99 = 25
        )
        assertTrue(allowed.allowed)
        assertEquals(VoiceGuardBlockReason.ALLOWED, allowed.reason)
    }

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
    fun `audio manager blocks voice reminder during adhan, silent mode, active call, or external video`() {
        var silent = false
        var inCall = false
        var videoPlaying = false
        var playedCount = 0
        var activeComplete: (() -> Unit)? = null

        val fakeBackend = object : AudioPlaybackBackend {
            override fun isDeviceSilentOrDnd(): Boolean = silent
            override fun isDeviceInActiveCall(): Boolean = inCall
            override fun isExternalMediaOrVideoActive(): Boolean = videoPlaying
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

        // 3. External video/music playback blocks automatic voice reminder
        inCall = false
        videoPlaying = true
        assertFalse(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = false))
        assertEquals(0, playedCount)
        videoPlaying = false

        // 4. Active Adhan STRICTLY blocks voice reminder from interrupting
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

        // 5. Once Adhan completes, voice reminder plays cleanly
        activeComplete?.invoke()
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertTrue(manager.playVoiceReminderClip(voiceTrack, bypassSilentCheck = false))
        assertEquals(AudioPlaybackPhase.PLAYING_VOICE_REMINDER, manager.playbackState.value.phase)
        assertEquals(2, playedCount)
    }

    @Test
    fun `top banner notification displays vocalized arabic dhikr text in app font and stays until cleared`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notifHelper = NotificationHelper(context)
        val dhikrText = "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ ﷺ"
        val persistentNotif = notifHelper.buildVoiceReminderTransientNotification(
            clipTitle = dhikrText,
            categoryLabel = "الصلاة على النبي ﷺ"
        )
        assertEquals(NotificationHelper.CHANNEL_VOICE_REMINDER_ID, persistentNotif.channelId)
        assertEquals(0L, persistentNotif.timeoutAfter)
        assertNotNull("Collapsed custom RemoteViews must be attached", persistentNotif.contentView)
        assertNotNull("Expanded custom RemoteViews must be attached", persistentNotif.bigContentView)
        assertEquals("الصلاة على النبي ﷺ", persistentNotif.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(dhikrText, persistentNotif.extras.getString(Notification.EXTRA_TEXT))

        val timedNotif = notifHelper.buildVoiceReminderTransientNotification(
            clipTitle = dhikrText,
            categoryLabel = "الصلاة على النبي ﷺ",
            timeoutMs = 9_500L
        )
        assertEquals(9_500L, timedNotif.timeoutAfter)
    }

    @Test
    fun `settings persistence and scheduler roundtrip including screen unlock readiness work end to end`() = runBlocking {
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
        scheduler.resetCooldownStateForTest()

        settingsRepo.setVoiceRemindersEnabled(true)
        settingsRepo.setVoiceReminderScreenUnlockEnabled(true)
        settingsRepo.setVoiceReminderIntervalMinutes(15)
        settingsRepo.setVoiceReminderQuietHoursEnabled(true)
        settingsRepo.setVoiceReminderQuietHours(22, 6)
        settingsRepo.setVoiceReminderOnlyWhenScreenOn(true)

        val saved = settingsRepo.getSettingsOnce()
        assertTrue(saved.voiceRemindersEnabled)
        assertTrue(saved.voiceReminderScreenUnlockEnabled)
        assertEquals(15, saved.voiceReminderIntervalMinutes)
        assertTrue(saved.voiceReminderQuietHoursEnabled)
        assertEquals(22, saved.voiceReminderQuietStartHour)
        assertEquals(6, saved.voiceReminderQuietEndHour)
        assertTrue(saved.voiceReminderOnlyWhenScreenOn)

        val safeTime = middayMillis() - 90 * 60_000L // 10:30 AM (well outside Fajr and Dhuhr guards)
        val unlockReady = scheduler.evaluateScreenUnlockReadiness(
            nowMillis = safeTime,
            randomRoll0To99 = 10,
            screenInteractiveOverride = true
        )
        assertTrue("First screen unlock in safe window must be allowed", unlockReady.allowed)

        // Verify screen unlock always selects the short Salawat clip
        settingsRepo.setLastPlayedVoiceClipId("dhikr_01")
        val firstPick = scheduler.selectContextualClipForMoment(nowMillis = safeTime, isScreenUnlock = true)
        assertEquals(VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID, firstPick?.id)

        // Even after short Salawat played, screen unlock continues playing short Salawat, while periodic alternates
        settingsRepo.setLastPlayedVoiceClipId(VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID)
        val unlockAgainPick = scheduler.selectContextualClipForMoment(nowMillis = safeTime, isScreenUnlock = true)
        assertEquals(VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID, unlockAgainPick?.id)

        val periodicPick = scheduler.selectContextualClipForMoment(nowMillis = safeTime, isScreenUnlock = false)
        assertNotNull(periodicPick)
        assertNotEquals(VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID, periodicPick?.id)

        // Record unlock playback -> enforces 2-minute cooldown, then allows immediately after 2 minutes
        scheduler.recordReminderPlayed(
            clipId = VoiceReminderPolicy.SHORT_CONTINUOUS_SALAWAT_CLIP_ID,
            nowMillis = safeTime,
            isScreenUnlock = true
        )
        val blockedRightAfter = scheduler.evaluateScreenUnlockReadiness(
            nowMillis = safeTime + 60_000L,
            randomRoll0To99 = 10,
            screenInteractiveOverride = true
        )
        assertFalse("Unlock 1m later must be blocked by 2m cooldown", blockedRightAfter.allowed)
        assertEquals(VoiceGuardBlockReason.COOLDOWN_ACTIVE, blockedRightAfter.reason)

        val allowedAfter2m = scheduler.evaluateScreenUnlockReadiness(
            nowMillis = safeTime + 2 * 60_000L + 5_000L,
            randomRoll0To99 = 99,
            screenInteractiveOverride = true
        )
        assertTrue("Unlock past 2m cooldown must be allowed", allowedAfter2m.allowed)

        // Verify keeper & onboarding tour persistence
        settingsRepo.setVoiceReminderBackgroundKeeperEnabled(false)
        settingsRepo.setHasCompletedOnboardingTour(true)
        val updatedSettings = settingsRepo.getSettingsOnce()
        assertFalse(updatedSettings.voiceReminderBackgroundKeeperEnabled)
        assertTrue(updatedSettings.hasCompletedOnboardingTour)

        val scheduledAt = scheduler.reschedule(nowMillis = middayMillis())
        assertTrue("Enabled scheduler must produce a future safe trigger", scheduledAt > middayMillis())

        // Disabling cancels schedule cleanly
        settingsRepo.setVoiceRemindersEnabled(false)
        val afterDisable = scheduler.reschedule(nowMillis = middayMillis())
        assertEquals(0L, afterDisable)
    }
}
