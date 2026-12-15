package com.example.evaluacion.ui.usuarios

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.remote.backend.CodigoRecuperacion
import com.example.evaluacion.data.remote.backend.GenerarRecuperacionRequest
import com.example.evaluacion.data.remote.backend.RestablecerContrasenaRequest
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.ErrorCuenta
import com.example.evaluacion.data.repository.FalloCuenta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class CampoRecuperacion(val claveApi: String, val rechazo: String) {
    USUARIO("usuarioId", "Ingresa un nombre de usuario de hasta 64 caracteres."),
    CODIGO("codigo", "Ingresa el código de 22 caracteres entregado por el administrador."),
    CONTRASENA("nuevaContrasena", "La contraseña debe tener entre 12 caracteres y 72 bytes."),
    CONFIRMACION("confirmacion", "Confirma la contraseña."),
    IDENTIDAD("identidadVerificada", "Confirma que verificaste la identidad ficticia.")
}

internal data class EstadoRecuperacion(
    val ocupado: Boolean = false,
    val errores: Map<CampoRecuperacion, String> = emptyMap(),
    val error: String? = null,
    val emitido: CodigoRecuperacion? = null,
    val restablecida: Boolean = false
)

internal class RecuperacionViewModel(
    private val repository: CuentasRepository,
    private val onSesionInvalida: () -> Unit = {}
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoRecuperacion())
    val estado = _estado.asStateFlow()

    fun generar(usuario: String, identidadVerificada: Boolean) {
        val id = usuario.trim()
        val errores = buildMap {
            validarUsuario(id)?.let { put(CampoRecuperacion.USUARIO, it) }
            if (!identidadVerificada) put(CampoRecuperacion.IDENTIDAD, CampoRecuperacion.IDENTIDAD.rechazo)
        }
        ejecutar(errores, emision = true) {
            val codigo = repository.generarRecuperacion(GenerarRecuperacionRequest(id, identidadVerificada))
            _estado.update { it.copy(emitido = codigo) }
        }
    }

    fun restablecer(usuario: String, codigo: String, contrasena: String, confirmacion: String) {
        val entrada = RestablecerContrasenaRequest(usuario.trim(), codigo.trim(), contrasena, confirmacion)
        val errores = buildMap {
            validarUsuario(entrada.usuarioId)?.let { put(CampoRecuperacion.USUARIO, it) }
            if (!FORMATO_CODIGO.matches(entrada.codigo)) put(CampoRecuperacion.CODIGO, CampoRecuperacion.CODIGO.rechazo)
            validarContrasena(contrasena)?.let { put(CampoRecuperacion.CONTRASENA, it) }
            validarConfirmacion(contrasena, confirmacion)?.let { put(CampoRecuperacion.CONFIRMACION, it) }
        }
        ejecutar(errores, emision = false) {
            repository.restablecerContrasena(entrada)
            _estado.update { it.copy(restablecida = true) }
        }
    }

    fun editar(campo: CampoRecuperacion) {
        _estado.update { it.copy(error = null, errores = it.errores - campo) }
    }

    private fun ejecutar(errores: Map<CampoRecuperacion, String>, emision: Boolean, operacion: suspend () -> Unit) {
        val actual = _estado.value
        if (actual.ocupado || actual.restablecida || actual.emitido != null) return
        _estado.value = EstadoRecuperacion(ocupado = errores.isEmpty(), errores = errores)
        if (errores.isNotEmpty()) return

        viewModelScope.launch {
            try {
                operacion()
            } catch (error: ErrorCuenta) {
                informar(error, emision)
                if (emision && error.fallo == FalloCuenta.SESION) onSesionInvalida()
            } finally {
                _estado.update { it.copy(ocupado = false) }
            }
        }
    }

    private fun informar(error: ErrorCuenta, emision: Boolean) {
        val campos = if (error.fallo == FalloCuenta.CLAVE_ANTERIOR && !emision) {
            mapOf(CampoRecuperacion.CONTRASENA to error.fallo.mensaje)
        } else {
            CampoRecuperacion.entries.filter { it.claveApi in error.camposInvalidos }.associateWith { it.rechazo }
        }
        val mensaje = when {
            campos.isNotEmpty() -> null
            error.fallo == FalloCuenta.CONEXION && emision -> "No se confirmó la emisión. Espera un minuto antes de volver a intentarlo."
            error.fallo == FalloCuenta.CONEXION -> "No se confirmó el cambio. Intenta iniciar sesión con la nueva contraseña."
            error.fallo == FalloCuenta.PERMISO && emision -> "Tu perfil no puede emitir el código o la cuenta está protegida."
            error.fallo == FalloCuenta.INVALIDA && !emision -> "El código no es válido. Pide uno nuevo al administrador."
            else -> error.fallo.mensaje
        }
        _estado.update { it.copy(errores = campos, error = mensaje) }
    }

    private fun validarUsuario(id: String) = CampoRecuperacion.USUARIO.rechazo.takeIf { id.length !in 1..64 }

    private companion object {
        val FORMATO_CODIGO = Regex("[A-Za-z0-9_-]{22}")
    }
}
