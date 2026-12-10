package com.example.recordatorios.data.remote

import com.google.gson.annotations.SerializedName

/**
 * DTO: representa el CONTRATO JSON del servicio remoto.
 * Nunca llega a las pantallas: el repositorio lo transforma a entidad de Room.
 */
data class RecordatorioDto(
    @SerializedName("id") val id: String,                 // = uuid local
    @SerializedName("titulo") val titulo: String,
    @SerializedName("descripcion") val descripcion: String?,
    @SerializedName("categoria_id") val categoriaId: Int,
    @SerializedName("categoria") val categoria: String,
    @SerializedName("prioridad") val prioridad: String,    // "ALTA" | "MEDIA" | "BAJA"
    @SerializedName("estado") val estado: String,          // "PENDIENTE" | "COMPLETADO" | "VENCIDO"
    @SerializedName("dias_atraso") val diasAtraso: Int,
    @SerializedName("fecha_limite") val fechaLimite: String?,
    @SerializedName("actualizado_en") val actualizadoEn: Long
)
