package com.jjmluz.photostv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class MonthRangeTest {

    private fun item(timestamp: Long, offset: Long) = MediaItem(
        key = "$timestamp",
        baseUrl = "https://example.invalid/photo",
        width = 1,
        height = 1,
        timestamp = timestamp,
        timezoneOffsetMs = offset,
        durationMs = null,
    )

    @Test
    fun `includes first local day with largest positive timezone offset`() {
        val month = YearMonth.of(2025, 1)
        val range = MonthRange(month)
        val offset = 14L * 60 * 60 * 1000
        val localStart = LocalDate.of(2025, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val photo = item(localStart - offset, offset)

        assertTrue(range.contains(photo))
        assertTrue(photo.timestamp >= range.lowerTimestamp)
    }

    @Test
    fun `includes last local day with largest negative timezone offset`() {
        val month = YearMonth.of(2025, 1)
        val range = MonthRange(month)
        val offset = -14L * 60 * 60 * 1000
        val localEnd = LocalDate.of(2025, 2, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() - 1
        val photo = item(localEnd - offset, offset)

        assertTrue(range.contains(photo))
        assertTrue(photo.timestamp < range.upperTimestamp)
    }

    @Test
    fun `excludes photos from adjacent months`() {
        val range = MonthRange(YearMonth.of(2025, 1))
        val before = LocalDate.of(2024, 12, 31).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val after = LocalDate.of(2025, 2, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

        assertFalse(range.contains(item(before, 0)))
        assertFalse(range.contains(item(after, 0)))
    }
}
