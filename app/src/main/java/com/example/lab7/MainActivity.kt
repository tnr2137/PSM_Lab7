package com.example.lab7

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lab7.data.NetworkMonitor
import com.example.lab7.ui.OfflineBanner
import com.example.lab7.ui.theme.Lab7Theme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialCity = prefs.getString(KEY_LAST_CITY, "") ?: ""

        setContent {
            Lab7Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        initialCity = initialCity,
                        onSaveCity = { cityToSave ->
                            prefs.edit().putString(KEY_LAST_CITY, cityToSave).apply()
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    companion object {
        const val PREFS_NAME = "WEATHER_PREFS"
        const val KEY_LAST_CITY = "LAST_CITY"
    }
}

@Composable
fun MainScreen(
    initialCity: String,
    onSaveCity: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val networkMonitor = remember(context) { NetworkMonitor(context.applicationContext) }
    val isConnected by remember(networkMonitor) {
        networkMonitor.observeConnectivity()
    }.collectAsStateWithLifecycle(initialValue = networkMonitor.isCurrentlyConnected())
    var cityName by remember { mutableStateOf(initialCity) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val weatherLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val savedCity = result.data?.getStringExtra(WeatherActivity.EXTRA_SAVED_CITY)
            if (!savedCity.isNullOrBlank()) {
                onSaveCity(savedCity)
            } else if (cityName.isNotBlank()) {
                onSaveCity(cityName)
            }
            errorMessage = null
        } else if (result.resultCode == android.app.Activity.RESULT_CANCELED) {
            val error = result.data?.getStringExtra(WeatherActivity.EXTRA_ERROR_MESSAGE)
            errorMessage = error ?: "Wystąpił nieokreślony błąd."
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!isConnected) {
            OfflineBanner(
                message = "Brak połączenia z internetem — wyszukiwanie niedostępne",
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Aplikacja Pogodowa",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = cityName,
                onValueChange = {
                    cityName = it
                    errorMessage = null
                },
                label = { Text("Nazwa miasta") },
                singleLine = true,
                isError = errorMessage != null,
                supportingText = {
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (cityName.isNotBlank()) {
                        val intent = Intent(context, WeatherActivity::class.java).apply {
                            putExtra(WeatherActivity.EXTRA_CITY_NAME, cityName.trim())
                        }
                        weatherLauncher.launch(intent)
                    }
                },
                enabled = cityName.isNotBlank() && isConnected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Pobierz pogodę", fontSize = 18.sp)
            }
        }
    }
}
