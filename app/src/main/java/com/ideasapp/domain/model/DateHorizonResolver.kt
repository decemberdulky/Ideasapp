package com.ideasapp.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateHorizonResolver {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val shortDateYearFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun resolveDueAtMillis(
        bucket: DateBucket,
        exactDateTime: LocalDateTime? = null,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val defaultTime = LocalTime.of(defaultReminderHour.coerceIn(0, 23), 0)
        val today = now.toLocalDate()

        val target: LocalDateTime? = when (bucket) {
            DateBucket.NONE -> null
            DateBucket.EXACT -> exactDateTime ?: today.atTime(defaultTime)
            DateBucket.TODAY -> {
                if (exactDateTime != null) {
                    exactDateTime
                } else {
                    val nineAm = today.atTime(defaultTime)
                    if (nineAm.isAfter(now)) {
                        nineAm
                    } else {
                        val nextHour = now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                        if (nextHour.toLocalDate() == today) nextHour else today.atTime(23, 30)
                    }
                }
            }
            DateBucket.TOMORROW -> today.plusDays(1).atTime(exactDateTime?.toLocalTime() ?: defaultTime)
            DateBucket.THIS_WEEK -> {
                val endDay = if (weekEndDay == WeekEndDay.FRIDAY) DayOfWeek.FRIDAY else DayOfWeek.SUNDAY
                val endDate = today.with(TemporalAdjusters.nextOrSame(endDay))
                endDate.atTime(defaultTime)
            }
            DateBucket.NEXT_WEEK -> {
                val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                nextMonday.atTime(defaultTime)
            }
            DateBucket.THIS_MONTH -> {
                val endOfMonth = today.with(TemporalAdjusters.lastDayOfMonth())
                endOfMonth.atTime(defaultTime)
            }
            DateBucket.NEXT_MONTH -> {
                val firstOfNextMonth = today.plusMonths(1).withDayOfMonth(1)
                firstOfNextMonth.atTime(defaultTime)
            }
            DateBucket.THIS_QUARTER -> {
                val endOfQuarter = endOfQuarter(today)
                endOfQuarter.atTime(defaultTime)
            }
            DateBucket.NEXT_QUARTER -> {
                val startOfNextQuarter = startOfNextQuarter(today)
                startOfNextQuarter.atTime(defaultTime)
            }
            DateBucket.AFTER_NEXT_QUARTER -> {
                val startOfQuarterAfterNext = startOfNextQuarter(startOfNextQuarter(today))
                startOfQuarterAfterNext.atTime(defaultTime)
            }
        }

        return target?.atZone(zoneId)?.toInstant()?.toEpochMilli()
    }

    fun startOfNextQuarter(date: LocalDate): LocalDate {
        val currentQuarter = (date.monthValue - 1) / 3 // 0..3
        val nextQuarterMonth = ((currentQuarter + 1) % 4) * 3 + 1
        val year = if (currentQuarter == 3) date.year + 1 else date.year
        return LocalDate.of(year, nextQuarterMonth, 1)
    }

    fun endOfQuarter(date: LocalDate): LocalDate {
        return startOfNextQuarter(date).minusDays(1)
    }

    fun formatDateBadge(
        bucket: DateBucket,
        dueAtMillis: Long?,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (bucket == DateBucket.NONE || dueAtMillis == null) return "No Date"
        val dt = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId).toLocalDateTime()
        val dateStr = if (dt.year != now.year) {
            dt.format(shortDateYearFormatter)
        } else {
            dt.format(shortDateFormatter)
        }
        val showTime = bucket == DateBucket.EXACT ||
            (bucket == DateBucket.TODAY && (dt.hour != 9 || dt.minute != 0))
        val timePart = if (showTime) " · ${dt.format(timeFormatter)}" else ""

        return when (bucket) {
            DateBucket.NONE -> "No Date"
            DateBucket.EXACT -> "$dateStr$timePart"
            DateBucket.TODAY -> "Today$timePart"
            DateBucket.TOMORROW -> "Tomorrow · $dateStr"
            DateBucket.THIS_WEEK -> "This Week · $dateStr"
            DateBucket.NEXT_WEEK -> "Next Week · $dateStr"
            DateBucket.THIS_MONTH -> "This Month · $dateStr"
            DateBucket.NEXT_MONTH -> "Next Month · $dateStr"
            DateBucket.THIS_QUARTER -> "This Quarter · $dateStr"
            DateBucket.NEXT_QUARTER -> "Next Quarter · $dateStr"
            DateBucket.AFTER_NEXT_QUARTER -> "After Next Qtr · $dateStr"
        }
    }

    fun isOverdue(
        status: EntryStatus,
        dueAtMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return status == EntryStatus.OPEN && dueAtMillis != null && dueAtMillis < nowMillis
    }

    fun matchesScheduleFilter(
        filter: ScheduleFilter,
        status: EntryStatus,
        bucket: DateBucket,
        dueAtMillis: Long?,
        now: LocalDateTime = LocalDateTime.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (filter == ScheduleFilter.ALL) return status != EntryStatus.ARCHIVED
        if (status == EntryStatus.ARCHIVED) return false

        val nowMillis = now.atZone(zoneId).toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val dt = dueAtMillis?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }

        return when (filter) {
            ScheduleFilter.ALL -> true
            ScheduleFilter.OVERDUE -> isOverdue(status, dueAtMillis, nowMillis)
            ScheduleFilter.NO_DATE -> dueAtMillis == null || bucket == DateBucket.NONE
            ScheduleFilter.TODAY -> dt == today || bucket == DateBucket.TODAY
            ScheduleFilter.TOMORROW -> dt == today.plusDays(1) || bucket == DateBucket.TOMORROW
            ScheduleFilter.THIS_WEEK -> {
                val endOfWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                bucket == DateBucket.THIS_WEEK || (dt != null && !dt.isBefore(today) && !dt.isAfter(endOfWeek))
            }
            ScheduleFilter.NEXT_WEEK -> {
                val startNext = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                val endNext = startNext.plusDays(6)
                bucket == DateBucket.NEXT_WEEK || (dt != null && !dt.isBefore(startNext) && !dt.isAfter(endNext))
            }
            ScheduleFilter.THIS_MONTH -> {
                bucket == DateBucket.THIS_MONTH ||
                    (dt != null && dt.year == today.year && dt.month == today.month)
            }
            ScheduleFilter.NEXT_MONTH -> {
                val nm = today.plusMonths(1)
                bucket == DateBucket.NEXT_MONTH ||
                    (dt != null && dt.year == nm.year && dt.month == nm.month)
            }
            ScheduleFilter.THIS_QUARTER -> {
                val endQ = endOfQuarter(today)
                bucket == DateBucket.THIS_QUARTER || (dt != null && !dt.isBefore(today) && !dt.isAfter(endQ))
            }
            ScheduleFilter.NEXT_QUARTER -> {
                val startNQ = startOfNextQuarter(today)
                val endNQ = endOfQuarter(startNQ)
                bucket == DateBucket.NEXT_QUARTER || (dt != null && !dt.isBefore(startNQ) && !dt.isAfter(endNQ))
            }
            ScheduleFilter.AFTER_NEXT_QUARTER -> {
                val startANQ = startOfNextQuarter(startOfNextQuarter(today))
                bucket == DateBucket.AFTER_NEXT_QUARTER || (dt != null && !dt.isBefore(startANQ))
            }
        }
    }

    fun toLocalDateTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDateTime()

    fun quarterLabel(date: LocalDate): String {
        val q = (date.monthValue - 1) / 3 + 1
        return "Q$q ${date.year}"
    }
}
