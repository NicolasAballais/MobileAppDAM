package com.example.evaluacion

import com.example.evaluacion.data.remote.backend.AltaUsuarioRequest
import com.example.evaluacion.data.remote.backend.EditarPerfilRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.ErrorCuenta
import com.example.evaluacion.data.repository.FalloCuenta
import com.example.evaluacion.ui.usuarios.CuentasViewModel
import com.example.evaluacion.ui.usuarios.CampoAlta
import com.example.evaluacion.ui.usuarios.VistaCuentas
import com.google.gson.JsonSyntaxException
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CuentasViewModelTest {
    private val api = mockk<UsuariosApi>()
    private val entrada = AltaUsuarioRequest("cliente-prueba", "Persona ficticia", "prueba@example.invalid", "clave ficticia segura", null)
    private val cuenta = UsuarioResponse(entrada.usuarioId, entrada.nombre, "CLIENTE", entrada.correo, editable = true)

    @BeforeEach
    fun preparar() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterEach
    fun restaurar() = Dispatchers.resetMain()

    @Test
    fun registroNormalizaCamposSinLeerLaSesionYEvitaDobleEnvio() = runTest {
        val datos = entrada.copy(empresa = "Pyme ficticia")
        coEvery { api.registrarCliente(datos) } returns cuenta
        val repo = CuentasRepository(api, permisoRed = { true }) { error("El alta es pública") }
        val vm = CuentasViewModel(VistaCuentas.REGISTRO, repo)
        val conEspacios = datos.copy(usuarioId = " ${datos.usuarioId} ", nombre = " ${datos.nombre} ", empresa = " Pyme ficticia ")

        vm.alta(conEspacios, entrada.contrasena)
        vm.alta(conEspacios, entrada.contrasena)
        runCurrent()
        vm.alta(conEspacios, entrada.contrasena)

        assertEquals("Cuenta creada. Ya puedes iniciar sesión.", vm.estado.value.confirmacion)
        assertFalse(vm.estado.value.ocupado)
        coVerify(exactly = 1) { api.registrarCliente(datos) }
    }

    @Test
    fun validaIdCamposClaveYConfirmacionAntesDelEnvio() = runTest {
        val vm = modelo(VistaCuentas.REGISTRO)
        val invalidas = listOf(
            Triple(entrada.copy(usuarioId = "INVALIDO"), entrada.contrasena, CampoAlta.USUARIO),
            Triple(entrada.copy(usuarioId = "a".repeat(24)), entrada.contrasena, CampoAlta.USUARIO),
            Triple(entrada.copy(usuarioId = "ab"), entrada.contrasena, CampoAlta.USUARIO),
            Triple(entrada.copy(correo = ""), entrada.contrasena, CampoAlta.CORREO),
            Triple(entrada.copy(correo = "invalido"), entrada.contrasena, CampoAlta.CORREO),
            Triple(entrada.copy(correo = "a@@invalid"), entrada.contrasena, CampoAlta.CORREO),
            Triple(entrada.copy(nombre = " "), entrada.contrasena, CampoAlta.NOMBRE),
            Triple(entrada.copy(nombre = "a".repeat(121)), entrada.contrasena, CampoAlta.NOMBRE),
            Triple(entrada.copy(empresa = "a".repeat(121)), entrada.contrasena, CampoAlta.EMPRESA),
            Triple(entrada.copy(contrasena = "a".repeat(11)), "a".repeat(11), CampoAlta.CONTRASENA),
            Triple(entrada.copy(contrasena = "á".repeat(37)), "á".repeat(37), CampoAlta.CONTRASENA),
            Triple(entrada, "confirmación diferente", CampoAlta.CONFIRMACION)
        )
        for ((datos, confirmacion, campo) in invalidas) {
            vm.alta(datos, confirmacion)
            assertEquals(setOf(campo), vm.estado.value.erroresAlta.keys)
            assertNull(vm.estado.value.error)
            assertFalse(vm.estado.value.ocupado)
        }
        coVerify(exactly = 0) { api.registrarCliente(any()) }
    }

    @Test
    fun informaIdDuplicadoYDejaCorregirElFormulario() = runTest {
        coEvery { api.registrarCliente(entrada) } throws http(409)
        val vm = modelo(VistaCuentas.REGISTRO)
        vm.alta(entrada, entrada.contrasena)
        runCurrent()
        assertEquals(FalloCuenta.DUPLICADA.mensaje, vm.estado.value.erroresAlta[CampoAlta.USUARIO])
        assertFalse(vm.estado.value.ocupado)
        vm.actualizarErroresAlta(CampoAlta.NOMBRE, entrada.copy(nombre = "Otro nombre"), entrada.contrasena)
        assertEquals(FalloCuenta.DUPLICADA.mensaje, vm.estado.value.erroresAlta[CampoAlta.USUARIO])

        val otra = entrada.copy(usuarioId = "otro-cliente")
        vm.actualizarErroresAlta(CampoAlta.USUARIO, otra, otra.contrasena)
        assertEquals(emptyMap<CampoAlta, String>(), vm.estado.value.erroresAlta)
        coEvery { api.registrarCliente(otra) } returns cuenta.copy(id = otra.usuarioId)
        vm.alta(otra, otra.contrasena)
        runCurrent()
        assertNotNull(vm.estado.value.confirmacion)
        assertNull(vm.estado.value.error)
    }

    @Test
    fun formularioVacioMarcaTodosLosObligatoriosYSeCorrigePorCampo() = runTest {
        val vm = modelo(VistaCuentas.REGISTRO)
        val vacia = AltaUsuarioRequest("", "", "", "", null)
        vm.actualizarErroresAlta(CampoAlta.USUARIO, vacia, "")
        assertEquals(emptyMap<CampoAlta, String>(), vm.estado.value.erroresAlta)

        vm.alta(vacia, "")
        assertEquals(CampoAlta.entries.toSet() - CampoAlta.EMPRESA, vm.estado.value.erroresAlta.keys)

        val identificada = vacia.copy(usuarioId = entrada.usuarioId)
        vm.actualizarErroresAlta(CampoAlta.USUARIO, identificada, "")
        assertEquals(setOf(CampoAlta.NOMBRE, CampoAlta.CORREO, CampoAlta.CONTRASENA, CampoAlta.CONFIRMACION),
            vm.estado.value.erroresAlta.keys)

        vm.actualizarErroresAlta(CampoAlta.CONTRASENA, entrada.copy(contrasena = "clave cambiada"), entrada.contrasena)
        assertEquals(setOf(CampoAlta.CONFIRMACION), vm.estado.value.erroresAlta.keys)
        vm.actualizarErroresAlta(CampoAlta.CONFIRMACION, entrada.copy(contrasena = "clave cambiada"), "clave cambiada")
        assertEquals(emptyMap<CampoAlta, String>(), vm.estado.value.erroresAlta)

        vm.alta(vacia, "")
        vm.reiniciarAlta()
        assertEquals(emptyMap<CampoAlta, String>(), vm.estado.value.erroresAlta)
        assertFalse(vm.estado.value.altaValidada)
        coVerify(exactly = 0) { api.registrarCliente(any()) }
    }

    @Test
    fun backendInformaCamposConMensajesLocalesYRespetaCorreoSinPunto() = runTest {
        val datos = entrada.copy(correo = "nombre@empresa")
        coEvery { api.registrarCliente(datos) } throws http(400,
            """{"campos":{"correo":"Mensaje remoto","nombre":"Otro mensaje","ajeno":"Ignorar"}}""")
        val vm = modelo(VistaCuentas.REGISTRO)
        vm.alta(datos, datos.contrasena)
        runCurrent()

        assertEquals(mapOf(CampoAlta.CORREO to CampoAlta.CORREO.rechazo, CampoAlta.NOMBRE to CampoAlta.NOMBRE.rechazo),
            vm.estado.value.erroresAlta)
        vm.actualizarErroresAlta(CampoAlta.CORREO, datos.copy(correo = entrada.correo), datos.contrasena)
        assertEquals(setOf(CampoAlta.NOMBRE), vm.estado.value.erroresAlta.keys)
        assertNull(vm.estado.value.error)
        coVerify(exactly = 1) { api.registrarCliente(datos) }
    }

    @Test
    fun listaTecnicosConBearerYAgregaLaCuentaCreada() = runTest {
        val anterior = UsuarioResponse("demo-tecnico", "Técnico demo", "TECNICO")
        val nuevo = UsuarioResponse("nuevo-tecnico", "Persona ficticia", "TECNICO")
        val alta = entrada.copy(usuarioId = nuevo.id!!)
        coEvery { api.tecnicos(AUTH) } returns listOf(anterior)
        coEvery { api.crearTecnico(AUTH, alta) } returns nuevo
        val vm = modelo(VistaCuentas.TECNICOS)
        runCurrent()
        assertEquals(listOf(anterior), vm.estado.value.tecnicos)

        vm.alta(alta, alta.contrasena)
        runCurrent()
        assertEquals(listOf(nuevo, anterior), vm.estado.value.tecnicos)
        assertEquals("Técnico registrado.", vm.estado.value.confirmacion)
        coVerify(exactly = 1) { api.crearTecnico(AUTH, alta) }
    }

    @Test
    fun perfilDemoSinCamposOpcionalesBloqueaEdicion() = runTest {
        val demo = UsuarioResponse("demo-tecnico", "Técnico demo", "TECNICO", editable = false)
        coEvery { api.perfil(AUTH) } returns demo
        val vm = modelo(VistaCuentas.PERFIL)
        runCurrent()
        vm.editarPerfil(EditarPerfilRequest("Otro nombre", null, null))
        vm.alta(entrada, entrada.contrasena)
        runCurrent()

        assertEquals(demo, vm.estado.value.perfil)
        assertNull(vm.estado.value.perfil?.empresa)
        assertNull(vm.estado.value.perfil?.correo)
        coVerify(exactly = 0) { api.editarPerfil(any(), any()) }
    }

    @Test
    fun editaSoloCamposPersonalesYActualizaElPerfilMostrado() = runTest {
        val datos = EditarPerfilRequest("Nombre nuevo", null, "Pyme ficticia")
        val editada = cuenta.copy(nombre = datos.nombre, correo = null, empresa = datos.empresa)
        coEvery { api.perfil(AUTH) } returns cuenta
        coEvery { api.editarPerfil(AUTH, datos) } returns editada
        val vm = modelo(VistaCuentas.PERFIL)
        runCurrent()

        vm.editarPerfil(datos.copy(correo = "inválido"))
        assertNotNull(vm.estado.value.error)
        vm.editarPerfil(EditarPerfilRequest(" Nombre nuevo ", "  ", " Pyme ficticia "))
        runCurrent()

        assertEquals(editada, vm.estado.value.perfil)
        assertEquals("Perfil actualizado.", vm.estado.value.confirmacion)
        coVerify(exactly = 1) { api.editarPerfil(AUTH, datos) }
    }

    @Test
    fun unaSesionExpiradaActivaElCierreYUn403NoCierraLaSesion() = runTest {
        coEvery { api.perfil(AUTH) } throws http(401)
        var cierres = 0
        val vm = modelo(VistaCuentas.PERFIL) { cierres++ }
        runCurrent()
        assertEquals(FalloCuenta.SESION.mensaje, vm.estado.value.error)
        assertEquals(1, cierres)

        coEvery { api.perfil(AUTH) } throws http(403)
        vm.cargar()
        runCurrent()
        assertEquals(FalloCuenta.PERMISO.mensaje, vm.estado.value.error)
        assertEquals(1, cierres)
    }

    @ParameterizedTest
    @CsvSource("400, INVALIDA", "404, NO_ENCONTRADA", "503, SERVICIO")
    fun erroresHttpMantienenElContextoDeLaOperacion(status: Int, esperado: FalloCuenta) = runTest {
        coEvery { api.registrarCliente(entrada) } throws http(status)
        val vm = modelo(VistaCuentas.REGISTRO)
        vm.alta(entrada, entrada.contrasena)
        runCurrent()
        assertEquals(esperado.mensaje, vm.estado.value.error)
        assertNull(vm.estado.value.confirmacion)
    }

    @Test
    fun configuracionPermisoYSesionAusentesNoHacenPeticiones() = runTest {
        val sinApi = CuentasRepository(null, permisoRed = { true })
        val sinPermiso = CuentasRepository(api, permisoRed = { false })
        val sinSesion = CuentasRepository(api, permisoRed = { true })
        assertEquals(FalloCuenta.CONFIGURACION, shouldThrow<ErrorCuenta> { sinApi.registrar(entrada) }.fallo)
        assertEquals(FalloCuenta.RED_LOCAL, shouldThrow<ErrorCuenta> { sinPermiso.registrar(entrada) }.fallo)
        assertEquals(FalloCuenta.SESION, shouldThrow<ErrorCuenta> { sinSesion.perfil() }.fallo)
        coVerify(exactly = 0) { api.registrarCliente(any()) }
        coVerify(exactly = 0) { api.perfil(any()) }
    }

    @Test
    fun unaRespuestaPerdidaNoReintentaLaEscrituraYJsonInvalidoNotificaError() = runTest {
        val repo = CuentasRepository(api, permisoRed = { true }) { AUTH }
        coEvery { api.registrarCliente(entrada) } throws IOException("Respuesta perdida")
        coEvery { api.perfil(AUTH) } throws JsonSyntaxException("JSON inválido")
        assertEquals(FalloCuenta.CONEXION, shouldThrow<ErrorCuenta> { repo.registrar(entrada) }.fallo)
        assertEquals(FalloCuenta.SERVICIO, shouldThrow<ErrorCuenta> { repo.perfil() }.fallo)
        coVerify(exactly = 1) { api.registrarCliente(entrada) }
    }

    private fun modelo(vista: VistaCuentas, onSesionInvalida: () -> Unit = {}) = CuentasViewModel(
        vista, CuentasRepository(api, permisoRed = { true }) { AUTH }, onSesionInvalida
    )

    private fun http(codigo: Int, cuerpo: String = "") = HttpException(Response.error<Unit>(codigo, cuerpo.toResponseBody()))

    private companion object { const val AUTH = "Bearer token-ficticio" }
}
