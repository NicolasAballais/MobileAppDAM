package com.example.evaluacion.data.remote.backend

import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

private const val SOLICITUDES = "api/v1/solicitudes"

interface SolicitudesApi {
    @GET(SOLICITUDES)
    suspend fun listar(
        @Header("Authorization") autorizacion: String,
        @Query("clienteId") clienteId: String?,
        @Query("estado") estado: String?,
        @Query("prioridad") prioridad: String?,
        @Query("tecnicoId") tecnicoId: String?
    ): List<SolicitudResponse>

    @GET("$SOLICITUDES/{id}")
    suspend fun detalle(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String
    ): SolicitudResponse

    @DELETE("$SOLICITUDES/{id}")
    suspend fun darDeBaja(@Header("Authorization") autorizacion: String, @Path("id") id: String)

    @GET("$SOLICITUDES/por-codigo/{codigo}")
    suspend fun porCodigo(
        @Header("Authorization") autorizacion: String,
        @Path("codigo") codigo: String
    ): SolicitudResponse

    @Multipart
    @POST("$SOLICITUDES/{id}/evidencias")
    suspend fun adjuntarEvidencia(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Header("Idempotency-Key") evidenciaId: String,
        @Part foto: MultipartBody.Part
    ): SolicitudResponse

    @Streaming
    @GET("$SOLICITUDES/{id}/evidencias/{evidenciaId}")
    suspend fun descargarEvidencia(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Path("evidenciaId") evidenciaId: String
    ): ResponseBody

    @POST(SOLICITUDES)
    suspend fun crear(
        @Header("Authorization") autorizacion: String,
        @Body entrada: CrearSolicitudRequest
    ): SolicitudResponse

    @PUT("$SOLICITUDES/{id}/prioridad")
    suspend fun priorizar(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Body entrada: PrioridadRequest
    ): SolicitudResponse

    @PUT("$SOLICITUDES/{id}/asignacion")
    suspend fun asignar(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Body entrada: AsignacionRequest
    ): SolicitudResponse

    @POST("$SOLICITUDES/{id}/transiciones")
    suspend fun transicionar(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Body entrada: TransicionRequest
    ): SolicitudResponse

    @POST("$SOLICITUDES/{id}/comentarios")
    suspend fun comentar(
        @Header("Authorization") autorizacion: String,
        @Path("id") id: String,
        @Body entrada: ComentarioRequest
    ): SolicitudResponse
}
