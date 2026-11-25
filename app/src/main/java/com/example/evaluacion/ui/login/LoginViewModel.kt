package com.example.evaluacion.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.auth.SesionActiva
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.ErrorAutenticacion
import com.example.evaluacion.data.repository.FalloAutenticacion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoLogin(
    val sesion: SesionActiva? = null,
    val cargando: Boolean = false,
    val cerrando: Boolean = false,
    val mensaje: String? = null,
    val usuarioError: String? = null,
    val claveError: String? = null,
    val permiteReintentar: Boolean = false
)

class LoginViewModel(private val repository: AutenticacionRepository) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoLogin())
    val estado = _estado.asStateFlow()
    private var vencimiento: Job? = null

    init {
        restaurarSesion()
    }

    fun restaurarSesion() {
        if (_estado.value.cargando || _estado.value.sesion != null) return
        _estado.value = EstadoLogin(cargando = true)
        viewModelScope.launch {
            try {
                val activa = repository.restaurar()
                if (activa == null) _estado.value = EstadoLogin() else activar(activa)
            } catch (error: ErrorAutenticacion) {
                _estado.value = EstadoLogin(
                    mensaje = error.fallo.mensaje,
                    permiteReintentar = error.fallo == FalloAutenticacion.CONEXION ||
                            error.fallo == FalloAutenticacion.SERVICIO ||
                            error.fallo == FalloAutenticacion.PERMISO_RED
                )
            }
        }
    }

    fun iniciarSesion(usuarioId: String, clave: String) {
        val actual = _estado.value
        if (actual.cargando || actual.sesion != null) return
        val id = usuarioId.trim()
        val usuarioError = when {
            id.isBlank() -> "Ingresa tu nombre de usuario."
            id.length > 64 -> "El nombre de usuario admite hasta 64 caracteres."
            else -> null
        }
        val claveError = when {
            clave.isBlank() -> "Ingresa la contraseña."
            clave.encodeToByteArray().size > 72 -> "La contraseña supera el límite de 72 bytes."
            else -> null
        }
        if (usuarioError != null || claveError != null) {
            _estado.value = actual.copy(usuarioError = usuarioError, claveError = claveError, mensaje = null)
            return
        }

        _estado.value = EstadoLogin(cargando = true)
        viewModelScope.launch {
            try {
                activar(repository.iniciar(id, clave))
            } catch (error: ErrorAutenticacion) {
                _estado.value = EstadoLogin(mensaje = error.fallo.mensaje)
            }
        }
    }

    fun cerrarSesion() {
        val actual = _estado.value
        if (actual.sesion == null || actual.cerrando) return
        vencimiento?.cancel()
        _estado.value = actual.copy(cerrando = true)
        viewModelScope.launch {
            val revocada = repository.cerrar()
            val mensaje = if (revocada) null else
                "Sesión cerrada en este dispositivo. No se pudo confirmar la revocación en el servidor."
            _estado.value = EstadoLogin(mensaje = mensaje)
        }
    }

    private fun activar(sesion: SesionActiva) {
        _estado.value = EstadoLogin(sesion = sesion)
        vencimiento?.cancel()
        vencimiento = viewModelScope.launch {
            delay((sesion.expiraEnMillis - System.currentTimeMillis()).coerceAtLeast(0))
            invalidarSesion(sesion)
        }
    }

    fun invalidarSesion(sesion: SesionActiva) {
        val actual = _estado.value
        if (actual.sesion !== sesion || actual.cerrando || actual.cargando) return
        vencimiento?.cancel()
        _estado.value = actual.copy(cargando = true)
        viewModelScope.launch {
            repository.olvidar()
            _estado.value = EstadoLogin(mensaje = FalloAutenticacion.EXPIRADA.mensaje)
        }
    }
}
