package com.example.lab7

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.lab7.data.WeatherData
import com.example.lab7.ui.OfflineBanner
import com.example.lab7.ui.WeatherViewModel
import com.example.lab7.ui.theme.Lab7Theme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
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
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: WeatherViewModel = viewModel(
        factory = WeatherViewModel.provideFactory(application, cityName, apiKey)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = context as? Activity

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onForeground()
                Lifecycle.Event.ON_STOP -> {
                    if (activity?.isChangingConfigurations != true) {
                        viewModel.onBackground()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.weatherData, uiState.isLoading, uiState.errorMessage) {
        if (uiState.weatherData != null) {
            onSuccessResult(cityName)
        } else if (!uiState.isLoading && uiState.errorMessage != null) {
            onFinishWithError(uiState.errorMessage!!)
        }
    }

    val weatherData = uiState.weatherData
    if (weatherData == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.isLoading) {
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
            } else if (uiState.errorMessage != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(text = uiState.errorMessage!!, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onBackClicked) {
                        Text("Powrót")
                    }
                }
            }
        }
    } else {
        val pullToRefreshState = rememberPullToRefreshState()

        Column(modifier = modifier.fillMaxSize()) {
            if (!uiState.isConnected) {
                OfflineBanner(message = "Brak połączenia z internetem — odświeżanie niedostępne")
            }

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { viewModel.refresh() },
                state = pullToRefreshState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    WeatherDetailsView(
                        data = weatherData,
                        isConnected = uiState.isConnected,
                        lastUpdatedMillis = uiState.lastUpdatedMillis,
                        refreshError = uiState.errorMessage,
                        onBackClicked = onBackClicked,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = maxHeight)
                            .padding(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WeatherDetailsView(
    data: WeatherData,
    isConnected: Boolean,
    lastUpdatedMillis: Long?,
    refreshError: String?,
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember(lastUpdatedMillis) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(lastUpdatedMillis) {
        if (lastUpdatedMillis != null) {
            while (true) {
                delay(30_000L)
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    val formattedDescription = data.description.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
    }

    Column(
        modifier = modifier,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = data.iconUrl,
                    contentDescription = formattedDescription,
                    placeholder = painterResource(R.drawable.ic_weather_placeholder),
                    error = painterResource(R.drawable.ic_weather_error),
                    fallback = painterResource(R.drawable.ic_weather_error),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(72.dp)
                )
                Text(
                    text = "${String.format(Locale.getDefault(), "%.1f", data.temperature)}°C",
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = formattedDescription,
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

            if (refreshError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = refreshError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (lastUpdatedMillis != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val timeText = remember(lastUpdatedMillis) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastUpdatedMillis))
                }
                val statusText = if (isConnected) {
                    "Zaktualizowano o $timeText"
                } else {
                    val minutesAgo = ((nowMillis - lastUpdatedMillis).coerceAtLeast(0L) / 60_000L).toInt()
                    val ageText = when (minutesAgo) {
                        0 -> "dane sprzed mniej niż minuty"
                        1 -> "dane sprzed 1 minuty"
                        else -> "dane sprzed $minutesAgo minut"
                    }
                    "Zaktualizowano o $timeText ($ageText)"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onBackClicked,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 16.dp)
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
