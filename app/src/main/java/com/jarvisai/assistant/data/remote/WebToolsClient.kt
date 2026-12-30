package com.jarvisai.assistant.data.remote

import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.ErrorHandler
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Keyless web intelligence helpers:
 * - Live weather via Open-Meteo (geocoding + forecast)
 * - Instant web facts via DuckDuckGo + Wikipedia
 * - Clean webpage text extraction for URL Summarizer
 */
class WebToolsClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(Constants.HTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(20L, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchWeather(cityQuery: String): ResultWrapper<String> = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim().ifEmpty { "Kolkata" }
        val encoded = URLEncoder.encode(cleanCity, "UTF-8")
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1"

        return@withContext runCatching {
            val geoJson = executeGet(geoUrl)
                ?: return@withContext ResultWrapper.Error("Could not look up location \"$cleanCity\".")
            val results = json.parseToJsonElement(geoJson).jsonObject["results"] as? JsonArray
            val first = results?.firstOrNull()?.jsonObject
                ?: return@withContext ResultWrapper.Error("No city matched \"$cleanCity\".")

            val name = first["name"]?.jsonPrimitive?.contentOrNull ?: cleanCity
            val country = first["country"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val lat = first["latitude"]?.jsonPrimitive?.doubleOrNull
                ?: return@withContext ResultWrapper.Error("Missing coordinates for $name.")
            val lon = first["longitude"]?.jsonPrimitive?.doubleOrNull
                ?: return@withContext ResultWrapper.Error("Missing coordinates for $name.")

            val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
            val weatherJson = executeGet(weatherUrl)
                ?: return@withContext ResultWrapper.Error("Failed to fetch forecast for $name.")

            val current = json.parseToJsonElement(weatherJson).jsonObject["current"]?.jsonObject
                ?: return@withContext ResultWrapper.Error("Forecast data unavailable.")

            val temp = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull
            val humidity = current["relative_humidity_2m"]?.jsonPrimitive?.intOrNull
            val wind = current["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull
            val code = current["weather_code"]?.jsonPrimitive?.intOrNull ?: 0
            val desc = wmoWeatherLabel(code)

            val place = if (country.isNotBlank()) "$name, $country" else name
            ResultWrapper.Success(
                "Weather in $place: $desc, ${temp ?: "--"}°C, Humidity ${humidity ?: "--"}%, Wind ${wind ?: "--"} km/h."
            )
        }.getOrElse { err ->
            ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }
    }

    suspend fun searchWeb(query: String): ResultWrapper<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext ResultWrapper.Error("Search query cannot be empty.")
        val encoded = URLEncoder.encode(clean, "UTF-8")

        return@withContext runCatching {
            val ddgRaw = executeGet("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
            val snippets = mutableListOf<String>()

            if (!ddgRaw.isNullOrBlank()) {
                val obj = runCatching { json.parseToJsonElement(ddgRaw).jsonObject }.getOrNull()
                val heading = obj?.get("Heading")?.jsonPrimitive?.contentOrNull.orEmpty()
                val abstractText = obj?.get("AbstractText")?.jsonPrimitive?.contentOrNull.orEmpty()
                val answer = obj?.get("Answer")?.jsonPrimitive?.contentOrNull.orEmpty()
                if (answer.isNotBlank()) snippets.add("Instant Answer: $answer")
                if (abstractText.isNotBlank()) snippets.add("$heading: $abstractText")
                val related = obj?.get("RelatedTopics") as? JsonArray
                related?.take(4)?.forEach { item ->
                    val text = item.jsonObject["Text"]?.jsonPrimitive?.contentOrNull
                    if (!text.isNullOrBlank()) snippets.add("- $text")
                }
            }

            // Fallback to Wikipedia summary if DuckDuckGo Instant Answer returned sparse data
            if (snippets.isEmpty()) {
                val wikiTitle = URLEncoder.encode(clean.replace(" ", "_"), "UTF-8")
                val wikiRaw = executeGet("https://en.wikipedia.org/api/rest_v1/page/summary/$wikiTitle")
                if (!wikiRaw.isNullOrBlank()) {
                    val wikiObj = runCatching { json.parseToJsonElement(wikiRaw).jsonObject }.getOrNull()
                    val extract = wikiObj?.get("extract")?.jsonPrimitive?.contentOrNull
                    if (!extract.isNullOrBlank()) snippets.add(extract)
                }
            }

            if (snippets.isEmpty()) {
                ResultWrapper.Success("No instant summary found for \"$clean\".")
            } else {
                ResultWrapper.Success(snippets.joinToString("\n").take(3000))
            }
        }.getOrElse { err ->
            ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
        }
    }

    suspend fun fetchUrlText(rawUrl: String, maxChars: Int = 10_000): ResultWrapper<String> =
        withContext(Dispatchers.IO) {
            val clean = rawUrl.trim()
            if (!clean.startsWith("https://") && !clean.startsWith("http://")) {
                return@withContext ResultWrapper.Error("URL must start with https:// or http://")
            }
            return@withContext runCatching {
                val html = executeGet(clean)
                    ?: return@withContext ResultWrapper.Error("Empty response from URL.")
                val stripped = html
                    .replace(Regex("""(?is)<script[^>]*>.*?</script>"""), " ")
                    .replace(Regex("""(?is)<style[^>]*>.*?</style>"""), " ")
                    .replace(Regex("""(?is)<[^>]+>"""), " ")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                if (stripped.isEmpty()) {
                    ResultWrapper.Error("No readable text extracted from that webpage.")
                } else {
                    ResultWrapper.Success(stripped.take(maxChars))
                }
            }.getOrElse { err ->
                ResultWrapper.Error(ErrorHandler.toUserMessage(err), err)
            }
        }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAI-Android/1.0")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun wmoWeatherLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Conditions code $code"
    }
}
