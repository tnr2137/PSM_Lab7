package com.example.lab7.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.lab7.data.NetworkMonitor
import com.example.lab7.data.WeatherData
import com.example.lab7.data.WeatherRepository
import com.example.lab7.data.WeatherResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.TimeSource

data class WeatherUiState(
    val cityName: String = "",
    val weatherData: WeatherData? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val isConnected: Boolean = true,
    val lastUpdatedMillis: Long? = null
)

class WeatherViewModel(
    application: Application,
    private val cityName: String,
    private val apiKey: String
) : AndroidViewModel(application) {

    private val networkMonitor = NetworkMonitor(application)

    private val _isForeground = MutableStateFlow(true)
    private val _isConnected = MutableStateFlow(networkMonitor.isCurrentlyConnected())

    private val _uiState = MutableStateFlow(
        WeatherUiState(
            cityName = cityName,
            isConnected = _isConnected.value
        )
    )
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var wasDisconnected = !_isConnected.value
    private var isFetchInProgress = false
    private var autoRefreshJob: Job? = null

    init {
        if (cityName.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Nie podano nazwy miasta."
                )
            }
        } else {
            viewModelScope.launch {
                _isForeground.collectLatest { foreground ->
                    if (foreground) {
                        networkMonitor.observeConnectivity().collect { connected ->
                            handleConnectivityChange(connected)
                        }
                    }
                }
            }

            viewModelScope.launch {
                fetchWeather(trigger = "initial", isManualRefresh = false)
            }

            startAutoRefreshLoop()
        }
    }

    fun onForeground() {
        _isForeground.value = true
    }

    fun onBackground() {
        _isForeground.value = false
    }

    fun refresh() {
        if (!_uiState.value.isConnected) {
            Log.d(TAG, "Pominięto ręczne odświeżenie dla '$cityName' — brak połączenia z internetem")
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    errorMessage = "Brak połączenia z internetem — odświeżanie niedostępne."
                )
            }
            return
        }

        viewModelScope.launch {
            val succeeded = fetchWeather(trigger = "manual", isManualRefresh = true)
            if (succeeded) {
                startAutoRefreshLoop()
            }
        }
    }

    private fun handleConnectivityChange(connected: Boolean) {
        _isConnected.value = connected
        _uiState.update { it.copy(isConnected = connected) }

        if (!connected) {
            wasDisconnected = true
        } else if (wasDisconnected) {
            wasDisconnected = false
            if (_uiState.value.weatherData != null) {
                _uiState.update { it.copy(errorMessage = null) }
                viewModelScope.launch {
                    val succeeded = fetchWeather(trigger = "reconnect", isManualRefresh = false)
                    if (succeeded) {
                        startAutoRefreshLoop()
                    }
                }
            }
        }
    }

    private suspend fun fetchWeather(trigger: String, isManualRefresh: Boolean): Boolean {
        if (isFetchInProgress) return false
        isFetchInProgress = true

        val timeText = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        Log.d(TAG, "[$timeText] Zapytanie o pogodę dla '$cityName' (powód: $trigger)")

        if (isManualRefresh) {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
        } else if (_uiState.value.weatherData == null) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        }

        if (!_uiState.value.isConnected && _uiState.value.weatherData == null) {
            isFetchInProgress = false
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = "Brak połączenia z siecią lub przekroczony czas oczekiwania."
                )
            }
            return false
        }

        return try {
            when (val result = WeatherRepository.fetchWeather(cityName, apiKey)) {
                is WeatherResult.Success -> {
                    _uiState.update {
                        it.copy(
                            weatherData = result.data,
                            errorMessage = null,
                            lastUpdatedMillis = System.currentTimeMillis()
                        )
                    }
                    true
                }
                is WeatherResult.Error -> {
                    _uiState.update {
                        it.copy(errorMessage = result.message)
                    }
                    false
                }
                is WeatherResult.Loading -> false
            }
        } finally {
            isFetchInProgress = false
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false
                )
            }
        }
    }

    private fun startAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            var remainingMs = AUTO_REFRESH_INTERVAL_MS
            while (isActive) {
                combine(_isForeground, _isConnected) { fg, conn -> fg && conn }.first { it }
                val mark = TimeSource.Monotonic.markNow()
                val intervalElapsed = withTimeoutOrNull(remainingMs) {
                    combine(_isForeground, _isConnected) { fg, conn -> fg && conn }.first { !it }
                    false
                } ?: true

                if (intervalElapsed) {
                    if (_isForeground.value && _isConnected.value && _uiState.value.weatherData != null) {
                        fetchWeather(trigger = "auto", isManualRefresh = false)
                    }
                    remainingMs = AUTO_REFRESH_INTERVAL_MS
                } else {
                    val elapsed = mark.elapsedNow().inWholeMilliseconds
                    remainingMs = (remainingMs - elapsed).coerceAtLeast(1_000L)
                }
            }
        }
    }

    companion object {
        private const val TAG = "WeatherViewModel"
        private const val AUTO_REFRESH_INTERVAL_MS = 5 * 60 * 1000L

        fun provideFactory(
            application: Application,
            cityName: String,
            apiKey: String
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(WeatherViewModel::class.java)) {
                    return WeatherViewModel(application, cityName, apiKey) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
