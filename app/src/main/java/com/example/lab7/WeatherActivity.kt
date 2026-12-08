package com.example.lab7

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lab7.data.WeatherData
import com.example.lab7.data.WeatherRepository
import com.example.lab7.data.WeatherResult
import com.example.lab7.ui.theme.Lab7Theme
import java.util.Locale

class WeatherActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val cityName = intent.getStringExtra(EXTRA_CITY_NAME) ?: ""

        setContent {
            Lab7Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    WeatherScreen(
                        cityName = cityName,
                        apiKey = BuildConfig.OPENWEATHER_API_KEY,
                        modifier = Modifier.padding(innerPadding),
                        onFinishWithError = { errorMsg ->
                            val resultIntent = Intent().apply {
                                putExtra(EXTRA_ERROR_MESSAGE, errorMsg)
                            }
                            setResult(RESULT_CANCELED, resultIntent)
                            finish()
                        },
                        onSuccessResult = { savedCity ->
                            val resultIntent = Intent().apply {
                                putExtra(EXTRA_SAVED_CITY, savedCity)
                            }
                            setResult(RESULT_OK, resultIntent)
                        },
                        onBackClicked = {
                            finish()
                        }
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_SAVED_CITY = "extra_saved_city"
        const val EXTRA_ERROR_MESSAGE = "extra_error_message"

        fun createIntent(context: Context, cityName: String): Intent {
            return Intent(context, WeatherActivity::class.java).apply {
                putExtra(EXTRA_CITY_NAME, cityName)
            }
        }
    }
}

@Composable
fun WeatherScreen(
    cityName: String,
    apiKey: String,
    modifier: Modifier = Modifier,
    onFinishWithError: (String) -> Unit,
    onSuccessResult: (String) -> Unit,
    onBackClicked: () -> Unit
) {
    var weatherState by remember { mutableStateOf<WeatherResult>(WeatherResult.Loading) }

    LaunchedEffect(cityName) {
        if (cityName.isBlank()) {
            onFinishWithError("Nie podano nazwy miasta.")
            return@LaunchedEffect
        }

        val result = WeatherRepository.fetchWeather(cityName, apiKey)
        when (result) {
            is WeatherResult.Success -> {
                onSuccessResult(cityName)
                weatherState = result
            }
            is WeatherResult.Error -> {
                onFinishWithError(result.message)
            }
            is WeatherResult.Loading -> {
                weatherState = result
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when (val state = weatherState) {
            is WeatherResult.Loading -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Pobieranie danych dla: $cityName...",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is WeatherResult.Success -> {
                WeatherDetailsView(
                    data = state.data,
                    onBackClicked = onBackClicked
                )
            }
            is WeatherResult.Error -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(text = state.message, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onBackClicked) {
                        Text("Powrót")
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherDetailsView(
    data: WeatherData,
    onBackClicked: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = data.cityName,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${String.format(Locale.getDefault(), "%.1f", data.temperature)}°C",
                fontSize = 54.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = data.description.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Spacer(modifier = Modifier.height(32.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WeatherDetailRow(
                        label = "Odczuwalna temperatura:",
                        value = "${String.format(Locale.getDefault(), "%.1f", data.feelsLike)}°C"
                    )
                    WeatherDetailRow(
                        label = "Ciśnienie:",
                        value = "${data.pressure} hPa"
                    )
                    WeatherDetailRow(
                        label = "Wilgotność:",
                        value = "${data.humidity}%"
                    )
                    WeatherDetailRow(
                        label = "Prędkość wiatru:",
                        value = "${String.format(Locale.getDefault(), "%.1f", data.windSpeed)} m/s"
                    )
                }
            }
        }

        Button(
            onClick = onBackClicked,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Text("Powrót", fontSize = 18.sp)
        }
    }
}

@Composable
fun WeatherDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
