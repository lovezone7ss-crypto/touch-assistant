package com.example.search

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SearchResultItem(
    val title: String,
    val snippet: String,
    val url: String,
    val source: String
)

data class OnlineSearchResponse(
    val query: String,
    val results: List<SearchResultItem>,
    val errorMessage: String? = null
)

class OnlineSearchRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun search(query: String, languageCode: String = "en"): OnlineSearchResponse =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) {
                return@withContext OnlineSearchResponse(trimmed, emptyList(), "Please enter a search query.")
            }
            if (!isNetworkAvailable()) {
                return@withContext OnlineSearchResponse(
                    trimmed,
                    emptyList(),
                    "No internet connection detected. Online search is unavailable in offline mode."
                )
            }

            val items = mutableListOf<SearchResultItem>()
            var lastError: String? = null
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val wikiLang = when (languageCode.lowercase()) {
                "bn", "hi", "ar", "es" -> languageCode.lowercase()
                else -> "en"
            }

            // 1. Wikipedia Search API (authorized public knowledge API, no key required)
            try {
                val wikiUrl = "https://$wikiLang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=4&format=json&utf8=1"
                val wikiReq = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "TouchAIAssistant/1.0 (Android)")
                    .build()
                client.newCall(wikiReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val arr = json.optJSONObject("query")?.optJSONArray("search")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                val title = obj.optString("title")
                                val rawSnippet = obj.optString("snippet")
                                    .replace(Regex("<[^>]*>"), " ")
                                    .replace("&quot;", "\"")
                                    .replace("&#039;", "'")
                                    .replace("&amp;", "&")
                                    .replace(Regex("\\s+"), " ")
                                    .trim()
                                val pageUrl = "https://$wikiLang.wikipedia.org/wiki/${
                                    URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                                }"
                                if (title.isNotBlank()) {
                                    items.add(
                                        SearchResultItem(
                                            title = title,
                                            snippet = rawSnippet.ifBlank { "Wikipedia article on $title" },
                                            url = pageUrl,
                                            source = "Wikipedia ($wikiLang)"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage
            }

            // 2. DuckDuckGo Instant Answer API
            try {
                val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
                val ddgReq = Request.Builder()
                    .url(ddgUrl)
                    .header("User-Agent", "TouchAIAssistant/1.0 (Android)")
                    .build()
                client.newCall(ddgReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val abstractText = json.optString("AbstractText")
                        val abstractUrl = json.optString("AbstractURL")
                        val heading = json.optString("Heading")
                        if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                            items.add(
                                0,
                                SearchResultItem(
                                    title = heading.ifBlank { trimmed },
                                    snippet = abstractText,
                                    url = abstractUrl,
                                    source = json.optString("AbstractSource").ifBlank { "DuckDuckGo Instant Answer" }
                                )
                            )
                        }
                        val related = json.optJSONArray("RelatedTopics")
                        if (related != null) {
                            for (i in 0 until minOf(related.length(), 3)) {
                                val obj = related.optJSONObject(i) ?: continue
                                val text = obj.optString("Text")
                                val firstUrl = obj.optString("FirstURL")
                                if (text.isNotBlank() && firstUrl.isNotBlank()) {
                                    items.add(
                                        SearchResultItem(
                                            title = text.substringBefore(" - ").take(80),
                                            snippet = text,
                                            url = firstUrl,
                                            source = "DuckDuckGo"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (lastError == null) lastError = e.localizedMessage
            }

            val deduped = items.distinctBy { it.url }.take(6)
            if (deduped.isEmpty()) {
                OnlineSearchResponse(
                    query = trimmed,
                    results = emptyList(),
                    errorMessage = lastError ?: "No live results found for \"$trimmed\"."
                )
            } else {
                OnlineSearchResponse(query = trimmed, results = deduped, errorMessage = null)
            }
        }
}
