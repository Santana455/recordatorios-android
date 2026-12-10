package com.example.recordatorios.data.remote

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Resultado de una llamada remota ya interpretado por la capa de datos.
 * Las pantallas nunca ven códigos HTTP ni excepciones de red.
 */
sealed interface ResultadoRemoto<out T> {
    data class Exito<T>(val datos: T) : ResultadoRemoto<T>
    data class SolicitudInvalida(val codigo: Int, val detalle: String) : ResultadoRemoto<Nothing> // 4xx
    data class ErrorServidor(val codigo: Int) : ResultadoRemoto<Nothing>                         // 5xx
    data object Timeout : ResultadoRemoto<Nothing>
    data object SinConexion : ResultadoRemoto<Nothing>
    data class Desconocido(val detalle: String) : ResultadoRemoto<Nothing>
}

/** Ejecuta una llamada Retrofit y clasifica la respuesta o el error. */
@Suppress("UNCHECKED_CAST")
suspend fun <T> llamadaSegura(llamada: suspend () -> Response<T>): ResultadoRemoto<T> =
    try {
        val respuesta = llamada()
        val codigo = respuesta.code()
        when {
            respuesta.isSuccessful -> ResultadoRemoto.Exito(respuesta.body() as T)
            codigo in 400..499 -> ResultadoRemoto.SolicitudInvalida(
                codigo, respuesta.errorBody()?.string() ?: "Solicitud inválida"
            )
            codigo >= 500 -> ResultadoRemoto.ErrorServidor(codigo)
            else -> ResultadoRemoto.Desconocido("Respuesta HTTP inesperada: $codigo")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocketTimeoutException) {      // va antes que IOException (es una subclase)
        ResultadoRemoto.Timeout
    } catch (e: IOException) {                 // sin red, DNS, conexión rechazada...
        ResultadoRemoto.SinConexion
    } catch (e: Exception) {
        ResultadoRemoto.Desconocido(e.message ?: e.javaClass.simpleName)
    }

/** Texto comprensible para mostrar al usuario. */
fun ResultadoRemoto<*>.describir(): String = when (this) {
    is ResultadoRemoto.Exito -> "Sincronizado correctamente"
    is ResultadoRemoto.SolicitudInvalida -> "El servidor rechazó los datos (HTTP $codigo)"
    is ResultadoRemoto.ErrorServidor -> "Error del servidor (HTTP $codigo). Se reintentará"
    ResultadoRemoto.Timeout -> "El servidor tardó demasiado en responder. Se reintentará"
    ResultadoRemoto.SinConexion -> "Sin conexión. Los cambios quedaron guardados en el teléfono"
    is ResultadoRemoto.Desconocido -> "Error inesperado: $detalle"
}
