package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.remote.backend.ComentarioResponse
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EventoResponse
import com.example.evaluacion.data.remote.backend.EvidenciaResponse
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.solicitudremota.formatearUltimaActualizacion
import com.example.evaluacion.ui.solicitudremota.mensajeSeguimiento
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PresentacionSolicitudRemotaTest {
    private val solicitud = SolicitudResponse(
        id = "id-interno", codigo = "SOL-ABC123", clienteId = "cliente-privado", tecnicoId = "tecnico-privado",
        servicioId = "servicio-interno", titulo = "Equipo sin red\nPuerto 2", descripcion = "Detalle privado",
        categoria = "Soporte", estado = EstadoRemoto.EN_PROCESO, prioridad = PrioridadRemota.ALTA,
        fechaCreacion = "2026-12-12T20:00:00Z", fechaActualizacion = "2026-12-13T01:25:00Z",
        historial = listOf(EventoResponse("h", "actor-interno", "NOTA", null, null, "Evento privado", "")),
        comentarios = listOf(ComentarioResponse("c", "autor-interno", "Comentario privado", "")),
        evidencias = listOf(EvidenciaResponse("e", "autor-interno", "foto-privada.jpg", "image/jpeg", ""))
    )

    @Test
    fun mensajeIncluyeSoloLosCamposDeSeguimiento() {
        val mensaje = mensajeSeguimiento("MobileAppDAM", solicitud)
        assertEquals(listOf(
            "MobileAppDAM",
            "Código de seguimiento: SOL-ABC123",
            "Título: Equipo sin red Puerto 2",
            "Categoría: Soporte",
            "Estado: En proceso",
            "Referencia de seguimiento: consulta SOL-ABC123 en MobileAppDAM con tu cuenta autorizada."
        ), mensaje.lines())
        listOf("id-interno", "cliente-privado", "tecnico-privado", "servicio-interno", "Detalle privado",
            "Evento privado", "Comentario privado", "foto-privada.jpg", "actor-interno", "autor-interno", "Prioridad").forEach {
            assertFalse(mensaje.contains(it))
        }
    }

    @Test
    fun formateaIsoEnLaZonaIndicadaIncluyendoFraccionesYDesfases() {
        val zona = TimeZone.getTimeZone("GMT-03:00")
        assertEquals("12/12/2026 22:25", formatearUltimaActualizacion(solicitud.fechaActualizacion, zona))
        assertEquals("12/12/2026 22:25", formatearUltimaActualizacion("2026-12-13T01:25:00.123456789Z", zona))
        assertEquals("12/12/2026 22:25", formatearUltimaActualizacion("2026-12-12T20:25:00-05:00", zona))
    }

    @Test
    fun noMuestraFechasAusentesOFormatosInvalidos() {
        listOf(null, "", "ayer", "2026-02-30T00:00:00Z", "2026-12-13T01:25:00", "2026-12-13T01:25:00Z resto")
            .forEach { assertNull(it, formatearUltimaActualizacion(it)) }
    }
}
