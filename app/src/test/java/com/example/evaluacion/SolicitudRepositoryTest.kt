package com.example.evaluacion

import androidx.room.withTransaction
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.local.EvidenciaDao
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudDao
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SolicitudRepositoryTest {
    private val database = mockk<AppDatabase>()
    private val solicitudes = mockk<SolicitudDao>()
    private val evidencias = mockk<EvidenciaDao>()
    private val guardada = SolicitudEntity(7, "SOL-ABC12345", "Impresora", "Atasco", "Soporte", "Revisión", fechaCreacion = 100L)

    @BeforeEach
    fun preparar() {
        every { database.solicitudDao() } returns solicitudes
        every { database.evidenciaDao() } returns evidencias
        every { solicitudes.obtenerTodas() } returns flowOf(listOf(guardada))
        // Ejecuta la lógica del repositorio con DAO simulados. Room instrumentado prueba la transacción real.
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { database.withTransaction<Any?>(any()) } coAnswers { secondArg<suspend () -> Any?>().invoke() }
    }

    @AfterEach
    fun liberar() = unmockkStatic("androidx.room.RoomDatabaseKt")

    @Test
    fun altaAsociaLasEvidenciasAlIdQueGeneroRoom() = runTest {
        val nueva = guardada.copy(id = 0)
        val evidencia = EvidenciaEntity(solicitudId = 0, rutaImagen = "prueba.jpg", fechaCreacion = 110L)
        val asociada = evidencia.copy(solicitudId = 7)
        val filaGuardada = asociada.copy(id = 3)
        coEvery { solicitudes.insertar(nueva) } returns 7L
        coEvery { evidencias.insertar(asociada) } returns 3L
        coEvery { evidencias.obtenerPorSolicitud(7) } returns listOf(filaGuardada)

        val resultado = SolicitudRepository(database).guardarConEvidencias(nueva, listOf(evidencia), emptyList())

        assertEquals(listOf(filaGuardada), resultado.evidencias)
        assertEquals(emptyList<String>(), resultado.archivosRetirados)
        coVerifyOrder {
            solicitudes.insertar(nueva)
            evidencias.insertar(asociada)
            evidencias.obtenerPorSolicitud(7)
        }
    }

    @Test
    fun edicionConservaIdentidadEstadoYArchivosCompartidos() = runTest {
        val retirada = EvidenciaEntity(3, 7, "compartida.jpg", 110L)
        val editada = guardada.copy(codigo = "SOL-00000000", titulo = "Impresora de red", estado = "Cerrada", fechaCreacion = 999L)
        coEvery { solicitudes.obtenerPorId(7) } returns guardada
        coEvery { solicitudes.actualizar(any()) } returns Unit
        coEvery { evidencias.eliminarPorId(3) } returns Unit
        coEvery { evidencias.obtenerPorSolicitud(7) } returns emptyList()
        coEvery { evidencias.tieneReferencia(retirada.rutaImagen) } returns true
        val repository = SolicitudRepository(database)

        assertEquals(listOf(guardada), repository.solicitudes.first())
        assertEquals(guardada, repository.obtenerPorId(7))
        val resultado = repository.guardarConEvidencias(editada, emptyList(), listOf(retirada))

        coVerify(exactly = 1) { solicitudes.actualizar(guardada.copy(titulo = "Impresora de red")) }
        coVerifyOrder { evidencias.eliminarPorId(3); evidencias.tieneReferencia(retirada.rutaImagen) }
        assertEquals(emptyList<String>(), resultado.archivosRetirados)
    }

    @Test
    fun editarUnaSolicitudDesaparecidaFallaAntesDeCambiarEvidencias() = runTest {
        coEvery { solicitudes.obtenerPorId(7) } returns null

        shouldThrow<IllegalStateException> {
            SolicitudRepository(database).guardarConEvidencias(guardada, emptyList(), emptyList())
        }

        coVerify(exactly = 0) { solicitudes.actualizar(any()) }
        coVerify(exactly = 0) { evidencias.obtenerPorSolicitud(any()) }
    }

    @Test
    fun bajaDevuelveSoloRutasSinOtrasReferenciasYUnaVezPorArchivo() = runTest {
        val libre = EvidenciaEntity(3, 7, "libre.jpg", 110L)
        val compartida = EvidenciaEntity(4, 7, "compartida.jpg", 111L)
        coEvery { evidencias.obtenerPorSolicitud(7) } returns listOf(libre, compartida, libre.copy(id = 5))
        coEvery { solicitudes.eliminarPorId(7) } returns Unit
        coEvery { evidencias.tieneReferencia(libre.rutaImagen) } returns false
        coEvery { evidencias.tieneReferencia(compartida.rutaImagen) } returns true

        assertEquals(listOf("libre.jpg"), SolicitudRepository(database).eliminarPorId(7))

        coVerifyOrder { evidencias.obtenerPorSolicitud(7); solicitudes.eliminarPorId(7); evidencias.tieneReferencia("libre.jpg") }
        coVerify(exactly = 1) { evidencias.tieneReferencia("libre.jpg") }
    }

    @Test
    fun repositorioDeEvidenciasConservaElIdYElResultadoDelDao() = runTest {
        val nueva = EvidenciaEntity(solicitudId = 7, rutaImagen = "prueba.jpg", fechaCreacion = 110L)
        val persistida = nueva.copy(id = 3)
        coEvery { evidencias.insertar(nueva) } returns 3L
        coEvery { evidencias.obtenerPorSolicitud(7) } returns listOf(persistida)
        coEvery { evidencias.eliminarPorId(3) } returns Unit
        val repository = EvidenciaRepository(evidencias)

        assertEquals(3L, repository.insertar(nueva))
        assertEquals(listOf(persistida), repository.obtenerPorSolicitud(7))
        repository.eliminarPorId(3)

        coVerify(exactly = 1) { evidencias.eliminarPorId(3) }
    }
}
