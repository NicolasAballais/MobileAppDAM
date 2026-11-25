package com.mobileappdam.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AltaUsuarioRequest(
        @NotBlank @Pattern(regexp = "(?![a-f0-9]{24}$)[a-z0-9][a-z0-9._-]{2,63}") String usuarioId,
        @NotBlank @Size(max = 120) String nombre,
        @NotBlank @Email @Size(max = 254) String correo,
        @NotBlank @Size(min = 12, max = 72) String contrasena,
        @Size(max = 120) String empresa) {
    @Override
    public String toString() {
        return "Solicitud de alta de usuario";
    }
}
