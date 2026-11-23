package com.mobileappdam.solicitudes.service;

import static com.mobileappdam.solicitudes.document.EstadoSolicitud.*;
import static com.mobileappdam.solicitudes.document.Solicitud.TipoEvento.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.dto.TransicionRequest;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GestionSolicitudService {
    private final SolicitudService solicitudes;
    private final SolicitudRepository repository;
    private final ConsultaSolicitudRepository consultas;

    public GestionSolicitudService(SolicitudService solicitudes, SolicitudRepository repository,
                                   ConsultaSolicitudRepository consultas) {
        this.solicitudes = solicitudes;
        this.repository = repository;
        this.consultas = consultas;
    }

    public SolicitudResponse asignar(Identidad usuario, String id, String tecnicoId) {
        usuario.exigirRol(Rol.ADMINISTRADOR);
        var actual = solicitudes.buscarVisible(usuario, id);
        comprobarEstado(actual, "asignar", EN_REVISION, ASIGNADA, EN_PROCESO);
        var tecnico = tecnicoId.strip();
        if (tecnico.equals(actual.tecnicoId())) {
            throw conflicto("La solicitud ya está asignada a ese técnico.");
        }
        if (!consultas.existeTecnico(tecnico)) {
            throw invalida("El identificador debe corresponder a un usuario con rol TECNICO.");
        }

        boolean reasignacion = actual.tecnicoId() != null;
        String texto = reasignacion
                ? "Técnico anterior: " + actual.tecnicoId() + ". Técnico nuevo: " + tecnico + "."
                : "Técnico asignado: " + tecnico + ".";
        return guardar(actual.registrar(ASIGNADA, actual.prioridad(), tecnico, actual.categoria(),
                reasignacion ? REASIGNACION : ASIGNACION, usuario.id(), texto, ahora()));
    }

    public SolicitudResponse priorizar(Identidad usuario, String id, Prioridad prioridad) {
        usuario.exigirRol(Rol.ADMINISTRADOR);
        var actual = solicitudes.buscarVisible(usuario, id);
        comprobarEstado(actual, "cambiar prioridad", RECIBIDA, EN_REVISION, ASIGNADA, EN_PROCESO,
                PENDIENTE_DE_INFORMACION);
        if (actual.prioridad() == prioridad) {
            return SolicitudResponse.desde(actual);
        }
        String texto = "Prioridad anterior: " + actual.prioridad() + ". Prioridad nueva: " + prioridad + ".";
        return guardar(actual.registrar(actual.estado(), prioridad, actual.tecnicoId(), actual.categoria(),
                PRIORIDAD_CAMBIADA, usuario.id(), texto, ahora()));
    }

    public SolicitudResponse comentarAvance(Identidad usuario, String id, String texto) {
        usuario.exigirRol(Rol.TECNICO);
        var actual = solicitudes.buscarVisible(usuario, id);
        comprobarEstado(actual, "registrar avances", EN_PROCESO);
        return guardar(actual.registrar(actual.estado(), actual.prioridad(), actual.tecnicoId(),
                actual.categoria(), AVANCE_REGISTRADO, usuario.id(), texto.strip(), ahora()));
    }

    public SolicitudResponse transicionar(Identidad usuario, String id, TransicionRequest entrada) {
        var accion = entrada.accion();
        usuario.exigirRol(accion.rol);
        var actual = solicitudes.buscarVisible(usuario, id);
        if (!accion.admite(actual.estado())) {
            throw conflicto("La acción " + accion + " no se permite desde " + actual.estado() + ".");
        }
        return guardar(aplicarTransicion(actual, usuario, entrada));
    }

    private Solicitud aplicarTransicion(Solicitud actual, Identidad usuario, TransicionRequest entrada) {
        var accion = entrada.accion();
        String texto = entrada.comentario() == null ? null : entrada.comentario().strip();
        if (accion.requiereComentario && (texto == null || texto.isBlank())) {
            throw invalida("Indica un comentario para la acción " + accion + ".");
        }

        String categoria = actual.categoria();
        String tecnico = actual.tecnicoId();
        EstadoSolicitud destino = accion.destino;

        if (entrada.categoria() != null) {
            if (accion != AccionSolicitud.REVISAR) {
                throw invalida("La categoría solo puede indicarse al revisar la solicitud.");
            }
            categoria = entrada.categoria().strip();
            if (!categoria.equals(actual.categoria())) {
                texto = ampliar(texto, "Categoría anterior: " + actual.categoria()
                        + ". Categoría nueva: " + categoria + ".");
            }
        }

        switch (accion) {
            case RESPONDER_INFORMACION -> destino = estadoAntesDeSolicitarInformacion(actual);
            case REABRIR -> {
                if (tecnico != null) {
                    texto = ampliar(texto, "Técnico anterior: " + tecnico + ".");
                }
                tecnico = null;
            }
            default -> { }
        }

        if (texto == null || texto.isBlank()) {
            texto = "Cambio de estado de " + actual.estado() + " a " + destino + ".";
        }
        return actual.registrar(destino, actual.prioridad(), tecnico, categoria, accion.evento,
                usuario.id(), texto, ahora());
    }

    private static EstadoSolicitud estadoAntesDeSolicitarInformacion(Solicitud solicitud) {
        return solicitud.historial().reversed().stream()
                .filter(evento -> evento.tipo() == INFORMACION_SOLICITADA)
                .findFirst()
                .map(Solicitud.Evento::estadoAnterior)
                .filter(AccionSolicitud.SOLICITAR_INFORMACION::admite)
                .orElseThrow(() -> conflicto("El historial no indica a qué estado debe regresar la solicitud."));
    }

    private SolicitudResponse guardar(Solicitud solicitud) {
        return SolicitudResponse.desde(repository.save(solicitud));
    }

    private static void comprobarEstado(Solicitud solicitud, String operacion, EstadoSolicitud... estados) {
        for (EstadoSolicitud estado : estados) {
            if (solicitud.estado() == estado) return;
        }
        throw conflicto("No se puede " + operacion + " desde " + solicitud.estado() + ".");
    }

    private static String ampliar(String comentario, String detalle) {
        return comentario == null || comentario.isBlank() ? detalle : comentario + " " + detalle;
    }

    private static ResponseStatusException conflicto(String detalle) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detalle);
    }

    private static ResponseStatusException invalida(String detalle) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detalle);
    }

    private static Instant ahora() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
