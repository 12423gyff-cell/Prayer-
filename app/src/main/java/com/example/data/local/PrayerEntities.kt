package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "prayer_records")
data class PrayerRecordEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
    val category: String,
    val categoryLabel: String,
    val recordType: String,
    val rulingStatus: String,
    val rulingLabel: String,
    val rakahs: String,
    val shortSummary: String,
    val performanceTime: String,
    val bestTime: String,
    val evidenceSummary: String,
    val source: String,
    val reference: String,
    val grade: String,
    val howToPerform: String,
    val scheduleCapability: String,
    val defaultRuleType: String,
    val linkedFardKey: String,
    val defaultOffsetMinutes: Int,
    val alternativeNamesJson: String,
    val relatedIdsJson: String,
    val fiqhNotes: String,
    val additionalEvidences: String,
    val extraFieldsJson: String,
    val sortOrder: Int
)

@Entity(
    tableName = "prayer_synonyms",
    indices = [Index(value = ["normalizedSynonym"]), Index(value = ["prayerId"])],
    foreignKeys = [
        ForeignKey(
            entity = PrayerRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["prayerId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PrayerSynonymEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val synonym: String,
    val normalizedSynonym: String,
    val prayerId: String
)

/**
 * Preserves top-level JSON metadata verbatim:
 * core_sources, record_type_guide, status_legend, ai_answer_contract, schema_version, source_note.
 */
@Entity(tableName = "database_meta")
data class DatabaseMetaEntity(
    @PrimaryKey val key: String,
    val jsonValue: String
)

/**
 * Strictly separates the 3 user states per prayer:
 * 1) isInMyList: whether the user added the prayer to "My List" (قائمتي)
 * 2) isReminderEnabled: whether reminders are turned ON for this prayer
 * 3) isScheduled + lastScheduledTriggerMillis: actual AlarmManager scheduling state
 */
@Entity(tableName = "user_prayer_states")
data class UserPrayerStateEntity(
    @PrimaryKey val prayerId: String,
    val isInMyList: Boolean = false,
    val isReminderEnabled: Boolean = false,
    val reminderRuleType: String = "MANUAL_ONLY",
    val linkedFardKey: String = "",
    val offsetMinutes: Int = 0,
    val fixedHour: Int = 9,
    val fixedMinute: Int = 0,
    val selectedAudioId: String = "",
    val isScheduled: Boolean = false,
    val lastScheduledTriggerMillis: Long = 0L
)

/**
 * Tracks fired alarms per (prayerId, dateKey) to guarantee no duplicate firing on the same day.
 */
@Entity(
    tableName = "fired_alarm_logs",
    primaryKeys = ["prayerId", "dateKey"]
)
data class FiredAlarmLogEntity(
    val prayerId: String,
    val dateKey: String,
    val firedAtMillis: Long
)
