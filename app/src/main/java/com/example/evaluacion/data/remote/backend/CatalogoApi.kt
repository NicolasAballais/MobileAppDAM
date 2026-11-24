package com.example.evaluacion.data.remote.backend

import retrofit2.http.GET
import retrofit2.http.Header

interface CatalogoApi {
    @GET("api/v1/servicios")
    suspend fun servicios(@Header("Authorization") autorizacion: String): List<ServicioCatalogoResponse>

    @GET("api/v1/usuarios")
    suspend fun directorio(@Header("Authorization") autorizacion: String): List<UsuarioResponse>
}

data class ServicioCatalogoResponse(
    val id: String,
    val nombre: String,
    val categoria: String,
    val descripcion: String
)
