package com.example.lab7.data

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

object WeatherRepository {
    suspend fun fetchWeather(cityName: String, apiKey: String): WeatherResult {
        if (apiKey.isBlank() || apiKey == "tu_wpisac_klucz") {
            return WeatherResult.Error("Brak prawidłowego klucza API (podaj klucz w local.properties).")
        }

        val trimmedCity = cityName.trim()
        val queryParam = if (trimmedCity.contains(",")) trimmedCity else "$trimmedCity,pl"

        return try {
            val response = WeatherNetwork.api.getCurrentWeather(
                cityQuery = queryParam,
                apiKey = apiKey
            )
            WeatherResult.Success(response.toWeatherData(fallbackCity = trimmedCity))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            when (e.code()) {
                404 -> WeatherResult.Error("Nie ma takiego miasta (błąd 404).")
                401 -> WeatherResult.Error("Klucz API został odrzucony (błąd 401).")
                else -> WeatherResult.Error("Błąd serwera (kod: ${e.code()}).")
            }
        } catch (e: IOException) {
            WeatherResult.Error("Brak połączenia z siecią lub przekroczony czas oczekiwania.")
        } catch (e: SerializationException) {
            WeatherResult.Error("Odpowiedź serwera w nieoczekiwanym kształcie.")
        } catch (e: Exception) {
            WeatherResult.Error("Nieoczekiwany błąd: ${e.localizedMessage}")
        }
    }
}
