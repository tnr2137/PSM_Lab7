package com.example.lab7.data

data class WeatherData(
    val cityName: String,
    val temperature: Double,
    val description: String,
    val feelsLike: Double,
    val pressure: Int,
    val humidity: Int,
    val windSpeed: Double,
    val iconCode: String = ""
) {
    val iconUrl: String?
        get() = iconCode.takeIf { it.isNotBlank() }?.let {
            "https://openweathermap.org/img/wn/${it}@2x.png"
        }
}

sealed interface WeatherResult {
    object Loading : WeatherResult
    data class Success(val data: WeatherData) : WeatherResult
    data class Error(val message: String) : WeatherResult
}
