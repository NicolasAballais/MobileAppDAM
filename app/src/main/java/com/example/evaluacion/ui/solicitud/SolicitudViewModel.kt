package com.example.evaluacion.ui.solicitud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.SolicitudRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class SolicitudViewModel(
    private val repository: SolicitudRepository
) : ViewModel() {

    // Estado del formulario.
    private val _uiState = MutableStateFlow(SolicitudUiState())

    // La UI puede observar el estado, pero no modificarlo directamente.
    val uiState: StateFlow<SolicitudUiState> = _uiState.asStateFlow()

    // Lista reactiva de solicitudes almacenadas en Room.
    val solicitudes: StateFlow<List<SolicitudEntity>> =
        repository.solicitudes.stateIn(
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

    fun onCategoriaChange(valor: String) {
        _uiState.update {
            it.copy(
                categoria = valor,
                categoriaError = null
            )
        }
    }

    fun onServicioChange(valor: String) {
        _uiState.update {
            it.copy(
                servicio = valor,
                servicioError = null
            )
        }
    }

    fun onEvidenciaChange(uri: String?) {
        _uiState.update {
            it.copy(evidenciaUri = uri)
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

        val categoriaError =
            if (state.categoria.isBlank()) {
                "La categoría es obligatoria"
            } else {
                null
            }

        val servicioError =
            if (state.servicio.isBlank()) {
                "El servicio relacionado es obligatorio"
            } else {
                null
            }

        _uiState.update {
            it.copy(
                tituloError = tituloError,
                descripcionError = descripcionError,
                categoriaError = categoriaError,
                servicioError = servicioError
            )
        }

        return tituloError == null &&
                descripcionError == null &&
                categoriaError == null &&
                servicioError == null
    }

    fun guardarSolicitud() {

        if (!validarFormulario()) {
            return
        }

        val state = _uiState.value

        _uiState.update {
            it.copy(guardando = true)
        }

        viewModelScope.launch {

            if (state.id == 0) {

                // Nueva solicitud.
                val codigoGenerado =
                    "SOL-${UUID.randomUUID().toString().take(8).uppercase()}"

                val nuevaSolicitud = SolicitudEntity(
                    codigo = codigoGenerado,
                    titulo = state.titulo,
                    descripcion = state.descripcion,
                    categoria = state.categoria,
                    servicio = state.servicio,
                    evidenciaUri = state.evidenciaUri,
                    estado = "Recibida",
                    fechaCreacion = System.currentTimeMillis()
                )

                repository.insertar(nuevaSolicitud)

            } else {

                // Edición de una solicitud existente.
                val solicitudExistente =
                    repository.obtenerPorId(state.id)

                solicitudExistente?.let {

                    val solicitudActualizada = it.copy(
                        titulo = state.titulo,
                        descripcion = state.descripcion,
                        categoria = state.categoria,
                        servicio = state.servicio,
                        evidenciaUri = state.evidenciaUri
                    )

                    repository.actualizar(solicitudActualizada)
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

    fun cargarSolicitud(id: Int) {

        viewModelScope.launch {

            val solicitud = repository.obtenerPorId(id)

            solicitud?.let {

                _uiState.value = SolicitudUiState(
                    id = it.id,
                    codigo = it.codigo,
                    titulo = it.titulo,
                    descripcion = it.descripcion,
                    categoria = it.categoria,
                    servicio = it.servicio,
                    evidenciaUri = it.evidenciaUri,
                    estado = it.estado
                )
            }
        }
    }

    fun nuevaSolicitud() {
        _uiState.value = SolicitudUiState()
    }

    fun onGuardadoConsumido() {
        _uiState.update {
            it.copy(guardadoExitosamente = false)
        }
    }
}

