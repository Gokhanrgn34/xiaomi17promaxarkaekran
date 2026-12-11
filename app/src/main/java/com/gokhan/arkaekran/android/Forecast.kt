package com.gokhan.arkaekran.android

import android.os.SystemClock
import com.gokhan.arkaekran.core.Env
import com.gokhan.arkaekran.core.Weather
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/** Open-Meteo'dan hava durumu. İnternete yalnızca yazılan şehir adı ve koordinatı gider. */
class Forecast(private val env: Env) {
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var value: Weather? = null
    @Volatile var error: String? = null
        private set
    @Volatile private var nextTry = 0L

    fun current(): Weather? {
        if (SystemClock.elapsedRealtime() >= nextTry) {
            nextTry = SystemClock.elapsedRealtime() + 5 * 60_000
            val city = env.get("hava.sehir", "İstanbul").ifBlank { "İstanbul" }
            worker.execute { fetch(city) }
        }
        return value
    }

    fun reset() {
        value = null
        error = null
        nextTry = 0
    }

    private fun json(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        try {
            return JSONObject(connection.inputStream.bufferedReader().readText())
        } finally {
            connection.disconnect()
        }
    }

    private fun fetch(city: String) {
        try {
            val found = json(
                "https://geocoding-api.open-meteo.com/v1/search?count=1&language=tr&name=" + URLEncoder.encode(city, "UTF-8"),
            ).optJSONArray("results")
            if (found == null || found.length() == 0) {
                error = "Şehir bulunamadı: $city"
                return
            }
            val place = found.getJSONObject(0)
            val data = json(
                "https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}&longitude=${place.getDouble("longitude")}" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=5&timezone=auto",
            )
            val now = data.getJSONObject("current")
            val daily = data.getJSONObject("daily")
            val codes = daily.getJSONArray("weather_code")
            value = Weather(
                city = place.getString("name"),
                temp = now.getDouble("temperature_2m").toFloat(),
                feels = now.getDouble("apparent_temperature").toFloat(),
                code = now.getInt("weather_code"),
                day = now.getInt("is_day") == 1,
                humidity = now.getInt("relative_humidity_2m"),
                wind = now.getDouble("wind_speed_10m").toFloat(),
                daily = (0 until codes.length()).map {
                    Triple(
                        codes.getInt(it),
                        daily.getJSONArray("temperature_2m_max").getDouble(it).toFloat(),
                        daily.getJSONArray("temperature_2m_min").getDouble(it).toFloat(),
                    )
                },
            )
            error = null
            nextTry = SystemClock.elapsedRealtime() + 30 * 60_000
        } catch (e: Exception) {
            error = "Hava durumu alınamadı (internet?)"
            nextTry = SystemClock.elapsedRealtime() + 60_000
        }
    }
}
