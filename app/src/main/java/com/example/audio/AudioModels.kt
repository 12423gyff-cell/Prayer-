package com.example.audio

enum class AudioKind(val id: String, val labelAr: String) {
    ADHAN("adhan", "أذان"),
    ANNOUNCEMENT_FARD("announcement_fard", "إعلان فريضة"),
    ANNOUNCEMENT_SUNNAH("announcement_sunnah", "إعلان سنة/نافلة"),
    ANNOUNCEMENT_SUNRISE("announcement_sunrise", "إعلان الشروق"),
    POST_ADHAN_DUA("post_adhan_dua", "الدعاء بعد الأذان"),
    VOICE_REMINDER("voice_reminder", "تذكير صوتي بالذكر");

    companion object {
        fun fromId(id: String): AudioKind = entries.firstOrNull { it.id == id } ?: ADHAN
    }
}

enum class AudioSourceStorage {
    ASSET,
    INTERNAL_FILE
}

data class AudioTrackEntry(
    val id: String,
    val displayName: String,
    val fileName: String,
    val path: String,
    val storage: AudioSourceStorage,
    val kind: AudioKind,
    val targetPrayerId: String = "",
    val format: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val verified: Boolean
)

data class AudioManifestState(
    val muezzins: List<AudioTrackEntry> = emptyList(),
    val announcements: List<AudioTrackEntry> = emptyList(),
    val postAdhanDua: AudioTrackEntry? = null,
    val auditNotes: List<String> = emptyList()
) {
    fun findMuezzinById(id: String): AudioTrackEntry? =
        muezzins.firstOrNull { it.id == id && it.verified }

    fun findEffectiveMuezzin(selectedId: String): AudioTrackEntry? =
        findMuezzinById(selectedId) ?: muezzins.firstOrNull { it.verified }

    /**
     * Resolves the appropriate Arabic announcement track:
     * 1) Exact match by prayerId (e.g. fard_fajr..fard_isha, fard_jumuah, sunrise, or custom imported sunnah).
     * 2) For Sunnah / Nawafil / other non-Fard prayers with no dedicated track, falls back to the
     *    general "حان الآن موعد إقامة الصلاة" announcement (targetPrayerId == "default_sunnah").
     */
    fun findAnnouncementForPrayer(prayerId: String, isFard: Boolean): AudioTrackEntry? {
        val exact = announcements.firstOrNull { it.verified && it.targetPrayerId == prayerId }
        if (exact != null) return exact
        if (!isFard && prayerId != "sunrise") {
            return announcements.firstOrNull {
                it.verified && it.targetPrayerId == "default_sunnah"
            }
        }
        return null
    }
}

enum class AudioPlaybackPhase {
    IDLE,
    PREVIEWING,
    PLAYING_ANNOUNCEMENT,
    PLAYING_ADHAN,
    PLAYING_POST_ADHAN_DUA,
    PLAYING_VOICE_REMINDER
}

data class AudioPlaybackUiState(
    val phase: AudioPlaybackPhase = AudioPlaybackPhase.IDLE,
    val activeTrackId: String? = null,
    val activeTrackLabel: String? = null,
    val lastError: String? = null
)
