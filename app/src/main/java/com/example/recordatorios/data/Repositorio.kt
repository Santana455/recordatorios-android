package com.example.recordatorios.data

import android.util.Log
import com.example.recordatorios.data.local.RecordatorioDao
import com.example.recordatorios.data.local.RecordatorioEntity
import com.example.recordatorios.data.preferencias.Orden
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.remote.RecordatoriosApi
import com.example.recordatorios.data.remote.ResultadoRemoto
import com.example.recordatorios.data.remote.describir
import com.example.recordatorios.data.remote.llamadaSegura
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.EstadoSync
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** Estado de la sincronización que se muestra en la interfaz. */
data class EstadoSincronizacion(
    val enCurso: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false,
    val ultimaSincronizacion: Long? = null
)

/** Contrato que usan los ViewModel. No expone Room, DTO ni Retrofit. */
interface RecordatorioRepository {
    fun observarRecordatorios(): Flow<List<Recordatorio>>
    fun observarPorId(id: Int): Flow<Recordatorio?>
    val cantidadPendientes: Flow<Int>
    val estadoSincronizacion: StateFlow<EstadoSincronizacion>
    val hayConexion: StateFlow<Boolean>
    fun categorias(): List<Categoria>

    suspend fun obtenerPorId(id: Int): Recordatorio?
    suspend fun crear(titulo: String, descripcion: String?, categoria: Categoria, prioridad: Prioridad): Int
    suspend fun actualizar(id: Int, titulo: String, descripcion: String?, categoria: Categoria, prioridad: Prioridad)
    suspend fun cambiarCompletado(id: Int, completado: Boolean)
    suspend fun eliminar(id: Int)
    suspend fun sincronizar()
}

/**
 * Repositorio LOCAL-FIRST:
 *  1. Toda operación se guarda primero en Room (la interfaz la ve al instante vía Flow).
 *  2. Queda marcada como PENDIENTE.
 *  3. La sincronización la envía al servidor cuando hay red y actualiza su estado
 *     sin crear un registro nuevo (el uuid es el mismo en el teléfono y en el servidor).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RepositorioLocalFirst(
    private val dao: RecordatorioDao,
    private val api: RecordatoriosApi,
    private val preferencias: PreferenciasRepository,
    override val hayConexion: StateFlow<Boolean>,
    private val alcance: CoroutineScope
) : RecordatorioRepository {

    private val candado = Mutex()                 // una sola sincronización a la vez
    private val otraVez = AtomicBoolean(false)    // se pidió otra mientras corría una

    private val _estado = MutableStateFlow(EstadoSincronizacion())
    override val estadoSincronizacion: StateFlow<EstadoSincronizacion> = _estado.asStateFlow()

    override val cantidadPendientes: Flow<Int> = dao.observarCantidadPendientes()

    // ---------- Lectura: SIEMPRE desde Room ----------

    override fun observarRecordatorios(): Flow<List<Recordatorio>> =
        preferencias.preferencias.flatMapLatest { prefs ->
            dao.observarVisibles(prefs.mostrarCompletados).map { lista ->
                val ordenada = when (prefs.orden) {
                    Orden.PRIORIDAD -> lista.sortedByDescending { nivelPrioridad(it.prioridad) }
                    Orden.TITULO -> lista.sortedBy { it.titulo.lowercase() }
                    Orden.RECIENTES -> lista.sortedByDescending { it.actualizadoEn }
                }
                ordenada.map { it.aDominio() }
            }
        }

    override fun observarPorId(id: Int): Flow<Recordatorio?> =
        dao.observarPorId(id).map { it?.aDominio() }

    override suspend fun obtenerPorId(id: Int): Recordatorio? =
        dao.obtenerPorId(id)?.takeIf { !it.eliminado }?.aDominio()

    override fun categorias(): List<Categoria> = DatosSimulados.categorias.toList()

    // ---------- Escritura: primero Room, después sincronizar ----------

    override suspend fun crear(
        titulo: String, descripcion: String?, categoria: Categoria, prioridad: Prioridad
    ): Int {
        val nuevo = RecordatorioEntity(
            uuid = UUID.randomUUID().toString(),
            titulo = titulo,
            descripcion = descripcion,
            categoriaId = categoria.id,
            categoriaNombre = categoria.nombre,
            prioridad = prioridad.aTexto(),
            estado = "PENDIENTE",
            fechaLimite = null,
            actualizadoEn = System.currentTimeMillis(),
            estadoSync = EstadoSync.PENDIENTE.name
        )
        val id = dao.insertar(nuevo).toInt()
        lanzarSincronizacion()
        return id
    }

    override suspend fun actualizar(
        id: Int, titulo: String, descripcion: String?, categoria: Categoria, prioridad: Prioridad
    ) {
        val actual = dao.obtenerPorId(id) ?: return
        dao.actualizar(
            actual.copy(
                titulo = titulo,
                descripcion = descripcion,
                categoriaId = categoria.id,
                categoriaNombre = categoria.nombre,
                prioridad = prioridad.aTexto(),
                actualizadoEn = System.currentTimeMillis(),
                estadoSync = EstadoSync.PENDIENTE.name
            )
        )
        lanzarSincronizacion()
    }

    override suspend fun cambiarCompletado(id: Int, completado: Boolean) {
        val actual = dao.obtenerPorId(id) ?: return
        dao.actualizar(
            actual.copy(
                estado = if (completado) "COMPLETADO" else "PENDIENTE",
                diasAtraso = 0,
                actualizadoEn = System.currentTimeMillis(),
                estadoSync = EstadoSync.PENDIENTE.name
            )
        )
        lanzarSincronizacion()
    }

    /** Borrado lógico: desaparece de la interfaz, y se borra de Room cuando el servidor confirma. */
    override suspend fun eliminar(id: Int) {
        val actual = dao.obtenerPorId(id) ?: return
        dao.actualizar(
            actual.copy(
                eliminado = true,
                actualizadoEn = System.currentTimeMillis(),
                estadoSync = EstadoSync.PENDIENTE.name
            )
        )
        lanzarSincronizacion()
    }

    // ---------- Sincronización controlada ----------

    private fun lanzarSincronizacion() {
        alcance.launch { sincronizar() }
    }

    override suspend fun sincronizar() {
        // Si ya hay una sincronización en curso, no se inicia otra (evita envíos duplicados).
        if (!candado.tryLock()) {
            otraVez.set(true)
            Log.d("SYNC", "Ya hay una sincronización en curso; se repetirá al terminar")
            return
        }
        try {
            if (!hayConexion.value) {
                _estado.update {
                    it.copy(enCurso = false, esError = true,
                        mensaje = "Sin conexión. Los cambios quedan guardados en el teléfono y se enviarán al volver la red.")
                }
                return
            }
            _estado.update { it.copy(enCurso = true, mensaje = "Sincronizando...", esError = false) }

            // 1) Subir operaciones pendientes
            var problema: ResultadoRemoto<*>? = null
            for (pendiente in dao.obtenerPendientes()) {
                val resultado = if (pendiente.eliminado) {
                    llamadaSegura { api.eliminar(pendiente.uuid) }
                } else {
                    llamadaSegura { api.guardar(pendiente.uuid, pendiente.aDto()) }
                }
                Log.d("SYNC", "${pendiente.uuid} -> ${resultado.javaClass.simpleName}")

                when (resultado) {
                    is ResultadoRemoto.Exito -> {
                        if (pendiente.eliminado) {
                            dao.eliminarSiNoCambio(pendiente.id, pendiente.actualizadoEn)
                        } else {
                            dao.marcarSync(pendiente.id, pendiente.actualizadoEn,
                                EstadoSync.SINCRONIZADO.name, 0, null)
                        }
                    }
                    is ResultadoRemoto.SolicitudInvalida -> {
                        // Datos rechazados: queda en ERROR para revisar y reintentar
                        dao.marcarSync(pendiente.id, pendiente.actualizadoEn, EstadoSync.ERROR.name,
                            pendiente.intentosSync + 1, resultado.describir())
                        problema = resultado
                    }
                    is ResultadoRemoto.ErrorServidor, ResultadoRemoto.Timeout, is ResultadoRemoto.Desconocido -> {
                        // Error temporal: sigue pendiente y se reintentará
                        dao.marcarSync(pendiente.id, pendiente.actualizadoEn, EstadoSync.ERROR.name,
                            pendiente.intentosSync + 1, resultado.describir())
                        problema = resultado
                    }
                    ResultadoRemoto.SinConexion -> {
                        problema = resultado
                        break   // no tiene sentido seguir intentando sin red
                    }
                }
            }

            // 2) Descargar del servidor y fusionar en Room (solo si la subida no falló por red/servidor)
            if (problema == null) {
                when (val remoto = llamadaSegura { api.listar() }) {
                    is ResultadoRemoto.Exito -> fusionar(remoto.datos.orEmpty())
                    else -> problema = remoto
                }
            }

            _estado.value = if (problema == null) {
                EstadoSincronizacion(mensaje = "Todo sincronizado", ultimaSincronizacion = System.currentTimeMillis())
            } else {
                EstadoSincronizacion(mensaje = problema.describir(), esError = true,
                    ultimaSincronizacion = _estado.value.ultimaSincronizacion)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("SYNC", "Error de almacenamiento durante la sincronización", e)
            _estado.value = EstadoSincronizacion(mensaje = "No se pudo acceder a la base local: ${e.message}", esError = true)
        } finally {
            candado.unlock()
            if (otraVez.getAndSet(false)) lanzarSincronizacion()
        }
    }

    /** Fusiona los datos del servidor en Room usando el uuid: nunca duplica. */
    private suspend fun fusionar(remotos: List<com.example.recordatorios.data.remote.RecordatorioDto>) {
        for (dto in remotos) {
            val local = dao.obtenerPorUuid(dto.id)
            when {
                local == null -> dao.insertar(dto.aEntidad())
                // Si hay un cambio local sin enviar, gana el local (se enviará en la próxima sincronización)
                local.estadoSync == EstadoSync.SINCRONIZADO.name && dto.actualizadoEn > local.actualizadoEn ->
                    dao.actualizar(dto.aEntidad(idLocal = local.id))
            }
        }
    }
}
