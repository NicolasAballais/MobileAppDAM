package com.example.evaluacion.data.auth

enum class RolUsuario(val etiqueta: String) {
    CLIENTE("Cliente"),
    ADMINISTRADOR("Administrador"),
    TECNICO("Técnico")
}

data class UsuarioAutenticado(val id: String, val nombre: String, val rol: RolUsuario)

data class SesionActiva(val usuario: UsuarioAutenticado, val expiraEnMillis: Long)

data class SesionGuardada(val token: String, val expiraEnMillis: Long) {
    override fun toString() = "Sesión guardada"
}

interface AlmacenSesion {
    fun leer(): SesionGuardada?
    fun guardar(sesion: SesionGuardada)
    fun borrar()
}
