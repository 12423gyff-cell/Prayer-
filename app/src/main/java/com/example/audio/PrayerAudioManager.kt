package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Abstraction over Android MediaPlayer & AudioFocus to allow deterministic unit testing
 * of the 3-stage sequential announcement -> Adhan -> Post-Adhan Dua pipeline and
 * non-blocking short Voice Reminders.
 */
interface AudioPlaybackBackend {
    fun isDeviceSilentOrDnd(): Boolean
    fun isDeviceInActiveCall(): Boolean = false
    fun isExternalMediaOrVideoActive(): Boolean = false
    fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean
    fun abandonFocus()
    fun playTrack(
        track: AudioTrackEntry,
        useAlarmStream: Boolean,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    )
    fun stopAndRelease()
}

class AndroidAudioPlaybackBackend(private val context: Context) : AudioPlaybackBackend {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val playerLock = Any()

    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var watchdogRunnable: Runnable? = null

    override fun isDeviceSilentOrDnd(): Boolean {
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode == AudioManager.RINGER_MODE_SILENT || mode == AudioManager.RINGER_MODE_VIBRATE
    }

    override fun isDeviceInActiveCall(): Boolean {
        val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    override fun isExternalMediaOrVideoActive(): Boolean {
        val isOwnPlaying = synchronized(playerLock) {
            runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
        }
        if (isOwnPlaying) return false
        return runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
    }

    private fun buildAudioAttributes(useAlarmStream: Boolean): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(if (useAlarmStream) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
            .setContentType(if (useAlarmStream) AudioAttributes.CONTENT_TYPE_SONIFICATION else AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    override fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean {
        val am = audioManager ?: return true
        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            // Do NOT abort Adhan or prayer alerts on transient notification/system ducks (AUDIOFOCUS_LOSS_TRANSIENT).
            // Only stop on permanent AUDIOFOCUS_LOSS when another media/phone call takes permanent control.
            if (change == AudioManager.AUDIOFOCUS_LOSS && !useAlarmStream) {
                onFocusLost()
            }
        }
        focusListener = listener

        val attrs = buildAudioAttributes(useAlarmStream)
        val focusGain = if (useAlarmStream) {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        } else {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        }
        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(focusGain)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(listener)
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    listener,
                    if (useAlarmStream) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC,
                    focusGain
                )
            }
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)

        // Never drop a scheduled prayer alarm or unlock Salawat if OS temporarily delays focus
        return if (useAlarmStream) true else (result != AudioManager.AUDIOFOCUS_REQUEST_FAILED)
    }

    override fun abandonFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                focusListener?.let {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(it)
                }
            }
        }
        focusListener = null
    }

    override fun playTrack(
        track: AudioTrackEntry,
        useAlarmStream: Boolean,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        stopAndRelease()
        synchronized(playerLock) {
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(buildAudioAttributes(useAlarmStream))
                mp.setVolume(1.0f, 1.0f)

                when (track.storage) {
                    AudioSourceStorage.ASSET -> {
                        context.assets.openFd(track.path).use { afd ->
                            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        }
                    }
                    AudioSourceStorage.INTERNAL_FILE -> {
                        val f = File(track.path)
                        if (!f.exists()) {
                            runCatching { mp.release() }
                            onError("ملف الصوت غير موجود على الجهاز")
                            return
                        }
                        mp.setDataSource(f.absolutePath)
                    }
                }

                mp.setOnPreparedListener { preparedPlayer ->
                    synchronized(playerLock) {
                        if (mediaPlayer === preparedPlayer) {
                            runCatching { preparedPlayer.start() }.onFailure { err ->
                                stopAndRelease()
                                onError(err.message ?: "تعذر بدء تشغيل الصوت")
                            }
                        }
                    }
                }
                mp.setOnCompletionListener {
                    stopAndRelease()
                    onComplete()
                }
                mp.setOnErrorListener { _, what, extra ->
                    stopAndRelease()
                    onError("فشل تشغيل الصوت (رمز $what/$extra)")
                    true
                }

                mediaPlayer = mp

                // Attach a bounded safety timeout for short voice reminders so the player can NEVER hang
                if (track.kind == AudioKind.VOICE_REMINDER) {
                    val timeoutMs = (track.durationMs.coerceIn(3_000L, 15_000L) + 6_000L)
                    val watchdog = Runnable {
                        val stillActive = synchronized(playerLock) { mediaPlayer === mp }
                        if (stillActive) {
                            stopAndRelease()
                            onComplete()
                        }
                    }
                    watchdogRunnable = watchdog
                    mainHandler.postDelayed(watchdog, timeoutMs)
                }

                // Non-blocking async preparation prevents main-thread freezes or ANRs on unlock
                mp.prepareAsync()
            } catch (e: Exception) {
                stopAndRelease()
                onError(e.message ?: "تعذر تشغيل الملف الصوتي")
            }
        }
    }

    override fun stopAndRelease() {
        synchronized(playerLock) {
            watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
            watchdogRunnable = null
            val mp = mediaPlayer
            mediaPlayer = null
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying) mp.stop()
                }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
        }
    }
}

/**
 * Independent prayer audio coordinator (decoupled from Compose UI):
 * - Enforces strictly non-overlapping sequential playback.
 * - For Fard & Jumuah prayers (hasAdhan = true):
 *     1) Announcement (if enabled & available)
 *     2) Selected Muezzin Adhan (if enabled & available)
 *     3) Post-Adhan Dua (if enabled & available and Adhan played)
 * - For Sunnah, Nawafil, and Sunrise (hasAdhan = false):
 *     1) Announcement ONLY — strictly NEVER plays Adhan or Post-Adhan Dua.
 * - Uses Android Alarm stream (USAGE_ALARM) for prayer alerts for clear, strong loudness,
 *   and Media stream (USAGE_MEDIA) for in-app previews and short voice reminders.
 * - Always releases MediaPlayer and abandons AudioFocus on completion, error, or stop().
 */
class PrayerAudioManager(
    private val backend: AudioPlaybackBackend
) {
    private val _playbackState = MutableStateFlow(AudioPlaybackUiState())
    val playbackState: StateFlow<AudioPlaybackUiState> = _playbackState.asStateFlow()

    @Volatile
    private var activeSessionId: Long = 0L

    @Volatile
    private var activeSequenceFinishedCallback: (() -> Unit)? = null

    fun isPlayingPrayerAlert(): Boolean {
        val phase = _playbackState.value.phase
        return phase == AudioPlaybackPhase.PLAYING_ANNOUNCEMENT ||
            phase == AudioPlaybackPhase.PLAYING_ADHAN ||
            phase == AudioPlaybackPhase.PLAYING_POST_ADHAN_DUA
    }

    fun isDeviceSilentOrDnd(): Boolean = backend.isDeviceSilentOrDnd()

    fun isDeviceInActiveCall(): Boolean = backend.isDeviceInActiveCall()

    fun isExternalMediaOrVideoActive(): Boolean {
        if (_playbackState.value.phase != AudioPlaybackPhase.IDLE) return false
        return backend.isExternalMediaOrVideoActive()
    }

    /**
     * Plays a short bundled voice reminder clip gently on the Media stream:
     * - Strictly refuses to interrupt an active prayer alert (Announcement / Adhan / Post-Adhan Dua).
     * - Respects Silent/Vibrate mode, active voice calls, and external video/music playback
     *   (unless [bypassSilentCheck] is true for explicit user test).
     * - Releases MediaPlayer and AudioFocus automatically on completion or error.
     */
    @Synchronized
    fun playVoiceReminderClip(
        track: AudioTrackEntry,
        bypassSilentCheck: Boolean = false,
        onFinished: (() -> Unit)? = null
    ): Boolean {
        if (!track.verified || isPlayingPrayerAlert() || backend.isDeviceInActiveCall()) {
            onFinished?.invoke()
            return false
        }
        if (!bypassSilentCheck && (backend.isDeviceSilentOrDnd() || isExternalMediaOrVideoActive())) {
            onFinished?.invoke()
            return false
        }
        stop()
        val session = ++activeSessionId
        val granted = backend.requestFocus(useAlarmStream = false) { stop() }
        if (!granted) {
            onFinished?.invoke()
            return false
        }
        activeSequenceFinishedCallback = onFinished
        _playbackState.value = AudioPlaybackUiState(
            phase = AudioPlaybackPhase.PLAYING_VOICE_REMINDER,
            activeTrackId = track.id,
            activeTrackLabel = track.displayName
        )
        backend.playTrack(
            track = track,
            useAlarmStream = false,
            onComplete = {
                synchronized(this) {
                    if (activeSessionId == session) {
                        finishCleanly()
                    }
                }
            },
            onError = { err ->
                synchronized(this) {
                    if (activeSessionId == session) {
                        finishWithError(err)
                    }
                }
            }
        )
        return true
    }

    @Synchronized
    fun previewTrack(track: AudioTrackEntry) {
        stop()
        if (!track.verified) {
            _playbackState.value = AudioPlaybackUiState(
                phase = AudioPlaybackPhase.IDLE,
                lastError = "الملف الصوتي غير متاح"
            )
            return
        }
        val session = ++activeSessionId
        val granted = backend.requestFocus(useAlarmStream = false) { stop() }
        if (!granted) {
            _playbackState.value = AudioPlaybackUiState(
                phase = AudioPlaybackPhase.IDLE,
                lastError = "تعذر الحصول على تركيز الصوت"
            )
            return
        }
        _playbackState.value = AudioPlaybackUiState(
            phase = AudioPlaybackPhase.PREVIEWING,
            activeTrackId = track.id,
            activeTrackLabel = track.displayName
        )
        backend.playTrack(
            track = track,
            useAlarmStream = false,
            onComplete = {
                if (activeSessionId == session) {
                    finishCleanly()
                }
            },
            onError = { err ->
                if (activeSessionId == session) {
                    finishWithError(err)
                }
            }
        )
    }

    /**
     * Triggers the authentic prayer alert audio sequence on the Alarm stream:
     * - Fard & Jumuah (`isFard = true`): [Announcement] -> [Adhan] -> [Post-Adhan Dua]
     * - Sunnah / Nawafil / Sunrise (`isFard = false`): [Announcement] ONLY (Adhan & Dua strictly blocked).
     * Returns true if any audio track started playing.
     */
    @Synchronized
    fun playPrayerAlertSequence(
        isFard: Boolean,
        announcementsEnabled: Boolean,
        adhanEnabled: Boolean,
        postAdhanDuaEnabled: Boolean = true,
        announcementTrack: AudioTrackEntry?,
        adhanTrack: AudioTrackEntry?,
        postAdhanDuaTrack: AudioTrackEntry? = null,
        onSequenceFinished: (() -> Unit)? = null
    ): Boolean {
        stop()

        // Respect Silent/Vibrate ringer mode cleanly without overriding user DND
        if (backend.isDeviceSilentOrDnd()) {
            _playbackState.value = AudioPlaybackUiState(phase = AudioPlaybackPhase.IDLE)
            onSequenceFinished?.invoke()
            return false
        }

        val queue = mutableListOf<Pair<AudioPlaybackPhase, AudioTrackEntry>>()

        if (announcementsEnabled && announcementTrack?.verified == true) {
            queue.add(AudioPlaybackPhase.PLAYING_ANNOUNCEMENT to announcementTrack)
        }
        // Adhan and Post-Adhan Dua are STRICTLY permitted only for Fard/Jumuah, NEVER for Sunnah/Nawafil/Sunrise!
        val adhanQueued = if (isFard && adhanEnabled && adhanTrack?.verified == true) {
            queue.add(AudioPlaybackPhase.PLAYING_ADHAN to adhanTrack)
            true
        } else {
            false
        }
        if (isFard && adhanQueued && postAdhanDuaEnabled && postAdhanDuaTrack?.verified == true) {
            queue.add(AudioPlaybackPhase.PLAYING_POST_ADHAN_DUA to postAdhanDuaTrack)
        }

        if (queue.isEmpty()) {
            _playbackState.value = AudioPlaybackUiState(phase = AudioPlaybackPhase.IDLE)
            onSequenceFinished?.invoke()
            return false
        }

        val session = ++activeSessionId
        val granted = backend.requestFocus(useAlarmStream = true) { stop() }
        if (!granted) {
            _playbackState.value = AudioPlaybackUiState(
                phase = AudioPlaybackPhase.IDLE,
                lastError = "تعذر الحصول على تركيز الصوت"
            )
            onSequenceFinished?.invoke()
            return false
        }

        activeSequenceFinishedCallback = onSequenceFinished
        playQueueAt(session = session, queue = queue, index = 0)
        return true
    }

    private fun playQueueAt(
        session: Long,
        queue: List<Pair<AudioPlaybackPhase, AudioTrackEntry>>,
        index: Int
    ) {
        if (index >= queue.size) {
            finishCleanly()
            return
        }
        val (phase, track) = queue[index]
        _playbackState.value = AudioPlaybackUiState(
            phase = phase,
            activeTrackId = track.id,
            activeTrackLabel = track.displayName
        )
        backend.playTrack(
            track = track,
            useAlarmStream = true,
            onComplete = {
                synchronized(this) {
                    if (activeSessionId != session) return@synchronized
                    playQueueAt(session, queue, index + 1)
                }
            },
            onError = { err ->
                synchronized(this) {
                    if (activeSessionId != session) return@synchronized
                    if (index + 1 < queue.size) {
                        playQueueAt(session, queue, index + 1)
                    } else {
                        finishWithError(err)
                    }
                }
            }
        )
    }

    @Synchronized
    fun stop() {
        activeSessionId++
        backend.stopAndRelease()
        backend.abandonFocus()
        _playbackState.value = AudioPlaybackUiState(phase = AudioPlaybackPhase.IDLE)
        val cb = activeSequenceFinishedCallback
        activeSequenceFinishedCallback = null
        cb?.invoke()
    }

    @Synchronized
    private fun finishCleanly() {
        backend.stopAndRelease()
        backend.abandonFocus()
        _playbackState.value = AudioPlaybackUiState(phase = AudioPlaybackPhase.IDLE)
        val cb = activeSequenceFinishedCallback
        activeSequenceFinishedCallback = null
        cb?.invoke()
    }

    @Synchronized
    private fun finishWithError(error: String) {
        backend.stopAndRelease()
        backend.abandonFocus()
        _playbackState.value = AudioPlaybackUiState(
            phase = AudioPlaybackPhase.IDLE,
            lastError = error
        )
        val cb = activeSequenceFinishedCallback
        activeSequenceFinishedCallback = null
        cb?.invoke()
    }
}
