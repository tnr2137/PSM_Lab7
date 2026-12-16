package com.example.lab7.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WeatherResponse(
    val name: String = "",
    val weather: List<WeatherConditionDto> = emptyList(),
    val main: MainWeatherDto,
    val wind: WindDto? = null
)

@Serializable
data class WeatherConditionDto(
    val description: String = "Brak opisu",
    val icon: String = ""
)

@Serializable
data class MainWeatherDto(
    val temp: Double,
    @SerialName("feels_like")
    val feelsLike: Double,
    val pressure: Int,
    val humidity: Int
)

@Serializable
data class WindDto(
    val speed: Double = 0.0
)

fun WeatherResponse.toWeatherData(fallbackCity: String = ""): WeatherData {
    val firstWeather = weather.firstOrNull()
    return WeatherData(
        cityName = name.ifBlank { fallbackCity },
        temperature = main.temp,
        description = firstWeather?.description?.ifBlank { "Brak opisu" } ?: "Brak opisu",
        feelsLike = main.feelsLike,
        pressure = main.pressure,
        humidity = main.humidity,
        windSpeed = wind?.speed ?: 0.0,
        iconCode = firstWeather?.icon ?: ""
    )
}
