package com.example.data.local

import com.example.domain.ArabicNormalizer
import org.json.JSONArray
import org.json.JSONObject

data class ParsedPrayerCatalog(
    val records: List<PrayerRecordEntity>,
    val synonyms: List<PrayerSynonymEntity>,
    val meta: List<DatabaseMetaEntity>,
    val auditWarnings: List<String>
)

/**
 * Parses prayers_database.json (or a user-supplied قاعدة_بيانات_الصلوات_للتطبيق.json)
 * while preserving all original diacritics, records, core_sources, name_index,
 * record_type_guide, status_legend, ai_answer_contract, and unknown extra fields.
 */
object PrayerDatabaseParser {

    private val knownRecordKeys = setOf(
        "id", "name", "title", "category", "category_label", "record_type",
        "ruling_status", "status", "ruling_label", "rakahs", "rakat",
        "short_summary", "summary", "performance_time", "time", "best_time",
        "evidence_summary", "source", "reference", "grade", "how_to_perform",
        "schedule_capability", "default_rule_type", "linked_fard_key",
        "default_offset_minutes", "alternative_names", "synonyms", "related_ids",
        "fiqh_notes", "additional_evidences"
    )

    fun parse(jsonText: String): ParsedPrayerCatalog {
        val root = JSONObject(jsonText)
        val warnings = mutableListOf<String>()
        val metaList = mutableListOf<DatabaseMetaEntity>()

        // Preserve every non-records top-level key intact in database_meta
        val keysIter = root.keys()
        while (keysIter.hasNext()) {
            val key = keysIter.next()
            if (key != "records") {
                metaList.add(DatabaseMetaEntity(key = key, jsonValue = root.get(key).toString()))
            }
        }

        val recordsArray = root.optJSONArray("records") ?: JSONArray()
        val seenIds = LinkedHashSet<String>()
        val parsedRecords = mutableListOf<PrayerRecordEntity>()
        val synonymsSet = LinkedHashSet<Pair<String, String>>() // (synonym, prayerId)

        for (i in 0 until recordsArray.length()) {
            val obj = recordsArray.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) {
                warnings.add("تجاوز سجل بلا معرّف في الفهرس $i")
                continue
            }
            if (!seenIds.add(id)) {
                warnings.add("تم اكتشاف معرّف مكرر وتجاهله منعاً للتكرار: $id")
                continue
            }

            val name = obj.optString("name").ifBlank { obj.optString("title") }.trim()
            if (name.isEmpty()) {
                warnings.add("السجل $id لا يحتوي على اسم")
                continue
            }

            val category = obj.optString("category", "other").trim().ifEmpty { "other" }
            val categoryLabel = obj.optString("category_label").ifBlank { defaultCategoryLabel(category) }
            val recordType = obj.optString("record_type", "standalone_prayer").trim()
            val rulingStatus = obj.optString("ruling_status").ifBlank { obj.optString("status", "") }
            val rulingLabel = obj.optString("ruling_label").ifBlank { rulingStatus }
            val rakahs = obj.optString("rakahs").ifBlank { obj.optString("rakat", "") }
            val shortSummary = obj.optString("short_summary").ifBlank { obj.optString("summary", "") }
            val performanceTime = obj.optString("performance_time").ifBlank { obj.optString("time", "") }
            val bestTime = obj.optString("best_time", "")
            val evidenceSummary = obj.optString("evidence_summary", "")
            val source = obj.optString("source", "")
            val reference = obj.optString("reference", "")
            val grade = obj.optString("grade", "")
            val howToPerform = obj.optString("how_to_perform", "")
            val scheduleCapability = obj.optString("schedule_capability").ifBlank {
                inferScheduleCapability(recordType, category)
            }
            val defaultRuleType = obj.optString("default_rule_type").ifBlank {
                if (scheduleCapability == "FARD_DAILY") "AT_PRAYER_TIME" else "MANUAL_ONLY"
            }
            val linkedFardKey = obj.optString("linked_fard_key", "")
            val defaultOffsetMinutes = obj.optInt("default_offset_minutes", 0)

            val altNamesArr = obj.optJSONArray("alternative_names")
                ?: obj.optJSONArray("synonyms")
                ?: JSONArray()
            for (j in 0 until altNamesArr.length()) {
                val alt = altNamesArr.optString(j).trim()
                if (alt.isNotEmpty()) {
                    synonymsSet.add(alt to id)
                }
            }

            val relatedIdsArr = obj.optJSONArray("related_ids") ?: JSONArray()
            val fiqhNotes = obj.optString("fiqh_notes", "")
            val additionalEvidences = obj.optString("additional_evidences", "")

            // Preserve any extra fields from custom user JSON files verbatim
            val extraObj = JSONObject()
            val recKeys = obj.keys()
            while (recKeys.hasNext()) {
                val rk = recKeys.next()
                if (rk !in knownRecordKeys) {
                    extraObj.put(rk, obj.get(rk))
                }
            }

            parsedRecords.add(
                PrayerRecordEntity(
                    id = id,
                    name = name,
                    normalizedName = ArabicNormalizer.normalize(name),
                    category = category,
                    categoryLabel = categoryLabel,
                    recordType = recordType,
                    rulingStatus = rulingStatus,
                    rulingLabel = rulingLabel,
                    rakahs = rakahs,
                    shortSummary = shortSummary,
                    performanceTime = performanceTime,
                    bestTime = bestTime,
                    evidenceSummary = evidenceSummary,
                    source = source,
                    reference = reference,
                    grade = grade,
                    howToPerform = howToPerform,
                    scheduleCapability = scheduleCapability,
                    defaultRuleType = defaultRuleType,
                    linkedFardKey = linkedFardKey,
                    defaultOffsetMinutes = defaultOffsetMinutes,
                    alternativeNamesJson = altNamesArr.toString(),
                    relatedIdsJson = relatedIdsArr.toString(),
                    fiqhNotes = fiqhNotes,
                    additionalEvidences = additionalEvidences,
                    extraFieldsJson = extraObj.toString(),
                    sortOrder = i
                )
            )
        }

        // Parse name_index object or array
        val nameIndexObj = root.optJSONObject("name_index")
        if (nameIndexObj != null) {
            val idxKeys = nameIndexObj.keys()
            while (idxKeys.hasNext()) {
                val synonym = idxKeys.next().trim()
                val rawTarget = nameIndexObj.opt(synonym)
                when (rawTarget) {
                    is String -> {
                        val targetId = rawTarget.trim()
                        if (targetId in seenIds) {
                            synonymsSet.add(synonym to targetId)
                        } else {
                            warnings.add("مرادف '$synonym' يشير إلى معرّف غير موجود: $targetId")
                        }
                    }
                    is JSONArray -> {
                        for (k in 0 until rawTarget.length()) {
                            val targetId = rawTarget.optString(k).trim()
                            if (targetId in seenIds) {
                                synonymsSet.add(synonym to targetId)
                            }
                        }
                    }
                }
            }
        }

        val synonymEntities = synonymsSet.map { (syn, pid) ->
            PrayerSynonymEntity(
                synonym = syn,
                normalizedSynonym = ArabicNormalizer.normalize(syn),
                prayerId = pid
            )
        }

        return ParsedPrayerCatalog(
            records = parsedRecords,
            synonyms = synonymEntities,
            meta = metaList,
            auditWarnings = warnings
        )
    }

    fun parseStringArray(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    private fun inferScheduleCapability(recordType: String, category: String): String {
        return when (recordType) {
            "standalone_prayer" -> when (category) {
                "fard" -> "FARD_DAILY"
                "sunnah_rawatib" -> "SUNNAH_RELATIVE"
                "nawafil" -> "OPTIONAL_MANUAL"
                else -> "OPTIONAL_MANUAL"
            }
            "weekly_obligatory_replacement" -> "WEEKLY_FRIDAY"
            else -> "NONE"
        }
    }

    private fun defaultCategoryLabel(category: String): String = when (category) {
        "fard" -> "الفروض"
        "sunnah_rawatib" -> "السنن الراتبة"
        "nawafil" -> "النوافل"
        "causal" -> "ذات الأسباب"
        else -> "أقسام أخرى"
    }
}
