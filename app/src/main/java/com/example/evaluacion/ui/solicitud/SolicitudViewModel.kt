package com.example.evaluacion.ui.solicitud

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class SolicitudViewModel(
    private val repository: SolicitudRepository,
    private val evidenciaRepository: EvidenciaRepository,
    solicitudId: Int = 0
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(SolicitudUiState(id = solicitudId, cargando = solicitudId != 0))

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

    private var archivoPendiente: File? = null
    private var formularioCerrado = false

    init {
        if (solicitudId != 0) cargarSolicitud(solicitudId)
    }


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


    fun prepararCaptura(carpeta: File): File? {
        if (!_uiState.value.puedeEditar) return null

        return try {
            carpeta.mkdirs()
            File.createTempFile("evidencia_", ".jpg", carpeta).also { archivo ->
                archivoPendiente = archivo
                _uiState.update { it.copy(capturandoFoto = true, mensajeError = null) }
            }
        } catch (error: IOException) {
            Log.e("SolicitudViewModel", "Error al preparar la captura", error)
            _uiState.update { it.copy(mensajeError = "No se pudo preparar la fotografía.") }
            null
        }
    }

    fun completarCaptura(exito: Boolean, mensajeError: String? = null) {
        val archivo = archivoPendiente ?: return
        archivoPendiente = null

        if (!exito || archivo.length() == 0L) {
            borrarArchivo(archivo)
            val mensaje = mensajeError ?: if (exito) "No se pudo guardar la fotografía." else null
            _uiState.update { it.copy(capturandoFoto = false, mensajeError = mensaje) }
            return
        }

        _uiState.update { state ->
            val evidencia = EvidenciaEntity(
                solicitudId = state.id,
                rutaImagen = archivo.absolutePath,
                fechaCreacion = System.currentTimeMillis()
            )
            state.copy(capturandoFoto = false, evidencias = state.evidencias + evidencia)
        }
    }

    fun eliminarEvidencia(evidencia: EvidenciaEntity) {
        val state = _uiState.value
        if (!state.puedeEditar || evidencia !in state.evidencias) return

        if (evidencia.id == 0) {
            borrarArchivo(File(evidencia.rutaImagen))
        } else {
            evidenciasEliminadas.add(evidencia)
        }

        _uiState.update { it.copy(evidencias = it.evidencias - evidencia) }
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
        if (!_uiState.value.puedeEditar || !validarFormulario()) return

        val state = _uiState.value
        val nuevasEvidencias = state.evidencias.filter { it.id == 0 }
        val retiradas = evidenciasEliminadas.toList()
        _uiState.update { it.copy(guardando = true, mensajeError = null) }

        viewModelScope.launch {
            // Si se cierra la pantalla, la limpieza debe esperar el resultado de Room.
            withContext(NonCancellable) {
                try {
                    check(nuevasEvidencias.all { File(it.rutaImagen).length() > 0L })
                    val codigo = state.codigo.ifEmpty {
                        "SOL-${UUID.randomUUID().toString().take(8).uppercase()}"
                    }
                    val solicitud = SolicitudEntity(
                        id = state.id,
                        codigo = codigo,
                        titulo = state.titulo,
                        descripcion = state.descripcion,
                        categoria = state.categoria,
                        servicio = state.servicio,
                        fechaCreacion = System.currentTimeMillis()
                    )
                    val resultado = repository.guardarConEvidencias(
                        solicitud,
                        nuevasEvidencias,
                        retiradas
                    )

                    evidenciasEliminadas.clear()
                    resultado.archivosRetirados.forEach { borrarArchivo(File(it)) }
                    _uiState.update {
                        it.copy(
                            evidencias = resultado.evidencias,
                            guardando = false,
                            guardadoExitosamente = true
                        )
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) {
                        _uiState.update { it.copy(guardando = false) }
                        throw error
                    }
                    Log.e("SolicitudViewModel", "Error al guardar la solicitud", error)
                    _uiState.update {
                        it.copy(
                            guardando = false,
                            mensajeError = "No se pudo guardar la solicitud. Intenta nuevamente."
                        )
                    }
                } finally {
                    if (formularioCerrado) limpiarBorrador()
                }
            }
        }
    }


    private fun cargarSolicitud(id: Int) {
        viewModelScope.launch {
            try {
                val solicitud = repository.obtenerPorId(id)
                if (solicitud == null) {
                    _uiState.update {
                        it.copy(cargando = false, errorCarga = "La solicitud ya no existe.")
                    }
                    return@launch
                }

                _uiState.value = SolicitudUiState(
                    id = solicitud.id,
                    codigo = solicitud.codigo,
                    titulo = solicitud.titulo,
                    descripcion = solicitud.descripcion,
                    categoria = solicitud.categoria,
                    servicio = solicitud.servicio,
                    evidencias = evidenciaRepository.obtenerPorSolicitud(id),
                    estado = solicitud.estado
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.e("SolicitudViewModel", "Error al cargar la solicitud", error)
                _uiState.update {
                    it.copy(cargando = false, errorCarga = "No se pudo cargar la solicitud.")
                }
            }
        }
    }

    fun descartarBorrador(): Boolean {
        val state = _uiState.value
        if (state.guardando || state.guardadoExitosamente) return false
        limpiarBorrador()
        return true
    }

    private fun limpiarBorrador() {
        archivoPendiente?.let(::borrarArchivo)
        archivoPendiente = null
        _uiState.value.evidencias
            .filter { it.id == 0 }
            .forEach { borrarArchivo(File(it.rutaImagen)) }
        evidenciasEliminadas.clear()
        _uiState.update { state ->
            state.copy(
                evidencias = state.evidencias.filter { it.id != 0 },
                capturandoFoto = false
            )
        }
    }

    private fun borrarArchivo(archivo: File) {
        try {
            if (archivo.exists() && !archivo.delete()) {
                Log.w("SolicitudViewModel", "No se pudo eliminar un archivo de evidencia.")
            }
        } catch (error: SecurityException) {
            Log.w("SolicitudViewModel", "No se pudo acceder a un archivo de evidencia.", error)
        }
    }

    override fun onCleared() {
        formularioCerrado = true
        if (!_uiState.value.guardando) limpiarBorrador()
        super.onCleared()
    }

    fun eliminarSolicitud(
        id: Int
    ) {
        viewModelScope.launch {
            repository.eliminarPorId(id).forEach { borrarArchivo(File(it)) }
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
