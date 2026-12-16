package com.example.lab7.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class NetworkMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(ConnectivityManager::class.java)

    fun isCurrentlyConnected(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasValidatedInternet()
    }

    fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        val initialState = isCurrentlyConnected()
        Log.d(TAG, "Stan początkowy sieci (validated internet): $initialState")
        trySend(initialState)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val connected = connectivityManager.getNetworkCapabilities(network)
                    ?.hasValidatedInternet() == true
                Log.d(TAG, "onAvailable -> validated internet: $connected")
                trySend(connected)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val connected = networkCapabilities.hasValidatedInternet()
                Log.d(TAG, "onCapabilitiesChanged -> validated internet: $connected")
                trySend(connected)
            }

            override fun onLost(network: Network) {
                Log.d(TAG, "onLost -> brak połączenia z internetem")
                trySend(false)
            }

            override fun onUnavailable() {
                Log.d(TAG, "onUnavailable -> brak sieci")
                trySend(false)
            }
        }

        connectivityManager.registerDefaultNetworkCallback(callback)
        Log.d(TAG, "Zarejestrowano NetworkCallback dla sieci domyślnej")

        awaitClose {
            Log.d(TAG, "Wyrejestrowanie NetworkCallback dla sieci domyślnej")
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }.distinctUntilChanged()

    private fun NetworkCapabilities.hasValidatedInternet(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    companion object {
        private const val TAG = "NetworkMonitor"
    }
}
