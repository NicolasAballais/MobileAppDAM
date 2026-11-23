package com.mobileappdam.usuarios.dto;

import java.time.Instant;

public record SesionResponse(String token, String tipo, Instant expiraEn, UsuarioResponse usuario) {
    @Override
    public String toString() {
        return "Respuesta de sesión con vencimiento " + expiraEn;
    }
}
