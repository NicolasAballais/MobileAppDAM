package com.mobileappdam.solicitudes.service;

import static com.mobileappdam.solicitudes.document.EstadoSolicitud.*;
import static com.mobileappdam.solicitudes.document.Solicitud.TipoEvento.*;

import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Solicitud.TipoEvento;
import java.util.EnumSet;

public enum AccionSolicitud {
    REVISAR(Rol.ADMINISTRADOR, EN_REVISION, REVISADA, false, RECIBIDA),
    INICIAR(Rol.TECNICO, EN_PROCESO, TRABAJO_INICIADO, false, ASIGNADA),
    RESOLVER(Rol.TECNICO, RESUELTA, RESOLUCION_PROPUESTA, true, EN_PROCESO),
    CONFIRMAR(Rol.CLIENTE, CERRADA, CIERRE_CONFIRMADO, false, RESUELTA),
    CERRAR(Rol.ADMINISTRADOR, CERRADA, CIERRE_ADMINISTRATIVO, false, RESUELTA),
    REABRIR(Rol.CLIENTE, EN_REVISION, REABIERTA, true, RESUELTA, CERRADA),
    SOLICITAR_INFORMACION(Rol.ADMINISTRADOR, PENDIENTE_DE_INFORMACION, INFORMACION_SOLICITADA, true,
            EN_REVISION, ASIGNADA, EN_PROCESO),
    RESPONDER_INFORMACION(Rol.CLIENTE, null, INFORMACION_RESPONDIDA, true, PENDIENTE_DE_INFORMACION),
    CANCELAR(Rol.ADMINISTRADOR, CANCELADA, CANCELACION, true,
            RECIBIDA, EN_REVISION, ASIGNADA, EN_PROCESO, PENDIENTE_DE_INFORMACION);

    final Rol rol;
    final EstadoSolicitud destino;
    final TipoEvento evento;
    final boolean requiereComentario;
    private final EnumSet<EstadoSolicitud> origenes;

    AccionSolicitud(Rol rol, EstadoSolicitud destino, TipoEvento evento, boolean requiereComentario,
                    EstadoSolicitud primero, EstadoSolicitud... otros) {
        this.rol = rol;
        this.destino = destino;
        this.evento = evento;
        this.requiereComentario = requiereComentario;
        this.origenes = EnumSet.of(primero, otros);
    }

    boolean admite(EstadoSolicitud estado) {
        return origenes.contains(estado);
    }
}
