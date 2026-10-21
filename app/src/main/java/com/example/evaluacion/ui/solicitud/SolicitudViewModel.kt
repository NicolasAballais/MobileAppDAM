package com.example.evaluacion.ui.solicitud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class SolicitudViewModel(
    private val repository: SolicitudRepository,
    private val evidenciaRepository: EvidenciaRepository
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(SolicitudUiState())

    val uiState: StateFlow<SolicitudUiState> =
        _uiState.asStateFlow()

    val solicitudes: StateFlow<List<SolicitudEntity>> =
        repository.solicitudes.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val evidenciasEliminadas =
        mutableListOf<EvidenciaEntity>()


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


    fun agregarEvidencia(
        rutaImagen: String
    ) {

        val nuevaEvidencia =
            EvidenciaEntity(
                solicitudId = _uiState.value.id,
                rutaImagen = rutaImagen,
                fechaCreacion =
                    System.currentTimeMillis()
            )

        _uiState.update {
            it.copy(
                evidencias =
                    it.evidencias + nuevaEvidencia
            )
        }
    }


    fun eliminarEvidencia(
        evidencia: EvidenciaEntity
    ) {

        if (evidencia.id == 0) {

            File(
                evidencia.rutaImagen
            ).delete()

        } else {

            evidenciasEliminadas.add(
                evidencia
            )
        }


        _uiState.update { state ->

            state.copy(
                evidencias =
                    state.evidencias.filterNot {

                        if (evidencia.id == 0) {

                            it.id == 0 &&
                                    it.rutaImagen ==
                                    evidencia.rutaImagen

                        } else {

                            it.id ==
                                    evidencia.id
                        }
                    }
            )
        }
    }


    fun validarFormulario(): Boolean {

        val state = _uiState.value

        val tituloError =
            if (state.titulo.isBlank()) {
                "El título es obligatorio"
            } else null

        val descripcionError =
            if (state.descripcion.isBlank()) {
                "La descripción es obligatoria"
            } else null

        val categoriaError =
            if (state.categoria.isBlank()) {
                "La categoría es obligatoria"
            } else null

        val servicioError =
            if (state.servicio.isBlank()) {
                "El servicio relacionado es obligatorio"
            } else null


        _uiState.update {
            it.copy(
                tituloError = tituloError,
                descripcionError =
                    descripcionError,
                categoriaError =
                    categoriaError,
                servicioError =
                    servicioError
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

        val state =
            _uiState.value


        _uiState.update {
            it.copy(
                guardando = true
            )
        }


        viewModelScope.launch {

            if (state.id == 0) {

                guardarNuevaSolicitud(
                    state
                )

            } else {

                actualizarSolicitud(
                    state
                )
            }


            evidenciasEliminadas.clear()


            _uiState.update {
                it.copy(
                    guardando = false,
                    guardadoExitosamente = true
                )
            }
        }
    }


    private suspend fun guardarNuevaSolicitud(
        state: SolicitudUiState
    ) {

        val codigoGenerado =
            "SOL-${
                UUID.randomUUID()
                    .toString()
                    .take(8)
                    .uppercase()
            }"


        val nuevaSolicitud =
            SolicitudEntity(
                codigo = codigoGenerado,
                titulo = state.titulo,
                descripcion = state.descripcion,
                categoria = state.categoria,
                servicio = state.servicio,
                estado = "Recibida",
                fechaCreacion =
                    System.currentTimeMillis()
            )


        val solicitudId =
            repository.insertar(
                nuevaSolicitud
            ).toInt()


        state.evidencias
            .filter {
                it.id == 0
            }
            .forEach { evidencia ->

                evidenciaRepository.insertar(
                    evidencia.copy(
                        solicitudId =
                            solicitudId
                    )
                )
            }
    }


    private suspend fun actualizarSolicitud(
        state: SolicitudUiState
    ) {

        val solicitudExistente =
            repository.obtenerPorId(
                state.id
            )


        solicitudExistente?.let {

            repository.actualizar(
                it.copy(
                    titulo = state.titulo,
                    descripcion =
                        state.descripcion,
                    categoria =
                        state.categoria,
                    servicio =
                        state.servicio
                )
            )
        }


        evidenciasEliminadas
            .forEach { evidencia ->

                evidenciaRepository
                    .eliminarPorId(
                        evidencia.id
                    )

                File(
                    evidencia.rutaImagen
                ).delete()
            }


        state.evidencias
            .filter {
                it.id == 0
            }
            .forEach { evidencia ->

                evidenciaRepository.insertar(
                    evidencia.copy(
                        solicitudId =
                            state.id
                    )
                )
            }
    }


    fun cargarSolicitud(
        id: Int
    ) {

        viewModelScope.launch {

            val solicitud =
                repository.obtenerPorId(id)

            val evidencias =
                evidenciaRepository
                    .obtenerPorSolicitud(id)


            solicitud?.let {

                _uiState.value =
                    SolicitudUiState(
                        id = it.id,
                        codigo = it.codigo,
                        titulo = it.titulo,
                        descripcion =
                            it.descripcion,
                        categoria =
                            it.categoria,
                        servicio =
                            it.servicio,
                        evidencias =
                            evidencias,
                        estado =
                            it.estado
                    )
            }


            evidenciasEliminadas.clear()
        }
    }


    fun nuevaSolicitud() {

        limpiarEvidenciasTemporales()

        evidenciasEliminadas.clear()

        _uiState.value =
            SolicitudUiState()
    }


    fun descartarCambiosEvidencias() {

        limpiarEvidenciasTemporales()

        evidenciasEliminadas.clear()
    }


    private fun limpiarEvidenciasTemporales() {

        _uiState.value
            .evidencias
            .filter {
                it.id == 0
            }
            .forEach {

                File(
                    it.rutaImagen
                ).delete()
            }
    }


    fun eliminarSolicitud(
        id: Int
    ) {

        viewModelScope.launch {

            val evidencias =
                evidenciaRepository
                    .obtenerPorSolicitud(id)


            repository.eliminarPorId(id)


            evidencias.forEach {

                File(
                    it.rutaImagen
                ).delete()
            }
        }
    }


    fun buscarSolicitudPorCodigo(
        codigo: String,
        onResultado:
            (SolicitudEntity?) -> Unit
    ) {

        viewModelScope.launch {

            val listaActual =
                repository
                    .solicitudes
                    .first()


            val solicitudEncontrada =
                listaActual.firstOrNull {

                    it.codigo.equals(
                        codigo.trim(),
                        ignoreCase = true
                    )
                }


            onResultado(
                solicitudEncontrada
            )
        }
    }


    fun onGuardadoConsumido() {

        _uiState.update {
            it.copy(
                guardadoExitosamente =
                    false
            )
        }
    }
}