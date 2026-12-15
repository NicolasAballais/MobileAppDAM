package com.mobileappdam.usuarios.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class RecuperacionDtos {
    private RecuperacionDtos() {}

    public record Generar(@NotBlank @Size(max = 64) String usuarioId,
            @AssertTrue boolean identidadVerificada) {}

    public record Restablecer(@NotBlank @Size(max = 64) String usuarioId,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{22}") String codigo,
            @NotBlank @Size(min = 12, max = 72) String nuevaContrasena,
            @NotBlank @Size(min = 12, max = 72) String confirmacion) {
        @Override
        public String toString() {
            return "Solicitud de restablecimiento de contraseña";
        }
    }

    public record CodigoEmitido(String codigo, Instant expiraEn) {
        @Override
        public String toString() {
            return "Código de recuperación con vencimiento " + expiraEn;
        }
    }
}
