package com.example.evaluacion

import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.SesionActiva
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.ErrorAutenticacion
import com.example.evaluacion.data.repository.FalloAutenticacion
import com.example.evaluacion.ui.login.LoginViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val repository = mockk<AutenticacionRepository>()

    @BeforeEach
    fun prepararMain() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterEach
    fun restaurarMain() = Dispatchers.resetMain()

    @Test
    fun validaElIdYElLimiteEnBytesAntesDeConsultar() = runTest {
        coEvery { repository.restaurar() } returns null
        val viewModel = LoginViewModel(repository)
        runCurrent()

        viewModel.iniciarSesion(" ", "ñ".repeat(37))

        assertEquals("Ingresa tu nombre de usuario.", viewModel.estado.value.usuarioError)
        assertEquals("La contraseña supera el límite de 72 bytes.", viewModel.estado.value.claveError)
        coVerify(exactly = 0) { repository.iniciar(any(), any()) }
    }

    @Test
    fun permiteReintentarLaRestauracionTrasUnaFallaTemporal() = runTest {
        coEvery { repository.restaurar() } throws ErrorAutenticacion(FalloAutenticacion.CONEXION) andThen null
        val viewModel = LoginViewModel(repository)
        runCurrent()

        assertEquals(FalloAutenticacion.CONEXION.mensaje, viewModel.estado.value.mensaje)
        assertTrue(viewModel.estado.value.permiteReintentar)

        viewModel.restaurarSesion()
        runCurrent()

        assertFalse(viewModel.estado.value.permiteReintentar)
        assertNull(viewModel.estado.value.mensaje)
        coVerify(exactly = 2) { repository.restaurar() }
    }

    @Test
    fun ignorarElVencimientoDeOtraSesionConservaLaActiva() = runTest {
        val usuario = UsuarioAutenticado("prueba", "Persona ficticia", RolUsuario.CLIENTE)
        val activa = SesionActiva(usuario, Long.MAX_VALUE)
        coEvery { repository.restaurar() } returns null
        coEvery { repository.iniciar("prueba", "clave ficticia") } returns activa
        coEvery { repository.olvidar() } returns Unit
        val viewModel = LoginViewModel(repository)
        runCurrent()

        viewModel.iniciarSesion(" prueba ", "clave ficticia")
        runCurrent()
        viewModel.invalidarSesion(activa.copy())

        assertEquals(activa, viewModel.estado.value.sesion)
        coVerify(exactly = 0) { repository.olvidar() }

        viewModel.invalidarSesion(activa)
        runCurrent()

        assertNull(viewModel.estado.value.sesion)
        assertEquals(FalloAutenticacion.EXPIRADA.mensaje, viewModel.estado.value.mensaje)
        coVerify(exactly = 1) { repository.olvidar() }
    }

    @Test
    fun credencialesRechazadasRestablecenElEstadoDelFormulario() = runTest {
        coEvery { repository.restaurar() } returns null
        coEvery { repository.iniciar("prueba", "clave ficticia") } throws ErrorAutenticacion(FalloAutenticacion.CREDENCIALES)
        val viewModel = LoginViewModel(repository)
        runCurrent()

        viewModel.iniciarSesion("prueba", "clave ficticia")
        runCurrent()

        assertFalse(viewModel.estado.value.cargando)
        assertNull(viewModel.estado.value.sesion)
        assertEquals(FalloAutenticacion.CREDENCIALES.mensaje, viewModel.estado.value.mensaje)
    }

    @Test
    fun cerrarSinRespuestaDelServidorQuitaLaSesionDeLaPantalla() = runTest {
        val usuario = UsuarioAutenticado("prueba", "Persona ficticia", RolUsuario.CLIENTE)
        coEvery { repository.restaurar() } returns SesionActiva(usuario, Long.MAX_VALUE)
        coEvery { repository.cerrar() } returns false
        val viewModel = LoginViewModel(repository)
        runCurrent()

        viewModel.cerrarSesion()
        viewModel.cerrarSesion()
        assertTrue(viewModel.estado.value.cerrando)
        runCurrent()

        assertNull(viewModel.estado.value.sesion)
        assertFalse(viewModel.estado.value.cerrando)
        assertEquals(
            "Sesión cerrada en este dispositivo. No se pudo confirmar la revocación en el servidor.",
            viewModel.estado.value.mensaje
        )
        coVerify(exactly = 1) { repository.cerrar() }
    }

    @Test
    fun elTemporizadorInvalidaLaSesionRestauradaAlVencer() = runTest {
        val usuario = UsuarioAutenticado("prueba", "Persona ficticia", RolUsuario.CLIENTE)
        val vigenciaMillis = 60_000L
        val activa = SesionActiva(usuario, System.currentTimeMillis() + vigenciaMillis)
        coEvery { repository.restaurar() } returns activa
        coEvery { repository.olvidar() } returns Unit
        val viewModel = LoginViewModel(repository)
        runCurrent()
        assertEquals(activa, viewModel.estado.value.sesion)

        advanceTimeBy(vigenciaMillis + 1)
        runCurrent()

        assertNull(viewModel.estado.value.sesion)
        assertEquals(FalloAutenticacion.EXPIRADA.mensaje, viewModel.estado.value.mensaje)
        coVerify(exactly = 1) { repository.olvidar() }
    }

    @Test
    fun unaSesionYaRevocadaNoOfreceReintentarLaRestauracion() = runTest {
        coEvery { repository.restaurar() } throws ErrorAutenticacion(FalloAutenticacion.EXPIRADA)
        val viewModel = LoginViewModel(repository)
        runCurrent()

        assertEquals(FalloAutenticacion.EXPIRADA.mensaje, viewModel.estado.value.mensaje)
        assertNull(viewModel.estado.value.sesion)
        assertFalse(viewModel.estado.value.permiteReintentar)
    }
}
