package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Loads and verifies real local audio files listed in assets/audio_manifest.json
 * and user-imported local files stored in filesDir/user_audio_manifest.json.
 * NEVER fabricates silent or missing muezzin entries.
 */
class AudioManifestRepository(private val context: Context) {

    private val userManifestFile: File
        get() = File(context.filesDir, "user_audio_manifest.json")

    private val userAudioDir: File
        get() = File(context.filesDir, "imported_audio").apply { mkdirs() }

    private val _manifestState = MutableStateFlow(AudioManifestState())
    val manifestState: StateFlow<AudioManifestState> = _manifestState.asStateFlow()

    suspend fun refresh(): AudioManifestState = withContext(Dispatchers.IO) {
        val notes = mutableListOf<String>()
        val muezzins = mutableListOf<AudioTrackEntry>()
        val announcements = mutableListOf<AudioTrackEntry>()
        var postAdhanDua: AudioTrackEntry? = null

        // 1. Read bundled assets/audio_manifest.json
        runCatching {
            val raw = context.assets.open("audio_manifest.json").bufferedReader().use { it.readText() }
            val parsed = parseManifestJson(raw, AudioSourceStorage.ASSET, notes)
            muezzins.addAll(parsed.muezzins)
            announcements.addAll(parsed.announcements)
            if (parsed.postAdhanDua != null) postAdhanDua = parsed.postAdhanDua
        }.onFailure {
            notes.add("تعذر قراءة assets/audio_manifest.json: ${it.message}")
        }

        // 2. Read user-imported audio manifest if present
        if (userManifestFile.exists()) {
            runCatching {
                val raw = userManifestFile.readText()
                val parsed = parseManifestJson(raw, AudioSourceStorage.INTERNAL_FILE, notes)
                muezzins.addAll(parsed.muezzins)
                announcements.addAll(parsed.announcements)
                if (parsed.postAdhanDua != null) postAdhanDua = parsed.postAdhanDua
            }.onFailure {
                notes.add("تعذر قراءة فهرس الصوت المستورد: ${it.message}")
            }
        }

        val state = AudioManifestState(
            muezzins = muezzins.filter { it.verified },
            announcements = announcements.filter { it.verified },
            postAdhanDua = postAdhanDua?.takeIf { it.verified },
            auditNotes = notes
        )
        _manifestState.value = state
        state
    }

    companion object {
        private val ALLOWED_AUDIO_EXTENSIONS = setOf("mp3", "ogg", "wav", "m4a", "aac")
        const val MAX_IMPORT_AUDIO_BYTES = 25L * 1024L * 1024L // 25 MB safety limit
    }

    suspend fun importLocalAudio(
        uri: Uri,
        displayName: String,
        kind: AudioKind,
        targetPrayerId: String = ""
    ): Result<AudioTrackEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = queryFileName(uri) ?: "audio_${System.currentTimeMillis()}.mp3"
            val sanitizedOriginalName = File(rawName).name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val ext = sanitizedOriginalName.substringAfterLast('.', "mp3").lowercase()
            if (ext !in ALLOWED_AUDIO_EXTENSIONS) {
                error("صيغة الملف غير مدعومة ($ext). الصيغ المسموحة: MP3, OGG, WAV, M4A, AAC")
            }

            val id = "${kind.id}_${UUID.randomUUID().toString().take(8)}"
            val baseDirCanonical = userAudioDir.canonicalPath + File.separator
            val destFile = File(userAudioDir, "$id.$ext")
            if (!destFile.canonicalPath.startsWith(baseDirCanonical)) {
                error("مسار الملف المستهدف خارج النطاق الآمن للتطبيق")
            }

            var copiedBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } >= 0) {
                        copiedBytes += read
                        if (copiedBytes > MAX_IMPORT_AUDIO_BYTES) {
                            output.close()
                            destFile.delete()
                            error("حجم الملف الصوتي يتجاوز الحد الأقصى المسموح به (25 ميجابايت)")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: error("تعذر فتح الملف الصوتي المختار")

            val sizeBytes = destFile.length()
            if (sizeBytes <= 0L) {
                destFile.delete()
                error("الملف الصوتي فارغ (0 بايت) ولا يمكن اعتماده")
            }

            val durationMs = probeDurationMs(destFile)
            val entry = AudioTrackEntry(
                id = id,
                displayName = displayName.trim().ifEmpty { sanitizedOriginalName.substringBeforeLast('.') }.take(80),
                fileName = sanitizedOriginalName,
                path = destFile.canonicalPath,
                storage = AudioSourceStorage.INTERNAL_FILE,
                kind = kind,
                targetPrayerId = targetPrayerId,
                format = ext,
                durationMs = durationMs,
                fileSizeBytes = sizeBytes,
                verified = true
            )

            appendToUserManifest(entry)
            refresh()
            entry
        }
    }

    suspend fun removeImportedAudio(trackId: String) = withContext(Dispatchers.IO) {
        if (!userManifestFile.exists()) return@withContext
        val baseDirCanonical = userAudioDir.canonicalPath + File.separator
        val root = JSONObject(userManifestFile.readText())
        val filterArray: (String) -> JSONArray = { key ->
            val old = root.optJSONArray(key) ?: JSONArray()
            val updated = JSONArray()
            for (i in 0 until old.length()) {
                val obj = old.optJSONObject(i) ?: continue
                if (obj.optString("id") == trackId) {
                    val path = obj.optString("path")
                    if (path.isNotBlank()) {
                        val candidate = File(path)
                        if (runCatching { candidate.canonicalPath.startsWith(baseDirCanonical) }.getOrDefault(false)) {
                            candidate.delete()
                        }
                    }
                } else {
                    updated.put(obj)
                }
            }
            updated
        }
        root.put("muezzins", filterArray("muezzins"))
        root.put("announcements", filterArray("announcements"))
        userManifestFile.writeText(root.toString(2))
        refresh()
    }

    private data class ParsedManifest(
        val muezzins: List<AudioTrackEntry>,
        val announcements: List<AudioTrackEntry>,
        val postAdhanDua: AudioTrackEntry?
    )

    private fun parseManifestJson(
        raw: String,
        storage: AudioSourceStorage,
        notes: MutableList<String>
    ): ParsedManifest {
        val root = JSONObject(raw)
        val muezzins = parseSection(root.optJSONArray("muezzins"), AudioKind.ADHAN, storage, notes)
        val announcements = parseSection(root.optJSONArray("announcements"), null, storage, notes)
        val duaObj = root.optJSONObject("post_adhan_dua")
        val dua = duaObj?.let { parseSingleEntry(it, AudioKind.POST_ADHAN_DUA, storage, notes) }
        return ParsedManifest(muezzins, announcements, dua)
    }

    private fun parseSection(
        arr: JSONArray?,
        forcedKind: AudioKind?,
        storage: AudioSourceStorage,
        notes: MutableList<String>
    ): List<AudioTrackEntry> {
        if (arr == null) return emptyList()
        val list = mutableListOf<AudioTrackEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseSingleEntry(obj, forcedKind, storage, notes)?.let { list.add(it) }
        }
        return list
    }

    private fun parseSingleEntry(
        obj: JSONObject,
        forcedKind: AudioKind?,
        storage: AudioSourceStorage,
        notes: MutableList<String>
    ): AudioTrackEntry? {
        val id = obj.optString("id").trim()
        val name = obj.optString("display_name").ifBlank { obj.optString("muezzin_name") }.trim()
        val path = obj.optString("path").trim()
        val fileName = obj.optString("file_name").ifBlank { path.substringAfterLast('/') }
        val kind = forcedKind ?: AudioKind.fromId(obj.optString("type", "announcement_fard"))
        val format = obj.optString("format").ifBlank { fileName.substringAfterLast('.', "") }
        val durationMs = obj.optLong("duration_ms", 0L)
        val targetPrayerId = obj.optString("target_prayer_id", "")

        if (id.isEmpty() || path.isEmpty()) return null
        val verifiedSize = verifyTrackExists(path, storage)
        if (verifiedSize <= 0L) {
            notes.add("تم استبعاد الملف غير الموجود أو الفارغ: $name ($path)")
            return null
        }

        return AudioTrackEntry(
            id = id,
            displayName = name.ifBlank { fileName },
            fileName = fileName,
            path = path,
            storage = storage,
            kind = kind,
            targetPrayerId = targetPrayerId,
            format = format,
            durationMs = durationMs,
            fileSizeBytes = verifiedSize,
            verified = true
        )
    }

    private fun verifyTrackExists(path: String, storage: AudioSourceStorage): Long {
        return when (storage) {
            AudioSourceStorage.ASSET -> runCatching {
                context.assets.openFd(path).use { it.length }
            }.getOrElse {
                runCatching {
                    context.assets.open(path).use { it.readBytes().size.toLong() }
                }.getOrDefault(0L)
            }
            AudioSourceStorage.INTERNAL_FILE -> {
                val f = File(path)
                if (f.exists() && f.isFile) f.length() else 0L
            }
        }
    }

    private fun appendToUserManifest(entry: AudioTrackEntry) {
        val root = if (userManifestFile.exists()) {
            runCatching { JSONObject(userManifestFile.readText()) }.getOrElse { JSONObject() }
        } else {
            JSONObject().apply {
                put("schema_version", "1.1")
                put("muezzins", JSONArray())
                put("announcements", JSONArray())
            }
        }

        val key = if (entry.kind == AudioKind.ADHAN) "muezzins" else "announcements"
        val arr = root.optJSONArray(key) ?: JSONArray()
        arr.put(
            JSONObject().apply {
                put("id", entry.id)
                put("display_name", entry.displayName)
                put("file_name", entry.fileName)
                put("path", entry.path)
                put("type", entry.kind.id)
                put("target_prayer_id", entry.targetPrayerId)
                put("format", entry.format)
                put("duration_ms", entry.durationMs)
                put("file_size_bytes", entry.fileSizeBytes)
            }
        )
        root.put(key, arr)
        userManifestFile.writeText(root.toString(2))
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun probeDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
