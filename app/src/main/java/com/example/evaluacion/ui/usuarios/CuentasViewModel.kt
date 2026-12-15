package com.example.evaluacion.ui.usuarios

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.remote.backend.AltaUsuarioRequest
import com.example.evaluacion.data.remote.backend.EditarPerfilRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.ErrorCuenta
import com.example.evaluacion.data.repository.FalloCuenta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VistaCuentas { REGISTRO, TECNICOS, PERFIL }

enum class CampoAlta(val claveApi: String, val rechazo: String) {
    USUARIO("usuarioId", "Revisa el formato del nombre de usuario."),
    NOMBRE("nombre", "Ingresa un nombre de hasta 120 caracteres."),
    CORREO("correo", "Ingresa un correo electrónico válido."),
    EMPRESA("empresa", "La empresa admite hasta 120 caracteres."),
    CONTRASENA("contrasena", "La contraseña debe tener entre 12 caracteres y 72 bytes."),
    CONFIRMACION("", "Confirma la contraseña.")
}

data class EstadoCuentas(
    val ocupado: Boolean = false,
    val tecnicos: List<UsuarioResponse>? = null,
    val perfil: UsuarioResponse? = null,
    val error: String? = null,
    val confirmacion: String? = null,
    val erroresAlta: Map<CampoAlta, String> = emptyMap(),
    val altaValidada: Boolean = false
)

class CuentasViewModel(
    private val vista: VistaCuentas,
    private val repository: CuentasRepository,
    private val onSesionInvalida: () -> Unit = {}
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoCuentas())
    val estado = _estado.asStateFlow()
    private var rechazosAlta: Map<CampoAlta, String> = emptyMap()

    init { cargar() }

    fun cargar() {
        when (vista) {
            VistaCuentas.REGISTRO -> Unit
            VistaCuentas.TECNICOS -> ejecutar {
                val tecnicos = repository.tecnicos()
                _estado.update { it.copy(tecnicos = tecnicos) }
            }
            VistaCuentas.PERFIL -> ejecutar {
                val perfil = repository.perfil()
                _estado.update { it.copy(perfil = perfil) }
            }
        }
    }

    fun alta(entrada: AltaUsuarioRequest, confirmacion: String) {
        val actual = _estado.value
        if (vista == VistaCuentas.PERFIL || actual.ocupado ||
            (vista == VistaCuentas.REGISTRO && actual.confirmacion != null)) return
        val datos = entrada.normalizar()
        rechazosAlta = emptyMap()
        val errores = validarAlta(datos, confirmacion)
        _estado.update { it.copy(erroresAlta = errores, altaValidada = true, error = null, confirmacion = null) }
        if (errores.isNotEmpty()) return

        ejecutar(alFallar = ::mostrarErroresDeAlta) {
            if (vista == VistaCuentas.REGISTRO) {
                repository.registrar(datos)
                _estado.update { it.copy(confirmacion = "Cuenta creada. Ya puedes iniciar sesión.") }
            } else {
                val tecnico = repository.crearTecnico(datos)
                _estado.update {
                    val lista = it.tecnicos.orEmpty().filterNot { existente -> existente.id == tecnico.id } + tecnico
                    it.copy(tecnicos = lista.sortedBy { nuevo -> nuevo.nombre }, confirmacion = "Técnico registrado.")
                }
            }
        }
    }

    fun actualizarErroresAlta(campo: CampoAlta, entrada: AltaUsuarioRequest, confirmacion: String) {
        if (!_estado.value.altaValidada || _estado.value.ocupado) return
        rechazosAlta = rechazosAlta - campo
        val errores = rechazosAlta + validarAlta(entrada.normalizar(), confirmacion)
        _estado.update { it.copy(erroresAlta = errores) }
    }

    fun reiniciarAlta() {
        rechazosAlta = emptyMap()
        _estado.update { it.copy(erroresAlta = emptyMap(), altaValidada = false) }
    }

    private fun mostrarErroresDeAlta(error: ErrorCuenta): Boolean {
        rechazosAlta = if (error.fallo == FalloCuenta.DUPLICADA) {
            mapOf(CampoAlta.USUARIO to FalloCuenta.DUPLICADA.mensaje)
        } else {
            CampoAlta.entries.filter { it != CampoAlta.CONFIRMACION && it.claveApi in error.camposInvalidos }
                .associateWith { it.rechazo }
        }
        _estado.update { it.copy(erroresAlta = rechazosAlta) }
        return rechazosAlta.isNotEmpty()
    }

    fun editarPerfil(entrada: EditarPerfilRequest) {
        if (vista != VistaCuentas.PERFIL || _estado.value.ocupado || _estado.value.perfil?.editable != true) return
        val datos = EditarPerfilRequest(entrada.nombre.trim(), entrada.correo?.trim()?.takeIf(String::isNotEmpty),
            entrada.empresa?.trim()?.takeIf(String::isNotEmpty))
        val error = validarDatosPersonales(datos.nombre, datos.correo, datos.empresa).values.firstOrNull()
        if (error != null) {
            _estado.update { it.copy(error = error, confirmacion = null) }
            return
        }
        ejecutar {
            val perfil = repository.editarPerfil(datos)
            _estado.update { it.copy(perfil = perfil, confirmacion = "Perfil actualizado.") }
        }
    }

    private fun ejecutar(alFallar: (ErrorCuenta) -> Boolean = { false }, operacion: suspend () -> Unit) {
        if (_estado.value.ocupado) return
        _estado.update { it.copy(ocupado = true, error = null, confirmacion = null) }
        viewModelScope.launch {
            try {
                operacion()
            } catch (error: ErrorCuenta) {
                if (!alFallar(error)) _estado.update { it.copy(error = error.message) }
                if (vista != VistaCuentas.REGISTRO && error.fallo == FalloCuenta.SESION) onSesionInvalida()
            } finally {
                _estado.update { it.copy(ocupado = false) }
            }
        }
    }

    private fun AltaUsuarioRequest.normalizar() = copy(
        usuarioId = usuarioId.trim(), nombre = nombre.trim(), correo = correo.trim(),
        empresa = empresa?.trim()?.takeIf(String::isNotEmpty)
    )

    private fun validarAlta(datos: AltaUsuarioRequest, confirmacion: String): Map<CampoAlta, String> = buildMap {
        putAll(validarDatosPersonales(datos.nombre, datos.correo, datos.empresa))
        val usuario = datos.usuarioId
        val errorUsuario = when {
            usuario.isEmpty() -> "Ingresa un nombre de usuario."
            usuario.length !in 3..64 -> "Usa entre 3 y 64 caracteres."
            FORMATO_MONGO.matches(usuario) -> "Evita usar exactamente 24 caracteres hexadecimales."
            !ID.matches(usuario) -> "Empieza con una minúscula o un número. Admite minúsculas, números, puntos, guiones y guiones bajos."
            else -> null
        }
        if (errorUsuario != null) put(CampoAlta.USUARIO, errorUsuario)
        if (datos.correo.isEmpty()) put(CampoAlta.CORREO, "Ingresa el correo electrónico.")
        validarContrasena(datos.contrasena)?.let { put(CampoAlta.CONTRASENA, it) }
        validarConfirmacion(datos.contrasena, confirmacion)?.let { put(CampoAlta.CONFIRMACION, it) }
    }

    private fun validarDatosPersonales(nombre: String, correo: String?, empresa: String?) = buildMap {
        if (nombre.isBlank()) put(CampoAlta.NOMBRE, "Ingresa tu nombre.")
        else if (nombre.length > 120) put(CampoAlta.NOMBRE, CampoAlta.NOMBRE.rechazo)
        if (correo != null && (correo.length > 254 || !formatoCorreo(correo))) {
            put(CampoAlta.CORREO, CampoAlta.CORREO.rechazo)
        }
        if (empresa != null && empresa.length > 120) put(CampoAlta.EMPRESA, CampoAlta.EMPRESA.rechazo)
    }

    private fun formatoCorreo(correo: String): Boolean {
        val separador = correo.lastIndexOf('@')
        if (separador <= 0 || separador == correo.lastIndex) return false
        val local = correo.substring(0, separador)
        // La validación completa de @Email corresponde al backend.
        return correo.substring(separador + 1).none { it.isWhitespace() } &&
            (local.startsWith('"') || local.none { it.isWhitespace() || it == '@' })
    }

    private companion object {
        val ID = Regex("[a-z0-9][a-z0-9._-]{2,63}")
        val FORMATO_MONGO = Regex("[a-f0-9]{24}")
    }
}

internal fun validarContrasena(contrasena: String): String? = when {
    contrasena.isBlank() -> "Ingresa una contraseña."
    contrasena.length < 12 -> "Usa al menos 12 caracteres."
    contrasena.encodeToByteArray().size > 72 -> "La contraseña admite hasta 72 bytes."
    else -> null
}

internal fun validarConfirmacion(contrasena: String, confirmacion: String): String? = when {
    confirmacion.isBlank() -> CampoAlta.CONFIRMACION.rechazo
    confirmacion != contrasena -> "Las contraseñas deben coincidir."
    else -> null
}
