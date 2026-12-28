package com.ideasapp

import com.ideasapp.domain.classifier.NaturalDateParser
import com.ideasapp.domain.model.DateBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NaturalDateParserTest {

    private val now = LocalDateTime.of(2026, 12, 28, 10, 0)

    @Test
    fun parsesRelativeHorizonsProperly() {
        assertEquals(DateBucket.AFTER_NEXT_QUARTER, NaturalDateParser.parse("redesign site after next quarter", now).bucket)
        assertEquals(DateBucket.NEXT_QUARTER, NaturalDateParser.parse("launch campaign next quarter", now).bucket)
        assertEquals(DateBucket.THIS_QUARTER, NaturalDateParser.parse("close books this quarter", now).bucket)
        assertEquals(DateBucket.NEXT_MONTH, NaturalDateParser.parse("renew domain next month", now).bucket)
        assertEquals(DateBucket.THIS_MONTH, NaturalDateParser.parse("pay bills this month", now).bucket)
        assertEquals(DateBucket.NEXT_WEEK, NaturalDateParser.parse("review metrics next week", now).bucket)
        assertEquals(DateBucket.THIS_WEEK, NaturalDateParser.parse("ship feature this week", now).bucket)
        assertEquals(DateBucket.TOMORROW, NaturalDateParser.parse("call vendor tomorrow", now).bucket)
        assertEquals(DateBucket.TODAY, NaturalDateParser.parse("send update today", now).bucket)
    }

    @Test
    fun parsesAfterNextQuarterBeforeNextQuarter() {
        val parsed = NaturalDateParser.parse("Plan hiring after next quarter", now)
        assertEquals(DateBucket.AFTER_NEXT_QUARTER, parsed.bucket)
        assertNotNull(parsed.dueAtMillis)
    }

    @Test
    fun parsesExplicitDatesAndTimes() {
        val tomorrowAt5 = NaturalDateParser.parse("Call Rahul tomorrow at 5 pm", now)
        assertEquals(DateBucket.TOMORROW, tomorrowAt5.bucket)
        assertEquals(17, tomorrowAt5.exactDateTime?.hour)

        val jan15 = NaturalDateParser.parse("Submit tax form on 15 Jan", now)
        assertEquals(DateBucket.EXACT, jan15.bucket)
        assertEquals(LocalDate.of(2027, 1, 15), jan15.exactDateTime?.toLocalDate())

        val iso = NaturalDateParser.parse("Audit server 2027-02-20 at 9:30 am", now)
        assertEquals(DateBucket.EXACT, iso.bucket)
        assertEquals(LocalDate.of(2027, 2, 20), iso.exactDateTime?.toLocalDate())
        assertEquals(9, iso.exactDateTime?.hour)
        assertEquals(30, iso.exactDateTime?.minute)
    }

    @Test
    fun returnsNoneWhenNoDateMentioned() {
        val parsed = NaturalDateParser.parse("New idea for dark mode colors", now)
        assertEquals(DateBucket.NONE, parsed.bucket)
        assertNull(parsed.dueAtMillis)
    }
}
