package com.example.recordatorios.ui.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.EstadoSincronizacion
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estados mutuamente excluyentes de la pantalla de listado
sealed interface ListaUiState {
    data object Cargando : ListaUiState
    data object Vacio : ListaUiState
    data class ConDatos(val recordatorios: List<Recordatorio>) : ListaUiState
    data class Error(val mensaje: String) : ListaUiState
}

class ListaViewModel(
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ListaUiState>(ListaUiState.Cargando)
    val uiState: StateFlow<ListaUiState> = _uiState.asStateFlow()

    val hayConexion: StateFlow<Boolean> = repositorio.hayConexion
    val estadoSync: StateFlow<EstadoSincronizacion> = repositorio.estadoSincronizacion
    val pendientes: StateFlow<Int> = repositorio.cantidadPendientes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private var trabajoCarga: Job? = null

    init {
        cargar()
    }

    /** Observa Room a través del repositorio: cualquier cambio en la base llega solo. */
    fun cargar() {
        trabajoCarga?.cancel()
        trabajoCarga = viewModelScope.launch {
            _uiState.update { ListaUiState.Cargando }
            repositorio.observarRecordatorios()
                .catch { e ->
                    _uiState.update {
                        ListaUiState.Error("No se pudieron leer los recordatorios guardados: ${e.message}")
                    }
                }
                .collect { lista ->
                    _uiState.update {
                        if (lista.isEmpty()) ListaUiState.Vacio else ListaUiState.ConDatos(lista)
                    }
                }
        }
    }

    fun reintentar() = cargar()

    fun sincronizar() {
        viewModelScope.launch { repositorio.sincronizar() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ListaViewModel(ServiceLocator.repositorio) }
        }
    }
}
