package com.example.recordatorios.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Todas las consultas reciben el uid: cada cuenta solo ve sus propios registros. */
@Dao
interface RecordatorioDao {

    // ---------- Consultas observables (las usa la interfaz vía repositorio) ----------

    /** Listado visible de la cuenta. Filtro por estado: oculta los completados si se pide. */
    @Query(
        """
        SELECT * FROM recordatorios
        WHERE uid = :uid AND eliminado = 0
          AND (:mostrarCompletados = 1 OR estado != 'COMPLETADO')
        """
    )
    fun observarVisibles(uid: String, mostrarCompletados: Boolean): Flow<List<RecordatorioEntity>>

    /** Filtro por prioridad ("ALTA", "MEDIA" o "BAJA"). */
    @Query("SELECT * FROM recordatorios WHERE uid = :uid AND eliminado = 0 AND prioridad = :prioridad")
    fun observarPorPrioridad(uid: String, prioridad: String): Flow<List<RecordatorioEntity>>

    /** Un recordatorio por identificador local (solo si pertenece a la cuenta). */
    @Query("SELECT * FROM recordatorios WHERE id = :id AND uid = :uid AND eliminado = 0")
    fun observarPorId(id: Int, uid: String): Flow<RecordatorioEntity?>

    @Query("SELECT COUNT(*) FROM recordatorios WHERE uid = :uid AND estadoSync != 'SINCRONIZADO'")
    fun observarCantidadPendientes(uid: String): Flow<Int>

    // ---------- Consultas puntuales (las usa el repositorio) ----------

    @Query("SELECT * FROM recordatorios WHERE id = :id AND uid = :uid")
    suspend fun obtenerPorId(id: Int, uid: String): RecordatorioEntity?

    @Query("SELECT * FROM recordatorios WHERE uuid = :uuid LIMIT 1")
    suspend fun obtenerPorUuid(uuid: String): RecordatorioEntity?

    @Query("SELECT * FROM recordatorios WHERE uid = :uid")
    suspend fun obtenerTodos(uid: String): List<RecordatorioEntity>

    /** Operaciones que todavía no confirma la nube (pendientes o con error). */
    @Query("SELECT * FROM recordatorios WHERE uid = :uid AND estadoSync != 'SINCRONIZADO' ORDER BY actualizadoEn")
    suspend fun obtenerPendientes(uid: String): List<RecordatorioEntity>

    @Query("SELECT COUNT(*) FROM recordatorios WHERE uid = :uid AND estadoSync != 'SINCRONIZADO'")
    suspend fun contarPendientes(uid: String): Int

    // ---------- Escritura ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(recordatorio: RecordatorioEntity): Long

    @Update
    suspend fun actualizar(recordatorio: RecordatorioEntity)

    /**
     * Cambia solo los datos de sincronización, y SOLO si el registro no fue
     * modificado mientras se enviaba (misma versión "actualizadoEn").
     */
    @Query(
        """
        UPDATE recordatorios
        SET estadoSync = :estadoSync, intentosSync = :intentos, ultimoError = :error
        WHERE id = :id AND actualizadoEn = :version
        """
    )
    suspend fun marcarSync(id: Int, version: Long, estadoSync: String, intentos: Int, error: String?): Int

    @Query("DELETE FROM recordatorios WHERE id = :id AND actualizadoEn = :version")
    suspend fun eliminarSiNoCambio(id: Int, version: Long): Int

    @Query("DELETE FROM recordatorios WHERE id = :id")
    suspend fun eliminarDefinitivo(id: Int)

    /** Al cerrar sesión: borra la copia local de esa cuenta en este teléfono. */
    @Query("DELETE FROM recordatorios WHERE uid = :uid")
    suspend fun borrarDeUsuario(uid: String): Int
}
