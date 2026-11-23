package com.mobileappdam.solicitudes.dto;

import com.mobileappdam.solicitudes.service.AccionSolicitud;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TransicionRequest(
        @NotNull(message = "es obligatoria") AccionSolicitud accion,
        @Size(max = 2000, message = "máximo 2000 caracteres") String comentario,
        @Pattern(regexp = "(?sU).*\\S.*", message = "no puede estar en blanco")
        @Size(max = 80, message = "máximo 80 caracteres") String categoria
) {}
