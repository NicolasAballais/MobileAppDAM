package com.example.evaluacion.ui.solicitudremota

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.evaluacion.data.remote.backend.SolicitudResponse

@Composable
internal fun HistorialRemoto(solicitud: SolicitudResponse, estado: EstadoSolicitudesRemotas) {
    HorizontalDivider()
    Text("Historial", style = MaterialTheme.typography.titleMedium)
    if (solicitud.historial.isEmpty()) Text("Todavía no hay eventos.")
    solicitud.historial.asReversed().forEach { evento ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(etiquetaEvento(evento.tipo), style = MaterialTheme.typography.titleSmall)
            val estados = if (evento.estadoAnterior == evento.estadoNuevo) evento.estadoNuevo?.etiqueta else
                listOfNotNull(evento.estadoAnterior?.etiqueta, evento.estadoNuevo?.etiqueta).joinToString(" → ")
            if (!estados.isNullOrBlank()) Text(estados)
            evento.comentario?.let { Text(it) }
            AutorYFecha(estado.nombreUsuario(evento.actorId), evento.fecha)
        }
    }

    HorizontalDivider()
    Text("Comentarios", style = MaterialTheme.typography.titleMedium)
    if (solicitud.comentarios.isEmpty()) Text("Todavía no hay comentarios.")
    solicitud.comentarios.asReversed().forEach { comentario ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(comentario.texto)
            AutorYFecha(estado.nombreUsuario(comentario.autorId), comentario.fecha)
        }
    }
}

@Composable
private fun AutorYFecha(autor: String?, fecha: String) {
    Text(
        listOfNotNull(autor, fecha.replace('T', ' ').replace("Z", " UTC")).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall
    )
}

private fun etiquetaEvento(tipo: String) = when (tipo) {
    "CREADA" -> "Solicitud creada"
    "EDITADA" -> "Solicitud editada"
    "BAJA_LOGICA" -> "Solicitud dada de baja"
    "REVISADA" -> "Solicitud revisada"
    "PRIORIDAD_CAMBIADA" -> "Cambio de prioridad"
    "ASIGNACION" -> "Asignación de técnico"
    "REASIGNACION" -> "Reasignación de técnico"
    "TRABAJO_INICIADO" -> "Atención iniciada"
    "AVANCE_REGISTRADO" -> "Avance registrado"
    "EVIDENCIA_ADJUNTADA" -> "Foto adjuntada"
    "RESOLUCION_PROPUESTA" -> "Resolución propuesta"
    "CIERRE_CONFIRMADO" -> "Cierre confirmado"
    "CIERRE_ADMINISTRATIVO" -> "Cierre administrativo"
    "REABIERTA" -> "Solicitud reabierta"
    "INFORMACION_SOLICITADA" -> "Información solicitada"
    "INFORMACION_RESPONDIDA" -> "Información respondida"
    "CANCELACION" -> "Solicitud cancelada"
    else -> tipo
}
