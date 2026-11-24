package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.repository.ErrorRemoto
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.LIMITE_FOTO_REMOTA
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.google.gson.JsonSyntaxException
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.ProtocolException
import javax.net.ssl.SSLException
import kotlinx.coroutines.test.runTest
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import retrofit2.HttpException
import retrofit2.Response

class EvidenciasRemotasRepositoryTest {
    private val api = mockk<SolicitudesApi>()
    private val repo = SolicitudesRemotasRepository(api, null, autorizacion = { "Bearer prueba" })

    @TempDir
    lateinit var archivos: File

    @Test
    fun adjuntaLosBytesConElTipoYElIdentificadorDelBorrador() = runTest {
        val bytes = byteArrayOf(1, 2, 3)
        val archivo = File(archivos, "imagen.jpg").apply { writeBytes(bytes) }
        val parte = slot<MultipartBody.Part>()
        val detalle = mockk<SolicitudResponse>()
        coEvery { api.adjuntarEvidencia("Bearer prueba", "sol-1", "foto-1", capture(parte)) } returns detalle

        assertSame(detalle, repo.adjuntarEvidencia("sol-1", "foto-1", archivo))

        assertEquals("form-data; name=\"foto\"; filename=\"evidencia.jpg\"", parte.captured.headers?.get("Content-Disposition"))
        assertEquals("image/jpeg", parte.captured.body.contentType().toString())
        val contenido = Buffer().also { parte.captured.body.writeTo(it) }
        assertArrayEquals(bytes, contenido.readByteArray())
    }

    @Test
    fun rechazaArchivosVaciosYDemasiadoGrandesAntesDeLlamarALaApi() = runTest {
        val vacio = File(archivos, "vacio.jpg").apply { createNewFile() }
        val grande = File(archivos, "grande.jpg")
        RandomAccessFile(grande, "rw").use { it.setLength(LIMITE_FOTO_REMOTA + 1) }

        val sinFoto = shouldThrow<ErrorRemoto> { repo.adjuntarEvidencia("sol-1", "foto-1", vacio) }
        val fueraDeLimite = shouldThrow<ErrorRemoto> { repo.adjuntarEvidencia("sol-1", "foto-1", grande) }

        assertEquals(FalloRemoto.INVALIDA, sinFoto.fallo)
        assertEquals("La foto ya no está disponible.", sinFoto.mensaje)
        assertEquals("La foto supera el límite de 5 MiB.", fueraDeLimite.mensaje)
        coVerify(exactly = 0) { api.adjuntarEvidencia(any(), any(), any(), any()) }
    }

    @Test
    fun mantieneElMensajeDeTamanoSiElServidorRechazaLaSubida() = runTest {
        val archivo = File(archivos, "imagen.jpg").apply { writeText("bytes de prueba") }
        coEvery { api.adjuntarEvidencia(any(), any(), any(), any()) } throws
            HttpException(Response.error<Unit>(413, "".toResponseBody()))

        val error = shouldThrow<ErrorRemoto> { repo.adjuntarEvidencia("sol-1", "foto-1", archivo) }

        assertEquals(FalloRemoto.INVALIDA, error.fallo)
        assertEquals("La foto supera el límite de 5 MiB.", error.mensaje)
        coVerify(exactly = 1) { api.adjuntarEvidencia(any(), any(), any(), any()) }
    }

    @Test
    fun admiteUnaDescargaEnElLimiteYRechazaUnaRespuestaMayor() = runTest {
        val maximo = ByteArray(LIMITE_FOTO_REMOTA.toInt()) { 23 }
        coEvery { api.descargarEvidencia("Bearer prueba", "sol-1", "foto-1") } returns maximo.toResponseBody()
        coEvery { api.descargarEvidencia("Bearer prueba", "sol-1", "foto-2") } returns
            ByteArray(maximo.size + 1).toResponseBody()

        assertArrayEquals(maximo, repo.descargarEvidencia("sol-1", "foto-1"))
        val error = shouldThrow<ErrorRemoto> { repo.descargarEvidencia("sol-1", "foto-2") }

        assertEquals(FalloRemoto.SERVICIO, error.fallo)
        assertEquals("La foto supera el límite de descarga.", error.mensaje)
        coVerify(exactly = 1) { api.descargarEvidencia("Bearer prueba", "sol-1", "foto-2") }
    }

    @ParameterizedTest
    @ValueSource(strings = ["[", "[]", "{\"detail\":42}", "{\"detail\":\"  \"}", "{\"mensaje\":\"error\"}"])
    fun unCuerpoDeErrorInutilizableConservaElMensajeLocal(json: String) = runTest {
        coEvery { api.detalle("Bearer prueba", "sol-1") } throws HttpException(Response.error<Unit>(400, json.toResponseBody()))

        val error = shouldThrow<ErrorRemoto> { repo.detalle("sol-1") }

        assertEquals(FalloRemoto.INVALIDA, error.fallo)
        assertEquals(FalloRemoto.INVALIDA.mensaje, error.mensaje)
        coVerify(exactly = 1) { api.detalle("Bearer prueba", "sol-1") }
    }

    @Test
    fun unCuerpoDeExitoMalformadoSeInformaComoErrorDeServicio() = runTest {
        coEvery { api.detalle("Bearer prueba", "sol-1") } throws JsonSyntaxException("JSON inválido")

        val error = shouldThrow<ErrorRemoto> { repo.detalle("sol-1") }

        assertEquals(FalloRemoto.SERVICIO, error.fallo)
        coVerify(exactly = 1) { api.detalle("Bearer prueba", "sol-1") }
    }

    @Test
    fun unaLecturaConErrorDeTlsOProtocoloNoSeReintenta() = runTest {
        coEvery { api.descargarEvidencia("Bearer prueba", "sol-1", "foto-tls") } throws SSLException("TLS ficticio")
        coEvery { api.descargarEvidencia("Bearer prueba", "sol-1", "foto-protocolo") } throws ProtocolException("Protocolo ficticio")

        for (id in listOf("foto-tls", "foto-protocolo")) {
            val error = shouldThrow<ErrorRemoto> { repo.descargarEvidencia("sol-1", id) }
            assertEquals(FalloRemoto.CONEXION, error.fallo)
            coVerify(exactly = 1) { api.descargarEvidencia("Bearer prueba", "sol-1", id) }
        }
    }

    @Test
    fun conservaElConflictoAunqueElCuerpoDeErrorSeInterrumpa() = runTest {
        val cuerpoInterrumpido = object : ResponseBody() {
            override fun contentType() = null
            override fun contentLength() = -1L
            override fun source(): BufferedSource = throw IOException("Se interrumpió el cuerpo del error")
        }
        coEvery { api.detalle("Bearer prueba", "sol-1") } throws HttpException(Response.error<Unit>(409, cuerpoInterrumpido))

        val error = shouldThrow<ErrorRemoto> { repo.detalle("sol-1") }

        assertEquals(FalloRemoto.CONFLICTO, error.fallo)
        assertEquals(FalloRemoto.CONFLICTO.mensaje, error.mensaje)
        coVerify(exactly = 1) { api.detalle("Bearer prueba", "sol-1") }
    }
}
