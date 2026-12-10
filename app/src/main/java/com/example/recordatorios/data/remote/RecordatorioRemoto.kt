package com.example.recordatorios.data.remote

/**
 * Modelo REMOTO: representa el documento guardado en Cloud Firestore en
 *   users/{uid}/reminders/{id}
 * No depende de Room ni de la interfaz. El repositorio lo transforma a entidad.
 */
data class RecordatorioRemoto(
    val id: String,               // = uuid local (identificador estable Room <-> Firestore)
    val uid: String,              // dueño del documento (lo verifican las reglas de seguridad)
    val titulo: String,
    val descripcion: String?,
    val categoriaId: Int,
    val categoriaNombre: String,
    val prioridad: String,        // "ALTA" | "MEDIA" | "BAJA"
    val estado: String,           // "PENDIENTE" | "COMPLETADO" | "VENCIDO"
    val diasAtraso: Int,
    val fechaLimite: String?,
    val actualizadoEn: Long
)
