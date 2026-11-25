package com.mobileappdam.usuarios.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.document.Usuario;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UsuarioResponse(String id, String nombre, Rol rol, String correo, String empresa, Boolean editable) {
    public static UsuarioResponse desde(Usuario usuario) {
        return new UsuarioResponse(usuario.id(), usuario.nombre(), usuario.rol(), null, null, null);
    }

    public static UsuarioResponse perfil(Usuario usuario, boolean editable) {
        return new UsuarioResponse(usuario.id(), usuario.nombre(), usuario.rol(), usuario.correo(), usuario.empresa(), editable);
    }
}
