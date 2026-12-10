package com.example.recordatorios.ui.detalle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.EstadoRecordatorio
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DetalleUiState {
    data object Cargando : DetalleUiState
    data class Encontrado(val recordatorio: Recordatorio) : DetalleUiState
    data class Error(val mensaje: String) : DetalleUiState
}

class DetalleViewModel(
    savedStateHandle: SavedStateHandle,
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    // El id llega como argumento de navegación ("detalle/{id}")
    val id: Int = checkNotNull(savedStateHandle.get<Int>("id"))

    private val _uiState = MutableStateFlow<DetalleUiState>(DetalleUiState.Cargando)
    val uiState: StateFlow<DetalleUiState> = _uiState.asStateFlow()

    /** Se pone en true cuando el registro se eliminó: la pantalla vuelve al listado. */
    private val _eliminado = MutableStateFlow(false)
    val eliminado: StateFlow<Boolean> = _eliminado.asStateFlow()

    private var trabajo: Job? = null

    init {
        cargar()
    }

    /** Observa el registro en Room: si cambia (edición o sincronización) se actualiza solo. */
    fun cargar() {
        trabajo?.cancel()
        trabajo = viewModelScope.launch {
            _uiState.update { DetalleUiState.Cargando }
            repositorio.observarPorId(id)
                .catch { e -> _uiState.update { DetalleUiState.Error("No se pudo leer el recordatorio: ${e.message}") } }
                .collect { recordatorio ->
                    _uiState.update {
                        if (recordatorio == null) DetalleUiState.Error("No se encontró el recordatorio #$id.")
                        else DetalleUiState.Encontrado(recordatorio)
                    }
                }
        }
    }

    fun alternarCompletado() {
        val actual = (_uiState.value as? DetalleUiState.Encontrado)?.recordatorio ?: return
        viewModelScope.launch {
            repositorio.cambiarCompletado(id, actual.estado !is EstadoRecordatorio.Completado)
        }
    }

    fun eliminar() {
        viewModelScope.launch {
            trabajo?.cancel()          // deja de observar antes de borrar
            repositorio.eliminar(id)
            _eliminado.value = true
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { DetalleViewModel(createSavedStateHandle(), ServiceLocator.repositorio) }
        }
    }
}
