package com.mobileappdam.usuarios.dto;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.document.Usuario;

public record UsuarioResponse(String id, String nombre, Rol rol) {
    public static UsuarioResponse desde(Identidad usuario) {
        return new UsuarioResponse(usuario.id(), usuario.nombre(), usuario.rol());
    }

    public static UsuarioResponse desde(Usuario usuario) {
        return new UsuarioResponse(usuario.id(), usuario.nombre(), usuario.rol());
    }
}
