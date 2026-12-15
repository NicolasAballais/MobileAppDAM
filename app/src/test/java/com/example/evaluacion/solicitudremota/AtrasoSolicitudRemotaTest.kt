package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.solicitudremota.estaAtrasada
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtrasoSolicitudRemotaTest {
    private val ahora = Instant.parse("2026-12-13T12:00:00Z").toEpochMilli()
    private val solicitud = SolicitudResponse("sol", "SOL-PRUEBA", "cliente", null, "servicio", "Prueba",
        "Datos ficticios", "Soporte", EstadoRemoto.RECIBIDA, PrioridadRemota.MEDIA,
        "2026-12-06T12:00:00Z", null, emptyList(), emptyList(), emptyList())

    @Test
    fun exigeMasDeSieteDiasConPrecisionDeMilisegundos() {
        assertFalse(solicitud.estaAtrasada(ahora))
        assertTrue(solicitud.estaAtrasada(ahora + 1))
        assertFalse(solicitud.estaAtrasada(ahora - 1))
        assertFalse(solicitud.copy(fechaCreacion = "2026-12-06T12:00:00.001Z").estaAtrasada(ahora + 1))
        assertTrue(solicitud.copy(fechaCreacion = "2026-12-06T08:59:59.999-03:00").estaAtrasada(ahora))
    }

    @Test
    fun excluyeEstadosTerminalesYFechasNoUtilizables() {
        for (estado in listOf(EstadoRemoto.RESUELTA, EstadoRemoto.CERRADA, EstadoRemoto.CANCELADA)) {
            assertFalse(solicitud.copy(estado = estado).estaAtrasada(ahora + 1))
        }
        for (fecha in listOf(null, "", "ayer", "2026-02-31T00:00:00Z", "2026-12-14T00:00:00Z")) {
            assertFalse(solicitud.copy(fechaCreacion = fecha).estaAtrasada(ahora))
        }
    }
}
