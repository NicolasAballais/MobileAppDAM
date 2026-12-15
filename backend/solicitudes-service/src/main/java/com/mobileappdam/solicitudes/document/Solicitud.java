package com.mobileappdam.solicitudes.document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("solicitudes")
public record Solicitud(
        @Id String id,
        @Indexed(name = "solicitud_codigo_unico", unique = true) String codigo,
        String clienteId,
        String tecnicoId,
        String servicioId,
        String titulo,
        String descripcion,
        String categoria,
        EstadoSolicitud estado,
        Prioridad prioridad,
        Instant fechaCreacion,
        Instant fechaActualizacion,
        Instant eliminadaEn,
        List<Evento> historial,
        List<Comentario> comentarios,
        List<Evidencia> evidencias,
        @Version Long version
) {
    public static Solicitud nueva(String id, String codigo, String clienteId, String servicioId,
                                  String titulo, String descripcion, String categoria, Instant fecha) {
        var estado = EstadoSolicitud.RECIBIDA;
        var evento = Evento.crear(TipoEvento.CREADA, clienteId, null, estado, fecha);
        return new Solicitud(id, codigo, clienteId, null, servicioId, titulo, descripcion, categoria,
                estado, Prioridad.MEDIA, fecha, fecha, null, List.of(evento), List.of(), List.of(), null);
    }

    public Solicitud editar(String servicioId, String titulo, String descripcion, String categoria, Instant fecha) {
        return actualizar(servicioId, titulo, descripcion, categoria, fecha, null, TipoEvento.EDITADA, null);
    }

    public Solicitud darDeBaja(String actorId, Instant fecha) {
        return actualizar(servicioId, titulo, descripcion, categoria, fecha, fecha, TipoEvento.BAJA_LOGICA, actorId);
    }

    private Solicitud actualizar(String servicioId, String titulo, String descripcion, String categoria,
                                  Instant fecha, Instant eliminadaEn, TipoEvento tipoEvento, String actorId) {
        var eventos = new ArrayList<>(historial);
        eventos.add(Evento.crear(tipoEvento, actorId, estado, estado, fecha));
        return new Solicitud(id, codigo, clienteId, tecnicoId, servicioId, titulo, descripcion, categoria,
                estado, prioridad, fechaCreacion, fecha, eliminadaEn, List.copyOf(eventos), comentarios,
                evidencias, version);
    }

    public Solicitud registrar(EstadoSolicitud nuevoEstado, Prioridad nuevaPrioridad, String nuevoTecnico,
                               String nuevaCategoria, TipoEvento accion, String actorId, String texto, Instant fecha) {
        var eventos = new ArrayList<>(historial);
        eventos.add(new Evento(UUID.randomUUID().toString(), actorId, accion, estado, nuevoEstado, texto, fecha));
        var nuevosComentarios = new ArrayList<>(comentarios);
        if (accion == TipoEvento.AVANCE_REGISTRADO || accion == TipoEvento.INFORMACION_RESPONDIDA) {
            nuevosComentarios.add(new Comentario(UUID.randomUUID().toString(), actorId, texto, fecha));
        }
        return new Solicitud(id, codigo, clienteId, nuevoTecnico, servicioId, titulo, descripcion, nuevaCategoria,
                nuevoEstado, nuevaPrioridad, fechaCreacion, fecha, eliminadaEn, List.copyOf(eventos),
                List.copyOf(nuevosComentarios), evidencias, version);
    }

    public enum TipoEvento {
        CREADA, EDITADA, BAJA_LOGICA, REVISADA, PRIORIDAD_CAMBIADA, ASIGNACION, REASIGNACION,
        TRABAJO_INICIADO, AVANCE_REGISTRADO, RESOLUCION_PROPUESTA, CIERRE_CONFIRMADO,
        CIERRE_ADMINISTRATIVO, REABIERTA, INFORMACION_SOLICITADA, INFORMACION_RESPONDIDA, CANCELACION,
        EVIDENCIA_ADJUNTADA
    }

    public Solicitud agregarEvidencia(Evidencia evidencia) {
        var fotos = new ArrayList<>(evidencias);
        fotos.add(evidencia);
        var eventos = new ArrayList<>(historial);
        eventos.add(new Evento(UUID.randomUUID().toString(), evidencia.autorId(), TipoEvento.EVIDENCIA_ADJUNTADA,
                estado, estado, evidencia.nombre(), evidencia.fecha()));
        return new Solicitud(id, codigo, clienteId, tecnicoId, servicioId, titulo, descripcion, categoria,
                estado, prioridad, fechaCreacion, evidencia.fecha(), eliminadaEn, List.copyOf(eventos),
                comentarios, List.copyOf(fotos), version);
    }

    public record Evento(
            String id, String actorId, TipoEvento tipo, EstadoSolicitud estadoAnterior,
            EstadoSolicitud estadoNuevo, String comentario, Instant fecha
    ) {
        static Evento crear(TipoEvento tipo, String actorId, EstadoSolicitud anterior,
                            EstadoSolicitud nuevo, Instant fecha) {
            return new Evento(UUID.randomUUID().toString(), actorId, tipo, anterior, nuevo, null, fecha);
        }
    }

    public record Comentario(String id, String autorId, String texto, Instant fecha) {}

    public record Evidencia(
            String id, String autorId, String nombre, String tipo, String claveArchivo, Instant fecha
    ) {}
}
