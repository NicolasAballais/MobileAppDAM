package com.example.evaluacion.ui.qr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.local.QrEntity
import com.example.evaluacion.data.repository.QrRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class QrViewModel(
    private val repository: QrRepository
) : ViewModel() {

    // Estado del formulario.
    private val _uiState = MutableStateFlow(QrUiState())

    // La UI puede observar el estado, pero no modificarlo directamente.
    val uiState: StateFlow<QrUiState> = _uiState.asStateFlow()

    val qrs: StateFlow<List<QrEntity>> =
        repository.qrs.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun onTituloChange(valor: String) {
        _uiState.update {
            it.copy(
                titulo = valor,
                tituloError = null
            )
        }
    }

    fun onDescripcionChange(valor: String) {
        _uiState.update {
            it.copy(
                descripcion = valor,
                descripcionError = null
            )
        }
    }

    fun validarFormulario(): Boolean {

        val state = _uiState.value

        val tituloError =
            if (state.titulo.isBlank()) {
                "El título es obligatorio"
            } else {
                null
            }

        val descripcionError =
            if (state.descripcion.isBlank()) {
                "La descripción es obligatoria"
            } else {
                null
            }


        _uiState.update {
            it.copy(
                tituloError = tituloError,
                descripcionError = descripcionError
            )
        }

        return tituloError == null &&
                descripcionError == null
    }

    fun guardarQr() {

        if (!validarFormulario()) {
            return
        }

        val state = _uiState.value

        _uiState.update {
            it.copy(guardando = true)
        }

        viewModelScope.launch {

            if (state.id == 0) {

                val codigoGenerado =
                    "SOL-${UUID.randomUUID().toString().take(8).uppercase()}"

                val nuevoQr = QrEntity(
                    codigo = codigoGenerado,
                    titulo = state.titulo,
                    descripcion = state.descripcion,
                    estado = "Recibida",
                    fechaCreacion = System.currentTimeMillis()
                )

                repository.insertar(nuevoQr)

            } else {

                val qrExistente =
                    repository.obtenerPorId(state.id)

                qrExistente?.let {

                    val qrActualizado = it.copy(
                        titulo = state.titulo,
                        descripcion = state.descripcion
                    )

                    repository.actualizar(qrActualizado)
                }
            }

            _uiState.update {
                it.copy(
                    guardando = false,
                    guardadoExitosamente = true
                )
            }
        }
    }

    fun cargarQr(id: Int) {

        viewModelScope.launch {

            val qr = repository.obtenerPorId(id)

            qr?.let {

                _uiState.value = QrUiState(
                    id = it.id,
                    codigo = it.codigo,
                    titulo = it.titulo,
                    descripcion = it.descripcion,
                    estado = it.estado
                )
            }
        }
    }

    fun nuevoQr() {
        _uiState.value = QrUiState()
    }

    fun onGuardadoConsumido() {
        _uiState.update {
            it.copy(guardadoExitosamente = false)
        }
    }
}

