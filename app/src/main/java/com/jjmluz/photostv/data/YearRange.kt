package com.jjmluz.photostv.data

import java.time.LocalDate
import java.time.ZoneOffset

/**
 * UTC paging bounds for one local calendar year.
 *
 * Google Photos orders the timeline by UTC capture time, while the app displays the
 * wall-clock time using each item's timezone offset. Padding both ends by 14 hours
 * ensures every possible civil-time offset is included; [contains] then applies the
 * exact local-year test.
 */
data class YearRange(val year: Int) {
    init {
        require(year in 1..9998) { "Year must be between 1 and 9998" }
    }

    val lowerTimestamp: Long =
        LocalDate.of(year, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() - MAX_OFFSET_MS

    val upperTimestamp: Long =
        LocalDate.of(year + 1, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + MAX_OFFSET_MS

    fun contains(item: MediaItem): Boolean = item.localDateTime.year == year

    /** Once UTC paging passes this point, no later page can contain this local year. */
    fun isBeforeRange(item: MediaItem): Boolean = item.timestamp < lowerTimestamp

    private companion object {
        const val MAX_OFFSET_MS = 14L * 60 * 60 * 1000
    }
}
