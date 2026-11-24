package com.example.evaluacion

import android.net.Uri
import com.example.evaluacion.data.local.QrDao
import com.example.evaluacion.data.local.QrEntity
import com.example.evaluacion.data.repository.QrRepository
import com.example.evaluacion.ui.qr.QrUiState
import com.example.evaluacion.ui.qr.QrViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

@OptIn(ExperimentalCoroutinesApi::class)
class QrViewModelTest {
    private val dao = mockk<QrDao>()
    private val guardado = QrEntity(7, "SOL-ABC12345", "Impresora", "QR original", "Recibida", 100L)

    @BeforeEach
    fun preparar() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { dao.obtenerTodas() } returns flowOf(listOf(guardado))
    }

    @AfterEach
    fun restaurar() = Dispatchers.resetMain()

    @Test
    fun noGuardaSinEscaneoYValidaLosCamposAlEditar() = runTest {
        val vm = QrViewModel(QrRepository(dao))
        vm.guardarQr()
        vm.guardarQrEscaneado("   ")
        assertEquals("Primero debes escanear un QR.", vm.uiState.value.errorGuardado)

        coEvery { dao.obtenerPorId(7) } returns guardado
        vm.cargarQr(7)
        runCurrent()
        vm.onTituloChange(" ")
        vm.onDescripcionChange("")
        vm.guardarQr()

        assertEquals("El título es obligatorio", vm.uiState.value.tituloError)
        assertEquals("La descripción es obligatoria", vm.uiState.value.descripcionError)
        assertFalse(vm.uiState.value.guardando)
        coVerify(exactly = 0) { dao.insertar(any()) }
        coVerify(exactly = 0) { dao.actualizar(any()) }
    }

    @Test
    fun editarActualizaSoloTituloYDescripcionYConservaElCodigo() = runTest {
        coEvery { dao.obtenerPorId(7) } returns guardado
        coEvery { dao.actualizar(any()) } returns Unit
        val vm = QrViewModel(QrRepository(dao))
        vm.cargarQr(7)
        runCurrent()
        assertEquals(guardado.codigo, vm.uiState.value.codigo)
        assertEquals(guardado.estado, vm.uiState.value.estado)
        vm.onTituloChange("Impresora de red")
        vm.onDescripcionChange("Segundo piso")
        vm.guardarQr()
        runCurrent()

        coVerify(exactly = 1) { dao.actualizar(guardado.copy(titulo = "Impresora de red", descripcion = "Segundo piso")) }
        assertTrue(vm.uiState.value.guardadoExitosamente)
        vm.onGuardadoConsumido()
        assertFalse(vm.uiState.value.guardadoExitosamente)
    }

    @ParameterizedTest
    @CsvSource(
        "www.soporte.example, https://www.soporte.example, https, www.soporte.example, soporte",
        "ftp://archivos.example, ftp://archivos.example, ftp, archivos.example, QR escaneado",
        "https://, https://, https, <null>, QR escaneado",
        "http://.example, http://.example, http, .example, QR escaneado",
        nullValues = ["<null>"]
    )
    fun generaUnTituloSoloDesdeUnHostWebValido(
        contenido: String, entradaUri: String, esquema: String, host: String?, titulo: String
    ) = runTest {
        val uri = mockk<Uri>()
        val fila = slot<QrEntity>()
        coEvery { dao.insertar(capture(fila)) } returns 8L
        mockkStatic(Uri::class)
        try {
            every { Uri.parse(entradaUri) } returns uri
            every { uri.scheme } returns esquema
            every { uri.host } returns host
            val vm = QrViewModel(QrRepository(dao))

            vm.guardarQrEscaneado("  $contenido  ")
            runCurrent()

            assertEquals(contenido, fila.captured.codigo)
            assertEquals(titulo, fila.captured.titulo)
            assertEquals(contenido, fila.captured.descripcion)
            assertTrue(vm.uiState.value.guardadoExitosamente)
        } finally {
            unmockkStatic(Uri::class)
        }
    }

    @Test
    fun reemplazarUnEscaneoConservaElTituloSiEstaVacio() = runTest {
        coEvery { dao.obtenerPorId(7) } returns guardado
        coEvery { dao.actualizar(any()) } returns Unit
        val vm = QrViewModel(QrRepository(dao))
        vm.cargarQr(7)
        runCurrent()
        vm.onTituloChange("")
        vm.onDescripcionChange("")

        vm.guardarQrEscaneado(" SOL-76543210 ")
        runCurrent()

        coVerify(exactly = 1) { dao.actualizar(guardado.copy(codigo = "SOL-76543210", descripcion = "SOL-76543210")) }
        coVerify(exactly = 0) { dao.insertar(any()) }
        assertTrue(vm.uiState.value.guardadoExitosamente)
    }

    @Test
    fun fallaDePersistenciaConservaElFormularioYPermiteReintentar() = runTest {
        coEvery { dao.insertar(any()) } throws IOException() andThen 8L
        val vm = QrViewModel(QrRepository(dao))
        vm.onTituloChange("Etiqueta")
        vm.onDescripcionChange("Bodega")

        vm.guardarQrEscaneado("SOL-76543210")
        runCurrent()
        assertEquals("No se pudo guardar el QR.", vm.uiState.value.errorGuardado)
        assertEquals("Etiqueta", vm.uiState.value.titulo)
        assertFalse(vm.uiState.value.guardadoExitosamente)
        assertFalse(vm.uiState.value.guardando)

        vm.guardarQrEscaneado("SOL-76543210")
        runCurrent()
        assertNull(vm.uiState.value.errorGuardado)
        assertTrue(vm.uiState.value.guardadoExitosamente)
        coVerify(exactly = 2) { dao.insertar(match { it.codigo == "SOL-76543210" && it.descripcion == "Bodega" }) }
    }

    @Test
    fun eliminarUsaElIdDelRegistroYCerrarElEditorLimpiaElEstado() = runTest {
        coEvery { dao.obtenerPorId(7) } returns guardado
        coEvery { dao.eliminarPorId(7) } returns Unit
        val vm = QrViewModel(QrRepository(dao))
        vm.cargarQr(7)
        runCurrent()
        assertEquals(7, vm.uiState.value.id)

        vm.eliminarQr(7)
        vm.nuevoQr()
        runCurrent()

        coVerify(exactly = 1) { dao.eliminarPorId(7) }
        assertEquals(QrUiState(), vm.uiState.value)
    }

    @Test
    fun lasFilasDelDaoSeExponenAlConsultarElListado() = runTest {
        val vm = QrViewModel(QrRepository(dao))

        assertEquals(listOf(guardado), vm.qrs.first { it.isNotEmpty() })
    }
}
