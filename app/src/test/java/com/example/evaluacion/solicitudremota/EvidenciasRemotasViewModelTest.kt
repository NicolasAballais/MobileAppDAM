package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EvidenciaResponse
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasViewModel
import com.example.evaluacion.ui.solicitudremota.permiteAdjuntar
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class EvidenciasRemotasViewModelTest {
    private val api = mockk<SolicitudesApi>()
    private val catalogo = mockk<CatalogoApi>()
    private val visible = EvidenciaResponse("foto-servidor", "cliente", "foto.jpg", "image/jpeg", FECHA)
    private var detalle = SolicitudResponse(
        "sol-1", "SOL-ABCDEF0123456789ABCDEF01", "cliente", "tecnico", "srv", "Equipo sin red",
        "Se desconecta al iniciar", "Soporte", EstadoRemoto.RECIBIDA, PrioridadRemota.MEDIA,
        FECHA, FECHA, emptyList(), emptyList(), listOf(visible)
    )

    @TempDir
    lateinit var archivos: File

    @BeforeEach
    fun preparar() {
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { api.listar(any(), any(), any(), any(), any()) } coAnswers { listOf(detalle) }
        coEvery { api.detalle(any(), "sol-1") } coAnswers { detalle }
        coEvery { catalogo.servicios(any()) } returns emptyList()
    }

    @AfterEach
    fun restaurarMain() = Dispatchers.resetMain()

    @ParameterizedTest
    @CsvSource(
        "CLIENTE, cliente, RECIBIDA, true",
        "CLIENTE, cliente, EN_REVISION, true",
        "CLIENTE, cliente, PENDIENTE_DE_INFORMACION, true",
        "CLIENTE, cliente, RESUELTA, false",
        "CLIENTE, otra-persona, RECIBIDA, false",
        "TECNICO, tecnico, EN_PROCESO, true",
        "TECNICO, tecnico, ASIGNADA, false",
        "TECNICO, otro-tecnico, EN_PROCESO, false",
        "ADMINISTRADOR, admin, EN_PROCESO, false"
    )
    fun adjuntarRequiereElRolLaRelacionConLaSolicitudYUnEstadoPermitido(
        rol: RolUsuario, id: String, estado: EstadoRemoto, esperado: Boolean
    ) {
        val usuario = UsuarioAutenticado(id, "Persona ficticia", rol)
        assertEquals(esperado, detalle.copy(estado = estado).permiteAdjuntar(usuario))
    }

    @Test
    fun capturaVaciaSeEliminaYDescartarQuitaLaFotoSinEnviar() = runTest {
        val vm = abrirDetalle()
        val vacia = requireNotNull(vm.prepararFoto())
        assertTrue(vm.estado.value.capturandoFoto)
        assertNull(vm.prepararFoto())
        vm.descartarFoto()
        assertTrue(vacia.isFile)

        vm.completarFoto(exito = true)
        assertFalse(vacia.exists())
        assertNull(vm.estado.value.fotoPendiente)
        assertEquals("La cámara no guardó la foto.", vm.estado.value.error?.mensaje)

        val archivo = capturar(vm)
        assertFalse(vm.estado.value.capturandoFoto)
        vm.descartarFoto()

        assertFalse(archivo.exists())
        assertNull(vm.estado.value.fotoPendiente)
        vm.subirFoto()
        runCurrent()
        coVerify(exactly = 0) { api.adjuntarEvidencia(any(), any(), any(), any()) }
    }

    @Test
    fun rutaOcupadaImpidePrepararUnaCapturaSinDejarEstadoPendiente() = runTest {
        val ruta = File(archivos, "ocupada").apply { writeText("archivo de prueba") }
        val vm = abrirDetalle(ruta)

        assertNull(vm.prepararFoto())
        assertEquals("No se pudo preparar el archivo de la foto.", vm.estado.value.error?.mensaje)
        assertNull(vm.estado.value.fotoPendiente)
        assertFalse(vm.estado.value.capturandoFoto)
        assertEquals("archivo de prueba", ruta.readText())
    }

    @Test
    fun confirmaLaSubidaYQuitaElBorradorLocalConElMismoId() = runTest {
        val vm = abrirDetalle()
        val archivo = capturar(vm)
        val pendiente = requireNotNull(vm.estado.value.fotoPendiente)
        val nueva = visible.copy(id = pendiente.id)
        coEvery { api.adjuntarEvidencia("Bearer cliente", detalle.id, pendiente.id, any()) } returns
            detalle.copy(evidencias = detalle.evidencias + nueva)

        vm.subirFoto()
        val estado = vm.estado.first { !it.cargando }

        assertEquals("Foto adjuntada.", estado.confirmacion)
        assertTrue(nueva in estado.detalle!!.evidencias)
        assertNull(estado.fotoPendiente)
        assertFalse(archivo.exists())
        coVerify(exactly = 1) { api.adjuntarEvidencia("Bearer cliente", detalle.id, pendiente.id, any()) }
    }

    @Test
    fun confirmaUnaSubidaConRespuestaPerdidaSinDuplicarLaEvidencia() = runTest {
        val vm = abrirDetalle()
        val archivo = capturar(vm)
        val nuevoId = requireNotNull(vm.estado.value.fotoPendiente).id
        coEvery { api.adjuntarEvidencia("Bearer cliente", "sol-1", nuevoId, any()) } coAnswers {
            detalle = detalle.copy(evidencias = detalle.evidencias + visible.copy(id = nuevoId))
            throw IOException("El servidor guardó la foto y perdió la respuesta")
        }

        vm.subirFoto()
        val incierta = vm.estado.first { !it.cargando }
        assertEquals(FalloRemoto.CONEXION, incierta.error?.fallo)
        assertTrue(incierta.detallePorComprobar)
        assertEquals(nuevoId, incierta.fotoPendiente?.id)
        assertTrue(archivo.isFile)
        vm.subirFoto()
        runCurrent()

        vm.comprobarResultado()
        val recuperada = vm.estado.first { !it.cargando && it.detalleComprobado }

        assertFalse(recuperada.detallePorComprobar)
        assertNull(recuperada.fotoPendiente)
        assertEquals(1, recuperada.detalle!!.evidencias.count { it.id == nuevoId })
        assertFalse(archivo.exists())
        coVerify(exactly = 1) { api.adjuntarEvidencia(any(), any(), any(), any()) }
    }

    @Test
    fun recuperaLaDescargaTrasUnFalloYPermiteCerrarLaVistaPrevia() = runTest {
        val vm = abrirDetalle()
        val bytes = byteArrayOf(1, 5, 7)
        var intentos = 0
        coEvery { api.descargarEvidencia("Bearer cliente", "sol-1", visible.id) } coAnswers {
            if (++intentos <= 2) throw IOException("Descarga interrumpida")
            bytes.toResponseBody()
        }

        vm.verFoto(visible.copy(id = "foto-ajena"))
        assertFalse(vm.estado.value.cargando)
        vm.verFoto(visible)
        val fallida = vm.estado.first { !it.cargando }
        assertEquals(FalloRemoto.CONEXION, fallida.error?.fallo)
        assertTrue(fallida.puedeReintentarConsulta)
        assertNull(fallida.fotoConsultada)

        vm.alPasarASegundoPlano()
        vm.alVolverAPrimerPlano()
        val vista = vm.estado.first { !it.cargando }

        assertEquals(visible.id, vista.fotoConsultada?.id)
        assertArrayEquals(bytes, vista.fotoConsultada!!.contenido)
        assertNull(vista.error)
        vm.ocultarFoto()
        assertNull(vm.estado.value.fotoConsultada)
        coVerify(exactly = 3) { api.descargarEvidencia(any(), any(), visible.id) }
        coVerify(exactly = 0) { api.descargarEvidencia(any(), any(), "foto-ajena") }
    }

    @Test
    fun descargaDenegadaNoExponeBytesNiReintenta() = runTest {
        val vm = abrirDetalle()
        coEvery { api.descargarEvidencia(any(), any(), visible.id) } throws
            HttpException(Response.error<Unit>(403, "".toResponseBody()))

        vm.verFoto(visible)
        val estado = vm.estado.first { !it.cargando }

        assertEquals(FalloRemoto.PERMISO, estado.error?.fallo)
        assertNull(estado.fotoConsultada)
        assertFalse(estado.puedeReintentarConsulta)
        coVerify(exactly = 1) { api.descargarEvidencia(any(), any(), visible.id) }
    }

    @Test
    fun unaActualizacionConservaLaVistaPreviaSoloMientrasLaFotoExista() = runTest {
        val vm = abrirDetalle()
        val bytes = byteArrayOf(4, 2)
        coEvery { api.descargarEvidencia(any(), any(), visible.id) } returns bytes.toResponseBody()
        vm.verFoto(visible)
        assertEquals(visible.id, vm.estado.first { !it.cargando }.fotoConsultada?.id)

        detalle = detalle.copy(prioridad = PrioridadRemota.ALTA)
        vm.alPasarASegundoPlano()
        vm.alVolverAPrimerPlano()
        val actualizada = vm.estado.first { !it.cargando }
        assertEquals(PrioridadRemota.ALTA, actualizada.detalle?.prioridad)
        assertArrayEquals(bytes, actualizada.fotoConsultada!!.contenido)

        detalle = detalle.copy(evidencias = emptyList())
        vm.alPasarASegundoPlano()
        vm.alVolverAPrimerPlano()
        val sinFoto = vm.estado.first { !it.cargando }
        assertTrue(sinFoto.detalle!!.evidencias.isEmpty())
        assertNull(sinFoto.fotoConsultada)
        coVerify(exactly = 1) { api.descargarEvidencia(any(), any(), visible.id) }
    }

    @Test
    fun descartarUnArchivoInaccesibleMantieneElBorradorIdentificable() = runTest {
        val vm = abrirDetalle()
        val ruta = capturar(vm)
        val pendiente = vm.estado.value.fotoPendiente
        check(ruta.delete() && ruta.mkdir())
        val otroArchivo = File(ruta, "otra-evidencia").apply { writeText("conservar") }

        vm.descartarFoto()

        assertEquals("No se pudo descartar la foto del borrador.", vm.estado.value.error?.mensaje)
        assertEquals(pendiente, vm.estado.value.fotoPendiente)
        assertEquals("conservar", otroArchivo.readText())
        coVerify(exactly = 0) { api.adjuntarEvidencia(any(), any(), any(), any()) }
    }

    private suspend fun abrirDetalle(carpeta: File = archivos): SolicitudesRemotasViewModel {
        val repo = SolicitudesRemotasRepository(api, catalogo, autorizacion = { "Bearer cliente" })
        val usuario = UsuarioAutenticado("cliente", "Persona ficticia", RolUsuario.CLIENTE)
        return SolicitudesRemotasViewModel(usuario, repo, carpeta) { error("Sesión ficticia rechazada") }.also { vm ->
            vm.estado.first { !it.cargando }
            vm.abrirDetalle("sol-1")
            vm.estado.first { !it.cargando && it.detalle != null }
        }
    }

    private fun capturar(vm: SolicitudesRemotasViewModel): File = requireNotNull(vm.prepararFoto()).apply {
        writeBytes(byteArrayOf(3, 1, 2))
        vm.completarFoto(exito = true)
    }

    private companion object {
        const val FECHA = "2026-11-23T10:00:00Z"
    }
}
