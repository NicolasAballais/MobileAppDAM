package com.example.evaluacion

import com.example.evaluacion.data.auth.AlmacenSesion
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.SesionGuardada
import com.example.evaluacion.data.remote.backend.LoginRequest
import com.example.evaluacion.data.remote.backend.AltaUsuarioRequest
import com.example.evaluacion.data.remote.backend.CodigoRecuperacion
import com.example.evaluacion.data.remote.backend.EditarPerfilRequest
import com.example.evaluacion.data.remote.backend.GenerarRecuperacionRequest
import com.example.evaluacion.data.remote.backend.RestablecerContrasenaRequest
import com.example.evaluacion.data.remote.backend.SesionResponse
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.ErrorAutenticacion
import com.example.evaluacion.data.repository.FalloAutenticacion
import com.google.gson.JsonSyntaxException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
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

    @Test
    fun elAlmacenamientoInseguroRevocaElTokenYNoActivaLaSesion() = runBlocking {
        val posiblesFallos = listOf(
            GeneralSecurityException("Almacén no disponible"),
            IOException("Disco inaccesible"),
            IllegalStateException("Almacén sin inicializar"),
            ProviderException("Proveedor inaccesible")
        )
        for (fallo in posiblesFallos) {
            almacen.falloAlGuardar = fallo
            api.pasos.clear()

            verificarError(FalloAutenticacion.ALMACENAMIENTO) { repository.iniciar("prueba", "entrada ficticia") }

            assertNull(almacen.sesion)
            assertEquals(listOf("iniciar", "perfil", "cerrar"), api.pasos)
        }
    }

    @Test
    fun distingueUnTokenInvalidoDeUnTipoDeSesionDesconocido() = runBlocking {
        api.tokenRespuesta = "token-malformado"
        verificarError(FalloAutenticacion.SERVICIO) { repository.iniciar("prueba", "entrada ficticia") }
        assertEquals(listOf("iniciar"), api.pasos)
        assertNull(almacen.sesion)

        api.tokenRespuesta = tokenPrueba
        api.tipo = "Basic"
        api.pasos.clear()
        verificarError(FalloAutenticacion.SERVICIO) { repository.iniciar("prueba", "entrada ficticia") }
        assertEquals(listOf("iniciar", "cerrar"), api.pasos)
        assertNull(almacen.sesion)
    }

    @Test
    fun unaSesionOlvidadaSeQuitaSoloDelAlmacenLocal() = runBlocking {
        val activa = repository.iniciar("prueba", "entrada ficticia")
        api.pasos.clear()

        repository.olvidar()

        assertNull(almacen.sesion)
        assertNull(repository.autorizacionPara(activa))
        assertNull(repository.restaurar())
        assertTrue(api.pasos.isEmpty())
    }

    @Test
    fun nuncaConstruyeUnaCabeceraConTokenCorruptoOYaVencido() = runBlocking {
        var reloj = AHORA
        val repo = AutenticacionRepository(api, almacen) { reloj }
        val activa = repo.iniciar("prueba", "entrada ficticia")
        val original = requireNotNull(almacen.sesion)

        almacen.sesion = original.copy(token = "token-dañado")
        assertNull(repo.autorizacionPara(activa))

        almacen.sesion = original
        reloj = activa.expiraEnMillis
        assertNull(repo.autorizacionPara(activa))
        assertEquals(listOf("iniciar", "perfil"), api.pasos)
    }

    @Test
    fun unPerfilSinIdentidadONombreSeRechazaYRevocaLaSesionProvisional() = runBlocking {
        val perfilesIncompletos = listOf(
            UsuarioResponse(" ", "Persona de prueba", "CLIENTE"),
            UsuarioResponse("prueba", null, "CLIENTE")
        )
        for (perfil in perfilesIncompletos) {
            api.usuario = perfil
            api.pasos.clear()

            verificarError(FalloAutenticacion.SERVICIO) { repository.iniciar("prueba", "entrada ficticia") }

            assertNull(almacen.sesion)
            assertEquals(listOf("iniciar", "perfil", "cerrar"), api.pasos)
        }
    }

    @Test
    fun cuerpoInvalidoOConfiguracionAusenteSeDistinguenDeUnRechazoDeCredenciales() = runBlocking {
        api.errorLogin = JsonSyntaxException("Cuerpo inválido")
        verificarError(FalloAutenticacion.SERVICIO) { repository.iniciar("prueba", "entrada ficticia") }
        assertEquals(listOf("iniciar"), api.pasos)
        assertNull(almacen.sesion)

        val sinApi = AutenticacionRepository(null, almacen) { AHORA }
        verificarError(FalloAutenticacion.CONFIGURACION) { sinApi.iniciar("prueba", "entrada ficticia") }
        assertEquals(listOf("iniciar"), api.pasos)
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
        var falloAlGuardar: Exception? = null
        override fun leer() = sesion
        override fun guardar(sesion: SesionGuardada) {
            falloAlGuardar?.let { throw it }
            this.sesion = sesion
        }
        override fun borrar() { sesion = null }
    }

    private inner class ApiSimulada : UsuariosApi {
        override suspend fun registrarCliente(entrada: AltaUsuarioRequest): UsuarioResponse = error("No forma parte del login")
        override suspend fun tecnicos(autorizacion: String): List<UsuarioResponse> = error("No forma parte del login")
        override suspend fun crearTecnico(autorizacion: String, entrada: AltaUsuarioRequest): UsuarioResponse = error("No forma parte del login")
        override suspend fun editarPerfil(autorizacion: String, entrada: EditarPerfilRequest): UsuarioResponse = error("No forma parte del login")
        override suspend fun generarRecuperacion(autorizacion: String, entrada: GenerarRecuperacionRequest): CodigoRecuperacion =
            error("No forma parte del login")
        override suspend fun restablecerContrasena(entrada: RestablecerContrasenaRequest) = error("No forma parte del login")
        val pasos = mutableListOf<String>()
        var usuario = UsuarioResponse("prueba", "Persona de prueba", "CLIENTE")
        var fecha = "2025-01-01T00:30:00.123456Z"
        var tokenRespuesta = tokenPrueba
        var tipo = "Bearer"
        var errorLogin: Exception? = null
        var errorPerfil: Exception? = null
        var errorCierre: Exception? = null

        override suspend fun iniciarSesion(entrada: LoginRequest): SesionResponse {
            pasos.add("iniciar")
            errorLogin?.let { throw it }
            assertEquals("prueba", entrada.usuarioId)
            return SesionResponse(tokenRespuesta, tipo, fecha)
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
