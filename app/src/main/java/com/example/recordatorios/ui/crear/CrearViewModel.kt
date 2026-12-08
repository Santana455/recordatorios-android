package com.example.recordatorios.ui.crear

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.Prioridad
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado inmutable del formulario
data class CrearUiState(
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: Categoria? = null,
    val prioridad: Prioridad? = null,
    val categorias: List<Categoria> = emptyList(),
    val prioridades: List<Prioridad> = listOf(Prioridad.Alta, Prioridad.Media, Prioridad.Baja),
    val errorTitulo: String? = null,
    val errorDescripcion: String? = null,
    val errorCategoria: String? = null,
    val errorPrioridad: String? = null,
    val enviando: Boolean = false,
    val guardadoExitoso: Boolean = false,
    val errorGeneral: String? = null
) {
    val esValido: Boolean
        get() = CrearViewModel.validarTitulo(titulo) == null &&
                CrearViewModel.validarDescripcion(descripcion) == null &&
                categoria != null && categoria in categorias &&
                prioridad != null

    val puedeGuardar: Boolean get() = esValido && !enviando
}

class CrearViewModel(
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CrearUiState(categorias = repositorio.categorias()))
    val uiState: StateFlow<CrearUiState> = _uiState.asStateFlow()

    fun onTituloChange(valor: String) = _uiState.update {
        it.copy(titulo = valor, errorTitulo = validarTitulo(valor), errorGeneral = null)
    }

    fun onDescripcionChange(valor: String) = _uiState.update {
        it.copy(descripcion = valor, errorDescripcion = validarDescripcion(valor), errorGeneral = null)
    }

    fun onCategoriaChange(categoria: Categoria) = _uiState.update {
        it.copy(
            categoria = categoria,
            errorCategoria = if (categoria in it.categorias) null else "La categoría no es válida.",
            errorGeneral = null
        )
    }

    fun onPrioridadChange(prioridad: Prioridad) = _uiState.update {
        it.copy(prioridad = prioridad, errorPrioridad = null, errorGeneral = null)
    }

    fun guardar() {
        val actual = _uiState.value
        if (actual.enviando) return

        // Validación final de todos los campos
        _uiState.update {
            it.copy(
                errorTitulo = validarTitulo(it.titulo),
                errorDescripcion = validarDescripcion(it.descripcion),
                errorCategoria = when {
                    it.categoria == null -> "Selecciona una categoría."
                    it.categoria !in it.categorias -> "La categoría no es válida."
                    else -> null
                },
                errorPrioridad = if (it.prioridad == null) "Selecciona una prioridad." else null
            )
        }
        if (!_uiState.value.esValido) return

        viewModelScope.launch {
            _uiState.update { it.copy(enviando = true, errorGeneral = null) }
            try {
                repositorio.guardar(
                    titulo = actual.titulo.trim(),
                    descripcion = actual.descripcion.trim().ifBlank { null },
                    categoria = actual.categoria!!,
                    prioridad = actual.prioridad!!
                )
                _uiState.update { it.copy(enviando = false, guardadoExitoso = true) }
            } catch (e: IllegalStateException) {
                _uiState.update {
                    it.copy(enviando = false, errorGeneral = e.message ?: "No se pudo guardar.")
                }
            }
        }
    }

    companion object {
        fun validarTitulo(titulo: String): String? {
            val limpio = titulo.trim()
            return when {
                limpio.length < 4 -> "El título debe tener al menos 4 caracteres."
                limpio.length > 60 -> "El título no puede superar 60 caracteres."
                else -> null
            }
        }

        fun validarDescripcion(descripcion: String): String? =
            if (descripcion.length > 200) "La descripción no puede superar 200 caracteres." else null

        val Factory = viewModelFactory {
            initializer { CrearViewModel(ServiceLocator.repositorio) }
        }
    }
}