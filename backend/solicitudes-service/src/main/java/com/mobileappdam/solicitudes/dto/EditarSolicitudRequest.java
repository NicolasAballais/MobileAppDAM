package com.mobileappdam.solicitudes.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EditarSolicitudRequest(
        @Pattern(regexp = NO_VACIO, message = "no puede estar en blanco")
        @Size(max = 64, message = "máximo 64 caracteres") String servicioId,
        @Pattern(regexp = NO_VACIO, message = "no puede estar en blanco")
        @Size(max = 120, message = "máximo 120 caracteres") String titulo,
        @Pattern(regexp = NO_VACIO, message = "no puede estar en blanco")
        @Size(max = 2000, message = "máximo 2000 caracteres") String descripcion,
        @Pattern(regexp = NO_VACIO, message = "no puede estar en blanco")
        @Size(max = 80, message = "máximo 80 caracteres") String categoria
) {
    private static final String NO_VACIO = "(?sU).*\\S.*";

    public boolean tieneCambios() {
        return servicioId != null || titulo != null || descripcion != null || categoria != null;
    }
}
