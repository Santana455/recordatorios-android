package com.example.recordatorios.data.remote

import android.util.Log
import com.example.recordatorios.data.DatosSimulados
import com.example.recordatorios.model.EstadoRecordatorio
import com.example.recordatorios.model.Prioridad
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Modos para probar cada respuesta posible del servidor. */
enum class ModoServidor(val descripcion: String) {
    NORMAL("Responde correctamente (200)"),
    ERROR_500("Error del servidor (500)"),
    ERROR_400("Solicitud inválida (400)"),
    TIMEOUT("Tiempo de espera agotado")
}

/**
 * Servicio remoto SIMULADO, implementado como Interceptor de OkHttp.
 * Retrofit y OkHttp funcionan igual que con un servidor real: se arma la petición,
 * se serializa el JSON y se interpreta la respuesta HTTP. Lo único simulado es quién responde.
 *
 * - Guarda sus datos en un archivo JSON (simula la base de datos del servidor).
 * - Si el teléfono no tiene red, falla igual que un servidor real (UnknownHostException).
 * - Se puede forzar error 500, 400 o timeout desde la pantalla de Ajustes.
 */
class ServidorSimulado(
    private val archivo: File,
    private val hayConexion: () -> Boolean
) : Interceptor {

    private val gson = Gson()
    private val datos: MutableMap<String, RecordatorioDto> = cargar()

    private val _modo = MutableStateFlow(ModoServidor.NORMAL)
    val modo: StateFlow<ModoServidor> = _modo.asStateFlow()

    private val _cantidad = MutableStateFlow(datos.size)
    /** Cantidad de registros en el servidor (sirve para comprobar que no hay duplicados). */
    val cantidad: StateFlow<Int> = _cantidad.asStateFlow()

    fun cambiarModo(nuevo: ModoServidor) {
        _modo.value = nuevo
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val peticion = chain.request()

        if (!hayConexion()) throw UnknownHostException("Sin conexión a internet")
        Thread.sleep(700) // latencia de red simulada (corre en un hilo de OkHttp, no en el principal)

        when (_modo.value) {
            ModoServidor.TIMEOUT -> {
                Thread.sleep(1500)
                throw SocketTimeoutException("Tiempo de espera agotado (simulado)")
            }
            ModoServidor.ERROR_500 ->
                return responder(peticion, 500, """{"error":"Error interno del servidor (simulado)"}""")
            ModoServidor.ERROR_400 ->
                if (peticion.method != "GET") {
                    return responder(peticion, 400, """{"error":"Datos inválidos (simulado)"}""")
                }
            ModoServidor.NORMAL -> Unit
        }

        val segmentos = peticion.url.pathSegments.filter { it.isNotBlank() }
        val id = segmentos.lastOrNull()?.takeIf { it != "recordatorios" }

        return synchronized(datos) {
            when (peticion.method) {
                "GET" -> responder(peticion, 200, gson.toJson(datos.values.toList()))
                "PUT" -> {
                    if (id == null) return@synchronized responder(peticion, 400, """{"error":"Falta id"}""")
                    val buffer = Buffer()
                    peticion.body?.writeTo(buffer)
                    val dto = gson.fromJson(buffer.readUtf8(), RecordatorioDto::class.java)
                    datos[id] = dto            // crea o reemplaza: idempotente
                    guardar()
                    responder(peticion, 200, gson.toJson(dto))
                }
                "DELETE" -> {
                    if (id != null) datos.remove(id)
                    guardar()
                    responder(peticion, 200, "")
                }
                else -> responder(peticion, 405, """{"error":"Método no permitido"}""")
            }
        }
    }

    private fun responder(peticion: Request, codigo: Int, json: String): Response =
        Response.Builder()
            .request(peticion)
            .protocol(Protocol.HTTP_1_1)
            .code(codigo)
            .message(if (codigo < 400) "OK" else "Error")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()

    private fun cargar(): MutableMap<String, RecordatorioDto> {
        try {
            if (archivo.exists()) {
                val tipo = object : TypeToken<MutableMap<String, RecordatorioDto>>() {}.type
                val leido: MutableMap<String, RecordatorioDto>? = gson.fromJson(archivo.readText(), tipo)
                if (leido != null) return leido
            }
        } catch (e: Exception) {
            Log.w("SERVIDOR", "No se pudo leer el archivo del servidor simulado; se reinicia", e)
        }
        // Primera vez: el servidor parte con los datos de ejemplo de la Actividad 1
        val semilla = DatosSimulados.recordatorios.associate { r ->
            val uuid = "seed-${r.id}"
            uuid to RecordatorioDto(
                id = uuid,
                titulo = r.titulo,
                descripcion = r.descripcion,
                categoriaId = r.categoria.id,
                categoria = r.categoria.nombre,
                prioridad = when (r.prioridad) {
                    Prioridad.Alta -> "ALTA"
                    Prioridad.Media -> "MEDIA"
                    Prioridad.Baja -> "BAJA"
                },
                estado = when (r.estado) {
                    is EstadoRecordatorio.Completado -> "COMPLETADO"
                    is EstadoRecordatorio.Vencido -> "VENCIDO"
                    is EstadoRecordatorio.Pendiente -> "PENDIENTE"
                },
                diasAtraso = (r.estado as? EstadoRecordatorio.Vencido)?.diasAtraso ?: 0,
                fechaLimite = r.fechaLimite,
                actualizadoEn = 1L
            )
        }.toMutableMap()
        archivo.writeText(gson.toJson(semilla))
        return semilla
    }

    private fun guardar() {
        archivo.writeText(gson.toJson(datos))
        _cantidad.value = datos.size
    }
}
