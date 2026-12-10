package com.example.recordatorios.data.remote

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Resultado de una operación remota YA interpretado por la capa de datos.
 * Las pantallas nunca ven excepciones ni códigos de Firebase: solo estos casos.
 */
sealed interface ResultadoRemoto<out T> {
    data class Exito<T>(val datos: T) : ResultadoRemoto<T>
    data class SolicitudInvalida(val detalle: String) : ResultadoRemoto<Nothing>  // datos rechazados
    data class ErrorServidor(val detalle: String) : ResultadoRemoto<Nothing>      // falla temporal del servicio
    data object Timeout : ResultadoRemoto<Nothing>
    data object SinConexion : ResultadoRemoto<Nothing>
    data object SinPermiso : ResultadoRemoto<Nothing>     // reglas de seguridad de Firestore
    data object SesionInvalida : ResultadoRemoto<Nothing> // token vencido / cuenta eliminada
    data class Desconocido(val detalle: String) : ResultadoRemoto<Nothing>
}

/** Espera una Task de Firebase dentro de una corrutina (sin bloquear el hilo principal). */
suspend fun <T> Task<T>.esperar(): T? = suspendCancellableCoroutine { continuacion ->
    addOnCompleteListener { tarea ->
        if (tarea.isSuccessful) {
            continuacion.resume(tarea.result)
        } else {
            continuacion.resumeWithException(tarea.exception ?: IllegalStateException("La tarea de Firebase falló"))
        }
    }
}

/** Ejecuta una operación de Firebase y clasifica el resultado o el error. */
suspend fun <T> llamadaSegura(operacion: suspend () -> T): ResultadoRemoto<T> =
    try {
        ResultadoRemoto.Exito(operacion())
    } catch (e: TimeoutCancellationException) {   // va ANTES que CancellationException (es subclase)
        ResultadoRemoto.Timeout
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        when (e.code) {
            Code.PERMISSION_DENIED -> ResultadoRemoto.SinPermiso
            Code.UNAUTHENTICATED -> ResultadoRemoto.SesionInvalida
            Code.UNAVAILABLE -> ResultadoRemoto.SinConexion
            Code.DEADLINE_EXCEEDED -> ResultadoRemoto.Timeout
            Code.INVALID_ARGUMENT, Code.FAILED_PRECONDITION, Code.OUT_OF_RANGE,
            Code.ALREADY_EXISTS, Code.NOT_FOUND -> ResultadoRemoto.SolicitudInvalida(e.code.name)
            else -> ResultadoRemoto.ErrorServidor(e.code.name)   // INTERNAL, ABORTED, UNKNOWN, RESOURCE_EXHAUSTED...
        }
    } catch (e: FirebaseNetworkException) {
        ResultadoRemoto.SinConexion
    } catch (e: Exception) {
        ResultadoRemoto.Desconocido(e.message ?: e.javaClass.simpleName)
    }

/** Texto comprensible para mostrar al usuario. */
fun ResultadoRemoto<*>.describir(): String = when (this) {
    is ResultadoRemoto.Exito -> "Sincronizado correctamente"
    is ResultadoRemoto.SolicitudInvalida -> "Firebase rechazó los datos ($detalle)"
    is ResultadoRemoto.ErrorServidor -> "Error del servicio en la nube ($detalle). Se reintentará"
    ResultadoRemoto.Timeout -> "La nube tardó demasiado en responder. Se reintentará"
    ResultadoRemoto.SinConexion -> "Sin conexión. Los cambios quedaron guardados en el teléfono"
    ResultadoRemoto.SinPermiso -> "Acceso denegado por las reglas de seguridad (PERMISSION_DENIED)"
    ResultadoRemoto.SesionInvalida -> "La sesión ya no es válida. Inicia sesión nuevamente"
    is ResultadoRemoto.Desconocido -> "Error inesperado: $detalle"
}
