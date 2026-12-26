package com.example

import com.example.domain.util.MonthBoundaryHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.YearMonth

class MonthBoundaryHelperTest {

    private val colombo = MonthBoundaryHelper.COLOMBO_ZONE // UTC+05:30

    @Test
    fun `asia colombo midnight boundary separates november and december accurately`() {
        val nov = YearMonth.of(2026, 11)
        val dec = YearMonth.of(2026, 12)

        // 2026-11-30 23:59:59.999 +05:30 == 2026-11-30T18:29:59.999Z
        val lastMsNov = Instant.parse("2026-11-30T18:29:59.999Z").toEpochMilli()
        // 2026-12-01 00:00:00.000 +05:30 == 2026-11-30T18:30:00.000Z
        val firstMsDec = Instant.parse("2026-11-30T18:30:00.000Z").toEpochMilli()

        assertTrue(MonthBoundaryHelper.isInMonth(lastMsNov, nov, colombo))
        assertFalse(MonthBoundaryHelper.isInMonth(lastMsNov, dec, colombo))

        assertFalse(MonthBoundaryHelper.isInMonth(firstMsDec, nov, colombo))
        assertTrue(MonthBoundaryHelper.isInMonth(firstMsDec, dec, colombo))
    }
}
