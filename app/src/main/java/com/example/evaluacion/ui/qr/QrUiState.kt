package com.example.evaluacion.ui.qr

data class QrUiState(
    val id: Int = 0,
    val codigo: String = "",
    val titulo: String = "",
    val descripcion: String = "",
    val estado: String = "Recibida",
    val tituloError: String? = null,
    val descripcionError: String? = null,

    val guardando: Boolean = false,
    val guardadoExitosamente: Boolean = false,
    val errorGuardado: String? = null
)
