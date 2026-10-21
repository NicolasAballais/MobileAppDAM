package com.example.evaluacion.ui.solicitud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudRepository

class SolicitudViewModelFactory(
    private val solicitudRepository: SolicitudRepository,
    private val evidenciaRepository: EvidenciaRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (
            modelClass.isAssignableFrom(
                SolicitudViewModel::class.java
            )
        ) {

            @Suppress("UNCHECKED_CAST")
            return SolicitudViewModel(
                repository = solicitudRepository,
                evidenciaRepository = evidenciaRepository
            ) as T
        }

        throw IllegalArgumentException(
            "ViewModel desconocido: ${modelClass.name}"
        )
    }
}