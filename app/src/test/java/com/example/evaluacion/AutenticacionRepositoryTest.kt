package com.example.evaluacion

import com.example.evaluacion.data.auth.AlmacenSesion
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.SesionGuardada
import com.example.evaluacion.data.remote.backend.LoginRequest
import com.example.evaluacion.data.remote.backend.SesionResponse
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.ErrorAutenticacion
import com.example.evaluacion.data.repository.FalloAutenticacion
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AutenticacionRepositoryTest {
    private val tokenPrueba = "a".repeat(43)
    private val almacen = AlmacenEnMemoria()
    private val api = ApiSimulada()
    private val repository = AutenticacionRepository(api, almacen) { AHORA }

    @Test
    fun confirmaTodosLosRolesConElPerfilAntesDeGuardar() = runBlocking {
        for (rol in RolUsuario.entries) {
            api.usuario = UsuarioResponse("prueba", "Persona de prueba", rol.name)
            val sesion = repository.iniciar("prueba", "entrada ficticia")
            assertEquals(rol, sesion.usuario.rol)
            assertEquals("prueba", sesion.usuario.id)
            assertEquals(AHORA + 1_800_123, sesion.expiraEnMillis)
            assertEquals(SesionGuardada(tokenPrueba, sesion.expiraEnMillis), almacen.sesion)
            assertEquals(listOf("iniciar", "perfil"), api.pasos.takeLast(2))
        }
    }

    @Test
    fun permisoDeRedDenegadoEvitaLaPeticion() = runBlocking {
        val sinPermiso = AutenticacionRepository(api, almacen, permisoRed = { false }) { AHORA }
        verificarError(FalloAutenticacion.PERMISO_RED) {
            sinPermiso.iniciar("prueba", "entrada ficticia")
        }
        assertTrue(api.pasos.isEmpty())
    }

    @Test
    fun distingueCredencialesIncorrectasDeFaltaDeConexion() = runBlocking {
        api.errorLogin = errorHttp(401)
        verificarError(FalloAutenticacion.CREDENCIALES) {
            repository.iniciar("prueba", "entrada ficticia")
        }
        api.errorLogin = IOException()
        verificarError(FalloAutenticacion.CONEXION) {
            repository.iniciar("prueba", "entrada ficticia")
        }
        assertNull(almacen.sesion)
        assertFalse("perfil" in api.pasos)
    }

    @Test
    fun siElPerfilRechazaElTokenNoActivaNiGuardaLaSesion() = runBlocking {
        api.errorPerfil = errorHttp(401)
        verificarError(FalloAutenticacion.EXPIRADA) {
            repository.iniciar("prueba", "entrada ficticia")
        }
        assertNull(almacen.sesion)
        assertEquals(listOf("iniciar", "perfil", "cerrar"), api.pasos)
    }

    @Test
    fun alRestaurarRechazaVencimientoLocalYSesionRevocada() = runBlocking {
        almacen.sesion = SesionGuardada(tokenPrueba, AHORA)
        verificarError(FalloAutenticacion.EXPIRADA) { repository.restaurar() }
        assertNull(almacen.sesion)
        assertTrue(api.pasos.isEmpty())

        almacen.sesion = SesionGuardada(tokenPrueba, AHORA + 60_000)
        api.errorPerfil = errorHttp(401)
        verificarError(FalloAutenticacion.EXPIRADA) { repository.restaurar() }
        assertNull(almacen.sesion)
        assertEquals(listOf("perfil"), api.pasos)
    }

    @Test
    fun fallaDeRedAlRestaurarPermiteReintentarSinAceptarUnPerfilLocal() = runBlocking {
        val anterior = SesionGuardada(tokenPrueba, AHORA + 60_000)
        almacen.sesion = anterior
        api.errorPerfil = IOException()
        verificarError(FalloAutenticacion.CONEXION) { repository.restaurar() }
        assertEquals(anterior, almacen.sesion)

        api.errorPerfil = null
        assertEquals(RolUsuario.CLIENTE, repository.restaurar()?.usuario?.rol)
        assertEquals(listOf("perfil", "perfil"), api.pasos)
    }

    @Test
    fun cierreSiempreEliminaLaSesionLocalYDetectaRevocacionFallida() = runBlocking {
        almacen.sesion = SesionGuardada(tokenPrueba, AHORA + 60_000)
        assertTrue(repository.cerrar())
        assertNull(almacen.sesion)

        almacen.sesion = SesionGuardada(tokenPrueba, AHORA + 60_000)
        api.errorCierre = IOException()
        assertFalse(repository.cerrar())
        assertNull(almacen.sesion)

        almacen.sesion = SesionGuardada(tokenPrueba, AHORA + 60_000)
        api.errorCierre = errorHttp(401)
        assertTrue(repository.cerrar())
        assertNull(almacen.sesion)
        assertEquals(listOf("cerrar", "cerrar", "cerrar"), api.pasos)
    }

    @Test
    fun noPersisteFechasInvalidasNiPerfilesDesconocidos() = runBlocking {
        api.fecha = "2025-02-30T00:30:00Z"
        verificarError(FalloAutenticacion.SERVICIO) {
            repository.iniciar("prueba", "entrada ficticia")
        }
        api.fecha = "2025-01-01T00:30:00Z"
        api.usuario = UsuarioResponse("prueba", "Persona de prueba", "OTRO")
        verificarError(FalloAutenticacion.SERVICIO) {
            repository.iniciar("prueba", "entrada ficticia")
        }
        assertNull(almacen.sesion)
    }

    @Test
    fun representacionesDeDepuracionOmitenSecretos() {
        assertFalse(SesionResponse(tokenPrueba, "Bearer", null).toString().contains(tokenPrueba))
        assertFalse(SesionGuardada(tokenPrueba, AHORA).toString().contains(tokenPrueba))
        val entrada = "entrada ficticia"
        assertFalse(LoginRequest("prueba", entrada).toString().contains(entrada))
    }

    @Test
    fun autorizaSolicitudesConLaSesionGuardadaVigente() = runBlocking {
        val activa = repository.iniciar("prueba", "entrada ficticia")
        assertTrue(repository.autorizacionPara(activa) == "Bearer $tokenPrueba")
        assertNull(repository.autorizacionPara(activa.copy(expiraEnMillis = AHORA)))
        almacen.sesion = null
        assertNull(repository.autorizacionPara(activa))
    }

    private suspend fun verificarError(esperado: FalloAutenticacion, bloque: suspend () -> Unit) {
        try {
            bloque()
            fail("Se esperaba el error $esperado")
        } catch (error: ErrorAutenticacion) {
            assertEquals(esperado, error.fallo)
        }
    }

    private fun errorHttp(codigo: Int) = HttpException(Response.error<Unit>(codigo, "".toResponseBody()))

    private class AlmacenEnMemoria : AlmacenSesion {
        var sesion: SesionGuardada? = null
        override fun leer() = sesion
        override fun guardar(sesion: SesionGuardada) { this.sesion = sesion }
        override fun borrar() { sesion = null }
    }

    private inner class ApiSimulada : UsuariosApi {
        val pasos = mutableListOf<String>()
        var usuario = UsuarioResponse("prueba", "Persona de prueba", "CLIENTE")
        var fecha = "2025-01-01T00:30:00.123456Z"
        var errorLogin: Exception? = null
        var errorPerfil: Exception? = null
        var errorCierre: Exception? = null

        override suspend fun iniciarSesion(entrada: LoginRequest): SesionResponse {
            pasos.add("iniciar")
            errorLogin?.let { throw it }
            assertEquals("prueba", entrada.usuarioId)
            return SesionResponse(tokenPrueba, "Bearer", fecha)
        }

        override suspend fun perfil(autorizacion: String): UsuarioResponse {
            pasos.add("perfil")
            assertTrue(autorizacion == "Bearer $tokenPrueba")
            errorPerfil?.let { throw it }
            return usuario
        }

        override suspend fun cerrarSesion(autorizacion: String) {
            pasos.add("cerrar")
            assertTrue(autorizacion == "Bearer $tokenPrueba")
            errorCierre?.let { throw it }
        }
    }

    private companion object {
        const val AHORA = 1_735_689_600_000L
    }
}
