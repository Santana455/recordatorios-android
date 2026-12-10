package com.example.recordatorios.data

import com.example.recordatorios.data.local.RecordatorioEntity
import com.example.recordatorios.data.remote.RecordatorioRemoto
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.EstadoRecordatorio
import com.example.recordatorios.model.EstadoSync
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.model.Recordatorio

// =====================================================================
// Mapeos explícitos entre capas:
//   Remoto (Firestore)  <->  Entidad (Room)  ->  Modelo de dominio (UI)
// =====================================================================

// ---------- Prioridad ----------
fun Prioridad.aTexto(): String = when (this) {
    Prioridad.Alta -> "ALTA"
    Prioridad.Media -> "MEDIA"
    Prioridad.Baja -> "BAJA"
}

fun prioridadDesdeTexto(texto: String): Prioridad = when (texto.uppercase()) {
    "ALTA" -> Prioridad.Alta
    "BAJA" -> Prioridad.Baja
    else -> Prioridad.Media
}

fun nivelPrioridad(texto: String): Int = prioridadDesdeTexto(texto).nivel

// ---------- Estado ----------
fun EstadoRecordatorio.aTexto(): String = when (this) {
    is EstadoRecordatorio.Pendiente -> "PENDIENTE"
    is EstadoRecordatorio.Completado -> "COMPLETADO"
    is EstadoRecordatorio.Vencido -> "VENCIDO"
}

fun estadoDesdeTexto(texto: String, diasAtraso: Int): EstadoRecordatorio = when (texto.uppercase()) {
    "COMPLETADO" -> EstadoRecordatorio.Completado
    "VENCIDO" -> if (diasAtraso > 0) EstadoRecordatorio.Vencido(diasAtraso) else EstadoRecordatorio.Pendiente
    else -> EstadoRecordatorio.Pendiente
}

// ---------- Entidad (Room) -> Dominio (UI) ----------
fun RecordatorioEntity.aDominio(): Recordatorio = Recordatorio(
    id = id,
    titulo = titulo,
    categoria = Categoria(categoriaId, categoriaNombre),
    prioridad = prioridadDesdeTexto(prioridad),
    estado = estadoDesdeTexto(estado, diasAtraso),
    descripcion = descripcion,
    fechaLimite = fechaLimite,
    estadoSync = runCatching { EstadoSync.valueOf(estadoSync) }.getOrDefault(EstadoSync.PENDIENTE),
    ultimoErrorSync = ultimoError
)

// ---------- Entidad (Room) -> Remoto (Firestore) ----------
fun RecordatorioEntity.aRemoto(): RecordatorioRemoto = RecordatorioRemoto(
    id = uuid,
    uid = uid,
    titulo = titulo,
    descripcion = descripcion,
    categoriaId = categoriaId,
    categoriaNombre = categoriaNombre,
    prioridad = prioridad,
    estado = estado,
    diasAtraso = diasAtraso,
    fechaLimite = fechaLimite,
    actualizadoEn = actualizadoEn
)

// ---------- Remoto (Firestore) -> Entidad (Room) ----------
fun RecordatorioRemoto.aEntidad(uidCuenta: String, idLocal: Int = 0): RecordatorioEntity = RecordatorioEntity(
    id = idLocal,
    uuid = id,
    uid = uidCuenta,
    titulo = titulo,
    descripcion = descripcion,
    categoriaId = categoriaId,
    categoriaNombre = categoriaNombre,
    prioridad = prioridad.uppercase(),
    estado = estado.uppercase(),
    diasAtraso = diasAtraso,
    fechaLimite = fechaLimite,
    actualizadoEn = actualizadoEn,
    estadoSync = EstadoSync.SINCRONIZADO.name
)
