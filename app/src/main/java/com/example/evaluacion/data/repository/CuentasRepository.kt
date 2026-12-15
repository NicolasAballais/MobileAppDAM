package com.example.evaluacion.data.repository

import com.example.evaluacion.data.remote.backend.AltaUsuarioRequest
import com.example.evaluacion.data.remote.backend.EditarPerfilRequest
import com.example.evaluacion.data.remote.backend.GenerarRecuperacionRequest
import com.example.evaluacion.data.remote.backend.RestablecerContrasenaRequest
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import retrofit2.HttpException

enum class FalloCuenta(val mensaje: String) {
    INVALIDA("Revisa los datos ingresados."),
    SESION("La sesión expiró. Vuelve a iniciar sesión."),
    PERMISO("Tu perfil no tiene permiso para esta operación."),
    NO_ENCONTRADA("El usuario ya no está disponible."),
    DUPLICADA("Ese nombre de usuario ya está en uso."),
    CLAVE_ANTERIOR("Usa una contraseña distinta de la anterior."),
    LIMITE("Espera un minuto entre emisiones para esta cuenta."),
    RED_LOCAL("Autoriza el acceso a la red local para usar el backend de desarrollo."),
    CONEXION("No se recibió respuesta del servicio de usuarios. Si acabas de crear la cuenta, comprueba si quedó registrada."),
    SERVICIO("El servicio de usuarios no pudo completar la operación."),
    CONFIGURACION("Falta configurar la dirección del servicio de usuarios.")
}

class ErrorCuenta(val fallo: FalloCuenta, val camposInvalidos: Set<String> = emptySet()) : Exception(fallo.mensaje)

class CuentasRepository(
    private val api: UsuariosApi?,
    private val permisoRed: () -> Boolean,
    private val autorizacion: suspend () -> String? = { null }
) {
    suspend fun registrar(entrada: AltaUsuarioRequest) = solicitar { registrarCliente(entrada) }
    suspend fun tecnicos() = solicitar { tecnicos(bearer()) }
    suspend fun crearTecnico(entrada: AltaUsuarioRequest) = solicitar { crearTecnico(bearer(), entrada) }
    suspend fun perfil() = solicitar { perfil(bearer()) }
    suspend fun editarPerfil(entrada: EditarPerfilRequest) = solicitar { editarPerfil(bearer(), entrada) }
    suspend fun generarRecuperacion(entrada: GenerarRecuperacionRequest) = solicitar { generarRecuperacion(bearer(), entrada) }
    suspend fun restablecerContrasena(entrada: RestablecerContrasenaRequest) = solicitar { restablecerContrasena(entrada) }

    private suspend fun bearer() = autorizacion() ?: throw ErrorCuenta(FalloCuenta.SESION)

    private suspend fun <T> solicitar(operacion: suspend UsuariosApi.() -> T): T {
        val servicio = api ?: throw ErrorCuenta(FalloCuenta.CONFIGURACION)
        if (!permisoRed()) throw ErrorCuenta(FalloCuenta.RED_LOCAL)
        return try {
            servicio.operacion()
        } catch (error: HttpException) {
            val fallo = when (error.code()) {
                400 -> FalloCuenta.INVALIDA
                401 -> FalloCuenta.SESION
                403 -> FalloCuenta.PERMISO
                404 -> FalloCuenta.NO_ENCONTRADA
                409 -> FalloCuenta.DUPLICADA
                422 -> FalloCuenta.CLAVE_ANTERIOR
                429 -> FalloCuenta.LIMITE
                else -> FalloCuenta.SERVICIO
            }
            throw ErrorCuenta(fallo, if (fallo == FalloCuenta.INVALIDA) camposInvalidos(error) else emptySet())
        } catch (_: IOException) {
            throw ErrorCuenta(FalloCuenta.CONEXION)
        } catch (_: JsonParseException) {
            throw ErrorCuenta(FalloCuenta.SERVICIO)
        }
    }

    private fun camposInvalidos(error: HttpException): Set<String> = try {
        error.response()?.errorBody()?.use { cuerpo ->
            val problema = JsonParser.parseReader(cuerpo.charStream()).takeIf { it.isJsonObject }
            problema?.asJsonObject?.get("campos")?.takeIf { it.isJsonObject }?.asJsonObject?.keySet()?.toSet()
        }.orEmpty()
    } catch (_: IOException) {
        emptySet()
    } catch (_: JsonParseException) {
        emptySet()
    }
}
