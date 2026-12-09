package com.lotta.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * LRCLIB fallback used only when Jellyfin has no embedded lyrics.
 * Network errors are surfaced to the caller so they are not mistaken for
 * a confirmed "no lyrics" result.
 */
class LRCLibClient {
    private val http = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun lyricsFor(item: JellyfinItem): JellyfinLyrics? = withContext(Dispatchers.IO) {
        val artist = item.artists.firstOrNull() ?: item.albumArtist ?: return@withContext null
        if (item.name.isBlank() || artist.isBlank()) return@withContext null

        val exact = mutableMapOf("track_name" to item.name, "artist_name" to artist)
        item.album?.takeIf { it.isNotBlank() }?.let { exact["album_name"] = it }
        item.runTimeTicks?.takeIf { it > 0 }?.let { exact["duration"] = (it / 10_000_000.0).toInt().toString() }
        val direct = requestJson("get", exact)
        direct?.let(::convert)?.let { return@withContext it }

        val search = requestJsonArray("search", mapOf("track_name" to cleanTitle(item.name), "artist_name" to artist))
        val candidates = (0 until search.length()).mapNotNull { search.optJSONObject(it) }
        val duration = item.durationSeconds.takeIf { it > 0 }
        val ranked = candidates.filter { candidate ->
            val d = candidate.optDouble("duration", Double.NaN)
            duration == null || d.isNaN() || kotlin.math.abs(d - duration) <= 3.0
        }
        val selected = ranked.firstOrNull { it.optString("syncedLyrics").isNotBlank() }
            ?: ranked.firstOrNull()
        selected?.let(::convert)
    }

    private fun requestJson(path: String, query: Map<String, String>): JSONObject? {
        val request = request(path, query)
        http.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            if (!response.isSuccessful) throw IllegalStateException("LRCLIB respondió HTTP ${response.code}.")
            return response.body?.string()?.takeIf { it.isNotBlank() }?.let(::JSONObject)
        }
    }

    private fun requestJsonArray(path: String, query: Map<String, String>): JSONArray {
        val request = request(path, query)
        http.newCall(request).execute().use { response ->
            if (response.code == 404) return JSONArray()
            if (!response.isSuccessful) throw IllegalStateException("LRCLIB respondió HTTP ${response.code}.")
            return response.body?.string()?.takeIf { it.isNotBlank() }?.let(::JSONArray) ?: JSONArray()
        }
    }

    private fun request(path: String, query: Map<String, String>): Request {
        val url = "https://lrclib.net/api/$path".toHttpUrl().newBuilder().apply {
            query.toSortedMap().forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        return Request.Builder().url(url)
            .header("User-Agent", "Lotta-Android/0.2 (Jellyfin music player)")
            .get().build()
    }

    private fun convert(record: JSONObject): JellyfinLyrics? {
        if (record.optBoolean("instrumental", false)) return null
        val synced = record.optString("syncedLyrics")
        if (synced.isNotBlank()) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) return JellyfinLyrics(lines)
        }
        val plain = record.optString("plainLyrics")
        if (plain.isBlank()) return null
        val lines = plain.lines().map { JellyfinLyricLine(it.trim(), null) }.filter { it.text.isNotEmpty() }
        return lines.takeIf { it.isNotEmpty() }?.let(::JellyfinLyrics)
    }

    internal fun parseLrc(source: String): List<JellyfinLyricLine> {
        val output = mutableListOf<JellyfinLyricLine>()
        val timePattern = Regex("""\[(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?]""")
        source.lineSequence().forEach { raw ->
            val matches = timePattern.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val text = timePattern.replace(raw, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fractionRaw = match.groupValues[3]
                val fraction = when (fractionRaw.length) {
                    1 -> (fractionRaw.toDoubleOrNull() ?: 0.0) / 10.0
                    2 -> (fractionRaw.toDoubleOrNull() ?: 0.0) / 100.0
                    3 -> (fractionRaw.toDoubleOrNull() ?: 0.0) / 1000.0
                    else -> 0.0
                }
                output += JellyfinLyricLine(text, minutes * 60.0 + seconds + fraction)
            }
        }
        return output.sortedBy { it.startSeconds }
    }

    private fun cleanTitle(value: String): String =
        value.replace(Regex("""\s*\([^)]*(feat\.?|ft\.?|remaster|live|version)[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[[^]]*(live|remaster|version)[^]]*]""", RegexOption.IGNORE_CASE), "")
            .trim()
}
