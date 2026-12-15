package com.example.evaluacion.data.repository

import com.example.evaluacion.data.remote.backend.AsignacionRequest
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.ComentarioRequest
import com.example.evaluacion.data.remote.backend.CrearSolicitudRequest
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.PrioridadRequest
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.remote.backend.TransicionRequest
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.File
import java.io.IOException
import java.net.ProtocolException
import javax.net.ssl.SSLException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException

internal const val LIMITE_FOTO_REMOTA = 5L * 1024 * 1024

enum class FalloRemoto(val mensaje: String) {
    INVALIDA("Revisa los datos ingresados e inténtalo nuevamente."),
    SESION("La sesión expiró o fue revocada. Vuelve a ingresar."),
    PERMISO("Tu perfil no tiene permiso para realizar esta operación."),
    NO_ENCONTRADA("La solicitud no existe o ya no está disponible para tu perfil."),
    CONFLICTO("La solicitud cambió o su estado no permite la operación. Comprueba su estado actual."),
    CONEXION("No se pudo conectar con el backend. Comprueba que el servicio esté disponible."),
    SERVICIO("El backend no pudo completar la operación. Intenta nuevamente."),
    RED_LOCAL("Autoriza el acceso a la red local para conectar con el backend."),
    CONFIGURACION("Falta configurar la dirección HTTPS de un servicio del backend.")
}

class ErrorRemoto(val fallo: FalloRemoto, val mensaje: String = fallo.mensaje) : Exception(mensaje)

class SolicitudesRemotasRepository(
    private val api: SolicitudesApi?,
    private val catalogo: CatalogoApi?,
    private val autorizacion: suspend () -> String?,
    private val permisoRed: () -> Boolean = { true }
) {
    suspend fun listar(filtros: FiltrosRemotos) = solicitar(api, lectura = true) {
        listar(it, filtros.clienteId, filtros.estado?.name, filtros.prioridad?.name, filtros.tecnicoId)
    }

    suspend fun detalle(id: String) = solicitar(api, lectura = true) { detalle(it, id) }

    suspend fun darDeBaja(id: String) = solicitar(api) { darDeBaja(it, id) }

    suspend fun porCodigo(codigo: String) = solicitar(api, lectura = true) { porCodigo(it, codigo) }

    suspend fun adjuntarEvidencia(id: String, evidenciaId: String, foto: File) = solicitar(api) { autorizacion ->
        val longitud = withContext(Dispatchers.IO) { foto.length() }
        if (longitud <= 0) throw ErrorRemoto(FalloRemoto.INVALIDA, "La foto ya no está disponible.")
        if (longitud > LIMITE_FOTO_REMOTA) throw ErrorRemoto(FalloRemoto.INVALIDA, "La foto supera el límite de 5 MiB.")
        val parte = MultipartBody.Part.createFormData("foto", "evidencia.jpg", foto.asRequestBody("image/jpeg".toMediaType()))
        adjuntarEvidencia(autorizacion, id, evidenciaId, parte)
    }

    suspend fun descargarEvidencia(id: String, evidenciaId: String) = solicitar(api, lectura = true) { autorizacion ->
        descargarEvidencia(autorizacion, id, evidenciaId).use { cuerpo ->
            withContext(Dispatchers.IO) {
                val fuente = cuerpo.source()
                if (fuente.request(LIMITE_FOTO_REMOTA + 1)) {
                    throw ErrorRemoto(FalloRemoto.SERVICIO, "La foto supera el límite de descarga.")
                }
                fuente.readByteArray()
            }
        }
    }

    suspend fun servicios() = solicitar(catalogo, lectura = true) { servicios(it) }

    suspend fun directorio() = solicitar(catalogo, lectura = true) { directorio(it) }

    suspend fun crear(entrada: CrearSolicitudRequest) = solicitar(api) { crear(it, entrada) }

    suspend fun priorizar(id: String, prioridad: PrioridadRemota) = solicitar(api) {
        priorizar(it, id, PrioridadRequest(prioridad))
    }

    suspend fun asignar(id: String, tecnicoId: String) = solicitar(api) {
        asignar(it, id, AsignacionRequest(tecnicoId))
    }

    suspend fun transicionar(id: String, entrada: TransicionRequest) = solicitar(api) {
        transicionar(it, id, entrada)
    }

    suspend fun comentar(id: String, texto: String) = solicitar(api) {
        comentar(it, id, ComentarioRequest(texto))
    }

    private suspend fun <Api, T> solicitar(
        servicio: Api?, lectura: Boolean = false, operacion: suspend Api.(String) -> T
    ): T {
        if (servicio == null) throw ErrorRemoto(FalloRemoto.CONFIGURACION)
        return try {
            val respuesta = try {
                servicio.operacion(encabezadoActual())
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                if (!lectura || error is SSLException || error is ProtocolException) throw error
                delay(250)
                servicio.operacion(encabezadoActual())
            }
            currentCoroutineContext().ensureActive()
            respuesta
        } catch (error: HttpException) {
            val fallo = when (error.code()) {
                400, 413 -> FalloRemoto.INVALIDA
                401 -> FalloRemoto.SESION
                403 -> FalloRemoto.PERMISO
                404 -> FalloRemoto.NO_ENCONTRADA
                409 -> FalloRemoto.CONFLICTO
                else -> FalloRemoto.SERVICIO
            }
            val detalle = when {
                error.code() == 413 -> "La foto supera el límite de 5 MiB."
                fallo == FalloRemoto.INVALIDA || fallo == FalloRemoto.CONFLICTO -> detalleProblema(error)
                else -> null
            }
            throw ErrorRemoto(fallo, detalle ?: fallo.mensaje)
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            throw ErrorRemoto(FalloRemoto.CONEXION)
        } catch (_: JsonParseException) {
            throw ErrorRemoto(FalloRemoto.SERVICIO)
        }
    }

    private suspend fun encabezadoActual(): String {
        if (!permisoRed()) throw ErrorRemoto(FalloRemoto.RED_LOCAL)
        return autorizacion() ?: throw ErrorRemoto(FalloRemoto.SESION)
    }

    private fun detalleProblema(error: HttpException): String? = try {
        error.response()?.errorBody()?.use { cuerpo ->
            JsonParser.parseReader(cuerpo.charStream()).takeIf { it.isJsonObject }
                ?.asJsonObject?.get("detail")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString?.takeIf { it.isNotBlank() && it.length <= 300 }
        }
    } catch (_: JsonParseException) {
        null
    } catch (_: IOException) {
        null
    }
}
