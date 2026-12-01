package com.example.data.repository

import android.content.Context
import com.example.data.local.DatabaseMetaEntity
import com.example.data.local.FiredAlarmLogEntity
import com.example.data.local.PrayerDao
import com.example.data.local.PrayerDatabaseParser
import com.example.data.local.PrayerRecordEntity
import com.example.data.local.UserPrayerStateEntity
import com.example.domain.ArabicNormalizer
import com.example.domain.FardKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class PrayerWithUserState(
    val record: PrayerRecordEntity,
    val userState: UserPrayerStateEntity
) {
    val isInMyList: Boolean get() = userState.isInMyList
    val isReminderEnabled: Boolean get() = userState.isReminderEnabled
    val isFardDaily: Boolean get() = record.scheduleCapability == "FARD_DAILY"
    val canScheduleReminder: Boolean get() = record.scheduleCapability != "NONE"
}

data class CatalogImportReport(
    val recordCount: Int,
    val synonymCount: Int,
    val metaCount: Int,
    val warnings: List<String>
)

class PrayerRepository(
    private val context: Context,
    private val prayerDao: PrayerDao
) {
    private val catalogMutex = Mutex()

    val allPrayersWithState: Flow<List<PrayerWithUserState>> = combine(
        prayerDao.observeAllRecords(),
        prayerDao.observeAllUserStates()
    ) { records, states ->
        val stateMap = states.associateBy { it.prayerId }
        records.map { rec ->
            PrayerWithUserState(
                record = rec,
                userState = stateMap[rec.id] ?: defaultUserStateFor(rec)
            )
        }
    }

    val allMeta: Flow<List<DatabaseMetaEntity>> = prayerDao.observeMeta()

    fun observePrayerWithState(prayerId: String): Flow<PrayerWithUserState?> = combine(
        prayerDao.observeRecordById(prayerId),
        prayerDao.observeUserState(prayerId)
    ) { rec, state ->
        rec?.let {
            PrayerWithUserState(
                record = it,
                userState = state ?: defaultUserStateFor(it)
            )
        }
    }

    fun searchPrayersWithState(query: String): Flow<List<PrayerWithUserState>> {
        val trimmed = query.trim()
        val recordFlow = if (trimmed.isEmpty()) {
            prayerDao.observeAllRecords()
        } else {
            prayerDao.searchRecords(trimmed, ArabicNormalizer.normalize(trimmed))
        }
        return combine(recordFlow, prayerDao.observeAllUserStates()) { records, states ->
            val stateMap = states.associateBy { it.prayerId }
            records.map { rec ->
                PrayerWithUserState(
                    record = rec,
                    userState = stateMap[rec.id] ?: defaultUserStateFor(rec)
                )
            }
        }
    }

    suspend fun ensureSeededFromAssets(): CatalogImportReport = withContext(Dispatchers.IO) {
        catalogMutex.withLock {
            val existingCount = prayerDao.countRecords()
            val hasCoreMeta = prayerDao.getMetaOnce("core_sources") != null
            val schemaVersion = prayerDao.getMetaOnce("schema_version")?.jsonValue
            if (existingCount > 0 && hasCoreMeta && schemaVersion == "2.1") {
                return@withLock CatalogImportReport(
                    recordCount = existingCount,
                    synonymCount = prayerDao.getAllSynonymsOnce().size,
                    metaCount = 5,
                    warnings = emptyList()
                )
            }
            val jsonText = context.assets.open("prayers_database.json").bufferedReader().use { it.readText() }
            importFromJsonStringUnlocked(jsonText, seedInitialDefaults = existingCount == 0)
        }
    }

    suspend fun importFromJsonString(
        jsonText: String,
        seedInitialDefaults: Boolean = false
    ): CatalogImportReport = withContext(Dispatchers.IO) {
        catalogMutex.withLock {
            importFromJsonStringUnlocked(jsonText, seedInitialDefaults)
        }
    }

    private suspend fun importFromJsonStringUnlocked(
        jsonText: String,
        seedInitialDefaults: Boolean = false
    ): CatalogImportReport {
        val parsed = PrayerDatabaseParser.parse(jsonText)
        require(parsed.records.isNotEmpty()) {
            "ملف قاعدة البيانات لا يحتوي على أي سجلات صلوات صالحة؛ تم الحفاظ على البيانات الحالية"
        }
        prayerDao.replaceCatalog(parsed.records, parsed.synonyms, parsed.meta)

        // Only initialize the 5 obligatory daily prayers in My List by default —
        // NEVER auto-add the entire library to My List!
        if (seedInitialDefaults) {
            val initialFardIds = FardKey.entries.map { it.prayerId }.toSet()
            val initialStates = parsed.records.map { rec ->
                val isFard = rec.id in initialFardIds
                UserPrayerStateEntity(
                    prayerId = rec.id,
                    isInMyList = isFard,
                    isReminderEnabled = isFard,
                    reminderRuleType = rec.defaultRuleType,
                    linkedFardKey = rec.linkedFardKey,
                    offsetMinutes = rec.defaultOffsetMinutes,
                    fixedHour = 9,
                    fixedMinute = 0,
                    selectedAudioId = "",
                    isScheduled = false,
                    lastScheduledTriggerMillis = 0L
                )
            }
            prayerDao.insertUserStatesIgnore(initialStates)
        }

        return CatalogImportReport(
            recordCount = parsed.records.size,
            synonymCount = parsed.synonyms.size,
            metaCount = parsed.meta.size,
            warnings = parsed.auditWarnings
        )
    }

    suspend fun getAllPrayersWithStateOnce(): List<PrayerWithUserState> = withContext(Dispatchers.IO) {
        val records = prayerDao.getAllRecordsOnce()
        val stateMap = prayerDao.getAllUserStatesOnce().associateBy { it.prayerId }
        records.map { rec ->
            PrayerWithUserState(
                record = rec,
                userState = stateMap[rec.id] ?: defaultUserStateFor(rec)
            )
        }
    }

    suspend fun getPrayerWithStateOnce(prayerId: String): PrayerWithUserState? = withContext(Dispatchers.IO) {
        val rec = prayerDao.getRecordByIdOnce(prayerId) ?: return@withContext null
        val state = prayerDao.getUserStateOnce(prayerId) ?: defaultUserStateFor(rec)
        PrayerWithUserState(rec, state)
    }

    suspend fun setInMyList(prayerId: String, inMyList: Boolean) = withContext(Dispatchers.IO) {
        val rec = prayerDao.getRecordByIdOnce(prayerId) ?: return@withContext
        val current = prayerDao.getUserStateOnce(prayerId) ?: defaultUserStateFor(rec)
        // Removing from My List also disables reminder; adding to My List does NOT silently force-enable reminder for non-daily prayers
        val updatedReminderEnabled = if (!inMyList) false else current.isReminderEnabled
        prayerDao.upsertUserState(
            current.copy(
                isInMyList = inMyList,
                isReminderEnabled = updatedReminderEnabled
            )
        )
    }

    suspend fun setReminderEnabled(prayerId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val rec = prayerDao.getRecordByIdOnce(prayerId) ?: return@withContext
        if (enabled && rec.scheduleCapability == "NONE") return@withContext
        val current = prayerDao.getUserStateOnce(prayerId) ?: defaultUserStateFor(rec)
        prayerDao.upsertUserState(
            current.copy(
                isInMyList = if (enabled) true else current.isInMyList,
                isReminderEnabled = enabled,
                reminderRuleType = if (enabled && current.reminderRuleType == "MANUAL_ONLY") {
                    if (rec.defaultRuleType != "MANUAL_ONLY") rec.defaultRuleType else "FIXED_TIME"
                } else {
                    current.reminderRuleType
                }
            )
        )
    }

    suspend fun saveReminderConfig(
        prayerId: String,
        isInMyList: Boolean,
        isReminderEnabled: Boolean,
        ruleType: String,
        linkedFardKey: String,
        offsetMinutes: Int,
        fixedHour: Int,
        fixedMinute: Int,
        selectedAudioId: String
    ) = withContext(Dispatchers.IO) {
        val rec = prayerDao.getRecordByIdOnce(prayerId) ?: return@withContext
        val allowedEnabled = isReminderEnabled && rec.scheduleCapability != "NONE"
        val current = prayerDao.getUserStateOnce(prayerId) ?: defaultUserStateFor(rec)
        prayerDao.upsertUserState(
            current.copy(
                isInMyList = isInMyList || allowedEnabled,
                isReminderEnabled = allowedEnabled,
                reminderRuleType = ruleType,
                linkedFardKey = linkedFardKey,
                offsetMinutes = offsetMinutes,
                fixedHour = fixedHour.coerceIn(0, 23),
                fixedMinute = fixedMinute.coerceIn(0, 59),
                selectedAudioId = selectedAudioId
            )
        )
    }

    suspend fun updateScheduledStatus(prayerId: String, isScheduled: Boolean, triggerMillis: Long) =
        withContext(Dispatchers.IO) {
            val rec = prayerDao.getRecordByIdOnce(prayerId) ?: return@withContext
            val current = prayerDao.getUserStateOnce(prayerId) ?: defaultUserStateFor(rec)
            prayerDao.upsertUserState(
                current.copy(
                    isScheduled = isScheduled,
                    lastScheduledTriggerMillis = if (isScheduled) triggerMillis else 0L
                )
            )
        }

    suspend fun hasAlarmFired(prayerId: String, dateKey: String): Boolean =
        withContext(Dispatchers.IO) { prayerDao.hasAlarmFired(prayerId, dateKey) }

    suspend fun logAlarmFired(prayerId: String, dateKey: String, firedAtMillis: Long) =
        withContext(Dispatchers.IO) {
            prayerDao.logFiredAlarm(FiredAlarmLogEntity(prayerId, dateKey, firedAtMillis))
            // Keep last 7 days of alarm logs
            prayerDao.pruneOldAlarmLogs(firedAtMillis - 7L * 24L * 3_600_000L)
        }

    private fun defaultUserStateFor(rec: PrayerRecordEntity): UserPrayerStateEntity =
        UserPrayerStateEntity(
            prayerId = rec.id,
            isInMyList = false,
            isReminderEnabled = false,
            reminderRuleType = rec.defaultRuleType,
            linkedFardKey = rec.linkedFardKey,
            offsetMinutes = rec.defaultOffsetMinutes,
            fixedHour = 9,
            fixedMinute = 0,
            selectedAudioId = "",
            isScheduled = false,
            lastScheduledTriggerMillis = 0L
        )
}
