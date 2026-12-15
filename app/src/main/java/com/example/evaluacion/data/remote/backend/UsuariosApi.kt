package com.example.evaluacion.data.remote.backend

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST

interface UsuariosApi {
    @POST("api/v1/sesiones")
    suspend fun iniciarSesion(@Body entrada: LoginRequest): SesionResponse

    @GET("api/v1/usuarios/me")
    suspend fun perfil(@Header("Authorization") autorizacion: String): UsuarioResponse

    @DELETE("api/v1/sesiones/actual")
    suspend fun cerrarSesion(@Header("Authorization") autorizacion: String)

    @POST("api/v1/usuarios/registro")
    suspend fun registrarCliente(@Body entrada: AltaUsuarioRequest): UsuarioResponse

    @GET("api/v1/usuarios?rol=TECNICO")
    suspend fun tecnicos(@Header("Authorization") autorizacion: String): List<UsuarioResponse>

    @POST("api/v1/usuarios/tecnicos")
    suspend fun crearTecnico(@Header("Authorization") autorizacion: String, @Body entrada: AltaUsuarioRequest): UsuarioResponse

    @PATCH("api/v1/usuarios/me")
    suspend fun editarPerfil(@Header("Authorization") autorizacion: String, @Body entrada: EditarPerfilRequest): UsuarioResponse

    @POST("api/v1/recuperaciones")
    suspend fun generarRecuperacion(@Header("Authorization") autorizacion: String,
        @Body entrada: GenerarRecuperacionRequest): CodigoRecuperacion

    @POST("api/v1/recuperaciones/restablecer")
    suspend fun restablecerContrasena(@Body entrada: RestablecerContrasenaRequest)
}

data class LoginRequest(val usuarioId: String, val contrasena: String) {
    override fun toString() = "Solicitud de inicio de sesión"
}

data class SesionResponse(val token: String?, val tipo: String?, val expiraEn: String?) {
    override fun toString() = "Respuesta de inicio de sesión"
}

data class UsuarioResponse(
    val id: String?,
    val nombre: String?,
    val rol: String?,
    val correo: String? = null,
    val empresa: String? = null,
    val editable: Boolean? = null
)

data class AltaUsuarioRequest(
    val usuarioId: String, val nombre: String, val correo: String, val contrasena: String, val empresa: String?
) {
    override fun toString() = "Solicitud de alta de usuario"
}

data class EditarPerfilRequest(val nombre: String, val correo: String?, val empresa: String?)

data class GenerarRecuperacionRequest(val usuarioId: String, val identidadVerificada: Boolean)

data class RestablecerContrasenaRequest(
    val usuarioId: String, val codigo: String, val nuevaContrasena: String, val confirmacion: String
) {
    override fun toString() = "Solicitud de restablecimiento de contraseña"
}

data class CodigoRecuperacion(val codigo: String, val expiraEn: String) {
    override fun toString() = "Código de recuperación emitido"
}
