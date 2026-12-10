package com.example.recordatorios.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Observa la conectividad real del teléfono (modo avión, Wi-Fi apagado, etc.). */
class MonitorRed(context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    private val _hayConexion = MutableStateFlow(estadoActual())
    val hayConexion: StateFlow<Boolean> = _hayConexion.asStateFlow()

    init {
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _hayConexion.value = true
            }

            override fun onLost(network: Network) {
                _hayConexion.value = false
            }

            override fun onCapabilitiesChanged(network: Network, capacidades: NetworkCapabilities) {
                _hayConexion.value = capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        })
    }

    private fun estadoActual(): Boolean {
        val capacidades = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
