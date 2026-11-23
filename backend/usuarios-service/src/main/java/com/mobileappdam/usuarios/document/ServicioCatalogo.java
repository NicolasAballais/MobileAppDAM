package com.mobileappdam.usuarios.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("servicios_catalogo")
public record ServicioCatalogo(
        @Id String id, String nombre, String categoria, String descripcion, boolean activo
) {}
