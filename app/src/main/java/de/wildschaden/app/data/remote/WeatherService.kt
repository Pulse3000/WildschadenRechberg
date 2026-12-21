package de.wildschaden.app.data.remote

import de.wildschaden.app.BuildConfig
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WeatherSnapshot(
    val temperatureCelsius: Double,
    val description: String
)

object WeatherService {
    private val placeholderKeys = setOf(
        "",
        "YOUR_OPENWEATHERMAP_API_KEY",
        "YOUR_API_KEY",
        "PLACEHOLDER"
    )

    private val weatherHttpClient: OkHttpClient by lazy {
        GeminiClient.okHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun fetchCurrentWeather(latitude: Double?, longitude: Double?): WeatherSnapshot {
        val lat = latitude ?: BuildConfig.WEATHER_LATITUDE
        val lon = longitude ?: BuildConfig.WEATHER_LONGITUDE
        val owmKey = BuildConfig.OPENWEATHERMAP_API_KEY.trim()

        if (owmKey !in placeholderKeys) {
            fetchFromOpenWeatherMap(lat, lon, owmKey)?.let { return it }
        }

        fetchFromOpenMeteo(lat, lon)?.let { return it }

        return WeatherSnapshot(16.8, "Heiter (Fallback)")
    }

    private fun fetchFromOpenWeatherMap(lat: Double, lon: Double, apiKey: String): WeatherSnapshot? {
        return runCatching {
            val url = String.format(
                Locale.US,
                "https://api.openweathermap.org/data/2.5/weather?lat=%.4f&lon=%.4f&units=metric&appid=%s",
                lat,
                lon,
                apiKey
            )
            val request = Request.Builder().url(url).get().build()
            weatherHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.use { it.string() } ?: return null
                val root = GeminiClient.json.parseToJsonElement(body).jsonObject
                val temp = root["main"]?.jsonObject?.get("temp")?.jsonPrimitive?.doubleOrNull
                    ?: return null
                val descEn = root["weather"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("description")?.jsonPrimitive?.content.orEmpty()
                val descDe = translateOpenWeatherDescription(descEn)
                WeatherSnapshot(temp, "$descDe (OpenWeatherMap)")
            }
        }.getOrNull()
    }

    private fun fetchFromOpenMeteo(lat: Double, lon: Double): WeatherSnapshot? {
        return runCatching {
            val url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true",
                lat,
                lon
            )
            val request = Request.Builder().url(url).get().build()
            weatherHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.use { it.string() } ?: return null
                val root = GeminiClient.json.parseToJsonElement(body).jsonObject
                val current = root["current_weather"]?.jsonObject ?: return null
                val temp = current["temperature"]?.jsonPrimitive?.doubleOrNull ?: return null
                val code = current["weathercode"]?.jsonPrimitive?.intOrNull ?: -1
                WeatherSnapshot(temp, mapWmoWeatherCode(code))
            }
        }.getOrNull()
    }

    internal fun translateOpenWeatherDescription(descEn: String): String {
        return when (descEn.trim().lowercase(Locale.US)) {
            "clear sky" -> "Sonnig / Klar"
            "few clouds" -> "Leicht bewölkt"
            "scattered clouds" -> "Wolkig"
            "broken clouds" -> "Stark bewölkt"
            "overcast clouds" -> "Bedeckt"
            "mist" -> "Nebelig"
            "fog" -> "Dichter Nebel"
            "light rain" -> "Leichter Regen"
            "moderate rain" -> "Mäßiger Regen"
            "heavy intensity rain" -> "Starker Regen"
            "thunderstorm" -> "Gewitter"
            "snow" -> "Schneefall"
            "" -> "Heiter"
            else -> descEn.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.GERMAN) else it.toString()
            }
        }
    }

    internal fun mapWmoWeatherCode(code: Int): String {
        return when (code) {
            0 -> "Sonnig / Klar"
            1, 2, 3 -> "Heiter bis bewölkt"
            45, 48 -> "Nebelig"
            51, 53, 55 -> "Nieselregen"
            61, 63, 65 -> "Mäßiger Regen"
            71, 73, 75 -> "Schneefall"
            77 -> "Schneegriesel"
            80, 81, 82 -> "Regenschauer"
            95, 96, 99 -> "Gewitter"
            else -> "Bewölkt"
        }
    }
}
