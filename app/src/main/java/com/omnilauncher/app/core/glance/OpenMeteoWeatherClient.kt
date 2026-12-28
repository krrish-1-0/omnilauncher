package com.omnilauncher.app.core.glance

import com.omnilauncher.app.core.platform.ActionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

enum class WeatherLocationSource {
    NONE,
    MANUAL,
    GPS
}

data class WeatherLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val source: WeatherLocationSource = WeatherLocationSource.MANUAL
)

data class GeocodedCity(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val displayLabel: String
        get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

data class LiveWeatherSnapshot(
    val tempC: Int,
    val condition: String,
    val windKmh: Int,
    val isDay: Boolean,
    val cityLabel: String,
    val isLive: Boolean,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

private data class WeatherCacheEntry(
    val key: String,
    val snapshot: LiveWeatherSnapshot,
    val cachedAtMs: Long
)

/**
 * Keyless live weather & city geocoding client backed by Open-Meteo (https://open-meteo.com/).
 * Requires an explicit user-selected or permission-granted [WeatherLocation] — never silently
 * defaults to hardcoded coordinates or fabricates offline weather values.
 */
object OpenMeteoWeatherClient {
    private const val CACHE_TTL_MS = 30 * 60 * 1000L
    private const val MAX_RESPONSE_BYTES = 256 * 1024

    @Volatile
    private var cacheEntry: WeatherCacheEntry? = null

    fun clearCache() {
        cacheEntry = null
    }

    suspend fun fetchCurrentWeather(
        location: WeatherLocation?,
        forceRefresh: Boolean = false
    ): ActionResult<LiveWeatherSnapshot> = withContext(Dispatchers.IO) {
        if (location == null || location.source == WeatherLocationSource.NONE || location.name.isBlank()) {
            return@withContext ActionResult.Unavailable("Weather location not configured.")
        }

        val now = System.currentTimeMillis()
        val key = String.format(Locale.US, "%.3f,%.3f", location.latitude, location.longitude)
        val existing = cacheEntry
        if (!forceRefresh && existing != null && existing.key == key && (now - existing.cachedAtMs) < CACHE_TTL_MS) {
            return@withContext ActionResult.Success(existing.snapshot)
        }

        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,is_day,weather_code,wind_speed_10m&timezone=auto",
            location.latitude,
            location.longitude
        )

        val fetchedResult = runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) error("Weather service HTTP ${conn.responseCode}")
                val body = readBoundedUtf8(conn)
                parseForecastJson(body, location.name, now)
            } finally {
                conn.disconnect()
            }
        }

        val err = fetchedResult.exceptionOrNull()
        if (err is CancellationException) throw err

        fetchedResult.onSuccess { snapshot ->
            cacheEntry = WeatherCacheEntry(key = key, snapshot = snapshot, cachedAtMs = now)
            return@withContext ActionResult.Success(snapshot)
        }

        if (existing != null && existing.key == key) {
            return@withContext ActionResult.Success(existing.snapshot.copy(isLive = false))
        }

        ActionResult.Failed(err?.message ?: "Unable to fetch weather right now.", err)
    }

    suspend fun searchCities(query: String): ActionResult<List<GeocodedCity>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext ActionResult.Success(emptyList())

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
        val res = runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) error("Geocoding HTTP ${conn.responseCode}")
                val body = readBoundedUtf8(conn)
                parseGeocodingJson(body)
            } finally {
                conn.disconnect()
            }
        }
        val err = res.exceptionOrNull()
        if (err is CancellationException) throw err
        res.fold(
            onSuccess = { ActionResult.Success(it) },
            onFailure = { ActionResult.Failed(it.message ?: "Unable to search cities.", it) }
        )
    }

    private fun readBoundedUtf8(conn: HttpURLConnection): String {
        val buffer = ByteArray(4 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        conn.inputStream.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_RESPONSE_BYTES) error("Weather response exceeded size limit.")
                out.write(buffer, 0, read)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    internal fun parseForecastJson(body: String, cityLabel: String, nowMs: Long): LiveWeatherSnapshot {
        val root = JSONObject(body)
        val current = root.getJSONObject("current")
        val temp = current.getDouble("temperature_2m").roundToInt()
        val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
        val isDay = current.optInt("is_day", 1) == 1
        val code = current.optInt("weather_code", 0)
        return LiveWeatherSnapshot(
            tempC = temp,
            condition = wmoCodeToCondition(code),
            windKmh = wind,
            isDay = isDay,
            cityLabel = cityLabel,
            isLive = true,
            lastUpdatedMillis = nowMs
        )
    }

    internal fun parseGeocodingJson(body: String): List<GeocodedCity> {
        val root = JSONObject(body)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<GeocodedCity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            if (name.isEmpty()) continue
            out.add(
                GeocodedCity(
                    name = name,
                    region = obj.optString("admin1", "").trim(),
                    country = obj.optString("country", "").trim(),
                    latitude = obj.optDouble("latitude", Double.NaN),
                    longitude = obj.optDouble("longitude", Double.NaN)
                )
            )
        }
        return out.filter { !it.latitude.isNaN() && !it.longitude.isNaN() }
    }

    fun wmoCodeToCondition(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}
