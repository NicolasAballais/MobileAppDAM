package com.example.evaluacion.ui.solicitudremota

import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import java.util.concurrent.TimeUnit

// Plazo provisional para la demostración académica. Pendiente de confirmar con el docente.
internal const val PLAZO_ATRASO_DIAS = 7L

internal fun SolicitudResponse.estaAtrasada(ahoraMs: Long): Boolean = when (estado) {
    EstadoRemoto.RESUELTA, EstadoRemoto.CERRADA, EstadoRemoto.CANCELADA -> false
    else -> {
        val creacion = leerFechaRemota(fechaCreacion)
        creacion != null && creacion.time < ahoraMs - TimeUnit.DAYS.toMillis(PLAZO_ATRASO_DIAS)
    }
}
