package com.example

import com.example.audio.AudioKind
import com.example.audio.AudioPlaybackBackend
import com.example.audio.AudioPlaybackPhase
import com.example.audio.AudioSourceStorage
import com.example.audio.AudioTrackEntry
import com.example.audio.PrayerAudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerAudioManagerTest {

    private class FakePlaybackBackend(
        var silentMode: Boolean = false
    ) : AudioPlaybackBackend {
        val playedIds = mutableListOf<String>()
        val alarmStreamFlags = mutableListOf<Boolean>()
        var activeTrack: AudioTrackEntry? = null
        var focusHeld: Boolean = false
        var releaseCount: Int = 0
        private var currentOnComplete: (() -> Unit)? = null

        override fun isDeviceSilentOrDnd(): Boolean = silentMode

        override fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean {
            focusHeld = true
            return true
        }

        override fun abandonFocus() {
            focusHeld = false
        }

        override fun playTrack(
            track: AudioTrackEntry,
            useAlarmStream: Boolean,
            onComplete: () -> Unit,
            onError: (String) -> Unit
        ) {
            assertEquals("Must not overlap two active tracks", null, activeTrack)
            activeTrack = track
            playedIds.add(track.id)
            alarmStreamFlags.add(useAlarmStream)
            currentOnComplete = onComplete
        }

        override fun stopAndRelease() {
            activeTrack = null
            currentOnComplete = null
            releaseCount++
        }

        fun simulateTrackFinished() {
            val cb = currentOnComplete
            activeTrack = null
            currentOnComplete = null
            cb?.invoke()
        }
    }

    private fun sampleTrack(id: String, kind: AudioKind, targetPrayerId: String = "") = AudioTrackEntry(
        id = id,
        displayName = id,
        fileName = "$id.mp3",
        path = "audio/$id.mp3",
        storage = AudioSourceStorage.ASSET,
        kind = kind,
        targetPrayerId = targetPrayerId,
        format = "mp3",
        durationMs = 3_000L,
        fileSizeBytes = 64_000L,
        verified = true
    )

    @Test
    fun `fard sequence plays announcement then adhan then post-adhan dua sequentially on alarm stream`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        val announcement = sampleTrack("ann_fajr", AudioKind.ANNOUNCEMENT_FARD, "fard_fajr")
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)
        val dua = sampleTrack("dua_after_adhan", AudioKind.POST_ADHAN_DUA)

        val started = manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = true,
            adhanEnabled = true,
            postAdhanDuaEnabled = true,
            announcementTrack = announcement,
            adhanTrack = adhan,
            postAdhanDuaTrack = dua
        )

        assertTrue(started)
        assertEquals(listOf("ann_fajr"), backend.playedIds)
        assertEquals(AudioPlaybackPhase.PLAYING_ANNOUNCEMENT, manager.playbackState.value.phase)
        assertTrue(backend.focusHeld)

        // Stage 1 completes -> Stage 2 (Adhan) starts
        backend.simulateTrackFinished()
        assertEquals(listOf("ann_fajr", "muezzin_abdulbasit"), backend.playedIds)
        assertEquals(AudioPlaybackPhase.PLAYING_ADHAN, manager.playbackState.value.phase)

        // Stage 2 completes -> Stage 3 (Post-Adhan Dua) starts
        backend.simulateTrackFinished()
        assertEquals(listOf("ann_fajr", "muezzin_abdulbasit", "dua_after_adhan"), backend.playedIds)
        assertEquals(AudioPlaybackPhase.PLAYING_POST_ADHAN_DUA, manager.playbackState.value.phase)

        // Stage 3 completes -> releases resources and abandons AudioFocus
        backend.simulateTrackFinished()
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertFalse(backend.focusHeld)
        assertEquals(listOf(true, true, true), backend.alarmStreamFlags)
    }

    @Test
    fun `fard sequence skips post-adhan dua when disabled in settings`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        val announcement = sampleTrack("ann_dhuhr", AudioKind.ANNOUNCEMENT_FARD, "fard_dhuhr")
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)
        val dua = sampleTrack("dua_after_adhan", AudioKind.POST_ADHAN_DUA)

        manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = true,
            adhanEnabled = true,
            postAdhanDuaEnabled = false,
            announcementTrack = announcement,
            adhanTrack = adhan,
            postAdhanDuaTrack = dua
        )
        backend.simulateTrackFinished()
        backend.simulateTrackFinished()

        assertEquals(listOf("ann_dhuhr", "muezzin_abdulbasit"), backend.playedIds)
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertFalse(backend.focusHeld)
    }

    @Test
    fun `sunnah and sunrise reminders play announcement only and NEVER play adhan or dua`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        val sunnahAnn = sampleTrack("ann_general_sunnah", AudioKind.ANNOUNCEMENT_SUNNAH, "default_sunnah")
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)
        val dua = sampleTrack("dua_after_adhan", AudioKind.POST_ADHAN_DUA)

        val started = manager.playPrayerAlertSequence(
            isFard = false,
            announcementsEnabled = true,
            adhanEnabled = true,
            postAdhanDuaEnabled = true,
            announcementTrack = sunnahAnn,
            adhanTrack = adhan,
            postAdhanDuaTrack = dua
        )

        assertTrue(started)
        assertEquals(listOf("ann_general_sunnah"), backend.playedIds)

        backend.simulateTrackFinished()
        // Neither Adhan nor Post-Adhan Dua may EVER be triggered for Sunnah or Sunrise
        assertEquals(listOf("ann_general_sunnah"), backend.playedIds)
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertFalse(backend.focusHeld)
    }

    @Test
    fun `previewTrack uses media stream instead of alarm stream`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)

        manager.previewTrack(adhan)
        assertEquals(AudioPlaybackPhase.PREVIEWING, manager.playbackState.value.phase)
        assertEquals(listOf(false), backend.alarmStreamFlags)

        manager.stop()
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertFalse(backend.focusHeld)
    }

    @Test
    fun `stop immediately halts playback and releases audio focus`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)

        manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = false,
            adhanEnabled = true,
            postAdhanDuaEnabled = true,
            announcementTrack = null,
            adhanTrack = adhan,
            postAdhanDuaTrack = sampleTrack("dua_after_adhan", AudioKind.POST_ADHAN_DUA)
        )
        assertEquals(AudioPlaybackPhase.PLAYING_ADHAN, manager.playbackState.value.phase)

        manager.stop()
        assertEquals(AudioPlaybackPhase.IDLE, manager.playbackState.value.phase)
        assertFalse(backend.focusHeld)
        assertEquals(null, backend.activeTrack)
    }

    @Test
    fun `silent device mode is respected and blocks playback`() {
        val backend = FakePlaybackBackend(silentMode = true)
        val manager = PrayerAudioManager(backend)
        val adhan = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN)

        val started = manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = true,
            adhanEnabled = true,
            postAdhanDuaEnabled = true,
            announcementTrack = null,
            adhanTrack = adhan,
            postAdhanDuaTrack = null
        )
        assertFalse(started)
        assertTrue(backend.playedIds.isEmpty())
        assertFalse(backend.focusHeld)
    }

    @Test
    fun `onSequenceFinished fires exactly once on natural completion or early stop`() {
        val backend = FakePlaybackBackend()
        val manager = PrayerAudioManager(backend)
        var finishedCalls = 0

        manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = true,
            adhanEnabled = true,
            postAdhanDuaEnabled = true,
            announcementTrack = sampleTrack("ann_fajr", AudioKind.ANNOUNCEMENT_FARD, "fard_fajr"),
            adhanTrack = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN),
            postAdhanDuaTrack = sampleTrack("dua_after_adhan", AudioKind.POST_ADHAN_DUA),
            onSequenceFinished = { finishedCalls++ }
        )
        assertEquals(0, finishedCalls)
        backend.simulateTrackFinished()
        assertEquals(0, finishedCalls)
        backend.simulateTrackFinished()
        assertEquals(0, finishedCalls)
        backend.simulateTrackFinished()
        assertEquals("Callback must fire exactly once after final stage", 1, finishedCalls)

        // Now verify early stop invokes callback once and doesn't duplicate
        var earlyStopCalls = 0
        manager.playPrayerAlertSequence(
            isFard = true,
            announcementsEnabled = false,
            adhanEnabled = true,
            postAdhanDuaEnabled = false,
            announcementTrack = null,
            adhanTrack = sampleTrack("muezzin_abdulbasit", AudioKind.ADHAN),
            postAdhanDuaTrack = null,
            onSequenceFinished = { earlyStopCalls++ }
        )
        manager.stop()
        manager.stop()
        assertEquals("Early stop must invoke onSequenceFinished exactly once", 1, earlyStopCalls)
    }
}
