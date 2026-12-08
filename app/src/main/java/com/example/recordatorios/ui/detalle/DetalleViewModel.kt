package com.example.recordatorios.ui.detalle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val id: Int = checkNotNull(savedStateHandle.get<Int>("id"))

    private val _uiState = MutableStateFlow<DetalleUiState>(DetalleUiState.Cargando)
    val uiState: StateFlow<DetalleUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        viewModelScope.launch {
            _uiState.update { DetalleUiState.Cargando }
            val recordatorio = repositorio.obtenerPorId(id)
            _uiState.update {
                if (recordatorio == null) DetalleUiState.Error("No se encontró el recordatorio #$id.")
                else DetalleUiState.Encontrado(recordatorio)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { DetalleViewModel(createSavedStateHandle(), ServiceLocator.repositorio) }
        }
    }
}