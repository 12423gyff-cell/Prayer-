package com.example.audio

enum class VoiceReminderCategory(val id: String, val labelAr: String) {
    DHIKR("dhikr", "ذكر"),
    DUA("dua", "دعاء"),
    PRAYER_PREP("prayer_prep", "تذكير بالصلاة");

    companion object {
        fun fromId(id: String?): VoiceReminderCategory =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: DHIKR
    }
}

data class VoiceReminderClip(
    val id: String,
    val titleAr: String,
    val category: VoiceReminderCategory,
    val fileName: String,
    val assetPath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val verified: Boolean
) {
    fun toAudioTrackEntry(): AudioTrackEntry = AudioTrackEntry(
        id = id,
        displayName = titleAr,
        fileName = fileName,
        path = assetPath,
        storage = AudioSourceStorage.ASSET,
        kind = AudioKind.VOICE_REMINDER,
        targetPrayerId = "",
        format = fileName.substringAfterLast('.', "mp3").lowercase(),
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        verified = verified
    )
}

data class VoiceReminderCatalogState(
    val clips: List<VoiceReminderClip> = emptyList(),
    val statusNote: String = ""
) {
    val verifiedClips: List<VoiceReminderClip>
        get() = clips.filter { it.verified }

    val hasVerifiedClips: Boolean
        get() = verifiedClips.isNotEmpty()
}

enum class VoiceGuardBlockReason {
    ALLOWED,
    PRAYER_GUARD_WINDOW,
    NIGHT_QUIET_HOURS,
    PHONE_SILENT_OR_VIBRATE,
    ACTIVE_CALL,
    ADHAN_PLAYING,
    SCREEN_LOCKED_OR_OFF,
    FEATURE_DISABLED,
    NO_CLIPS_BUNDLED
}

data class VoiceGuardEvaluation(
    val allowed: Boolean,
    val reason: VoiceGuardBlockReason,
    val blockedUntilMillis: Long? = null,
    val blockingPrayerNameAr: String = ""
)

data class VoiceReminderUiState(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 5,
    val onlyWhenScreenOn: Boolean = false,
    val catalog: VoiceReminderCatalogState = VoiceReminderCatalogState(),
    val currentGuardStatus: VoiceGuardEvaluation = VoiceGuardEvaluation(
        allowed = true,
        reason = VoiceGuardBlockReason.ALLOWED
    ),
    val nextSafeTriggerText: String = "",
    val nextSafeTriggerMillis: Long = 0L
)
