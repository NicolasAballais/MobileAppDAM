package com.mobileappdam.solicitudes.dto;

import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;
import com.mobileappdam.solicitudes.document.Solicitud;
import java.time.Instant;
import java.util.List;

public record SolicitudResponse(
        String id, String codigo, String clienteId, String tecnicoId, String servicioId, String titulo,
        String descripcion, String categoria, EstadoSolicitud estado, Prioridad prioridad,
        Instant fechaCreacion, Instant fechaActualizacion, List<EventoResponse> historial,
        List<ComentarioResponse> comentarios, List<EvidenciaResponse> evidencias
) {
    public static SolicitudResponse desde(Solicitud solicitud) {
        return new SolicitudResponse(solicitud.id(), solicitud.codigo(), solicitud.clienteId(), solicitud.tecnicoId(),
                solicitud.servicioId(), solicitud.titulo(), solicitud.descripcion(), solicitud.categoria(),
                solicitud.estado(), solicitud.prioridad(), solicitud.fechaCreacion(), solicitud.fechaActualizacion(),
                solicitud.historial().stream().map(evento -> new EventoResponse(
                        evento.id(), evento.actorId(), evento.tipo().name(), evento.estadoAnterior(),
                        evento.estadoNuevo(), evento.comentario(), evento.fecha())).toList(),
                solicitud.comentarios().stream().map(comentario -> new ComentarioResponse(
                        comentario.id(), comentario.autorId(), comentario.texto(), comentario.fecha())).toList(),
                solicitud.evidencias().stream().map(evidencia -> new EvidenciaResponse(
                        evidencia.id(), evidencia.autorId(), evidencia.nombre(), evidencia.tipo(),
                        evidencia.fecha())).toList());
    }

    public record EventoResponse(
            String id, String actorId, String tipo, EstadoSolicitud estadoAnterior,
            EstadoSolicitud estadoNuevo, String comentario, Instant fecha
    ) {}

    public record ComentarioResponse(String id, String autorId, String texto, Instant fecha) {}

    public record EvidenciaResponse(String id, String autorId, String nombre, String tipo, Instant fecha) {}
}
