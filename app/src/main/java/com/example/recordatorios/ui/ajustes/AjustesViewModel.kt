package com.example.recordatorios.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.EstadoSincronizacion
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.data.preferencias.Orden
import com.example.recordatorios.data.preferencias.Preferencias
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.preferencias.Tema
import com.example.recordatorios.data.remote.ModoServidor
import com.example.recordatorios.data.remote.ServidorSimulado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AjustesViewModel(
    private val preferencias: PreferenciasRepository,
    private val repositorio: RecordatorioRepository,
    private val servidor: ServidorSimulado?,
    val urlBase: String
) : ViewModel() {

    val prefs: StateFlow<Preferencias> = preferencias.preferencias
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Preferencias())

    val hayConexion: StateFlow<Boolean> = repositorio.hayConexion
    val estadoSync: StateFlow<EstadoSincronizacion> = repositorio.estadoSincronizacion
    val pendientes: StateFlow<Int> = repositorio.cantidadPendientes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val usaServidorSimulado: Boolean = servidor != null
    val modoServidor: StateFlow<ModoServidor> = servidor?.modo ?: MutableStateFlow(ModoServidor.NORMAL)
    val registrosServidor: StateFlow<Int> = servidor?.cantidad ?: MutableStateFlow(0)

    // Las escrituras en DataStore son suspendidas y corren en viewModelScope
    fun cambiarTema(tema: Tema) = viewModelScope.launch { preferencias.cambiarTema(tema) }
    fun cambiarMostrarCompletados(valor: Boolean) = viewModelScope.launch { preferencias.cambiarMostrarCompletados(valor) }
    fun cambiarOrden(orden: Orden) = viewModelScope.launch { preferencias.cambiarOrden(orden) }
    fun guardarValorInvalido() = viewModelScope.launch { preferencias.guardarValorInvalido() }
    fun restablecer() = viewModelScope.launch { preferencias.restablecer() }

    fun cambiarModoServidor(modo: ModoServidor) {
        servidor?.cambiarModo(modo)
    }

    fun sincronizar() = viewModelScope.launch { repositorio.sincronizar() }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                AjustesViewModel(
                    preferencias = ServiceLocator.preferencias,
                    repositorio = ServiceLocator.repositorio,
                    servidor = ServiceLocator.servidorSimulado,
                    urlBase = ServiceLocator.urlBase
                )
            }
        }
    }
}
