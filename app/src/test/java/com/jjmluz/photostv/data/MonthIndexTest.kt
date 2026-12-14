package com.jjmluz.photostv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class MonthIndexTest {
    @Test
    fun mergeKeepsCachedHistoryAndSortsNewestFirst() {
        val cached = listOf(YearMonth.of(2024, 1), YearMonth.of(2023, 12))
        val found = listOf(YearMonth.of(2024, 2), YearMonth.of(2024, 1))
        assertEquals(
            listOf(YearMonth.of(2024, 2), YearMonth.of(2024, 1), YearMonth.of(2023, 12)),
            mergeTimelineMonths(found, cached),
        )
    }

    @Test
    fun scanContinuesUntilItCrossesOldestCachedMonth() {
        val oldest = YearMonth.of(2023, 12)
        assertFalse(crossedCachedMonthBoundary(listOf(YearMonth.of(2024, 1)), oldest))
        assertFalse(crossedCachedMonthBoundary(emptyList(), oldest))
        assertTrue(crossedCachedMonthBoundary(listOf(YearMonth.of(2024, 1), YearMonth.of(2023, 11)), oldest))
    }

    @Test
    fun missingCacheNeverProvidesAStopBoundary() {
        assertFalse(crossedCachedMonthBoundary(listOf(YearMonth.of(2024, 1)), null))
    }
}