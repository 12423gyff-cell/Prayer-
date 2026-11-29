package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerDao {
    @Query("SELECT * FROM prayer_records ORDER BY sortOrder ASC")
    fun observeAllRecords(): Flow<List<PrayerRecordEntity>>

    @Query("SELECT * FROM prayer_records ORDER BY sortOrder ASC")
    suspend fun getAllRecordsOnce(): List<PrayerRecordEntity>

    @Query("SELECT * FROM prayer_records WHERE id = :id LIMIT 1")
    fun observeRecordById(id: String): Flow<PrayerRecordEntity?>

    @Query("SELECT * FROM prayer_records WHERE id = :id LIMIT 1")
    suspend fun getRecordByIdOnce(id: String): PrayerRecordEntity?

    @Query("SELECT COUNT(*) FROM prayer_records")
    suspend fun countRecords(): Int

    @Query(
        """
        SELECT DISTINCT p.* FROM prayer_records p
        LEFT JOIN prayer_synonyms s ON p.id = s.prayerId
        WHERE p.normalizedName LIKE '%' || :normalizedQuery || '%'
           OR p.name LIKE '%' || :rawQuery || '%'
           OR p.shortSummary LIKE '%' || :rawQuery || '%'
           OR s.normalizedSynonym LIKE '%' || :normalizedQuery || '%'
        ORDER BY p.sortOrder ASC
        """
    )
    fun searchRecords(rawQuery: String, normalizedQuery: String): Flow<List<PrayerRecordEntity>>

    @Query(
        """
        SELECT DISTINCT p.* FROM prayer_records p
        LEFT JOIN prayer_synonyms s ON p.id = s.prayerId
        WHERE p.normalizedName LIKE '%' || :normalizedQuery || '%'
           OR s.normalizedSynonym LIKE '%' || :normalizedQuery || '%'
        ORDER BY p.sortOrder ASC
        """
    )
    suspend fun searchRecordsOnce(normalizedQuery: String): List<PrayerRecordEntity>

    @Query("SELECT * FROM prayer_synonyms")
    suspend fun getAllSynonymsOnce(): List<PrayerSynonymEntity>

    @Query("SELECT * FROM database_meta")
    fun observeMeta(): Flow<List<DatabaseMetaEntity>>

    @Query("SELECT * FROM database_meta WHERE key = :key LIMIT 1")
    suspend fun getMetaOnce(key: String): DatabaseMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<PrayerRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSynonyms(synonyms: List<PrayerSynonymEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeta(meta: List<DatabaseMetaEntity>)

    @Query("DELETE FROM prayer_synonyms")
    suspend fun clearSynonyms()

    @Query("DELETE FROM prayer_records")
    suspend fun clearRecords()

    @Query("DELETE FROM database_meta")
    suspend fun clearMeta()

    @Transaction
    suspend fun replaceCatalog(
        records: List<PrayerRecordEntity>,
        synonyms: List<PrayerSynonymEntity>,
        meta: List<DatabaseMetaEntity>
    ) {
        clearSynonyms()
        clearRecords()
        clearMeta()
        insertRecords(records)
        insertSynonyms(synonyms)
        insertMeta(meta)
    }

    // User Prayer States
    @Query("SELECT * FROM user_prayer_states")
    fun observeAllUserStates(): Flow<List<UserPrayerStateEntity>>

    @Query("SELECT * FROM user_prayer_states")
    suspend fun getAllUserStatesOnce(): List<UserPrayerStateEntity>

    @Query("SELECT * FROM user_prayer_states WHERE prayerId = :prayerId LIMIT 1")
    fun observeUserState(prayerId: String): Flow<UserPrayerStateEntity?>

    @Query("SELECT * FROM user_prayer_states WHERE prayerId = :prayerId LIMIT 1")
    suspend fun getUserStateOnce(prayerId: String): UserPrayerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserState(state: UserPrayerStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUserStatesIgnore(states: List<UserPrayerStateEntity>)

    // Fired Alarm Logs
    @Query("SELECT EXISTS(SELECT 1 FROM fired_alarm_logs WHERE prayerId = :prayerId AND dateKey = :dateKey)")
    suspend fun hasAlarmFired(prayerId: String, dateKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun logFiredAlarm(entry: FiredAlarmLogEntity)

    @Query("DELETE FROM fired_alarm_logs WHERE firedAtMillis < :cutoffMillis")
    suspend fun pruneOldAlarmLogs(cutoffMillis: Long)
}
