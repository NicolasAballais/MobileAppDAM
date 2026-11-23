package com.mobileappdam.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 64) String usuarioId,
        @NotBlank @Size(max = 72) String contrasena
) {
    @Override
    public String toString() {
        return "Solicitud de inicio de sesión";
    }
}
