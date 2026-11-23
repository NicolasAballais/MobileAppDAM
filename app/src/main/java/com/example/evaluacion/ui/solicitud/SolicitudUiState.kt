package com.example.evaluacion.ui.solicitud

import com.example.evaluacion.data.local.EvidenciaEntity

data class SolicitudUiState(

    val id: Int = 0,

    val codigo: String = "",

    val titulo: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val servicio: String = "",

    val evidencias: List<EvidenciaEntity> = emptyList(),

    val estado: String = "Recibida",

    val tituloError: String? = null,
    val descripcionError: String? = null,
    val categoriaError: String? = null,
    val servicioError: String? = null,

    val cargando: Boolean = false,
    val errorCarga: String? = null,
    val capturandoFoto: Boolean = false,
    val guardando: Boolean = false,
    val mensajeError: String? = null,

    val guardadoExitosamente: Boolean = false
) {
    val puedeEditar: Boolean
        get() = !cargando && errorCarga == null && !capturandoFoto &&
                !guardando && !guardadoExitosamente
}
