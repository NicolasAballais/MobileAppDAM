package com.mobileappdam.usuarios.document;

import com.mobileappdam.backend.seguridad.Rol;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("usuarios")
public record Usuario(@Id String id, String nombre, Rol rol, String passwordHash, String correo, String empresa) {
    public Usuario(String id, String nombre, Rol rol, String passwordHash) {
        this(id, nombre, rol, passwordHash, null, null);
    }

    @Override
    public String toString() {
        return "Usuario " + id;
    }
}
