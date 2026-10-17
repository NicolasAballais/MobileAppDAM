package com.example.evaluacion.ui.solicitud


// Catálogo de categorías utilizado para clasificar las solicitudes del MVP.
// Estas categorías provienen de las sugerencias entregadas en el caso académico.
enum class CategoriaSolicitud(
    val nombre: String
) {

    DESARROLLO_WEB("Desarrollo web"),

    MANTENIMIENTO_WEB("Mantenimiento web"),

    INCIDENTE_TECNICO("Incidente técnico"),

    HOSTING("Hosting"),

    SOPORTE_CORREO("Soporte de correo"),

    MARKETING_DIGITAL("Marketing digital"),

    SOLICITUD_CAMBIO("Solicitud de cambio"),

    CONSULTA("Consulta"),

    ACCESO_CONFIGURACION("Acceso o configuración"),

    OTRO("Otro requerimiento")
}