package com.mobileappdam.solicitudes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearSolicitudRequest(
        @NotBlank(message = "es obligatorio") @Size(max = 64, message = "máximo 64 caracteres") String clienteId,
        @NotBlank(message = "es obligatorio") @Size(max = 64, message = "máximo 64 caracteres") String servicioId,
        @NotBlank(message = "es obligatorio") @Size(max = 120, message = "máximo 120 caracteres") String titulo,
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "máximo 2000 caracteres") String descripcion,
        @NotBlank(message = "es obligatorio") @Size(max = 80, message = "máximo 80 caracteres") String categoria
) {}
