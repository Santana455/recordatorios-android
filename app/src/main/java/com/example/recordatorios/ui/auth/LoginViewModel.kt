package com.example.recordatorios.ui.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.data.auth.AuthRepository
import com.example.recordatorios.data.auth.ResultadoAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado de la pantalla de acceso (registro / inicio de sesión). */
data class LoginUiState(
    val email: String = "",
    val contrasena: String = "",
    val modoRegistro: Boolean = false,
    val enCurso: Boolean = false,          // autenticación en curso
    val error: String? = null              // error de autenticación
) {
    val emailValido: Boolean get() = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val contrasenaValida: Boolean get() = contrasena.length >= 6
    val puedeEnviar: Boolean get() = emailValido && contrasenaValida && !enCurso
}

class LoginViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun cambiarEmail(valor: String) = _uiState.update { it.copy(email = valor, error = null) }
    fun cambiarContrasena(valor: String) = _uiState.update { it.copy(contrasena = valor, error = null) }
    fun alternarModo() = _uiState.update { it.copy(modoRegistro = !it.modoRegistro, error = null) }

    fun enviar() {
        val estado = _uiState.value
        if (!estado.puedeEnviar) return
        _uiState.update { it.copy(enCurso = true, error = null) }
        viewModelScope.launch {
            val resultado = if (estado.modoRegistro) {
                auth.registrar(estado.email, estado.contrasena)
            } else {
                auth.iniciarSesion(estado.email, estado.contrasena)
            }
            // La contraseña nunca se guarda: se limpia del estado después del intento
            _uiState.update {
                when (resultado) {
                    ResultadoAuth.Exito -> it.copy(enCurso = false, contrasena = "")
                    is ResultadoAuth.Error -> it.copy(enCurso = false, error = resultado.mensaje, contrasena = "")
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LoginViewModel(ServiceLocator.auth) }
        }
    }
}
