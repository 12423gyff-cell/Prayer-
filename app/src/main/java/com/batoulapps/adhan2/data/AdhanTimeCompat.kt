package com.batoulapps.adhan2.data

import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Lightweight pure-JVM UTC calendar/instant compatibility layer for Batoul Apps adhan2,
 * avoiding external kotlinx-datetime dependencies while keeping all astronomical equations
 * 100% verbatim and offline-safe across Android API 24+.
 */
enum class DateTimeUnit {
    SECOND,
    MINUTE,
    HOUR,
    DAY
}

data class MonthRef(val number: Int)

class TimeZone private constructor(internal val javaTimeZone: java.util.TimeZone) {
    companion object {
        val UTC: TimeZone = TimeZone(java.util.TimeZone.getTimeZone("UTC"))
        fun currentSystemDefault(): TimeZone = TimeZone(java.util.TimeZone.getDefault())
    }
}

data class Instant(private val epochMillis: Long) : Comparable<Instant> {
    fun toEpochMilliseconds(): Long = epochMillis

    fun plus(amount: Int, unit: DateTimeUnit, @Suppress("UNUSED_PARAMETER") timeZone: TimeZone): Instant {
        val deltaMillis = when (unit) {
            DateTimeUnit.SECOND -> amount.toLong() * 1_000L
            DateTimeUnit.MINUTE -> amount.toLong() * 60_000L
            DateTimeUnit.HOUR -> amount.toLong() * 3_600_000L
            DateTimeUnit.DAY -> amount.toLong() * 86_400_000L
        }
        return Instant(epochMillis + deltaMillis)
    }

    fun toLocalDateTime(timeZone: TimeZone): LocalDateTime {
        val cal = GregorianCalendar(timeZone.javaTimeZone).apply {
            timeInMillis = epochMillis
        }
        return LocalDateTime(
            year = cal.get(Calendar.YEAR),
            month = MonthRef(cal.get(Calendar.MONTH) + 1),
            day = cal.get(Calendar.DAY_OF_MONTH),
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            second = cal.get(Calendar.SECOND)
        )
    }

    override fun compareTo(other: Instant): Int = epochMillis.compareTo(other.epochMillis)

    companion object {
        fun fromEpochMilliseconds(epochMilliseconds: Long): Instant = Instant(epochMilliseconds)
    }
}

data class LocalDateTime(
    val year: Int,
    val month: MonthRef,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int
) {
    constructor(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int
    ) : this(year, MonthRef(month), day, hour, minute, second)

    val dayOfYear: Int
        get() {
            val cal = GregorianCalendar(TimeZone.UTC.javaTimeZone).apply {
                clear()
                set(year, month.number - 1, day, 0, 0, 0)
            }
            return cal.get(Calendar.DAY_OF_YEAR)
        }

    fun toInstant(timeZone: TimeZone): Instant {
        val cal = GregorianCalendar(timeZone.javaTimeZone).apply {
            clear()
            set(year, month.number - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }
        return Instant(cal.timeInMillis)
    }
}
