package com.example.evaluacion

import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudGuardada
import com.example.evaluacion.data.repository.SolicitudRepository
import com.example.evaluacion.ui.solicitud.SolicitudViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.jupiter.api.io.TempDir

@OptIn(ExperimentalCoroutinesApi::class)
class SolicitudViewModelTest {
    private val repository = mockk<SolicitudRepository>()
    private val evidencias = mockk<EvidenciaRepository>()
    private val guardada = SolicitudEntity(7, "SOL-ABC12345", "Impresora", "Atasco", "Soporte", "Revisión", fechaCreacion = 100L)

    @TempDir
    lateinit var archivos: File

    @BeforeEach
    fun preparar() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { repository.solicitudes } returns flowOf(emptyList())
        mockkStatic(Log::class)
        every { Log.e(any<String>(), any<String>(), any<Throwable>()) } returns 0
        every { Log.w(any<String>(), any<String>()) } returns 0
    }

    @AfterEach
    fun restaurarMain() {
        unmockkStatic(Log::class)
        Dispatchers.resetMain()
    }

    @Test
    fun camposVaciosMuestranErroresSinGuardar() = runTest {
        val viewModel = SolicitudViewModel(repository, evidencias)

        viewModel.guardarSolicitud()
        runCurrent()

        val estado = viewModel.uiState.value
        assertEquals("El título es obligatorio", estado.tituloError)
        assertEquals("La descripción es obligatoria", estado.descripcionError)
        assertEquals("La categoría es obligatoria", estado.categoriaError)
        assertEquals("El servicio relacionado es obligatorio", estado.servicioError)
        assertFalse(estado.guardando)
        coVerify(exactly = 0) { repository.guardarConEvidencias(any(), any(), any()) }

        viewModel.onTituloChange("Revisión de impresora")
        assertNull(viewModel.uiState.value.tituloError)
    }

    @Test
    fun solicitudValidaEsperaElGuardadoYEvitaUnSegundoEnvio() = runTest {
        val enviada = slot<SolicitudEntity>()
        val respuesta = CompletableDeferred<SolicitudGuardada>()
        coEvery { repository.guardarConEvidencias(capture(enviada), emptyList(), emptyList()) } coAnswers {
            respuesta.await()
        }
        val viewModel = SolicitudViewModel(repository, evidencias)
        viewModel.onTituloChange("Revisión de impresora")
        viewModel.onDescripcionChange("No imprime la página de prueba.")
        viewModel.onCategoriaChange("Soporte")
        viewModel.onServicioChange("Soporte técnico")

        viewModel.guardarSolicitud()
        viewModel.guardarSolicitud()
        runCurrent()

        assertTrue(viewModel.uiState.value.guardando)
        assertFalse(viewModel.uiState.value.guardadoExitosamente)
        assertTrue(Regex("SOL-[0-9A-F]{8}").matches(enviada.captured.codigo))
        assertEquals("Revisión de impresora", enviada.captured.titulo)
        coVerify(exactly = 1) { repository.guardarConEvidencias(any(), emptyList(), emptyList()) }

        respuesta.complete(SolicitudGuardada(emptyList(), emptyList()))
        runCurrent()

        assertTrue(viewModel.uiState.value.guardadoExitosamente)
        assertFalse(viewModel.uiState.value.guardando)
    }

    @Test
    fun solicitudEliminadaDuranteLaCargaNoSePuedeEditar() = runTest {
        coEvery { repository.obtenerPorId(7) } returns null
        val viewModel = SolicitudViewModel(repository, evidencias, solicitudId = 7)

        assertTrue(viewModel.uiState.value.cargando)
        runCurrent()

        assertEquals("La solicitud ya no existe.", viewModel.uiState.value.errorCarga)
        assertFalse(viewModel.uiState.value.puedeEditar)
        coVerify(exactly = 0) { evidencias.obtenerPorSolicitud(any()) }
    }

    @Test
    fun cargaLaSolicitudYBuscaElCodigoConEspaciosOMinusculas() = runTest {
        val foto = EvidenciaEntity(3, 7, "anterior.jpg", 110L)
        coEvery { repository.obtenerPorId(7) } returns guardada
        coEvery { evidencias.obtenerPorSolicitud(7) } returns listOf(foto)
        every { repository.solicitudes } returns flowOf(listOf(guardada))
        val vm = SolicitudViewModel(repository, evidencias, solicitudId = 7)
        val resultados = mutableListOf<SolicitudEntity?>()

        vm.buscarSolicitudPorCodigo("  sol-abc12345  ") { resultados += it }
        vm.buscarSolicitudPorCodigo("SOL-99999999") { resultados += it }
        runCurrent()

        val estado = vm.uiState.value
        assertEquals(guardada.titulo, estado.titulo)
        assertEquals(guardada.codigo, estado.codigo)
        assertEquals(listOf(foto), estado.evidencias)
        assertTrue(estado.puedeEditar)
        assertEquals(listOf(guardada, null), resultados)
        assertEquals(listOf(guardada), vm.solicitudes.first { it.isNotEmpty() })
    }

    @Test
    fun fallaAlLeerEvidenciasMuestraErrorYBloqueaCapturaYGuardado() = runTest {
        coEvery { repository.obtenerPorId(7) } returns guardada
        coEvery { evidencias.obtenerPorSolicitud(7) } throws IOException("Lectura interrumpida")
        val vm = SolicitudViewModel(repository, evidencias, solicitudId = 7)
        runCurrent()

        assertEquals("No se pudo cargar la solicitud.", vm.uiState.value.errorCarga)
        assertFalse(vm.uiState.value.cargando)
        assertNull(vm.prepararCaptura(archivos))
        vm.guardarSolicitud()
        runCurrent()
        coVerify(exactly = 0) { repository.guardarConEvidencias(any(), any(), any()) }
    }

    @Test
    fun unaCapturaVaciaOIncorrectaNoSeAgregaComoEvidencia() = runTest {
        val vm = SolicitudViewModel(repository, evidencias)
        val rutaOcupada = File(archivos, "no-es-carpeta").apply { writeText("ocupada") }
        assertNull(vm.prepararCaptura(rutaOcupada))
        assertEquals("No se pudo preparar la fotografía.", vm.uiState.value.mensajeError)

        val vacia = requireNotNull(vm.prepararCaptura(archivos))
        assertTrue(vm.uiState.value.capturandoFoto)
        assertNull(vm.prepararCaptura(archivos))
        vm.completarCaptura(exito = true)
        assertEquals("No se pudo guardar la fotografía.", vm.uiState.value.mensajeError)
        assertFalse(vacia.exists())

        val cancelada = requireNotNull(vm.prepararCaptura(archivos))
        vm.completarCaptura(exito = false, mensajeError = "La cámara se cerró.")
        assertEquals("La cámara se cerró.", vm.uiState.value.mensajeError)
        assertFalse(cancelada.exists())
        assertTrue(vm.uiState.value.evidencias.isEmpty())
        assertFalse(vm.uiState.value.capturandoFoto)
    }

    @Test
    fun falloAlGuardarMantieneLaFotoYElReintentoLaAsociaALaSolicitud() = runTest {
        val vm = SolicitudViewModel(repository, evidencias)
        vm.onTituloChange("Impresora")
        vm.onDescripcionChange("Atasco de papel")
        vm.onCategoriaChange("Soporte")
        vm.onServicioChange("Revisión")
        val foto = requireNotNull(vm.prepararCaptura(archivos)).apply { writeBytes(byteArrayOf(1, 2, 3)) }
        vm.completarCaptura(exito = true)
        val pendiente = vm.uiState.value.evidencias.single()
        val persistida = pendiente.copy(id = 3, solicitudId = 7)
        coEvery { repository.guardarConEvidencias(any(), listOf(pendiente), emptyList()) } throws
            IOException("Falló la transacción") andThen SolicitudGuardada(listOf(persistida), emptyList())

        vm.guardarSolicitud()
        runCurrent()

        assertEquals("No se pudo guardar la solicitud. Intenta nuevamente.", vm.uiState.value.mensajeError)
        assertEquals(listOf(pendiente), vm.uiState.value.evidencias)
        assertTrue(foto.isFile)
        assertTrue(vm.uiState.value.puedeEditar)

        vm.guardarSolicitud()
        runCurrent()
        assertEquals(listOf(persistida), vm.uiState.value.evidencias)
        assertNull(vm.uiState.value.mensajeError)
        assertTrue(vm.uiState.value.guardadoExitosamente)
        assertFalse(vm.descartarBorrador())
        vm.onGuardadoConsumido()
        assertFalse(vm.uiState.value.guardadoExitosamente)
        coVerify(exactly = 2) { repository.guardarConEvidencias(any(), listOf(pendiente), emptyList()) }
    }

    @Test
    fun editarEliminaSoloLaFotoConfirmadaComoSinReferencias() = runTest {
        val archivoPersistido = File(archivos, "original.jpg").apply { writeText("foto anterior") }
        val conservada = File(archivos, "compartida.jpg").apply { writeText("foto compartida") }
        val foto = EvidenciaEntity(3, 7, archivoPersistido.absolutePath, 110L)
        coEvery { repository.obtenerPorId(7) } returns guardada
        coEvery { evidencias.obtenerPorSolicitud(7) } returns listOf(foto)
        coEvery {
            repository.guardarConEvidencias(match { it.id == 7 && it.codigo == guardada.codigo }, emptyList(), listOf(foto))
        } returns SolicitudGuardada(emptyList(), listOf(archivoPersistido.absolutePath))
        val vm = SolicitudViewModel(repository, evidencias, solicitudId = 7)
        runCurrent()
        vm.onTituloChange("Segundo piso")
        vm.eliminarEvidencia(foto)
        assertTrue(archivoPersistido.isFile)

        val temporal = requireNotNull(vm.prepararCaptura(archivos)).apply { writeText("temporal") }
        vm.completarCaptura(exito = true)
        vm.eliminarEvidencia(vm.uiState.value.evidencias.single())
        assertFalse(temporal.exists())
        vm.eliminarEvidencia(foto)

        vm.guardarSolicitud()
        runCurrent()

        assertTrue(vm.uiState.value.guardadoExitosamente)
        assertFalse(archivoPersistido.exists())
        assertTrue(conservada.isFile)
        coVerify(exactly = 1) {
            repository.guardarConEvidencias(match { it.id == 7 && it.titulo == "Segundo piso" }, emptyList(), listOf(foto))
        }
    }

    @Test
    fun descartarYEliminarSoloLimpianArchivosPropios() = runTest {
        val sinReferencias = File(archivos, "libre.jpg").apply { writeText("foto") }
        val ajena = File(archivos, "otra.jpg").apply { writeText("foto ajena") }
        coEvery { repository.eliminarPorId(7) } returns listOf(sinReferencias.absolutePath)
        val vm = SolicitudViewModel(repository, evidencias)
        val agregada = requireNotNull(vm.prepararCaptura(archivos)).apply { writeText("nueva") }
        vm.completarCaptura(exito = true)
        val pendiente = requireNotNull(vm.prepararCaptura(archivos))

        assertTrue(vm.descartarBorrador())
        assertFalse(agregada.exists())
        assertFalse(pendiente.exists())
        assertTrue(vm.uiState.value.evidencias.isEmpty())
        vm.eliminarSolicitud(7)
        runCurrent()

        assertFalse(sinReferencias.exists())
        assertTrue(ajena.isFile)
    }

    @Test
    fun cancelarElGuardadoDesbloqueaElFormularioSinPerderElBorrador() = runTest {
        val vm = SolicitudViewModel(repository, evidencias)
        vm.onTituloChange("Impresora")
        vm.onDescripcionChange("Atasco de papel")
        vm.onCategoriaChange("Soporte")
        vm.onServicioChange("Revisión")
        coEvery { repository.guardarConEvidencias(any(), emptyList(), emptyList()) } throws
            CancellationException("Guardado cancelado")

        vm.guardarSolicitud()
        runCurrent()

        assertTrue(vm.uiState.value.puedeEditar)
        assertEquals("Impresora", vm.uiState.value.titulo)
        assertFalse(vm.uiState.value.guardadoExitosamente)
        assertNull(vm.uiState.value.mensajeError)
    }

    @Test
    fun cerrarElViewModelLimpiaUnaCapturaSinConfirmar() = runTest {
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { SolicitudViewModel(repository, evidencias) } }
        val vm = ViewModelProvider.create(store, factory)[SolicitudViewModel::class]
        val pendiente = requireNotNull(vm.prepararCaptura(archivos))

        store.clear()

        assertFalse(pendiente.exists())
        assertFalse(vm.uiState.value.capturandoFoto)
        assertTrue(vm.uiState.value.evidencias.isEmpty())
        coVerify(exactly = 0) { repository.guardarConEvidencias(any(), any(), any()) }
    }

    @Test
    fun unArchivoQueNoSePuedeQuitarNoProvocaUnBorradoRecursivo() = runTest {
        val ruta = File(archivos, "ruta-cambiada.jpg").apply { mkdir() }
        val contenido = File(ruta, "otro-archivo").apply { writeText("conservar") }
        coEvery { repository.eliminarPorId(7) } returns listOf(ruta.absolutePath)
        val vm = SolicitudViewModel(repository, evidencias)

        vm.eliminarSolicitud(7)
        runCurrent()

        assertEquals("conservar", contenido.readText())
        coVerify(exactly = 1) { repository.eliminarPorId(7) }
    }
}
