package com.jjmluz.photostv.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/** A Jamendo track. Most are CC BY, so the artist is credited on screen while it plays. */
data class Track(val title: String, val artist: String, val audioUrl: String)

/**
 * Jamendo's catalogue of Creative Commons music (developer.jamendo.com/v3.0), streamed rather
 * than bundled. Free for non-commercial apps, with a client id from devportal.jamendo.com.
 */
class Jamendo private constructor(
    private val http: OkHttpClient,
    private val prefs: SharedPreferences?,
    initialClientId: String
) {
    constructor(http: OkHttpClient, context: Context) : this(
        http,
        context.getSharedPreferences("jamendo", Context.MODE_PRIVATE),
        ""
    )

    /** Test seam: keeps API tests independent of Android's SharedPreferences implementation. */
    internal constructor(http: OkHttpClient, clientId: String) : this(http, null, clientId)

    private var observableClientId: String by mutableStateOf(
        prefs?.getString("client_id", initialClientId) ?: initialClientId
    )
    val clientId: String get() = observableClientId

    val available get() = clientId.isNotBlank()

    fun setClientId(value: String) {
        observableClientId = value.trim()
        prefs?.edit()?.putString("client_id", clientId)?.apply()
        cache.clear()
    }

    private val cache = HashMap<String, List<Track>>()

    /** This month's most popular instrumental tracks tagged [tag], in a new random order each time. */
    suspend fun tracks(tag: String): List<Track> {
        val tracks = cache[tag] ?: fetchWithRetries(tag).also { if (it.isNotEmpty()) cache[tag] = it }
        return tracks.shuffled()
    }

    // The API answers the same query with no results now and then (about one time in three),
    // more so with its vocalinstrumental filter, so instrumentals are picked here and empty
    // answers are asked again.
    private suspend fun fetchWithRetries(tag: String): List<Track> {
        repeat(ATTEMPTS - 1) {
            fetch(tag).let { if (it.isNotEmpty()) return it }
            delay(RETRY_DELAY_MS)
        }
        return fetch(tag)
    }

    private suspend fun fetch(tag: String): List<Track> = withContext(Dispatchers.IO) {
        val url = "https://api.jamendo.com/v3.0/tracks/".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("format", "json")
            .addQueryParameter("limit", "200")
            .addQueryParameter("tags", tag)
            .addQueryParameter("include", "musicinfo")
            .addQueryParameter("audioformat", "mp32")
            .addQueryParameter("order", "popularity_month")
            .build()
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Jamendo: HTTP ${response.code}")
            val json = JSONObject(response.body!!.string())
            val headers = json.getJSONObject("headers")
            if (headers.optString("status") != "success") throw IOException("Jamendo: ${headers.optString("error_message")}")
            val results = json.getJSONArray("results")
            List(results.length()) { results.getJSONObject(it) }.mapNotNull { track ->
                val vocals = track.optJSONObject("musicinfo")?.optString("vocalinstrumental")
                if (vocals != "instrumental") return@mapNotNull null
                val audio = track.optString("audio").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                Track(track.optString("name"), track.optString("artist_name"), audio)
            }
        }
    }

    private companion object {
        const val ATTEMPTS = 4
        const val RETRY_DELAY_MS = 1_000L
    }
}
