package com.ideasapp.domain.classifier

import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.WeekEndDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

data class ParsedDateResult(
    val bucket: DateBucket,
    val exactDateTime: LocalDateTime? = null,
    val dueAtMillis: Long? = null,
    val matchedPhrase: String? = null
)

/**
 * Pure-Kotlin offline English natural date & horizon parser.
 * Supports: today, tomorrow, this week, next week, this month, next month,
 * this quarter, next quarter, after next quarter, weekdays, explicit dates
 * ("15 Jan", "Jan 15", "2027-01-20"), and times ("at 5 pm", "at 9:30 am", "evening").
 */
object NaturalDateParser {

    private val monthMap = mapOf(
        "jan" to Month.JANUARY, "january" to Month.JANUARY,
        "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
        "mar" to Month.MARCH, "march" to Month.MARCH,
        "apr" to Month.APRIL, "april" to Month.APRIL,
        "may" to Month.MAY,
        "jun" to Month.JUNE, "june" to Month.JUNE,
        "jul" to Month.JULY, "july" to Month.JULY,
        "aug" to Month.AUGUST, "august" to Month.AUGUST,
        "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
        "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
        "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
        "dec" to Month.DECEMBER, "december" to Month.DECEMBER
    )

    private val weekdayMap = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY
    )

    private val isoDateRegex = Regex("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b")
    private val dayMonthRegex = Regex("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\\s+(\\d{4}))?\\b")
    private val monthDayRegex = Regex("\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s+(\\d{4}))?\\b")
    private val inNDaysRegex = Regex("\\bin\\s+(\\d{1,3})\\s+(day|days|week|weeks|month|months)\\b")
    private val timeRegex = Regex("\\b(?:at|by)?\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)\\b")
    private val weekdayRegex = Regex("\\b(next\\s+|this\\s+|on\\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b")

    fun parse(
        input: String,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY
    ): ParsedDateResult {
        val lower = input.lowercase()
        val parsedTime = parseTime(lower)
        val defaultTime = LocalTime.of(defaultReminderHour.coerceIn(0, 23), 0)
        val today = now.toLocalDate()

        // 1. Order matters: check longer horizon phrases FIRST!
        val horizonChecks: List<Pair<Regex, DateBucket>> = listOf(
            Regex("\\b(after next quarter|quarter after next|beyond next quarter|next to next quarter|two quarters from now)\\b") to DateBucket.AFTER_NEXT_QUARTER,
            Regex("\\b(next quarter|upcoming quarter|following quarter)\\b") to DateBucket.NEXT_QUARTER,
            Regex("\\b(this quarter|end of quarter|end of the quarter|current quarter)\\b") to DateBucket.THIS_QUARTER,
            Regex("\\b(next month|coming month|following month)\\b") to DateBucket.NEXT_MONTH,
            Regex("\\b(this month|end of month|end of the month|current month)\\b") to DateBucket.THIS_MONTH,
            Regex("\\b(next week|coming week|following week)\\b") to DateBucket.NEXT_WEEK,
            Regex("\\b(this week|end of week|end of the week|by weekend|this weekend)\\b") to DateBucket.THIS_WEEK,
            Regex("\\b(tomorrow|tmrw|tmr)\\b") to DateBucket.TOMORROW,
            Regex("\\b(today|tonight|this evening|this afternoon|this morning)\\b") to DateBucket.TODAY
        )

        for ((regex, bucket) in horizonChecks) {
            val match = regex.find(lower)
            if (match != null) {
                val exactDt = when (bucket) {
                    DateBucket.TODAY -> {
                        val t = parsedTime ?: when {
                            match.value.contains("evening") || match.value.contains("tonight") -> LocalTime.of(19, 0)
                            match.value.contains("afternoon") -> LocalTime.of(15, 0)
                            else -> null
                        }
                        t?.let { today.atTime(it) }
                    }
                    DateBucket.TOMORROW -> {
                        val t = parsedTime ?: when {
                            lower.contains("tomorrow evening") || lower.contains("tomorrow night") -> LocalTime.of(19, 0)
                            lower.contains("tomorrow afternoon") -> LocalTime.of(15, 0)
                            else -> defaultTime
                        }
                        today.plusDays(1).atTime(t)
                    }
                    else -> null
                }
                val millis = DateHorizonResolver.resolveDueAtMillis(
                    bucket = bucket,
                    exactDateTime = exactDt,
                    now = now,
                    defaultReminderHour = defaultReminderHour,
                    weekEndDay = weekEndDay
                )
                return ParsedDateResult(bucket, exactDt, millis, match.value)
            }
        }

        // 2. ISO date yyyy-MM-dd
        isoDateRegex.find(lower)?.let { m ->
            val date = runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()
            if (date != null) {
                val dt = date.atTime(parsedTime ?: defaultTime)
                return ParsedDateResult(
                    bucket = DateBucket.EXACT,
                    exactDateTime = dt,
                    dueAtMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.EXACT, dt, now, defaultReminderHour, weekEndDay),
                    matchedPhrase = m.value
                )
            }
        }

        // 3. "15 jan" / "15th january 2027"
        dayMonthRegex.find(lower)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = monthMap[m.groupValues[2]]
            val explicitYear = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && day in 1..31) {
                val date = buildNextValidDate(today, month, day, explicitYear)
                if (date != null) {
                    val dt = date.atTime(parsedTime ?: defaultTime)
                    return ParsedDateResult(
                        bucket = DateBucket.EXACT,
                        exactDateTime = dt,
                        dueAtMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.EXACT, dt, now, defaultReminderHour, weekEndDay),
                        matchedPhrase = m.value
                    )
                }
            }
        }

        // 4. "jan 15" / "january 15th, 2027"
        monthDayRegex.find(lower)?.let { m ->
            val month = monthMap[m.groupValues[1]]
            val day = m.groupValues[2].toIntOrNull()
            val explicitYear = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && day in 1..31) {
                val date = buildNextValidDate(today, month, day, explicitYear)
                if (date != null) {
                    val dt = date.atTime(parsedTime ?: defaultTime)
                    return ParsedDateResult(
                        bucket = DateBucket.EXACT,
                        exactDateTime = dt,
                        dueAtMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.EXACT, dt, now, defaultReminderHour, weekEndDay),
                        matchedPhrase = m.value
                    )
                }
            }
        }

        // 5. "in N days/weeks/months"
        inNDaysRegex.find(lower)?.let { m ->
            val amount = m.groupValues[1].toLongOrNull()
            val unit = m.groupValues[2]
            if (amount != null && amount > 0) {
                val date = when {
                    unit.startsWith("day") -> today.plusDays(amount)
                    unit.startsWith("week") -> today.plusWeeks(amount)
                    else -> today.plusMonths(amount)
                }
                val dt = date.atTime(parsedTime ?: defaultTime)
                return ParsedDateResult(
                    bucket = DateBucket.EXACT,
                    exactDateTime = dt,
                    dueAtMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.EXACT, dt, now, defaultReminderHour, weekEndDay),
                    matchedPhrase = m.value
                )
            }
        }

        // 6. Weekday ("next monday", "on friday")
        weekdayRegex.find(lower)?.let { m ->
            val qualifier = m.groupValues[1].trim()
            val dow = weekdayMap[m.groupValues[2]]
            if (dow != null) {
                val date = if (qualifier == "next") {
                    val candidate = today.with(TemporalAdjusters.next(dow))
                    if (java.time.temporal.ChronoUnit.DAYS.between(today, candidate) <= 2) {
                        candidate.plusWeeks(1)
                    } else candidate
                } else {
                    today.with(TemporalAdjusters.nextOrSame(dow))
                }
                val dt = date.atTime(parsedTime ?: defaultTime)
                return ParsedDateResult(
                    bucket = DateBucket.EXACT,
                    exactDateTime = dt,
                    dueAtMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.EXACT, dt, now, defaultReminderHour, weekEndDay),
                    matchedPhrase = m.value
                )
            }
        }

        // 7. Standalone time ("at 5 pm") -> Today (or tomorrow if already passed)
        if (parsedTime != null) {
            val candidate = today.atTime(parsedTime)
            val dt = if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
            val bucket = if (dt.toLocalDate() == today) DateBucket.TODAY else DateBucket.TOMORROW
            return ParsedDateResult(
                bucket = bucket,
                exactDateTime = dt,
                dueAtMillis = DateHorizonResolver.resolveDueAtMillis(bucket, dt, now, defaultReminderHour, weekEndDay),
                matchedPhrase = dt.toLocalTime().toString()
            )
        }

        // 8. Soft long-term cues
        if (Regex("\\b(long term|someday|later this year|far future)\\b").containsMatchIn(lower)) {
            val millis = DateHorizonResolver.resolveDueAtMillis(
                DateBucket.AFTER_NEXT_QUARTER, null, now, defaultReminderHour, weekEndDay
            )
            return ParsedDateResult(DateBucket.AFTER_NEXT_QUARTER, null, millis, "long term")
        }

        return ParsedDateResult(DateBucket.NONE, null, null, null)
    }

    private fun parseTime(lower: String): LocalTime? {
        val m = timeRegex.find(lower) ?: return null
        val rawHour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        val meridiem = m.groupValues[3].replace(".", "")
        if (rawHour !in 1..12 || minute !in 0..59) return null
        val hour24 = when {
            meridiem == "am" && rawHour == 12 -> 0
            meridiem == "pm" && rawHour < 12 -> rawHour + 12
            else -> rawHour
        }
        return LocalTime.of(hour24, minute)
    }

    private fun buildNextValidDate(today: LocalDate, month: Month, day: Int, explicitYear: Int?): LocalDate? {
        val year = explicitYear ?: today.year
        val candidate = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return if (explicitYear == null && candidate.isBefore(today)) {
            runCatching { LocalDate.of(year + 1, month, day) }.getOrNull()
        } else {
            candidate
        }
    }
}
