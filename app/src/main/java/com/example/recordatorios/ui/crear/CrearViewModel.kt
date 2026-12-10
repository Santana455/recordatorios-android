package com.example.recordatorios.ui.crear

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.Prioridad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado inmutable del formulario (crear o editar)
data class CrearUiState(
    val idEdicion: Int? = null,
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
    val esEdicion: Boolean get() = idEdicion != null

    val esValido: Boolean
        get() = CrearViewModel.validarTitulo(titulo) == null &&
            CrearViewModel.validarDescripcion(descripcion) == null &&
            categoria != null && categoria in categorias &&
            prioridad != null

    val puedeGuardar: Boolean get() = esValido && !enviando
}

class CrearViewModel(
    savedStateHandle: SavedStateHandle,
    private val repositorio: RecordatorioRepository
) : ViewModel() {

    // Si la ruta es "editar/{id}" llega el id; si es "crear" es null
    private val idEdicion: Int? = savedStateHandle.get<Int>("id")?.takeIf { it > 0 }

    private val _uiState = MutableStateFlow(
        CrearUiState(idEdicion = idEdicion, categorias = repositorio.categorias())
    )
    val uiState: StateFlow<CrearUiState> = _uiState.asStateFlow()

    init {
        if (idEdicion != null) cargarParaEditar(idEdicion)
    }

    private fun cargarParaEditar(id: Int) {
        viewModelScope.launch {
            val existente = repositorio.obtenerPorId(id)
            _uiState.update {
                if (existente == null) {
                    it.copy(errorGeneral = "No se encontró el recordatorio #$id.")
                } else {
                    it.copy(
                        titulo = existente.titulo,
                        descripcion = existente.descripcion.orEmpty(),
                        categoria = it.categorias.firstOrNull { c -> c.id == existente.categoria.id },
                        prioridad = existente.prioridad
                    )
                }
            }
        }
    }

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
        // Evita doble envío: si ya se está guardando (o ya se guardó), un segundo toque no hace nada
        if (actual.enviando || actual.guardadoExitoso) return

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

        // Se marca "enviando" ANTES de lanzar la corrutina (de forma síncrona),
        // así un doble toque rápido no crea dos registros
        _uiState.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            try {
                // Local-first: se guarda en Room al instante; la sincronización ocurre después
                val titulo = actual.titulo.trim()
                val descripcion = actual.descripcion.trim().ifBlank { null }
                if (actual.idEdicion != null) {
                    repositorio.actualizar(actual.idEdicion, titulo, descripcion, actual.categoria!!, actual.prioridad!!)
                } else {
                    repositorio.crear(titulo, descripcion, actual.categoria!!, actual.prioridad!!)
                }
                _uiState.update { it.copy(guardadoExitoso = true) }   // sigue "enviando" hasta salir de la pantalla
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Error de almacenamiento (por ejemplo, disco lleno): se informa sin cerrar la app
                _uiState.update {
                    it.copy(enviando = false, errorGeneral = "No se pudo guardar en el teléfono: ${e.message}")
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
            initializer { CrearViewModel(createSavedStateHandle(), ServiceLocator.repositorio) }
        }
    }
}
