package com.example.evaluacion

import com.example.evaluacion.data.remote.backend.CodigoRecuperacion
import com.example.evaluacion.data.remote.backend.GenerarRecuperacionRequest
import com.example.evaluacion.data.remote.backend.RestablecerContrasenaRequest
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.FalloCuenta
import com.example.evaluacion.ui.usuarios.CampoRecuperacion
import com.example.evaluacion.ui.usuarios.RecuperacionViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RecuperacionViewModelTest {
    private val api = mockk<UsuariosApi>()
    private val entrada = UUID.randomUUID().toString().let { clave ->
        RestablecerContrasenaRequest("cliente-prueba", "r".repeat(22), clave, clave)
    }

    @BeforeEach
    fun preparar() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterEach
    fun restaurar() = Dispatchers.resetMain()

    @Test
    fun impideEnviarCamposVaciosYPermiteCorregirCadaError() = runTest {
        val vm = modelo()
        vm.restablecer(" ", "", "", "")

        val campos = setOf(CampoRecuperacion.USUARIO, CampoRecuperacion.CODIGO,
            CampoRecuperacion.CONTRASENA, CampoRecuperacion.CONFIRMACION)
        assertEquals(campos, vm.estado.value.errores.keys)
        vm.editar(CampoRecuperacion.CODIGO)
        assertEquals(campos - CampoRecuperacion.CODIGO, vm.estado.value.errores.keys)
        assertFalse(vm.estado.value.ocupado)
        coVerify(exactly = 0) { api.restablecerContrasena(any()) }
    }

    @Test
    fun rechazaCodigoMalformadoClaveCortaExcesoDeBytesYConfirmacionDistinta() = runTest {
        val vm = modelo()
        val casos = listOf(
            entrada.copy(codigo = "z".repeat(21)) to CampoRecuperacion.CODIGO,
            entrada.copy(nuevaContrasena = "b".repeat(11), confirmacion = "b".repeat(11)) to CampoRecuperacion.CONTRASENA,
            entrada.copy(nuevaContrasena = "á".repeat(37), confirmacion = "á".repeat(37)) to CampoRecuperacion.CONTRASENA,
            entrada.copy(confirmacion = UUID.randomUUID().toString()) to CampoRecuperacion.CONFIRMACION,
            entrada.copy(usuarioId = "u".repeat(65)) to CampoRecuperacion.USUARIO
        )
        for ((datos, campo) in casos) {
            vm.restablecer(datos.usuarioId, datos.codigo, datos.nuevaContrasena, datos.confirmacion)
            assertEquals(setOf(campo), vm.estado.value.errores.keys)
        }
        coVerify(exactly = 0) { api.restablecerContrasena(any()) }
    }

    @Test
    fun restableceSinSesionConfirmaYEvitaDoblesEnvios() = runTest {
        val vm = modelo()
        coEvery { api.restablecerContrasena(entrada) } returns Unit
        repetirEnvio(vm)
        assertTrue(vm.estado.value.ocupado)
        repetirEnvio(vm)
        runCurrent()
        repetirEnvio(vm)
        assertTrue(vm.estado.value.restablecida)
        assertFalse(vm.estado.value.ocupado)
        coVerify(exactly = 1) { api.restablecerContrasena(entrada) }
    }

    @Test
    fun informaCodigoInvalidoSinAfirmarExistenciaDeLaCuenta() = runTest {
        val vm = modelo()
        coEvery { api.restablecerContrasena(entrada) } throws http(400)
        repetirEnvio(vm)
        runCurrent()

        assertEquals("El código no es válido. Pide uno nuevo al administrador.", vm.estado.value.error)
        assertFalse(vm.estado.value.restablecida)
        vm.editar(CampoRecuperacion.CODIGO)
        assertNull(vm.estado.value.error)
    }

    @Test
    fun muestraErrorDeCampoDelBackendYSaleDeCargaCuandoFallaLaRed() = runTest {
        val vm = modelo()
        coEvery { api.restablecerContrasena(entrada) } throws http(400, """{"campos":{"nuevaContrasena":"inválida"}}""")
        repetirEnvio(vm)
        runCurrent()
        assertEquals(setOf(CampoRecuperacion.CONTRASENA), vm.estado.value.errores.keys)

        coEvery { api.restablecerContrasena(entrada) } throws http(422)
        repetirEnvio(vm)
        runCurrent()
        assertEquals(FalloCuenta.CLAVE_ANTERIOR.mensaje, vm.estado.value.errores[CampoRecuperacion.CONTRASENA])

        coEvery { api.restablecerContrasena(entrada) } throws IOException()
        repetirEnvio(vm)
        runCurrent()
        assertEquals("No se confirmó el cambio. Intenta iniciar sesión con la nueva contraseña.", vm.estado.value.error)
        assertFalse(vm.estado.value.ocupado)
    }

    @Test
    fun requiereConfirmacionDeIdentidadYEmiteSoloConSesion() = runTest {
        val vm = modelo(autorizacion = { "Bearer sesion-ficticia" })
        val codigo = CodigoRecuperacion(entrada.codigo, "2026-12-16T00:00:00Z")
        val solicitud = GenerarRecuperacionRequest(entrada.usuarioId, true)
        coEvery { api.generarRecuperacion("Bearer sesion-ficticia", solicitud) } returns codigo

        vm.generar("", false)
        assertEquals(setOf(CampoRecuperacion.USUARIO, CampoRecuperacion.IDENTIDAD), vm.estado.value.errores.keys)
        vm.generar(" ${entrada.usuarioId} ", true)
        runCurrent()
        vm.generar(entrada.usuarioId, true)

        assertEquals(codigo, vm.estado.value.emitido)
        assertFalse(codigo.toString().contains(entrada.codigo))
        assertFalse(entrada.toString().contains(entrada.nuevaContrasena))
        coVerify(exactly = 1) { api.generarRecuperacion("Bearer sesion-ficticia", solicitud) }
    }

    @Test
    fun reportaLimitePermisosYExpiracionDeSesionAdministrativa() = runTest {
        var invalidaciones = 0
        val vm = modelo(autorizacion = { "Bearer sesion-ficticia" }) { invalidaciones++ }

        coEvery { api.generarRecuperacion(any(), any()) } throws http(429)
        vm.generar(entrada.usuarioId, true)
        runCurrent()
        assertEquals(FalloCuenta.LIMITE.mensaje, vm.estado.value.error)

        coEvery { api.generarRecuperacion(any(), any()) } throws http(403)
        vm.generar(entrada.usuarioId, true)
        runCurrent()
        assertTrue(vm.estado.value.error.orEmpty().contains("protegida"))
        assertEquals(0, invalidaciones)

        coEvery { api.generarRecuperacion(any(), any()) } throws http(401)
        vm.generar(entrada.usuarioId, true)
        runCurrent()
        assertEquals(1, invalidaciones)
        assertNull(vm.estado.value.emitido)
    }

    private fun repetirEnvio(vm: RecuperacionViewModel) =
        vm.restablecer(" ${entrada.usuarioId} ", " ${entrada.codigo} ", entrada.nuevaContrasena, entrada.confirmacion)

    private fun modelo(autorizacion: suspend () -> String? = { error("El canje es público") },
        onSesionInvalida: () -> Unit = {}) = RecuperacionViewModel(CuentasRepository(api, { true }, autorizacion), onSesionInvalida)

    private fun http(codigo: Int, cuerpo: String = "{}") = HttpException(Response.error<Unit>(codigo, cuerpo.toResponseBody()))
}
