package com.example.recordatorios.ui.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.ModoSimulacion
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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

    private val _falloGuardado = MutableStateFlow(repositorio.fallarGuardado)
    val falloGuardado: StateFlow<Boolean> = _falloGuardado.asStateFlow()

    private var trabajoCarga: Job? = null

    init {
        cargar()
    }

    fun cargar() {
        trabajoCarga?.cancel()
        trabajoCarga = viewModelScope.launch {
            _uiState.update { ListaUiState.Cargando }
            repositorio.observarRecordatorios()
                .catch { e ->
                    _uiState.update { ListaUiState.Error(e.message ?: "Ocurrió un error inesperado.") }
                }
                .collect { lista ->
                    _uiState.update {
                        if (lista.isEmpty()) ListaUiState.Vacio
                        else ListaUiState.ConDatos(lista.sortedByDescending { r -> r.prioridad.nivel })
                    }
                }
        }
    }

    fun reintentar() = cargar()

    fun simular(modo: ModoSimulacion) {
        repositorio.modoSimulacion = modo
        cargar()
    }

    fun cambiarFalloGuardado(activo: Boolean) {
        repositorio.fallarGuardado = activo
        _falloGuardado.update { activo }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ListaViewModel(ServiceLocator.repositorio) }
        }
    }
}