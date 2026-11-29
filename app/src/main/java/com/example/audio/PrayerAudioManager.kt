package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Abstraction over Android MediaPlayer & AudioFocus to allow deterministic unit testing
 * of the 3-stage sequential announcement -> Adhan -> Post-Adhan Dua pipeline.
 */
interface AudioPlaybackBackend {
    fun isDeviceSilentOrDnd(): Boolean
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
    private var mediaPlayer: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var focusListener: AudioManager.OnAudioFocusChangeListener? = null

    override fun isDeviceSilentOrDnd(): Boolean {
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode == AudioManager.RINGER_MODE_SILENT || mode == AudioManager.RINGER_MODE_VIBRATE
    }

    private fun buildAudioAttributes(useAlarmStream: Boolean): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(if (useAlarmStream) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
            .setContentType(if (useAlarmStream) AudioAttributes.CONTENT_TYPE_SPEECH else AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }

    override fun requestFocus(useAlarmStream: Boolean, onFocusLost: () -> Unit): Boolean {
        val am = audioManager ?: return false
        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
            ) {
                onFocusLost()
            }
        }
        focusListener = listener

        val attrs = buildAudioAttributes(useAlarmStream)
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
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
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            focusListener?.let {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(it)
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
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(buildAudioAttributes(useAlarmStream))
            // Full player gain (within the user's selected Android stream volume) for crisp loud output
            mp.setVolume(1.0f, 1.0f)

            when (track.storage) {
                AudioSourceStorage.ASSET -> {
                    val afd = context.assets.openFd(track.path)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }
                AudioSourceStorage.INTERNAL_FILE -> {
                    val f = File(track.path)
                    if (!f.exists()) {
                        mp.release()
                        onError("ملف الصوت غير موجود على الجهاز")
                        return
                    }
                    mp.setDataSource(f.absolutePath)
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
            mp.prepare()
            mp.start()
        } catch (e: Exception) {
            stopAndRelease()
            onError(e.message ?: "تعذر تشغيل الملف الصوتي")
        }
    }

    override fun stopAndRelease() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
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
 *   and Media stream (USAGE_MEDIA) for in-app previews.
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
