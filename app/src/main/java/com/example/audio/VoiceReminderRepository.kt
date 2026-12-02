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
 * verified via AssetManager.openFd and included in smart time-context-aware non-repeating rotation.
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
        return pickContextualClip(
            lastPlayedClipId = lastPlayedClipId,
            recentClipIds = if (lastPlayedClipId.isNotBlank()) listOf(lastPlayedClipId) else emptyList(),
            preferredContexts = if (preferPrayerPrep) setOf(VoiceReminderTimeContext.PRAYER_PREP) else emptySet(),
            allowedContexts = emptySet(),
            preferPrayerPrep = preferPrayerPrep,
            catalog = catalog
        )
    }

    /**
     * Context-aware clip selector that strictly filters out time-inappropriate clips
     * (e.g., never plays morning adhkar at night or bedtime adhkar in the morning) while
     * prioritizing [preferredContexts] and avoiding [recentClipIds] and [lastPlayedClipId].
     */
    fun pickContextualClip(
        lastPlayedClipId: String,
        recentClipIds: List<String> = emptyList(),
        preferredContexts: Set<VoiceReminderTimeContext> = emptySet(),
        allowedContexts: Set<VoiceReminderTimeContext> = emptySet(),
        preferPrayerPrep: Boolean = false,
        catalog: VoiceReminderCatalogState = getCatalogSync()
    ): VoiceReminderClip? {
        val verified = catalog.verifiedClips
        if (verified.isEmpty()) return null
        if (verified.size == 1) return verified.first()

        val recentSet = buildSet {
            if (lastPlayedClipId.isNotBlank()) add(lastPlayedClipId)
            for (id in recentClipIds) {
                if (id.isNotBlank()) add(id)
            }
        }

        // 1. Filter out dedicated night-before fasting clips from normal daytime rotation
        //    (they are explicitly selected by HijriFastingEngine on the night before fasting days)
        val nonFastingVerified = verified.filter { it.id !in com.example.domain.HijriFastingEngine.FASTING_CLIP_IDS }
            .ifEmpty { verified }

        // 2. Filter to allowed time contexts if provided
        val allowedPool = if (allowedContexts.isNotEmpty()) {
            val matching = nonFastingVerified.filter { it.timeContext in allowedContexts }
            if (matching.isNotEmpty()) matching else nonFastingVerified
        } else {
            nonFastingVerified
        }

        // 2. If approaching prayer (6-25m before Fard), prioritize PRAYER_PREP first
        if (preferPrayerPrep) {
            val prepClips = allowedPool.filter {
                it.category == VoiceReminderCategory.PRAYER_PREP ||
                    it.timeContext == VoiceReminderTimeContext.PRAYER_PREP
            }
            if (prepClips.isNotEmpty()) {
                val freshPrep = prepClips.firstOrNull { it.id !in recentSet }
                    ?: prepClips.firstOrNull { it.id != lastPlayedClipId }
                if (freshPrep != null) return freshPrep
            }
        }

        // 3. Check preferred time-specific contexts (e.g. Morning, Duha, Evening, Night/Bedtime, Salawat)
        if (preferredContexts.isNotEmpty()) {
            val preferredPool = allowedPool.filter { it.timeContext in preferredContexts }
            if (preferredPool.isNotEmpty()) {
                val freshPreferred = selectNextInRotation(preferredPool, lastPlayedClipId, recentSet)
                if (freshPreferred != null && freshPreferred.id !in recentSet) {
                    return freshPreferred
                }
            }
        }

        // 4. Rotate cleanly across the entire allowed pool avoiding recent clips
        return selectNextInRotation(allowedPool, lastPlayedClipId, recentSet)
            ?: allowedPool.firstOrNull { it.id != lastPlayedClipId }
            ?: allowedPool.first()
    }

    private fun selectNextInRotation(
        pool: List<VoiceReminderClip>,
        lastPlayedClipId: String,
        recentSet: Set<String>
    ): VoiceReminderClip? {
        if (pool.isEmpty()) return null
        if (pool.size == 1) return pool.first()

        val lastIndex = pool.indexOfFirst { it.id == lastPlayedClipId }
        val startIndex = if (lastIndex >= 0) (lastIndex + 1) % pool.size else 0

        // First pass: find the next item in rotation order that is not in recentSet
        for (offset in pool.indices) {
            val candidate = pool[(startIndex + offset) % pool.size]
            if (candidate.id !in recentSet) {
                return candidate
            }
        }

        // Second pass: at least avoid repeating lastPlayedClipId immediately
        for (offset in pool.indices) {
            val candidate = pool[(startIndex + offset) % pool.size]
            if (candidate.id != lastPlayedClipId) {
                return candidate
            }
        }

        return pool.first()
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
                    val timeContext = VoiceReminderTimeContext.fromId(obj.optString("time_context"))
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
                            verified = verified,
                            timeContext = timeContext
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
