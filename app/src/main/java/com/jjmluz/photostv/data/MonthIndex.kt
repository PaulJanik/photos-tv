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
 * The months that have photos, newest first, for the timeline's month picker.
 *
 * Build the index from the same ordinary, paged library feed used by the photo grid.
 * Date-seek requests are deliberately not used here: Google Photos can return an empty
 * result for a date seek even while the unfiltered library feed contains photos.
 * The result is cached between launches, per account.
 */
class MonthIndex(context: Context, private val api: PhotosApi, private val scope: CoroutineScope) {

    private val prefs = context.getSharedPreferences("timeline", Context.MODE_PRIVATE)
    private val _months = MutableStateFlow(emptyList<YearMonth>())
    val months: StateFlow<List<YearMonth>> = _months.asStateFlow()
    private var job: Job? = null
    private var key = "months"

    /** Rescans the library of [account] (null when it isn't known), showing its cached months meanwhile. */
    fun refresh(account: String?) {
        job?.cancel()
        key = account?.let { "months:$it" } ?: "months"
        _months.value = cached()
        job = scope.launch {
            val cached = _months.value
            val found = linkedSetOf<YearMonth>()
            val seenPageTokens = hashSetOf<String>()
            var pageId: String? = null
            var pageCount = 0
            try {
                while (true) {
                    val page = api.timeline(pageId)
                    pageCount++
                    page.items.forEach { found += YearMonth.from(it.localDateTime) }

                    // Keep the panel populated while the full history is being scanned.
                    _months.value = (found + cached).distinct().sortedDescending()

                    val next = page.nextPageId ?: break
                    if (!seenPageTokens.add(next)) {
                        throw IOException("Timeline month scan stopped: repeated page token")
                    }
                    pageId = next
                }

                val result = found.sortedDescending()
                _months.value = result
                prefs.edit().putString(key, result.joinToString(",")).apply()
                Log.i("PhotosTV", "Timeline: ${result.size} months with photos across $pageCount pages")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PhotosTV", "Timeline month scan failed after $pageCount pages (${found.size} months found)", e)
                // Do not replace a previously useful cache with an incomplete scan.
                if (found.isNotEmpty()) _months.value = (found + cached).distinct().sortedDescending()
            }
        }
    }

    /** Forgets the months of the account last refreshed. */
    fun clear() {
        job?.cancel()
        _months.value = emptyList()
        prefs.edit().remove(key).apply()
    }

    private fun cached(): List<YearMonth> =
        prefs.getString(key, null)?.split(",")?.mapNotNull { runCatching { YearMonth.parse(it) }.getOrNull() }.orEmpty()
}
