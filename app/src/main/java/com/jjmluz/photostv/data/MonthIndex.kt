package com.jjmluz.photostv.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.YearMonth

/**
 * Cached month index for the timeline. Initial scans use the ordinary paged library feed.
 * Later launches stop once the newest-first feed crosses the oldest month in the complete cache.
 */
class MonthIndex(context: Context, private val api: PhotosApi, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("timeline", Context.MODE_PRIVATE)
    private val _months = MutableStateFlow(emptyList<YearMonth>())
    val months: StateFlow<List<YearMonth>> = _months.asStateFlow()
    private var job: Job? = null
    private var key = "months"

    /** A manual refresh requests a full rescan; ordinary launches use the cached boundary. */
    fun refresh(account: String?, fullScan: Boolean = false) {
        job?.cancel()
        key = account?.let { "months:$it" } ?: "months"
        _months.value = cached()
        job = scope.launch {
            val cached = _months.value
            val oldestCached = cached.minOrNull()
            val scanAll = fullScan || oldestCached == null
            val found = linkedSetOf<YearMonth>()
            val seenPageTokens = hashSetOf<String>()
            var pageId: String? = null
            var pageCount = 0
            try {
                while (true) {
                    val page = api.timeline(pageId)
                    pageCount++
                    val pageMonths = page.items.map { YearMonth.from(it.localDateTime) }
                    if (scanAll) found.addAll(pageMonths)
                    else found.addAll(pageMonths.filter { it >= oldestCached!! })
                    _months.value = mergeTimelineMonths(found, if (scanAll) emptyList() else cached)
                    if (!scanAll && crossedCachedMonthBoundary(pageMonths, oldestCached)) break
                    val next = page.nextPageId ?: break
                    if (!seenPageTokens.add(next)) throw IOException("Timeline month scan stopped: repeated page token")
                    pageId = next
                }
                val result = if (scanAll) found.sortedDescending() else mergeTimelineMonths(found, cached)
                _months.value = result
                prefs.edit().putString(key, result.joinToString(",")).apply()
                Log.i("PhotosTV", "Timeline: ${result.size} months across $pageCount pages (fullScan=$scanAll)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PhotosTV", "Timeline month scan failed after $pageCount pages (${found.size} months found)", e)
                if (found.isNotEmpty()) _months.value = mergeTimelineMonths(found, cached)
            }
        }
    }

    fun clear() {
        job?.cancel()
        _months.value = emptyList()
        prefs.edit().remove(key).apply()
    }

    private fun cached(): List<YearMonth> =
        prefs.getString(key, null)?.split(",")?.mapNotNull { runCatching { YearMonth.parse(it) }.getOrNull() }.orEmpty()
}

internal fun mergeTimelineMonths(found: Collection<YearMonth>, cached: Collection<YearMonth>): List<YearMonth> =
    (found + cached).distinct().sortedDescending()

internal fun crossedCachedMonthBoundary(pageMonths: Collection<YearMonth>, oldestCached: YearMonth?): Boolean =
    oldestCached != null && pageMonths.any { it < oldestCached }