package com.example.recordatorios.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Esquema de la tabla "recordatorios" en Room (fuente local de la interfaz).
 *
 * - id: identificador local (lo usa la navegación "detalle/{id}").
 * - uuid: identificador ESTABLE compartido con Firestore (= id del documento).
 *   La misma operación enviada dos veces modifica el mismo documento, nunca crea una copia.
 * - uid: cuenta dueña del registro. Todas las consultas filtran por uid, así una
 *   cuenta nunca ve en pantalla los datos de otra que usó el mismo teléfono.
 * - estadoSync / intentosSync / ultimoError: control de sincronización.
 * - eliminado: borrado lógico hasta que la nube confirme la eliminación.
 */
@Entity(
    tableName = "recordatorios",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["uid"])]
)
data class RecordatorioEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val uuid: String,
    val uid: String,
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
