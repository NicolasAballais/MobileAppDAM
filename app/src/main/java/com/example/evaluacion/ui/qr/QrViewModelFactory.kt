package com.example.evaluacion.ui.qr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.evaluacion.data.repository.QrRepository
import com.example.evaluacion.ui.qr.QrViewModel

class QrViewModelFactory(
    private val repository: QrRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (modelClass.isAssignableFrom(QrViewModel::class.java)) {

            @Suppress("UNCHECKED_CAST")
            return QrViewModel(repository) as T
        }

        throw IllegalArgumentException(
            "ViewModel desconocido: ${modelClass.name}"
        )
    }
}
