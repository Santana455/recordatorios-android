package com.example.recordatorios.data

import android.util.Log
import com.example.recordatorios.data.auth.AuthRepository
import com.example.recordatorios.data.auth.EstadoSesion
import com.example.recordatorios.data.local.RecordatorioDao
import com.example.recordatorios.data.local.RecordatorioEntity
import com.example.recordatorios.data.preferencias.Orden
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.remote.FuenteRemotaRecordatorios
import com.example.recordatorios.data.remote.RecordatorioRemoto
import com.example.recordatorios.data.remote.ResultadoRemoto
import com.example.recordatorios.data.remote.describir
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.EstadoSync
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

/** Contrato que usan los ViewModel. No expone Room, Firestore ni Firebase. */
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

    /** Intenta sincronizar y devuelve cuántos cambios quedaron sin subir. */
    suspend fun prepararCierreSesion(): Int
    /** Borra la copia local de la cuenta y cierra la sesión. */
    suspend fun cerrarSesion()
    /** Prueba de seguridad: intenta leer los recordatorios de OTRA cuenta. */
    suspend fun probarAccesoAjeno(uidAjeno: String): String
}

/**
 * Repositorio LOCAL-FIRST con Firebase:
 *  1. Toda operación se guarda primero en Room (la interfaz la ve al instante vía Flow).
 *  2. Queda marcada como PENDIENTE y asociada al uid de la cuenta.
 *  3. La sincronización la envía a Firestore (users/{uid}/reminders/{uuid}) cuando hay red,
 *     y actualiza su estado sin crear un registro nuevo (el uuid es el mismo en ambos lados).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RepositorioLocalFirst(
    private val dao: RecordatorioDao,
    private val remota: FuenteRemotaRecordatorios,
    private val preferencias: PreferenciasRepository,
    private val auth: AuthRepository,
    override val hayConexion: StateFlow<Boolean>,
    private val alcance: CoroutineScope
) : RecordatorioRepository {

    private val candado = Mutex()                 // una sola sincronización a la vez
    private val otraVez = AtomicBoolean(false)    // se pidió otra mientras corría una

    private val _estado = MutableStateFlow(EstadoSincronizacion())
    override val estadoSincronizacion: StateFlow<EstadoSincronizacion> = _estado.asStateFlow()

    /** uid de la sesión, como flujo (null = sin sesión). */
    private val uidFlujo: Flow<String?> =
        auth.estado.map { (it as? EstadoSesion.Activa)?.usuario?.uid }

    private fun uidObligatorio(): String =
        auth.uidActual ?: throw IllegalStateException("No hay una sesión activa")

    override val cantidadPendientes: Flow<Int> =
        uidFlujo.flatMapLatest { uid -> if (uid == null) flowOf(0) else dao.observarCantidadPendientes(uid) }

    // ---------- Lectura: SIEMPRE desde Room, solo los datos de la cuenta actual ----------

    override fun observarRecordatorios(): Flow<List<Recordatorio>> =
        combine(uidFlujo, preferencias.preferencias) { uid, prefs -> uid to prefs }
            .flatMapLatest { (uid, prefs) ->
                if (uid == null) flowOf(emptyList<Recordatorio>())
                else dao.observarVisibles(uid, prefs.mostrarCompletados).map { lista ->
                    val ordenada = when (prefs.orden) {
                        Orden.PRIORIDAD -> lista.sortedByDescending { nivelPrioridad(it.prioridad) }
                        Orden.TITULO -> lista.sortedBy { it.titulo.lowercase() }
                        Orden.RECIENTES -> lista.sortedByDescending { it.actualizadoEn }
                    }
                    ordenada.map { it.aDominio() }
                }
            }

    override fun observarPorId(id: Int): Flow<Recordatorio?> =
        uidFlujo.flatMapLatest { uid ->
            if (uid == null) flowOf<Recordatorio?>(null) else dao.observarPorId(id, uid).map { it?.aDominio() }
        }

    override suspend fun obtenerPorId(id: Int): Recordatorio? {
        val uid = auth.uidActual ?: return null
        return dao.obtenerPorId(id, uid)?.takeIf { !it.eliminado }?.aDominio()
    }

    override fun categorias(): List<Categoria> = DatosSimulados.categorias.toList()

    // ---------- Escritura: primero Room, después sincronizar ----------

    override suspend fun crear(
        titulo: String, descripcion: String?, categoria: Categoria, prioridad: Prioridad
    ): Int {
        val nuevo = RecordatorioEntity(
            uuid = UUID.randomUUID().toString(),       // identificador estable Room <-> Firestore
            uid = uidObligatorio(),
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
        val actual = dao.obtenerPorId(id, uidObligatorio()) ?: return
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
        val actual = dao.obtenerPorId(id, uidObligatorio()) ?: return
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

    /** Borrado lógico: desaparece de la interfaz, y se borra de Room cuando Firestore confirma. */
    override suspend fun eliminar(id: Int) {
        val actual = dao.obtenerPorId(id, uidObligatorio()) ?: return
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
            val uid = auth.uidActual
            if (uid == null) {
                _estado.value = EstadoSincronizacion(mensaje = "Inicia sesión para sincronizar")
                return
            }
            if (!hayConexion.value) {
                _estado.update {
                    it.copy(enCurso = false, esError = true,
                        mensaje = "Sin conexión. Los cambios quedan guardados en el teléfono y se enviarán al volver la red.")
                }
                return
            }
            _estado.update { it.copy(enCurso = true, mensaje = "Sincronizando con la nube...", esError = false) }

            // 1) Subir operaciones pendientes de ESTA cuenta
            var problema: ResultadoRemoto<*>? = null
            for (pendiente in dao.obtenerPendientes(uid)) {
                val resultado = if (pendiente.eliminado) {
                    remota.eliminar(uid, pendiente.uuid)
                } else {
                    remota.guardar(uid, pendiente.aRemoto())      // set() idempotente por uuid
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
                    ResultadoRemoto.SinConexion -> {
                        problema = resultado
                        break   // no tiene sentido seguir intentando sin red
                    }
                    ResultadoRemoto.SesionInvalida -> {
                        problema = resultado
                        break
                    }
                    else -> {
                        // SinPermiso, SolicitudInvalida, ErrorServidor, Timeout, Desconocido:
                        // el dato local se conserva y queda en ERROR para reintentar
                        dao.marcarSync(pendiente.id, pendiente.actualizadoEn, EstadoSync.ERROR.name,
                            pendiente.intentosSync + 1, resultado.describir())
                        problema = resultado
                    }
                }
            }

            // 2) Descargar de Firestore y fusionar en Room (recupera datos de otro dispositivo)
            if (problema == null) {
                when (val remoto = remota.listar(uid)) {
                    is ResultadoRemoto.Exito -> fusionar(uid, remoto.datos)
                    else -> problema = remoto
                }
            }

            if (problema == ResultadoRemoto.SesionInvalida) {
                auth.invalidarSesion(ResultadoRemoto.SesionInvalida.describir())
            }

            _estado.value = if (problema == null) {
                EstadoSincronizacion(mensaje = "Todo sincronizado", ultimaSincronizacion = System.currentTimeMillis())
            } else {
                EstadoSincronizacion(mensaje = problema.describir(), esError = true,
                    ultimaSincronizacion = _estado.value.ultimaSincronizacion)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("SYNC", "Error de almacenamiento durante la sincronización", e)
            _estado.value = EstadoSincronizacion(mensaje = "No se pudo acceder a la base local: ${e.message}", esError = true)
        } finally {
            candado.unlock()
            if (otraVez.getAndSet(false)) lanzarSincronizacion()
        }
    }

    /**
     * Fusiona los datos de Firestore en Room usando el uuid: nunca duplica.
     * - Documento nuevo en la nube (creado en otro dispositivo) -> se inserta.
     * - Documento más nuevo en la nube y sin cambios locales pendientes -> se actualiza.
     * - Registro local sincronizado que ya no está en la nube (borrado en otro dispositivo) -> se elimina.
     */
    private suspend fun fusionar(uid: String, remotos: List<RecordatorioRemoto>) {
        val idsRemotos = remotos.map { it.id }.toSet()
        for (r in remotos) {
            val local = dao.obtenerPorUuid(r.id)
            when {
                local == null -> dao.insertar(r.aEntidad(uid))
                local.uid != uid -> Log.w("SYNC", "uuid ${r.id} pertenece a otra cuenta; se ignora")
                local.estadoSync == EstadoSync.SINCRONIZADO.name && r.actualizadoEn > local.actualizadoEn ->
                    dao.actualizar(r.aEntidad(uid, idLocal = local.id))
            }
        }
        for (local in dao.obtenerTodos(uid)) {
            if (local.estadoSync == EstadoSync.SINCRONIZADO.name && local.uuid !in idsRemotos) {
                dao.eliminarDefinitivo(local.id)
            }
        }
    }

    // ---------- Sesión y seguridad ----------

    override suspend fun prepararCierreSesion(): Int {
        val uid = auth.uidActual ?: return 0
        sincronizar()
        return dao.contarPendientes(uid)
    }

    override suspend fun cerrarSesion() {
        val uid = auth.uidActual
        if (uid != null) {
            val borrados = dao.borrarDeUsuario(uid)
            Log.d("AUTH", "Cierre de sesión: se borraron $borrados registros locales de la cuenta")
        }
        _estado.value = EstadoSincronizacion()
        auth.cerrarSesion()
    }

    override suspend fun probarAccesoAjeno(uidAjeno: String): String {
        val propio = auth.uidActual ?: return "Primero inicia sesión"
        if (uidAjeno.isBlank() || uidAjeno == propio) return "Escribe el uid de OTRA cuenta"
        val resultado = remota.listar(uidAjeno.trim())
        Log.w("SEGURIDAD", "Intento de leer datos de otra cuenta -> ${resultado.javaClass.simpleName}")
        return when (resultado) {
            is ResultadoRemoto.Exito -> "¡ATENCIÓN! Se pudieron leer ${resultado.datos.size} registros ajenos"
            else -> resultado.describir()
        }
    }
}
