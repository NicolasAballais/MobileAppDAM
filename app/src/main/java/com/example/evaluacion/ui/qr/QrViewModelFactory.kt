package com.example.evaluacion.ui.qr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.evaluacion.data.repository.QrRepository
import com.example.evaluacion.ui.qr.QrViewModel

// Factory encargada de crear SolicitudViewModel.
// Se necesita porque SolicitudViewModel recibe un Repository mediante su constructor:
// SolicitudViewModel(repository)
// Android no conoce automáticamente cómo crear ese Repository,
// por lo que esta Factory se encarga de entregárselo.
class QrViewModelFactory(
    private val repository: QrRepository
) : ViewModelProvider.Factory {

    // Android llama a esta función cuando necesita
    // crear una instancia de un ViewModel.

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        // Comprueba que el ViewModel solicitado
        // sea SolicitudViewModel.
        if (modelClass.isAssignableFrom(QrViewModel::class.java)) {

            // Crea el ViewModel y le entrega
            // el Repository que necesita.
            @Suppress("UNCHECKED_CAST")
            return QrViewModel(repository) as T
        }

        // Si se solicita otro ViewModel que esta Factory
        // no sabe construir, se genera un error.
        throw IllegalArgumentException(
            "ViewModel desconocido: ${modelClass.name}"
        )
    }
}
