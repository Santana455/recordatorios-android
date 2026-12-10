package com.example.recordatorios.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.BuildConfig
import com.example.recordatorios.data.EstadoSincronizacion
import com.example.recordatorios.data.RecordatorioRepository
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.data.auth.AuthRepository
import com.example.recordatorios.data.auth.EstadoSesion
import com.example.recordatorios.data.preferencias.Orden
import com.example.recordatorios.data.preferencias.Preferencias
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.preferencias.Tema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado del cierre de sesión. */
sealed interface EstadoCierre {
    data object Inactivo : EstadoCierre
    data object Preparando : EstadoCierre
    data class ConfirmarPerdida(val pendientes: Int) : EstadoCierre
}

/** Estado de la prueba de seguridad (acceso a datos de otra cuenta). */
data class PruebaSeguridad(
    val uidAjeno: String = "",
    val enCurso: Boolean = false,
    val resultado: String? = null
)

class AjustesViewModel(
    private val preferencias: PreferenciasRepository,
    private val repositorio: RecordatorioRepository,
    auth: AuthRepository
) : ViewModel() {

    val prefs: StateFlow<Preferencias> = preferencias.preferencias
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Preferencias())

    val hayConexion: StateFlow<Boolean> = repositorio.hayConexion
    val estadoSync: StateFlow<EstadoSincronizacion> = repositorio.estadoSincronizacion
    val pendientes: StateFlow<Int> = repositorio.cantidadPendientes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val email: StateFlow<String> = auth.estado
        .map { (it as? EstadoSesion.Activa)?.usuario?.email ?: "-" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "-")
    val uid: StateFlow<String> = auth.estado
        .map { (it as? EstadoSesion.Activa)?.usuario?.uid ?: "-" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "-")

    // Datos de la versión (para relacionar reportes de testers con el artefacto exacto)
    val version = "${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})"
    val variante = "${BuildConfig.FLAVOR}${BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() }}"
    val ambiente = BuildConfig.AMBIENTE
    val rutaNube = "${ServiceLocator.coleccionUsuarios}/{uid}/reminders"

    private val _cierre = MutableStateFlow<EstadoCierre>(EstadoCierre.Inactivo)
    val cierre: StateFlow<EstadoCierre> = _cierre.asStateFlow()

    private val _prueba = MutableStateFlow(PruebaSeguridad())
    val prueba: StateFlow<PruebaSeguridad> = _prueba.asStateFlow()

    // ---------- Preferencias (DataStore) ----------
    fun cambiarTema(tema: Tema) = viewModelScope.launch { preferencias.cambiarTema(tema) }
    fun cambiarMostrarCompletados(valor: Boolean) = viewModelScope.launch { preferencias.cambiarMostrarCompletados(valor) }
    fun cambiarOrden(orden: Orden) = viewModelScope.launch { preferencias.cambiarOrden(orden) }
    fun guardarValorInvalido() = viewModelScope.launch { preferencias.guardarValorInvalido() }
    fun restablecer() = viewModelScope.launch { preferencias.restablecer() }

    fun sincronizar() = viewModelScope.launch { repositorio.sincronizar() }

    // ---------- Cierre de sesión ----------
    /** Primero intenta subir lo pendiente; si algo no se pudo subir, pide confirmación. */
    fun solicitarCierreSesion() {
        if (_cierre.value == EstadoCierre.Preparando) return
        _cierre.value = EstadoCierre.Preparando
        viewModelScope.launch {
            val sinSubir = repositorio.prepararCierreSesion()
            if (sinSubir == 0) repositorio.cerrarSesion()
            else _cierre.value = EstadoCierre.ConfirmarPerdida(sinSubir)
        }
    }

    fun confirmarCierreSesion() {
        viewModelScope.launch { repositorio.cerrarSesion() }
    }

    fun cancelarCierreSesion() {
        _cierre.value = EstadoCierre.Inactivo
    }

    // ---------- Prueba de seguridad ----------
    fun cambiarUidAjeno(valor: String) = _prueba.update { it.copy(uidAjeno = valor, resultado = null) }

    fun probarAccesoAjeno() {
        val uidAjeno = _prueba.value.uidAjeno
        _prueba.update { it.copy(enCurso = true, resultado = null) }
        viewModelScope.launch {
            val texto = repositorio.probarAccesoAjeno(uidAjeno)
            _prueba.update { it.copy(enCurso = false, resultado = texto) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                AjustesViewModel(
                    preferencias = ServiceLocator.preferencias,
                    repositorio = ServiceLocator.repositorio,
                    auth = ServiceLocator.auth
                )
            }
        }
    }
}
