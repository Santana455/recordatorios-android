package com.example.recordatorios.data.auth

import android.util.Log
import com.example.recordatorios.data.remote.esperar
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Identidad autenticada, sin tipos de Firebase (la UI no los conoce). */
data class Usuario(val uid: String, val email: String?)

/** Estado de la sesión que observa la aplicación. */
sealed interface EstadoSesion {
    /** No hay sesión. [mensaje] explica por qué (ej. sesión invalidada). */
    data class SinSesion(val mensaje: String? = null) : EstadoSesion
    data class Activa(val usuario: Usuario) : EstadoSesion
}

/** Resultado de registrar o iniciar sesión, ya traducido para la interfaz. */
sealed interface ResultadoAuth {
    data object Exito : ResultadoAuth
    data class Error(val mensaje: String) : ResultadoAuth
}

/**
 * AUTENTICACIÓN (quién es la persona) con Firebase Authentication.
 * - Firebase guarda y renueva el token de forma segura: la app NO guarda
 *   contraseñas ni tokens en DataStore ni en Room.
 * - La AUTORIZACIÓN (qué datos puede tocar) la deciden las reglas de Firestore.
 */
class AuthRepository(private val auth: FirebaseAuth) {

    private val _estado = MutableStateFlow(estadoDesde(auth.currentUser, null))
    val estado: StateFlow<EstadoSesion> = _estado.asStateFlow()

    /** uid de la sesión actual (o null). */
    val uidActual: String? get() = (estado.value as? EstadoSesion.Activa)?.usuario?.uid

    private var motivoCierre: String? = null

    init {
        // Reacciona a inicio de sesión, cierre y pérdida de la sesión
        auth.addAuthStateListener { fa ->
            _estado.value = estadoDesde(fa.currentUser, motivoCierre)
            Log.d("AUTH", "Estado de sesión: ${_estado.value}")
        }
    }

    private fun estadoDesde(usuario: FirebaseUser?, mensaje: String?): EstadoSesion =
        if (usuario == null) EstadoSesion.SinSesion(mensaje)
        else EstadoSesion.Activa(Usuario(usuario.uid, usuario.email))

    suspend fun registrar(email: String, contrasena: String): ResultadoAuth = ejecutar {
        auth.createUserWithEmailAndPassword(email.trim(), contrasena).esperar()
    }

    suspend fun iniciarSesion(email: String, contrasena: String): ResultadoAuth = ejecutar {
        auth.signInWithEmailAndPassword(email.trim(), contrasena).esperar()
    }

    fun cerrarSesion() {
        motivoCierre = null
        auth.signOut()
    }

    /**
     * Al reabrir la app con una sesión guardada, comprueba con Firebase que siga siendo válida.
     * Si la cuenta fue eliminada o deshabilitada, cierra la sesión y lo informa.
     * Sin conexión no se cierra la sesión (la app sigue funcionando offline).
     */
    suspend fun verificarSesion() {
        val usuario = auth.currentUser ?: return
        try {
            usuario.reload().esperar()
            usuario.getIdToken(false).esperar()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            invalidarSesion("Tu sesión ya no es válida (la cuenta fue eliminada o deshabilitada). Inicia sesión nuevamente.")
        } catch (e: FirebaseNetworkException) {
            Log.w("AUTH", "Sin conexión para verificar la sesión; se mantiene la sesión local")
        } catch (e: Exception) {
            Log.w("AUTH", "No se pudo verificar la sesión: ${e.message}")
        }
    }

    /** Cierra la sesión por pérdida o invalidez y guarda el motivo para mostrarlo. */
    fun invalidarSesion(motivo: String) {
        Log.w("AUTH", "Sesión invalidada: $motivo")
        motivoCierre = motivo
        auth.signOut()
    }

    private suspend fun ejecutar(operacion: suspend () -> Unit): ResultadoAuth =
        try {
            motivoCierre = null
            operacion()
            ResultadoAuth.Exito
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AUTH", "Error de autenticación: ${e.javaClass.simpleName}")
            ResultadoAuth.Error(traducir(e))
        }

    /** Traduce los errores del proveedor a mensajes comprensibles (sin detalles técnicos). */
    private fun traducir(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil: usa al menos 6 caracteres."
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo."
        is FirebaseAuthInvalidUserException -> "No existe una cuenta activa con ese correo."
        is FirebaseAuthInvalidCredentialsException -> "Correo o contraseña incorrectos."
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos."
        is FirebaseNetworkException -> "Sin conexión. Para iniciar sesión necesitas internet."
        else -> "No se pudo completar la operación. Intenta nuevamente."
    }
}
