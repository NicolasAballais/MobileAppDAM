package com.example.evaluacion.ui.solicitudremota

import com.example.evaluacion.data.remote.backend.CrearSolicitudRequest
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse

data class BorradorRemoto(
    val titulo: String = "",
    val descripcion: String = "",
    val servicioId: String? = null
) {
    fun validar(servicio: ServicioCatalogoResponse?) = ErroresBorrador(
        titulo = validarTexto(titulo, 120),
        descripcion = validarTexto(descripcion, 2000),
        servicio = when {
            servicio == null || servicio.id != servicioId -> "Selecciona un servicio del catálogo."
            validarTexto(servicio.id, 64) != null || validarTexto(servicio.categoria, 80) != null ->
                "El servicio seleccionado tiene datos inválidos."
            else -> null
        }
    )

    fun entrada(servicio: ServicioCatalogoResponse) = CrearSolicitudRequest(
        servicio.id, titulo.trim(), descripcion.trim(), servicio.categoria.trim()
    )
}

data class ErroresBorrador(
    val titulo: String? = null,
    val descripcion: String? = null,
    val servicio: String? = null
) {
    val hayErrores get() = titulo != null || descripcion != null || servicio != null
}

internal fun validarTexto(texto: String, maximo: Int, obligatorio: Boolean = true): String? = when {
    obligatorio && texto.isBlank() -> "Completa este campo."
    texto.trim().length > maximo -> "Máximo ${maximo} caracteres."
    else -> null
}
