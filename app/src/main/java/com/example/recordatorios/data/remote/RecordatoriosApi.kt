package com.example.recordatorios.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Interfaz Retrofit del servicio remoto.
 * PUT /recordatorios/{id} es idempotente (crea o reemplaza): enviar dos veces
 * la misma operación no genera un registro duplicado en el servidor.
 */
interface RecordatoriosApi {

    @GET("recordatorios")
    suspend fun listar(): Response<List<RecordatorioDto>>

    @PUT("recordatorios/{id}")
    suspend fun guardar(
        @Path("id") id: String,
        @Body recordatorio: RecordatorioDto
    ): Response<RecordatorioDto>

    @DELETE("recordatorios/{id}")
    suspend fun eliminar(@Path("id") id: String): Response<Unit>
}
