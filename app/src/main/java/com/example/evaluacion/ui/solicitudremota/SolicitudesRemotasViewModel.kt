package com.example.evaluacion.ui.solicitudremota

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.AccionRemota
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EvidenciaResponse
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.TransicionRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.repository.ErrorRemoto
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.qr.esCodigoSeguimientoRemoto
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

enum class VistaRemota { LISTA, CREAR, DETALLE, QR }

data class FotoConsultada(val id: String, val contenido: ByteArray)

internal fun SolicitudResponse.permiteAdjuntar(usuario: UsuarioAutenticado): Boolean = when (usuario.rol) {
    RolUsuario.CLIENTE -> clienteId == usuario.id && estado in setOf(
        EstadoRemoto.RECIBIDA, EstadoRemoto.EN_REVISION, EstadoRemoto.PENDIENTE_DE_INFORMACION
    )
    RolUsuario.TECNICO -> tecnicoId == usuario.id && estado == EstadoRemoto.EN_PROCESO
    RolUsuario.ADMINISTRADOR -> false
}

data class EstadoSolicitudesRemotas(
    val vista: VistaRemota = VistaRemota.LISTA,
    val solicitudes: List<SolicitudResponse> = emptyList(),
    val filtros: FiltrosRemotos = FiltrosRemotos(),
    val directorio: List<UsuarioResponse>? = null,
    val detalleId: String? = null,
    val detalle: SolicitudResponse? = null,
    val catalogo: List<ServicioCatalogoResponse> = emptyList(),
    val borrador: BorradorRemoto = BorradorRemoto(),
    val erroresBorrador: ErroresBorrador = ErroresBorrador(),
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val error: ErrorRemoto? = null,
    val confirmacion: String? = null,
    val puedeReintentarConsulta: Boolean = false,
    val detallePorComprobar: Boolean = false,
    val detalleComprobado: Boolean = false,
    val borradorPorComprobar: Boolean = false,
    val capturandoFoto: Boolean = false,
    val fotoPendiente: FotoPendiente? = null,
    val fotoConsultada: FotoConsultada? = null,
    val resumenGeneral: Map<EstadoRemoto, Int>? = null,
    val atrasadas: Set<String> = emptySet(),
    val soloAtrasadas: Boolean = false
) {
    val solicitudesVisibles: List<SolicitudResponse>
        get() = if (soloAtrasadas) solicitudes.filter { it.id in atrasadas } else solicitudes
}

class SolicitudesRemotasViewModel(
    val usuario: UsuarioAutenticado,
    private val repository: SolicitudesRemotasRepository,
    carpetaFotos: File? = null,
    private val ahoraMs: () -> Long = System::currentTimeMillis,
    private val onSesionInvalida: () -> Unit
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoSolicitudesRemotas())
    val estado = _estado.asStateFlow()
    private var sesionInvalida = false
    private var operacionActual: Job? = null
    private var reintentoConsulta: (() -> Unit)? = null
    private var estuvoEnSegundoPlano = false
    private var catalogoCargado = false
    private val fotos = carpetaFotos?.let { BorradoresFotosRemotas(it, usuario.id) }

    init {
        cargarLista(FiltrosRemotos())
    }

    fun aplicarFiltros(filtros: FiltrosRemotos, soloAtrasadas: Boolean = false) {
        if (usuario.rol != RolUsuario.ADMINISTRADOR || _estado.value.vista != VistaRemota.LISTA) return
        cargarLista(filtros, soloAtrasadas)
    }

    fun actualizarResumen() {
        val actual = _estado.value
        aplicarFiltros(actual.filtros, actual.soloAtrasadas)
    }

    fun abrirDetalle(id: String) {
        if (ocupado() || _estado.value.vista != VistaRemota.LISTA) return
        _estado.update {
            it.copy(vista = VistaRemota.DETALLE, detalleId = id, detalle = null, confirmacion = null)
        }
        cargarDetalle(id)
    }

    fun abrirLectorQr() {
        if (ocupado() || _estado.value.vista != VistaRemota.LISTA) return
        reintentoConsulta = null
        _estado.update {
            it.copy(vista = VistaRemota.QR, error = null, confirmacion = null, puedeReintentarConsulta = false)
        }
    }

    fun consultarQr(texto: String) {
        if (ocupado() || _estado.value.vista != VistaRemota.QR) return
        val codigo = texto.trim().uppercase(Locale.ROOT)
        if (!esCodigoSeguimientoRemoto(codigo)) {
            reintentoConsulta = null
            _estado.update {
                it.copy(
                    error = ErrorRemoto(FalloRemoto.INVALIDA, "El QR debe contener SOL- y 24 caracteres hexadecimales."),
                    puedeReintentarConsulta = false
                )
            }
            return
        }
        ejecutar(reintento = { consultarQr(codigo) }) {
            val solicitud = repository.porCodigo(codigo)
            actualizarSolicitud(solicitud) { it.copy(vista = VistaRemota.DETALLE, detalleId = solicitud.id) }
            cargarCatalogoSiFalta(opcional = true)
        }
    }

    fun abrirCreacion() {
        val actual = _estado.value
        if (ocupado() || usuario.rol != RolUsuario.CLIENTE || actual.vista != VistaRemota.LISTA ||
            actual.borradorPorComprobar
        ) return
        reintentoConsulta = null
        _estado.update {
            it.copy(vista = VistaRemota.CREAR, error = null, confirmacion = null, puedeReintentarConsulta = false)
        }
        cargarCatalogo()
    }

    fun cambiarBorrador(borrador: BorradorRemoto) {
        if (ocupado() || _estado.value.vista != VistaRemota.CREAR) return
        _estado.update { it.copy(borrador = borrador, erroresBorrador = ErroresBorrador()) }
    }

    fun crear() {
        val actual = _estado.value
        if (ocupado() || usuario.rol != RolUsuario.CLIENTE || actual.vista != VistaRemota.CREAR ||
            actual.borradorPorComprobar
        ) return
        val servicio = actual.catalogo.firstOrNull { it.id == actual.borrador.servicioId }
        val errores = actual.borrador.validar(servicio)
        _estado.update { it.copy(erroresBorrador = errores) }
        if (errores.hayErrores || servicio == null) return

        ejecutar(escritura = true) {
            val solicitud = repository.crear(actual.borrador.entrada(servicio))
            actualizarSolicitud(solicitud) {
                it.copy(
                    vista = VistaRemota.DETALLE,
                    detalleId = solicitud.id,
                    borrador = BorradorRemoto(),
                    confirmacion = "Solicitud recibida. Ya puedes consultar su código."
                )
            }
        }
    }

    fun alPasarASegundoPlano() {
        estuvoEnSegundoPlano = true
    }

    fun alVolverAPrimerPlano() {
        if (!estuvoEnSegundoPlano) return
        estuvoEnSegundoPlano = false
        if (ocupado()) return
        reintentoConsulta?.let {
            it()
            return
        }

        val actual = _estado.value
        when (actual.vista) {
            VistaRemota.LISTA -> cargarLista(actual.filtros, actual.soloAtrasadas)
            VistaRemota.CREAR -> if (!actual.borradorPorComprobar) cargarCatalogo()
            VistaRemota.DETALLE -> actual.detalleId?.let(::cargarDetalle)
            VistaRemota.QR -> Unit
        }
    }

    fun reintentarConsulta() {
        if (!ocupado()) reintentoConsulta?.invoke()
    }

    fun comprobarResultado() {
        if (ocupado()) return
        val actual = _estado.value
        when (actual.vista) {
            VistaRemota.CREAR -> if (actual.borradorPorComprobar) volver()
            VistaRemota.DETALLE -> if (actual.detallePorComprobar) actual.detalleId?.let(::cargarDetalle)
            VistaRemota.LISTA, VistaRemota.QR -> Unit
        }
    }

    fun volver() {
        val actual = _estado.value
        if (actual.guardando || actual.capturandoFoto || sesionInvalida || actual.vista == VistaRemota.LISTA) return
        val consulta = operacionActual
        operacionActual = null
        consulta?.cancel()
        _estado.update {
            it.copy(
                vista = VistaRemota.LISTA, detalleId = null, detalle = null, error = null,
                confirmacion = null, cargando = false, detallePorComprobar = false,
                fotoPendiente = null, fotoConsultada = null
            )
        }
        cargarLista(actual.filtros, actual.soloAtrasadas)
    }

    fun cargarDirectorio() {
        if (usuario.rol == RolUsuario.ADMINISTRADOR) {
            ejecutar(reintento = ::cargarDirectorio) { actualizarDirectorio() }
        }
    }

    fun priorizar(prioridad: PrioridadRemota) {
        val solicitud = detalleEditable(OperacionRemota.PRIORIZAR) ?: return
        if (prioridad == solicitud.prioridad) return
        guardar(solicitud.id, OperacionRemota.PRIORIZAR) { repository.priorizar(solicitud.id, prioridad) }
    }

    fun darDeBaja() {
        val solicitud = detalleEditable(OperacionRemota.BAJA_LOGICA) ?: return
        ejecutar(solicitudId = solicitud.id, escritura = true, baja = true, reintento = ::darDeBaja) {
            repository.darDeBaja(solicitud.id)
            val actual = _estado.value
            _estado.update {
                it.copy(vista = VistaRemota.LISTA, detalle = null, detalleId = null, fotoConsultada = null,
                    fotoPendiente = null, solicitudes = it.solicitudes.filterNot { item -> item.id == solicitud.id },
                    resumenGeneral = null, atrasadas = it.atrasadas - solicitud.id,
                    confirmacion = OperacionRemota.BAJA_LOGICA.confirmacion)
            }
            try {
                consultarLista(actual.filtros, actual.soloAtrasadas)
            } catch (error: ErrorRemoto) {
                if (error.fallo == FalloRemoto.SESION) throw error
                reintentoConsulta = { cargarLista(actual.filtros, actual.soloAtrasadas) }
                _estado.update { it.copy(error = error, puedeReintentarConsulta = true) }
            }
        }
    }

    fun asignar(tecnicoId: String) {
        val operacion = if (_estado.value.detalle?.tecnicoId == null) OperacionRemota.ASIGNAR
            else OperacionRemota.REASIGNAR
        val solicitud = detalleEditable(operacion) ?: return
        if (tecnicoId.isBlank() || tecnicoId == solicitud.tecnicoId ||
            _estado.value.directorio.orEmpty().none { it.id == tecnicoId && it.rol == RolUsuario.TECNICO.name }
        ) {
            val error = ErrorRemoto(FalloRemoto.INVALIDA, "Selecciona un técnico disponible del directorio.")
            _estado.update { it.copy(error = error) }
            return
        }
        guardar(solicitud.id, operacion) { repository.asignar(solicitud.id, tecnicoId) }
    }

    fun comentar(texto: String) {
        val operacion = OperacionRemota.COMENTAR
        val solicitud = detalleEditable(operacion) ?: return
        val error = validarTexto(texto, 2000)
        if (error != null) {
            _estado.update { it.copy(error = ErrorRemoto(FalloRemoto.INVALIDA, error)) }
            return
        }
        guardar(solicitud.id, operacion) { repository.comentar(solicitud.id, texto.trim()) }
    }

    fun prepararFoto(): File? {
        val actual = _estado.value
        val solicitud = actual.detalle ?: return null
        if (ocupado() || actual.detallePorComprobar || actual.fotoPendiente != null || !solicitud.permiteAdjuntar(usuario)) {
            return null
        }
        val borradores = fotos ?: return null
        return try {
            val foto = borradores.preparar(solicitud.id)
            _estado.update { it.copy(capturandoFoto = true, fotoPendiente = foto, confirmacion = null, error = null) }
            foto.archivo
        } catch (_: IOException) {
            informarErrorFoto("No se pudo preparar el archivo de la foto.")
            null
        }
    }

    fun completarFoto(exito: Boolean, mensajeError: String? = null) {
        val actual = _estado.value
        if (!actual.capturandoFoto) return
        val foto = actual.fotoPendiente
        if (exito && foto != null && foto.archivo.length() > 0) {
            _estado.update { it.copy(capturandoFoto = false) }
        } else {
            foto?.archivo?.delete()
            _estado.update { it.copy(capturandoFoto = false, fotoPendiente = null) }
            (mensajeError ?: if (exito) "La cámara no guardó la foto." else null)?.let(::informarErrorFoto)
        }
    }

    fun informarErrorFoto(mensaje: String) {
        reintentoConsulta = null
        _estado.update {
            it.copy(error = ErrorRemoto(FalloRemoto.INVALIDA, mensaje), puedeReintentarConsulta = false)
        }
    }

    fun descartarFoto() {
        if (ocupado()) return
        val foto = _estado.value.fotoPendiente ?: return
        if (!foto.archivo.delete() && foto.archivo.exists()) {
            informarErrorFoto("No se pudo descartar la foto del borrador.")
            return
        }
        _estado.update { it.copy(fotoPendiente = null) }
    }

    fun subirFoto() {
        val actual = _estado.value
        val solicitud = actual.detalle ?: return
        val foto = actual.fotoPendiente ?: return
        if (ocupado() || actual.detallePorComprobar || !solicitud.permiteAdjuntar(usuario)) return
        ejecutar(solicitudId = solicitud.id, escritura = true) {
            val guardada = repository.adjuntarEvidencia(solicitud.id, foto.id, foto.archivo)
            actualizarSolicitud(guardada) { it.copy(confirmacion = "Foto adjuntada.") }
        }
    }

    fun verFoto(evidencia: EvidenciaResponse) {
        val solicitud = _estado.value.detalle ?: return
        if (ocupado() || evidencia !in solicitud.evidencias) return
        ejecutar(reintento = { verFoto(evidencia) }) {
            _estado.update { it.copy(fotoConsultada = null) }
            val contenido = repository.descargarEvidencia(solicitud.id, evidencia.id)
            _estado.update { it.copy(fotoConsultada = FotoConsultada(evidencia.id, contenido)) }
        }
    }

    fun ocultarFoto() {
        _estado.update { it.copy(fotoConsultada = null) }
    }

    fun transicionar(operacion: OperacionRemota, texto: String, categoria: String?) {
        val accion = operacion.accion ?: return
        val solicitud = detalleEditable(operacion) ?: return
        val clasificacion = categoria?.trim()?.takeIf { accion == AccionRemota.REVISAR && it.isNotEmpty() }
        val error = validarTexto(texto, 2000, operacion.requiereTexto)
            ?: clasificacion?.let { validarTexto(it, 80) }
        if (error != null) {
            _estado.update { it.copy(error = ErrorRemoto(FalloRemoto.INVALIDA, error)) }
            return
        }
        val entrada = TransicionRequest(accion, texto.trim().ifEmpty { null }, clasificacion)
        guardar(solicitud.id, operacion) { repository.transicionar(solicitud.id, entrada) }
    }

    private fun detalleEditable(operacion: OperacionRemota): SolicitudResponse? {
        val actual = _estado.value
        if (ocupado() || actual.detallePorComprobar || actual.vista != VistaRemota.DETALLE) return null
        return actual.detalle?.takeIf { operacion in it.operacionesPara(usuario) }
    }

    private fun guardar(id: String, operacion: OperacionRemota, enviar: suspend () -> SolicitudResponse) =
        ejecutar(solicitudId = id, escritura = true) {
            actualizarSolicitud(enviar()) { it.copy(confirmacion = operacion.confirmacion) }
        }

    private fun cargarLista(filtros: FiltrosRemotos, soloAtrasadas: Boolean = false) {
        ejecutar(reintento = { cargarLista(filtros, soloAtrasadas) }) {
            consultarLista(filtros, soloAtrasadas)
        }
    }

    private suspend fun consultarLista(filtros: FiltrosRemotos, soloAtrasadas: Boolean) {
        val administrador = usuario.rol == RolUsuario.ADMINISTRADOR
        val sinFiltros = FiltrosRemotos()
        if (administrador) _estado.update { it.copy(resumenGeneral = null, atrasadas = emptySet()) }
        val lista = repository.listar(filtros)
        _estado.update {
            it.copy(solicitudes = lista, filtros = filtros, soloAtrasadas = soloAtrasadas, borradorPorComprobar = false)
        }
        if (administrador) {
            val completo = if (filtros == sinFiltros) lista else repository.listar(sinFiltros)
            val cantidades = completo.groupingBy { it.estado }.eachCount()
            val ahora = ahoraMs()
            val atrasadas = completo.filter { it.estaAtrasada(ahora) }.map { it.id }.toSet()
            _estado.update {
                it.copy(resumenGeneral = EstadoRemoto.entries.associateWith { cantidades[it] ?: 0 }, atrasadas = atrasadas)
            }
            if (_estado.value.directorio == null) actualizarDirectorio()
        }
    }

    private suspend fun actualizarDirectorio() {
        val directorio = repository.directorio()
        _estado.update { it.copy(directorio = directorio) }
    }

    private fun cargarDetalle(id: String) {
        ejecutar(solicitudId = id, reintento = { cargarDetalle(id) }) {
            val solicitud = repository.detalle(id)
            val comprobado = _estado.value.detallePorComprobar
            actualizarSolicitud(solicitud) { it.copy(detalleComprobado = comprobado) }
            cargarCatalogoSiFalta(opcional = true)
        }
    }

    private fun cargarCatalogo() {
        if (!catalogoCargado) ejecutar(reintento = ::cargarCatalogo) { cargarCatalogoSiFalta() }
    }

    private suspend fun cargarCatalogoSiFalta(opcional: Boolean = false) {
        if (catalogoCargado) return
        try {
            val servicios = repository.servicios()
            catalogoCargado = true
            _estado.update { it.copy(catalogo = servicios) }
        } catch (error: ErrorRemoto) {
            if (!opcional || error.fallo == FalloRemoto.SESION) throw error
        }
    }

    private suspend fun actualizarSolicitud(
        solicitud: SolicitudResponse,
        cambiarVista: (EstadoSolicitudesRemotas) -> EstadoSolicitudesRemotas = { it }
    ) {
        val pendiente = fotos?.let { borradores ->
            withContext(Dispatchers.IO) {
                val local = borradores.recuperar(solicitud.id)
                if (local != null && solicitud.evidencias.any { it.id == local.id && it.autorId == usuario.id }) {
                    local.archivo.delete()
                    null
                } else local
            }
        }
        _estado.update { actual ->
            val coincide = actual.filtros.incluye(solicitud)
            val estabaEnLista = actual.solicitudes.any { it.id == solicitud.id }
            val lista = when {
                !coincide -> actual.solicitudes.filterNot { it.id == solicitud.id }
                estabaEnLista -> actual.solicitudes.map { if (it.id == solicitud.id) solicitud else it }
                else -> (actual.solicitudes + solicitud).sortedByDescending { it.fechaCreacion }
            }
            val visible = actual.fotoConsultada?.takeIf { foto ->
                actual.detalle?.id == solicitud.id && solicitud.evidencias.any { it.id == foto.id }
            }
            cambiarVista(
                actual.copy(
                    detalle = solicitud, solicitudes = lista, detallePorComprobar = false,
                    fotoPendiente = pendiente, fotoConsultada = visible
                )
            )
        }
    }

    private fun ocupado() = _estado.value.cargando || _estado.value.capturandoFoto || sesionInvalida

    private fun ejecutar(
        solicitudId: String? = null,
        escritura: Boolean = false,
        baja: Boolean = false,
        reintento: (() -> Unit)? = null,
        operacion: suspend () -> Unit
    ) {
        if (ocupado()) return
        reintentoConsulta = null
        _estado.update {
            it.copy(
                cargando = true, guardando = escritura, error = null, confirmacion = null,
                puedeReintentarConsulta = false, detalleComprobado = false
            )
        }
        operacionActual = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                operacion()
            } catch (error: ErrorRemoto) {
                coroutineContext.ensureActive()
                if (error.fallo in setOf(FalloRemoto.CONEXION, FalloRemoto.SERVICIO, FalloRemoto.RED_LOCAL)) {
                    reintentoConsulta = reintento
                }
                when (error.fallo) {
                    FalloRemoto.SESION -> {
                        sesionInvalida = true
                        _estado.value = EstadoSolicitudesRemotas()
                        onSesionInvalida()
                    }
                    FalloRemoto.NO_ENCONTRADA -> _estado.update { actual ->
                        if (solicitudId == null) actual.copy(error = error) else actual.copy(
                            error = error, detalle = null, detallePorComprobar = false,
                            fotoConsultada = null, fotoPendiente = null,
                            solicitudes = actual.solicitudes.filterNot { it.id == solicitudId }
                        )
                    }
                    FalloRemoto.CONEXION -> _estado.update {
                        it.copy(
                            error = if (baja) ErrorRemoto(FalloRemoto.CONEXION,
                                "No se pudo confirmar la baja. Puedes reintentar para comprobar el resultado.")
                            else if (escritura) ErrorRemoto(
                                FalloRemoto.CONEXION,
                                if (solicitudId == null) "No se recibió confirmación. Comprueba en el listado si se creó."
                                else "No se recibió confirmación. Comprueba si se guardó antes de volver a enviar."
                            ) else error,
                            detallePorComprobar = it.detallePorComprobar || (escritura && !baja && solicitudId != null),
                            borradorPorComprobar = it.borradorPorComprobar || (escritura && solicitudId == null)
                        )
                    }
                    FalloRemoto.CONFLICTO -> _estado.update {
                        it.copy(error = error, detallePorComprobar = solicitudId != null)
                    }
                    else -> _estado.update { it.copy(error = error) }
                }
                _estado.update { it.copy(puedeReintentarConsulta = reintentoConsulta != null) }
            } finally {
                if (operacionActual === coroutineContext.job) {
                    operacionActual = null
                    _estado.update { it.copy(cargando = false, guardando = false) }
                }
            }
        }
        operacionActual?.start()
    }

}
