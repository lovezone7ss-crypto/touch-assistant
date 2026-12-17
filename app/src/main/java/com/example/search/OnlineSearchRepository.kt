package com.example.search

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
    private val context: Context? = null,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val networkChecker: (() -> Boolean)? = null,
    private val wikipediaEndpoint: (String, String) -> String = { lang, encoded ->
        "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=4&format=json&utf8=1"
    },
    private val duckDuckGoEndpoint: (String) -> String = { encoded ->
        "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
    },
    private val weatherGeocodeEndpoint: (String) -> String = { encoded ->
        "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
    },
    private val weatherForecastEndpoint: (Double, Double) -> String = { lat, lon ->
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code&timezone=auto"
    }
) {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun isNetworkAvailable(): Boolean {
        networkChecker?.let { return it() }
        val ctx = context ?: return false
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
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

            // 0. Current Weather via Open-Meteo (authorized public weather API) when query asks about weather
            if (isWeatherQuery(trimmed)) {
                val city = extractWeatherCity(trimmed)
                if (city.isNotBlank()) {
                    fetchLiveWeather(city)?.let { items.add(it) }
                }
            }

            // 1. Wikipedia Search API (authorized public knowledge API, no key required)
            try {
                val wikiUrl = wikipediaEndpoint(wikiLang, encoded)
                val wikiReq = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "TouchAIAssistant/1.0 (Android)")
                    .build()
                client.newCall(wikiReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val json = mapAdapter.fromJson(body).orEmpty()
                        val queryObj = json["query"] as? Map<*, *>
                        val arr = queryObj?.get("search") as? List<*>
                        if (arr != null) {
                            for (entry in arr) {
                                val obj = entry as? Map<*, *> ?: continue
                                val title = (obj["title"] as? String).orEmpty()
                                val rawSnippet = (obj["snippet"] as? String).orEmpty()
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
                    } else {
                        lastError = "Wikipedia HTTP ${resp.code}"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.localizedMessage
            }

            // 2. DuckDuckGo Instant Answer API
            try {
                val ddgUrl = duckDuckGoEndpoint(encoded)
                val ddgReq = Request.Builder()
                    .url(ddgUrl)
                    .header("User-Agent", "TouchAIAssistant/1.0 (Android)")
                    .build()
                client.newCall(ddgReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val json = mapAdapter.fromJson(body).orEmpty()
                        val abstractText = (json["AbstractText"] as? String).orEmpty()
                        val abstractUrl = (json["AbstractURL"] as? String).orEmpty()
                        val heading = (json["Heading"] as? String).orEmpty()
                        val abstractSource = (json["AbstractSource"] as? String).orEmpty()
                        if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                            items.add(
                                SearchResultItem(
                                    title = heading.ifBlank { trimmed },
                                    snippet = abstractText,
                                    url = abstractUrl,
                                    source = abstractSource.ifBlank { "DuckDuckGo Instant Answer" }
                                )
                            )
                        }
                        val related = json["RelatedTopics"] as? List<*>
                        if (related != null) {
                            for (entry in related.take(3)) {
                                val obj = entry as? Map<*, *> ?: continue
                                val text = (obj["Text"] as? String).orEmpty()
                                val firstUrl = (obj["FirstURL"] as? String).orEmpty()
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
                    } else if (lastError == null) {
                        lastError = "DuckDuckGo HTTP ${resp.code}"
                    }
                }
            } catch (e: CancellationException) {
                throw e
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

    private fun isWeatherQuery(query: String): Boolean {
        val lower = query.lowercase()
        return listOf("weather", "forecast", "temperature", "rain in", "climate today").any { lower.contains(it) }
    }

    private fun extractWeatherCity(query: String): String {
        val m = Regex("""(?:in|for|at)\s+([A-Za-z0-9\s,\-]{2,40})""", RegexOption.IGNORE_CASE).find(query)
        val candidate = m?.groupValues?.getOrNull(1)
            ?.replace(Regex("""\b(today|now|right now|tomorrow|please)\b""", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.trimEnd('?', '.', ',')
            .orEmpty()
        return candidate
    }

    private fun fetchLiveWeather(city: String): SearchResultItem? {
        return try {
            val encodedCity = URLEncoder.encode(city, "UTF-8")
            val geoReq = Request.Builder().url(weatherGeocodeEndpoint(encodedCity)).build()
            var lat: Double? = null
            var lon: Double? = null
            var resolvedName = city
            var country = ""

            client.newCall(geoReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = mapAdapter.fromJson(resp.body?.string().orEmpty()).orEmpty()
                val results = json["results"] as? List<*> ?: return null
                val first = results.firstOrNull() as? Map<*, *> ?: return null
                lat = (first["latitude"] as? Number)?.toDouble()
                lon = (first["longitude"] as? Number)?.toDouble()
                resolvedName = (first["name"] as? String)?.ifBlank { city } ?: city
                country = (first["country"] as? String).orEmpty()
            }

            val finalLat = lat ?: return null
            val finalLon = lon ?: return null
            val forecastReq = Request.Builder().url(weatherForecastEndpoint(finalLat, finalLon)).build()
            client.newCall(forecastReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = mapAdapter.fromJson(resp.body?.string().orEmpty()).orEmpty()
                val current = json["current"] as? Map<*, *> ?: return null
                val temp = (current["temperature_2m"] as? Number)?.toDouble() ?: return null
                val humidity = (current["relative_humidity_2m"] as? Number)?.toInt()
                val wind = (current["wind_speed_10m"] as? Number)?.toDouble()
                val locationLabel = if (country.isNotBlank()) "$resolvedName, $country" else resolvedName
                val detail = buildString {
                    append("Current temperature: $temp°C")
                    if (humidity != null) append(", Humidity: $humidity%")
                    if (wind != null) append(", Wind: $wind km/h")
                    append(".")
                }
                SearchResultItem(
                    title = "Live Weather: $locationLabel",
                    snippet = detail,
                    url = "https://open-meteo.com/en/docs?latitude=$finalLat&longitude=$finalLon",
                    source = "Open-Meteo Live Weather"
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}

