package com.example.lab7

import com.example.lab7.data.WeatherNetwork
import com.example.lab7.data.WeatherResponse
import com.example.lab7.data.toWeatherData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WeatherResponseParsingTest {

    private fun loadSampleResponseJson(): String {
        val stream = requireNotNull(
            javaClass.getResourceAsStream("/weather_response.json")
        ) { "Brak pliku zasobów testowych /weather_response.json" }
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun parsesSavedWeatherResponseCorrectly() {
        val rawJson = loadSampleResponseJson()

        val parsed = WeatherNetwork.json.decodeFromString<WeatherResponse>(rawJson)
        val weatherData = parsed.toWeatherData()

        assertEquals("Tarnów", weatherData.cityName)
        assertEquals(17.0, weatherData.temperature, 0.001)
        assertEquals("zachmurzenie małe", weatherData.description)
        assertEquals(16.4, weatherData.feelsLike, 0.001)
        assertEquals(1016, weatherData.pressure)
        assertEquals(62, weatherData.humidity)
        assertEquals(3.6, weatherData.windSpeed, 0.001)
        assertEquals("02d", weatherData.iconCode)
        assertEquals("https://openweathermap.org/img/wn/02d@2x.png", weatherData.iconUrl)
    }

    @Test
    fun ignoresAdditionalUnknownFieldsInResponse() {
        val baseJson = loadSampleResponseJson()
        val jsonWithUnknownFields = baseJson
            .replace(
                "\"temp\": 17.0,",
                "\"temp\": 17.0,\n    \"uv_index\": 6.2,"
            )
            .replace(
                "\"cod\": 200",
                "\"cod\": 200,\n  \"nowe_pole_serwisu\": \"nieoczekiwana_wartosc\""
            )

        val parsed = WeatherNetwork.json.decodeFromString<WeatherResponse>(jsonWithUnknownFields)
        val weatherData = parsed.toWeatherData()

        assertNotNull(weatherData)
        assertEquals("Tarnów", weatherData.cityName)
        assertEquals(17.0, weatherData.temperature, 0.001)
        assertEquals(16.4, weatherData.feelsLike, 0.001)
        assertEquals(1016, weatherData.pressure)
        assertEquals(62, weatherData.humidity)
        assertEquals(3.6, weatherData.windSpeed, 0.001)
        assertEquals("02d", weatherData.iconCode)
    }
}
