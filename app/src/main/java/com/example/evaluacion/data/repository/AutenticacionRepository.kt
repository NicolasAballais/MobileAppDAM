package com.example.evaluacion.data.repository

import com.example.evaluacion.data.auth.AlmacenSesion
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.SesionActiva
import com.example.evaluacion.data.auth.SesionGuardada
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.LoginRequest
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.google.gson.JsonParseException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

enum class FalloAutenticacion(val mensaje: String) {
    CREDENCIALES("El nombre de usuario o la contraseña son incorrectos."),
    EXPIRADA("La sesión expiró o fue revocada. Vuelve a ingresar."),
    CONEXION("No se pudo conectar con el servicio de usuarios."),
    SERVICIO("El servicio de usuarios no pudo completar la operación."),
    PERMISO_RED("Autoriza el acceso a la red local para conectar con el backend de desarrollo."),
    CONFIGURACION("Falta configurar la dirección HTTPS del servicio de usuarios."),
    ALMACENAMIENTO("No se pudo guardar la sesión de forma segura.")
}

class ErrorAutenticacion(val fallo: FalloAutenticacion) : Exception(fallo.mensaje)

class AutenticacionRepository(
    private val api: UsuariosApi?,
    private val almacen: AlmacenSesion,
    private val permisoRed: () -> Boolean = { true },
    private val ahora: () -> Long = System::currentTimeMillis
) {
    suspend fun iniciar(usuarioId: String, contrasena: String): SesionActiva = withContext(Dispatchers.IO) {
        val respuesta = solicitar(FalloAutenticacion.CREDENCIALES) {
            servicio().iniciarSesion(LoginRequest(usuarioId, contrasena))
        }
        val token = respuesta.token?.takeIf { TOKEN.matches(it) }
            ?: throw ErrorAutenticacion(FalloAutenticacion.SERVICIO)
        try {
            if (!respuesta.tipo.equals("Bearer", ignoreCase = true)) {
                throw ErrorAutenticacion(FalloAutenticacion.SERVICIO)
            }
            val expiraEn = respuesta.expiraEn?.let(::leerFecha)
                ?: throw ErrorAutenticacion(FalloAutenticacion.SERVICIO)
            val guardada = SesionGuardada(token, expiraEn)
            val activa = confirmar(guardada)
            persistir(guardada)
            activa
        } catch (error: ErrorAutenticacion) {
            revocar(token)
            throw error
        }
    }

    suspend fun restaurar(): SesionActiva? = withContext(Dispatchers.IO) {
        val guardada = almacen.leer() ?: return@withContext null
        try {
            confirmar(guardada)
        } catch (error: ErrorAutenticacion) {
            if (error.fallo == FalloAutenticacion.EXPIRADA) almacen.borrar()
            throw error
        }
    }

    suspend fun cerrar(): Boolean = withContext(Dispatchers.IO) {
        val guardada = almacen.leer()
        almacen.borrar()
        guardada == null || revocar(guardada.token)
    }

    suspend fun olvidar() = withContext(Dispatchers.IO) { almacen.borrar() }

    suspend fun autorizacionPara(activa: SesionActiva): String? = withContext(Dispatchers.IO) {
        val guardada = almacen.leer() ?: return@withContext null
        if (guardada.expiraEnMillis != activa.expiraEnMillis || guardada.expiraEnMillis <= ahora() ||
            !TOKEN.matches(guardada.token)
        ) return@withContext null
        "Bearer ${guardada.token}"
    }

    private suspend fun confirmar(guardada: SesionGuardada): SesionActiva {
        comprobarVigencia(guardada)
        val perfil = solicitar(FalloAutenticacion.EXPIRADA) {
            servicio().perfil("Bearer ${guardada.token}")
        }
        comprobarVigencia(guardada)
        val rol = RolUsuario.entries.firstOrNull { it.name == perfil.rol }
        if (perfil.id.isNullOrBlank() || perfil.nombre.isNullOrBlank() || rol == null) {
            throw ErrorAutenticacion(FalloAutenticacion.SERVICIO)
        }
        return SesionActiva(UsuarioAutenticado(perfil.id, perfil.nombre, rol), guardada.expiraEnMillis)
    }

    private fun comprobarVigencia(guardada: SesionGuardada) {
        if (guardada.expiraEnMillis <= ahora()) {
            throw ErrorAutenticacion(FalloAutenticacion.EXPIRADA)
        }
    }

    private fun persistir(guardada: SesionGuardada) {
        try {
            almacen.guardar(guardada)
        } catch (_: GeneralSecurityException) {
            throw ErrorAutenticacion(FalloAutenticacion.ALMACENAMIENTO)
        } catch (_: IOException) {
            throw ErrorAutenticacion(FalloAutenticacion.ALMACENAMIENTO)
        } catch (_: IllegalStateException) {
            throw ErrorAutenticacion(FalloAutenticacion.ALMACENAMIENTO)
        } catch (_: ProviderException) {
            throw ErrorAutenticacion(FalloAutenticacion.ALMACENAMIENTO)
        }
    }

    private suspend fun revocar(token: String): Boolean {
        return try {
            solicitar(FalloAutenticacion.EXPIRADA) { servicio().cerrarSesion("Bearer $token") }
            true
        } catch (error: ErrorAutenticacion) {
            error.fallo == FalloAutenticacion.EXPIRADA
        }
    }

    private fun servicio(): UsuariosApi {
        val configurada = api ?: throw ErrorAutenticacion(FalloAutenticacion.CONFIGURACION)
        if (!permisoRed()) throw ErrorAutenticacion(FalloAutenticacion.PERMISO_RED)
        return configurada
    }

    private suspend fun <T> solicitar(ante401: FalloAutenticacion, operacion: suspend () -> T): T {
        return try {
            operacion()
        } catch (error: HttpException) {
            throw ErrorAutenticacion(if (error.code() == 401) ante401 else FalloAutenticacion.SERVICIO)
        } catch (_: IOException) {
            throw ErrorAutenticacion(FalloAutenticacion.CONEXION)
        } catch (_: JsonParseException) {
            throw ErrorAutenticacion(FalloAutenticacion.SERVICIO)
        }
    }

    private fun leerFecha(texto: String): Long? {
        val partes = INSTANTE.matchEntire(texto)?.groupValues ?: return null
        val milisegundos = partes[2].take(3).padEnd(3, '0')
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        return try {
            parser.parse("${partes[1]}.${milisegundos}Z")?.time
        } catch (_: java.text.ParseException) {
            null
        }
    }

    private companion object {
        val TOKEN = Regex("[A-Za-z0-9_-]{43}")
        val INSTANTE = Regex("""(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?Z""")
    }
}
