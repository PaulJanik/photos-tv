package com.jjmluz.photostv.data

import java.time.YearMonth
import java.time.ZoneOffset

/**
 * UTC paging bounds for one local calendar month.
 *
 * The timeline is ordered by UTC capture time, while month membership is determined
 * from the photo's local capture date. A 14-hour margin includes every civil timezone.
 */
data class MonthRange(val month: YearMonth) {
    val lowerTimestamp: Long =
        month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() - MAX_OFFSET_MS

    val upperTimestamp: Long =
        month.plusMonths(1).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + MAX_OFFSET_MS

    fun contains(item: MediaItem): Boolean =
        item.localDateTime.year == month.year && item.localDateTime.month == month.month

    /** Once UTC paging passes this point, no later page can contain this local month. */
    fun isBeforeRange(item: MediaItem): Boolean = item.timestamp < lowerTimestamp

    private companion object {
        const val MAX_OFFSET_MS = 14L * 60 * 60 * 1000
    }
}
