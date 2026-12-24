package com.example.data.innertube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * YouTube Music InnerTube API client (Laya-style WEB_REMIX, BD region by default).
 * Uses OkHttp + org.json to keep APK size, RAM, and battery usage minimal.
 */
object InnertubeApi {
    private const val MUSIC_BASE = "https://music.youtube.com/youtubei/v1"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private fun webRemixContext(hl: String = "en", gl: String = "BD"): JSONObject =
        JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "WEB_REMIX")
                .put("clientVersion", "1.20261201.01.00")
                .put("hl", hl)
                .put("gl", gl),
        )

    private suspend fun postMusic(endpoint: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$MUSIC_BASE/$endpoint")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9,bn;q=0.8")
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", "1.20261201.01.00")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("InnerTube HTTP ${response.code}: $endpoint")
                JSONObject(raw)
            }
        }

    suspend fun search(query: String, params: String? = null, gl: String = "BD"): JSONObject {
        val body = JSONObject().apply {
            put("context", webRemixContext(gl = gl))
            put("query", query)
            if (!params.isNullOrBlank()) put("params", params)
        }
        return postMusic("search", body)
    }

    suspend fun searchContinuation(continuationToken: String, gl: String = "BD"): JSONObject {
        val body = JSONObject().apply {
            put("context", webRemixContext(gl = gl))
            put("continuation", continuationToken)
        }
        return postMusic("search", body)
    }

    suspend fun searchSuggestions(input: String, gl: String = "BD"): JSONObject {
        val body = JSONObject().apply {
            put("context", webRemixContext(gl = gl))
            put("input", input)
        }
        return postMusic("music/get_search_suggestions", body)
    }

    /**
     * Fast YouTube Music / YouTube autocomplete fallback so suggestions remain accurate
     * and instant even if WEB_REMIX returns empty or errors on a specific network.
     */
    suspend fun fetchGoogleSuggestQueries(input: String, gl: String = "BD"): List<String> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(input.trim(), "UTF-8")
            val url = "https://suggestqueries-clients6.youtube.com/complete/search?client=firefox&ds=yt&hl=en&gl=$gl&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/json")
                .build()
            runCatching {
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val raw = resp.body?.string().orEmpty()
                    val arr = JSONArray(raw)
                    val suggestions = arr.optJSONArray(1) ?: return@use emptyList()
                    buildList {
                        for (i in 0 until suggestions.length()) {
                            val s = suggestions.optString(i).trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun browse(browseId: String, params: String? = null, gl: String = "BD"): JSONObject {
        val body = JSONObject().apply {
            put("context", webRemixContext(gl = gl))
            put("browseId", browseId)
            if (!params.isNullOrBlank()) put("params", params)
        }
        return postMusic("browse", body)
    }

    suspend fun browseContinuation(continuationToken: String, gl: String = "BD"): JSONObject {
        val body = JSONObject().apply {
            put("context", webRemixContext(gl = gl))
            put("continuation", continuationToken)
        }
        return postMusic("browse", body)
    }

    suspend fun fetchDesktopHtml(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "en-US,en;q=0.9,bn;q=0.8")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
