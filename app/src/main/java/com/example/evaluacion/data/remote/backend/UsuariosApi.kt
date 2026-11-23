package com.example.evaluacion.data.remote.backend

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface UsuariosApi {
    @POST("api/v1/sesiones")
    suspend fun iniciarSesion(@Body entrada: LoginRequest): SesionResponse

    @GET("api/v1/usuarios/me")
    suspend fun perfil(@Header("Authorization") autorizacion: String): UsuarioResponse

    @DELETE("api/v1/sesiones/actual")
    suspend fun cerrarSesion(@Header("Authorization") autorizacion: String)
}

data class LoginRequest(val usuarioId: String, val contrasena: String) {
    override fun toString() = "Solicitud de inicio de sesión"
}

data class SesionResponse(val token: String?, val tipo: String?, val expiraEn: String?) {
    override fun toString() = "Respuesta de inicio de sesión"
}

data class UsuarioResponse(val id: String?, val nombre: String?, val rol: String?)
