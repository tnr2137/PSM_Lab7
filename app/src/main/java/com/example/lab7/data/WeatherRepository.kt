package com.example.lab7.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WeatherRepository {
    suspend fun fetchWeather(cityName: String, apiKey: String): WeatherResult {
        return withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || apiKey == "tu_wpisac_klucz") {
                return@withContext WeatherResult.Error("Brak prawidłowego klucza API (podaj klucz w local.properties).")
            }

            val encodedCity = URLEncoder.encode(cityName.trim(), "UTF-8")
            val queryParam = if (cityName.contains(",")) encodedCity else "$encodedCity,pl"
            val urlString = "https://api.openweathermap.org/data/2.5/weather?q=$queryParam&appid=$apiKey&units=metric&lang=pl"

            var connection: HttpURLConnection? = null
            try {
                val url = URL(urlString)
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.doInput = true

                when (val responseCode = connection.responseCode) {
                    200 -> {
                        val stream = connection.inputStream
                        val responseText = stream.bufferedReader().use { it.readText() }
                        val json = JSONObject(responseText)

                        val name = json.optString("name", cityName)
                        val weatherArray = json.optJSONArray("weather")
                        val description = if (weatherArray != null && weatherArray.length() > 0) {
                            weatherArray.getJSONObject(0).optString("description", "Brak opisu")
                        } else {
                            "Brak opisu"
                        }

                        val mainObj = json.getJSONObject("main")
                        val temp = mainObj.getDouble("temp")
                        val feelsLike = mainObj.getDouble("feels_like")
                        val pressure = mainObj.getInt("pressure")
                        val humidity = mainObj.getInt("humidity")

                        val windObj = json.optJSONObject("wind")
                        val windSpeed = windObj?.optDouble("speed", 0.0) ?: 0.0

                        WeatherResult.Success(
                            WeatherData(
                                cityName = name,
                                temperature = temp,
                                description = description,
                                feelsLike = feelsLike,
                                pressure = pressure,
                                humidity = humidity,
                                windSpeed = windSpeed
                            )
                        )
                    }
                    404 -> WeatherResult.Error("Nie ma takiego miasta (błąd 404).")
                    401 -> WeatherResult.Error("Klucz API został odrzucony (błąd 401).")
                    else -> WeatherResult.Error("Błąd serwera (kod: $responseCode).")
                }
            } catch (e: IOException) {
                WeatherResult.Error("Brak połączenia z siecią lub przekroczony czas oczekiwania.")
            } catch (e: JSONException) {
                WeatherResult.Error("Odpowiedź serwera w nieoczekiwanym kształcie.")
            } catch (e: Exception) {
                WeatherResult.Error("Nieoczekiwany błąd: ${e.localizedMessage}")
            } finally {
                connection?.disconnect()
            }
        }
    }
}
