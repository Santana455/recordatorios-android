package com.example.recordatorios.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Esquema de la tabla "recordatorios" en Room.
 *
 * - id: identificador local estable (lo usa la navegación "detalle/{id}").
 * - uuid: identificador global que también usa el servidor. Es único:
 *   la misma operación enviada dos veces nunca crea dos registros.
 * - estadoSync / intentosSync / ultimoError: control de sincronización.
 * - eliminado: borrado lógico hasta que el servidor confirme la eliminación.
 */
@Entity(
    tableName = "recordatorios",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class RecordatorioEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val uuid: String,
    val titulo: String,
    val descripcion: String?,
    val categoriaId: Int,
    val categoriaNombre: String,
    val prioridad: String,          // "ALTA" | "MEDIA" | "BAJA"
    val estado: String,             // "PENDIENTE" | "COMPLETADO" | "VENCIDO"
    val diasAtraso: Int = 0,
    val fechaLimite: String?,       // "AAAA-MM-DD"
    val actualizadoEn: Long,        // marca de tiempo de la última modificación (versión)
    val estadoSync: String,         // "PENDIENTE" | "SINCRONIZADO" | "ERROR"
    val eliminado: Boolean = false,
    val intentosSync: Int = 0,
    val ultimoError: String? = null
)
