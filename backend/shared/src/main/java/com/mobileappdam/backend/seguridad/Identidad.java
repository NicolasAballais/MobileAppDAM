package com.mobileappdam.backend.seguridad;

import org.springframework.data.annotation.Id;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public record Identidad(@Id String id, String nombre, Rol rol) {
    public void exigirRol(Rol requerido) {
        if (rol != requerido) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu perfil no permite esta operación.");
        }
    }
}
