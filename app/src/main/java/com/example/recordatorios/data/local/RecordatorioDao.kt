package com.example.recordatorios.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordatorioDao {

    // ---------- Consultas observables (las usa la interfaz vía repositorio) ----------

    /** Listado completo visible. Filtro por estado: oculta los completados si se pide. */
    @Query(
        """
        SELECT * FROM recordatorios
        WHERE eliminado = 0
          AND (:mostrarCompletados = 1 OR estado != 'COMPLETADO')
        """
    )
    fun observarVisibles(mostrarCompletados: Boolean): Flow<List<RecordatorioEntity>>

    /** Filtro por prioridad ("ALTA", "MEDIA" o "BAJA"). */
    @Query("SELECT * FROM recordatorios WHERE eliminado = 0 AND prioridad = :prioridad")
    fun observarPorPrioridad(prioridad: String): Flow<List<RecordatorioEntity>>

    /** Un recordatorio por identificador local. */
    @Query("SELECT * FROM recordatorios WHERE id = :id AND eliminado = 0")
    fun observarPorId(id: Int): Flow<RecordatorioEntity?>

    @Query("SELECT COUNT(*) FROM recordatorios WHERE estadoSync != 'SINCRONIZADO'")
    fun observarCantidadPendientes(): Flow<Int>

    // ---------- Consultas puntuales (las usa el repositorio) ----------

    @Query("SELECT * FROM recordatorios WHERE id = :id")
    suspend fun obtenerPorId(id: Int): RecordatorioEntity?

    @Query("SELECT * FROM recordatorios WHERE uuid = :uuid LIMIT 1")
    suspend fun obtenerPorUuid(uuid: String): RecordatorioEntity?

    /** Operaciones que todavía no confirma el servidor (pendientes o con error). */
    @Query("SELECT * FROM recordatorios WHERE estadoSync != 'SINCRONIZADO' ORDER BY actualizadoEn")
    suspend fun obtenerPendientes(): List<RecordatorioEntity>

    // ---------- Escritura ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(recordatorio: RecordatorioEntity): Long

    @Update
    suspend fun actualizar(recordatorio: RecordatorioEntity)

    @Delete
    suspend fun eliminar(recordatorio: RecordatorioEntity)

    /**
     * Cambia solo los datos de sincronización, y SOLO si el registro no fue
     * modificado mientras se enviaba (misma versión "actualizadoEn").
     * Devuelve 0 si el usuario lo editó entretanto: queda pendiente para el próximo envío.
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
}
