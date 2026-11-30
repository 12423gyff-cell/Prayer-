package com.example.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Loads and verifies bundled short voice reminder clips from assets/voice_reminders_manifest.json.
 * Strictly read-only bundled clips (no device picker or recorder required).
 * Any clip added to assets/audio/voice_reminders/ and registered in the manifest is automatically
 * verified via AssetManager.openFd and included in smart non-repeating rotation.
 */
class VoiceReminderRepository(private val context: Context) {

    private val _catalogState = MutableStateFlow(VoiceReminderCatalogState())
    val catalogState: StateFlow<VoiceReminderCatalogState> = _catalogState.asStateFlow()

    suspend fun refresh(): VoiceReminderCatalogState = withContext(Dispatchers.IO) {
        val loaded = loadFromAssets()
        _catalogState.value = loaded
        loaded
    }

    fun getCatalogSync(): VoiceReminderCatalogState {
        val current = _catalogState.value
        if (current.clips.isNotEmpty() || current.statusNote.isNotBlank()) return current
        val loaded = loadFromAssets()
        _catalogState.value = loaded
        return loaded
    }

    /**
     * Picks the next verified bundled clip without repeating [lastPlayedClipId] when >= 2 clips exist.
     * When [preferPrayerPrep] is true (e.g., 6-25 minutes before an upcoming Fard prayer),
     * prefers PRAYER_PREP clips if any are bundled; otherwise rotates cleanly across all clips.
     */
    fun pickNextClip(
        lastPlayedClipId: String,
        preferPrayerPrep: Boolean = false,
        catalog: VoiceReminderCatalogState = getCatalogSync()
    ): VoiceReminderClip? {
        val verified = catalog.verifiedClips
        if (verified.isEmpty()) return null
        if (verified.size == 1) return verified.first()

        val preferredPool = if (preferPrayerPrep) {
            val prepClips = verified.filter { it.category == VoiceReminderCategory.PRAYER_PREP }
            if (prepClips.isNotEmpty()) prepClips else verified
        } else {
            verified
        }

        val lastIndex = preferredPool.indexOfFirst { it.id == lastPlayedClipId }
        return if (lastIndex >= 0) {
            preferredPool[(lastIndex + 1) % preferredPool.size]
        } else {
            // Avoid repeating the same clip if it was just played in another pool
            preferredPool.firstOrNull { it.id != lastPlayedClipId } ?: preferredPool.first()
        }
    }

    private fun loadFromAssets(): VoiceReminderCatalogState {
        val jsonText = runCatching {
            context.assets.open(MANIFEST_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return VoiceReminderCatalogState(
            clips = emptyList(),
            statusNote = "النظام جاهز — بانتظار إضافة التسجيلات الصوتية المدمجة"
        )

        return runCatching {
            val root = JSONObject(jsonText)
            val note = root.optString("note", "")
            val arr = root.optJSONArray("clips")
            val clips = mutableListOf<VoiceReminderClip>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val titleAr = obj.optString("title_ar").trim()
                    val path = obj.optString("path").trim()
                    if (id.isBlank() || path.isBlank()) continue
                    val fileName = obj.optString("file_name").trim()
                        .ifBlank { path.substringAfterLast('/') }
                    val category = VoiceReminderCategory.fromId(obj.optString("category"))
                    val durationMs = obj.optLong("duration_ms", 0L).coerceAtLeast(0L)
                    val sizeBytes = obj.optLong("file_size_bytes", 0L).coerceAtLeast(0L)
                    val verified = verifyAssetExists(path)
                    clips.add(
                        VoiceReminderClip(
                            id = id,
                            titleAr = titleAr.ifBlank { fileName },
                            category = category,
                            fileName = fileName,
                            assetPath = path,
                            durationMs = durationMs,
                            fileSizeBytes = sizeBytes,
                            verified = verified
                        )
                    )
                }
            }
            VoiceReminderCatalogState(
                clips = clips,
                statusNote = note
            )
        }.getOrElse {
            VoiceReminderCatalogState(
                clips = emptyList(),
                statusNote = "تعذر قراءة فهرس التسجيلات الصوتية"
            )
        }
    }

    private fun verifyAssetExists(assetPath: String): Boolean {
        if (assetPath.contains("..") || assetPath.startsWith("/")) return false
        return runCatching {
            context.assets.openFd(assetPath).use { it.length > 0L }
        }.recoverCatching {
            context.assets.open(assetPath).use { input ->
                val buf = ByteArray(16)
                input.read(buf) > 0
            }
        }.getOrDefault(false)
    }

    companion object {
        const val MANIFEST_ASSET_PATH = "voice_reminders_manifest.json"
    }
}
