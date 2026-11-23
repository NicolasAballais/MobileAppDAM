package com.mobileappdam.solicitudes.dto;

import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;

public record FiltrosSolicitud(String clienteId, EstadoSolicitud estado, Prioridad prioridad, String tecnicoId) {
    public boolean tieneFiltros() {
        return clienteId != null || estado != null || prioridad != null || tecnicoId != null;
    }
}
