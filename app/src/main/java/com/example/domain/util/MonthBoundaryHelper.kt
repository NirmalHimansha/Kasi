package com.example.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TimeRangeMillis(
    val startInclusive: Long,
    val endExclusive: Long
)

object MonthBoundaryHelper {

    val COLOMBO_ZONE: ZoneId = ZoneId.of("Asia/Colombo")
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val fullDateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun currentYearMonth(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): YearMonth = Instant.ofEpochMilli(nowMillis).atZone(zoneId).let { YearMonth.from(it) }

    fun monthRange(yearMonth: YearMonth, zoneId: ZoneId = ZoneId.systemDefault()): TimeRangeMillis {
        val start = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return TimeRangeMillis(startInclusive = start, endExclusive = end)
    }

    fun isInMonth(
        timestampMillis: Long,
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val range = monthRange(yearMonth, zoneId)
        return timestampMillis >= range.startInclusive && timestampMillis < range.endExclusive
    }

    fun localDateOf(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()

    fun formatMonthLabel(yearMonth: YearMonth): String = yearMonth.format(monthFormatter)

    fun formatDayHeader(
        date: LocalDate,
        today: LocalDate = LocalDate.now()
    ): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(shortDateFormatter)
    }

    fun formatDateTime(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).format(fullDateTimeFormatter)

    fun formatTime(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).format(timeFormatter)
}
