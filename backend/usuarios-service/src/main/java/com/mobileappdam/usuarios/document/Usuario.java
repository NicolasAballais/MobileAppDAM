package com.mobileappdam.usuarios.document;

import com.mobileappdam.backend.seguridad.Rol;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("usuarios")
public record Usuario(@Id String id, String nombre, Rol rol, String passwordHash) {
    @Override
    public String toString() {
        return "Usuario " + id;
    }
}
