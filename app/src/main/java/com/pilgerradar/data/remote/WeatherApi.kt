package com.pilgerradar.data.remote

import com.pilgerradar.data.model.WeatherForecast
import com.pilgerradar.data.model.WeatherSlot
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class WeatherApi(
    private val client: OkHttpClient,
    private val apiKey: String
) {

    private val baseUrl = "https://api.openweathermap.org/data/2.5"

    suspend fun current(lat: Double, lng: Double, locationLabel: String): WeatherForecast? {
        if (apiKey.isBlank()) return null
        val url = "$baseUrl/weather".toHttpUrl().newBuilder()
            .addQueryParameter("lat", lat.toString())
            .addQueryParameter("lon", lng.toString())
            .addQueryParameter("units", "metric")
            .addQueryParameter("lang", "de")
            .addQueryParameter("appid", apiKey)
            .build()
        val req = Request.Builder().url(url).get().build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                parseSlot(root, locationLabel)
            }
        }.getOrNull()
    }

    suspend fun threeDayForecast(lat: Double, lng: Double, locationLabel: String): WeatherForecast? {
        if (apiKey.isBlank()) return null
        val url = "$baseUrl/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("lat", lat.toString())
            .addQueryParameter("lon", lng.toString())
            .addQueryParameter("units", "metric")
            .addQueryParameter("lang", "de")
            .addQueryParameter("cnt", "24")
            .addQueryParameter("appid", apiKey)
            .build()
        val req = Request.Builder().url(url).get().build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                val list = root.optJSONArray("list") ?: return null
                val slots = (0 until list.length()).map { i ->
                    val item = list.getJSONObject(i)
                    val main = item.optJSONObject("main") ?: JSONObject()
                    val weather = item.optJSONArray("weather")?.optJSONObject(0) ?: JSONObject()
                    val wind = item.optJSONObject("wind") ?: JSONObject()
                    val rain = item.optJSONObject("rain")?.optDouble("3h", 0.0) ?: 0.0
                    val icon = weather.optString("icon", "01d")
                    WeatherSlot(
                        timestamp = item.optLong("dt") * 1000L,
                        tempC = main.optDouble("temp", 0.0).toFloat(),
                        description = weather.optString("description", "-"),
                        iconCode = icon,
                        emoji = WeatherSlot.emojiFor(icon),
                        windKmh = (wind.optDouble("speed", 0.0) * 3.6).toFloat(),
                        rainMm = rain.toFloat()
                    )
                }
                WeatherForecast(
                    location = locationLabel,
                    current = slots.firstOrNull() ?: defaultSlot(),
                    daily = slots.filterIndexed { i, _ -> i % 8 == 0 }.take(3)
                )
            }
        }.getOrNull()
    }

    private fun parseSlot(root: JSONObject, label: String): WeatherForecast {
        val main = root.optJSONObject("main") ?: JSONObject()
        val weather = root.optJSONArray("weather")?.optJSONObject(0) ?: JSONObject()
        val wind = root.optJSONObject("wind") ?: JSONObject()
        val icon = weather.optString("icon", "01d")
        val slot = WeatherSlot(
            timestamp = root.optLong("dt") * 1000L,
            tempC = main.optDouble("temp", 0.0).toFloat(),
            description = weather.optString("description", "-"),
            iconCode = icon,
            emoji = WeatherSlot.emojiFor(icon),
            windKmh = (wind.optDouble("speed", 0.0) * 3.6).toFloat()
        )
        return WeatherForecast(location = label, current = slot, daily = listOf(slot))
    }

    private fun defaultSlot() = WeatherSlot(
        timestamp = System.currentTimeMillis(),
        tempC = 0f,
        description = "-",
        iconCode = "01d",
        emoji = "🌤️"
    )
}
