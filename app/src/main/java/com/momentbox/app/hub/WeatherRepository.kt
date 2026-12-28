package com.momentbox.app.hub

import android.content.Context
import com.momentbox.app.data.CachedWeather
import com.momentbox.app.data.CityOption
import com.momentbox.app.data.HaysHubPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Fetches live weather from Open-Meteo (100% free, no API key, no login)
 * and caches results offline in HaysHubPreferences.
 */
object WeatherRepository {

    private const val STALE_MS = 19 * 60 * 1000L // ~20 minutes

    suspend fun refreshIfNeeded(context: Context, force: Boolean = false): CachedWeather = withContext(Dispatchers.IO) {
        val prefs = HaysHubPreferences(context.applicationContext)
        val state = prefs.getState()
        val now = System.currentTimeMillis()
        if (!force && state.weather.updatedAtMillis > 0L && (now - state.weather.updatedAtMillis) < STALE_MS) {
            return@withContext state.weather
        }
        try {
            val urlStr = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${state.cityLat}&longitude=${state.cityLon}" +
                "&current=temperature_2m,weather_code&timezone=auto"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val current = JSONObject(body).optJSONObject("current") ?: return@withContext state.weather
            val tempC = current.optDouble("temperature_2m", state.weather.tempC.toDouble()).roundToInt()
            val code = current.optInt("weather_code", 2)
            val (icon, label, tip) = mapWmoCode(code, tempC)
            val updated = CachedWeather(
                tempC = tempC,
                weatherCode = code,
                icon = icon,
                label = label,
                tip = tip,
                updatedAtMillis = now
            )
            prefs.saveWeather(updated)
            updated
        } catch (_: Exception) {
            state.weather
        }
    }

    suspend fun searchCity(query: String): CityOption? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext null
        try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=id&format=json"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("results") ?: return@withContext null
            if (arr.length() == 0) return@withContext null
            val first = arr.getJSONObject(0)
            CityOption(
                name = first.optString("name", clean),
                lat = first.optDouble("latitude", -6.2088),
                lon = first.optDouble("longitude", 106.8456)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun mapWmoCode(code: Int, tempC: Int): Triple<String, String, String> {
        return when (code) {
            0 -> Triple("☀", "Cerah", if (tempC >= 32) "Terik hari ini, jangan lupa minum." else "Langit cerah, pas buat jalan santai.")
            1, 2 -> Triple("⛅", "Cerah Berawan", "Cuaca adem, enak buat keluar sebentar.")
            3 -> Triple("☁", "Berawan", "Langit teduh, nyaman buat aktivitas.")
            45, 48 -> Triple("🌫", "Berkabut", "Jarak pandang berkabut, hati-hati di jalan.")
            51, 53, 55, 56, 57 -> Triple("🌦", "Gerimis", "Sedia payung tipis sebelum berangkat.")
            61, 63, 65, 66, 67, 80, 81, 82 -> Triple("🌧", "Hujan", "Bawa payung atau jas hujan sebelum keluar.")
            95, 96, 99 -> Triple("⛈", "Hujan Petir", "Hujan deras & petir, berteduh dulu ya.")
            else -> Triple("☁", "Berawan", "Cuaca nyaman buat beraktivitas.")
        }
    }
}
