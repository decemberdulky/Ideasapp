package com.ideasapp

import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.ScheduleFilter
import com.ideasapp.domain.model.WeekEndDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DateHorizonResolverTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    // Monday, Dec 28, 2026 at 08:00 AM
    private val now = LocalDateTime.of(2026, 12, 28, 8, 0)

    private fun toDate(millis: Long?): LocalDate {
        assertNotNull(millis)
        return Instant.ofEpochMilli(millis!!).atZone(zone).toLocalDate()
    }

    @Test
    fun resolvesNoneAsNull() {
        assertNull(DateHorizonResolver.resolveDueAtMillis(DateBucket.NONE, now = now, zoneId = zone))
    }

    @Test
    fun resolvesThisWeekSundayAndFriday() {
        val sunday = DateHorizonResolver.resolveDueAtMillis(
            DateBucket.THIS_WEEK, now = now, weekEndDay = WeekEndDay.SUNDAY, zoneId = zone
        )
        assertEquals(LocalDate.of(2027, 1, 3), toDate(sunday))

        val friday = DateHorizonResolver.resolveDueAtMillis(
            DateBucket.THIS_WEEK, now = now, weekEndDay = WeekEndDay.FRIDAY, zoneId = zone
        )
        assertEquals(LocalDate.of(2027, 1, 1), toDate(friday))
    }

    @Test
    fun resolvesMonthAndQuarterBoundariesAcrossYearEnd() {
        val thisMonth = DateHorizonResolver.resolveDueAtMillis(DateBucket.THIS_MONTH, now = now, zoneId = zone)
        assertEquals(LocalDate.of(2026, 12, 31), toDate(thisMonth))

        val nextMonth = DateHorizonResolver.resolveDueAtMillis(DateBucket.NEXT_MONTH, now = now, zoneId = zone)
        assertEquals(LocalDate.of(2027, 1, 1), toDate(nextMonth))

        val thisQuarter = DateHorizonResolver.resolveDueAtMillis(DateBucket.THIS_QUARTER, now = now, zoneId = zone)
        assertEquals(LocalDate.of(2026, 12, 31), toDate(thisQuarter))

        val nextQuarter = DateHorizonResolver.resolveDueAtMillis(DateBucket.NEXT_QUARTER, now = now, zoneId = zone)
        assertEquals(LocalDate.of(2027, 1, 1), toDate(nextQuarter))

        val afterNextQuarter = DateHorizonResolver.resolveDueAtMillis(DateBucket.AFTER_NEXT_QUARTER, now = now, zoneId = zone)
        assertEquals(LocalDate.of(2027, 4, 1), toDate(afterNextQuarter))
    }

    @Test
    fun overdueCheckSkipsDoneEntries() {
        val pastMillis = now.minusHours(2).atZone(zone).toInstant().toEpochMilli()
        val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
        assertTrue(DateHorizonResolver.isOverdue(EntryStatus.OPEN, pastMillis, nowMillis))
        assertFalse(DateHorizonResolver.isOverdue(EntryStatus.DONE, pastMillis, nowMillis))
    }

    @Test
    fun scheduleFilterMatchesNextQuarterAndAfterNextQuarter() {
        val nqMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.NEXT_QUARTER, now = now, zoneId = zone)
        val anqMillis = DateHorizonResolver.resolveDueAtMillis(DateBucket.AFTER_NEXT_QUARTER, now = now, zoneId = zone)

        assertTrue(
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.NEXT_QUARTER, EntryStatus.OPEN, DateBucket.NEXT_QUARTER, nqMillis, now, zone
            )
        )
        assertTrue(
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.AFTER_NEXT_QUARTER, EntryStatus.OPEN, DateBucket.AFTER_NEXT_QUARTER, anqMillis, now, zone
            )
        )
        assertFalse(
            DateHorizonResolver.matchesScheduleFilter(
                ScheduleFilter.TODAY, EntryStatus.OPEN, DateBucket.NEXT_QUARTER, nqMillis, now, zone
            )
        )
    }
}
