package com.example.evaluacion.ui.solicitud

// Representa el estado completo de la pantalla del formulario de solicitudes.
// SolicitudUiState: Estado temporal de la pantalla
// Contiene:
// - Los datos que el usuario está escribiendo.
// - Los mensajes de error de cada campo.
// - Estados de la interfaz, como si se está guardando o si el guardado terminó.
// El ViewModel modifica este estado y la interfaz solamente lo observa.
data class SolicitudUiState(

    // ID interno utilizado por Room.
    // Si vale 0 significa que estamos creando una solicitud nueva.
    // Si tiene otro valor significa que estamos editando una existente.
    val id: Int = 0,

    // Código visible y único de la solicitud.
    // Ejemplo: SOL-AB12CD34.
    val codigo: String = "",

    // Datos ingresados por el usuario en el formulario.
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val servicio: String = "",

    // Guarda la referencia de la evidencia fotográfica asociada.
    // Puede ser null cuando todavía no se ha adjuntado ninguna evidencia.
    val evidenciaUri: String? = null,

    // Toda solicitud nueva comienza en estado "Recibida", según los requisitos del caso.
    val estado: String = "Recibida",


    // Mensajes de error asociados a cada campo.
    // null significa que el campo actualmente no presenta error.
    val tituloError: String? = null,
    val descripcionError: String? = null,
    val categoriaError: String? = null,
    val servicioError: String? = null,


    // Indica si actualmente se está ejecutando el proceso de guardado.
    // Más adelante puede utilizarse para deshabilitar botones o mostrar un indicador de progreso.
    val guardando: Boolean = false,

    // Permite comunicar a la interfaz que el guardado terminó correctamente.
    val guardadoExitosamente: Boolean = false
)