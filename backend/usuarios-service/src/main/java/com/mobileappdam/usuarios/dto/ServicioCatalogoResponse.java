package com.mobileappdam.usuarios.dto;

import com.mobileappdam.usuarios.document.ServicioCatalogo;

public record ServicioCatalogoResponse(String id, String nombre, String categoria, String descripcion) {
    public static ServicioCatalogoResponse desde(ServicioCatalogo servicio) {
        return new ServicioCatalogoResponse(
                servicio.id(), servicio.nombre(), servicio.categoria(), servicio.descripcion());
    }
}
