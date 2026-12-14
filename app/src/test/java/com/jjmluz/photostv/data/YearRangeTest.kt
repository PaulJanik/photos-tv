package com.jjmluz.photostv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class YearRangeTest {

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
    fun `includes local new year with the largest positive timezone offset`() {
        val range = YearRange(2025)
        val offset = 14L * 60 * 60 * 1000
        val localNewYear = LocalDate.of(2025, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val photo = item(localNewYear - offset, offset)

        assertTrue(range.contains(photo))
        assertTrue(photo.timestamp >= range.lowerTimestamp)
    }

    @Test
    fun `includes last local day with the largest negative timezone offset`() {
        val range = YearRange(2025)
        val offset = -14L * 60 * 60 * 1000
        val localEnd = LocalDate.of(2026, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() - 1
        val photo = item(localEnd - offset, offset)

        assertTrue(range.contains(photo))
        assertTrue(photo.timestamp < range.upperTimestamp)
    }

    @Test
    fun `excludes photos from adjacent local years`() {
        val range = YearRange(2025)
        val nextYear = LocalDate.of(2026, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val previousYear = LocalDate.of(2024, 12, 31).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

        assertFalse(range.contains(item(nextYear, 0)))
        assertFalse(range.contains(item(previousYear, 0)))
    }
}
