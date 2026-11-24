package com.example.evaluacion.ui.solicitudremota

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.AccionRemota
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.TransicionRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.repository.ErrorRemoto
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.job

enum class VistaRemota { LISTA, CREAR, DETALLE }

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
    val borradorPorComprobar: Boolean = false
)

class SolicitudesRemotasViewModel(
    val usuario: UsuarioAutenticado,
    private val repository: SolicitudesRemotasRepository,
    private val onSesionInvalida: () -> Unit
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoSolicitudesRemotas())
    val estado = _estado.asStateFlow()
    private var sesionInvalida = false
    private var operacionActual: Job? = null
    private var reintentoConsulta: (() -> Unit)? = null
    private var estuvoEnSegundoPlano = false
    private var catalogoCargado = false

    init {
        cargarLista(FiltrosRemotos())
    }

    fun aplicarFiltros(filtros: FiltrosRemotos) {
        if (usuario.rol != RolUsuario.ADMINISTRADOR || _estado.value.vista != VistaRemota.LISTA) return
        cargarLista(filtros)
    }

    fun abrirDetalle(id: String) {
        if (ocupado() || _estado.value.vista != VistaRemota.LISTA) return
        _estado.update {
            it.copy(vista = VistaRemota.DETALLE, detalleId = id, detalle = null, confirmacion = null)
        }
        cargarDetalle(id)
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
            VistaRemota.LISTA -> cargarLista(actual.filtros)
            VistaRemota.CREAR -> if (!actual.borradorPorComprobar) cargarCatalogo()
            VistaRemota.DETALLE -> actual.detalleId?.let(::cargarDetalle)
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
            VistaRemota.LISTA -> Unit
        }
    }

    fun volver() {
        val actual = _estado.value
        if (actual.guardando || sesionInvalida || actual.vista == VistaRemota.LISTA) return
        val consulta = operacionActual
        operacionActual = null
        consulta?.cancel()
        _estado.update {
            it.copy(
                vista = VistaRemota.LISTA, detalleId = null, detalle = null, error = null,
                confirmacion = null, cargando = false, detallePorComprobar = false
            )
        }
        cargarLista(actual.filtros)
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

    private fun cargarLista(filtros: FiltrosRemotos) {
        ejecutar(reintento = { cargarLista(filtros) }) {
            val lista = repository.listar(filtros)
            _estado.update { it.copy(solicitudes = lista, filtros = filtros, borradorPorComprobar = false) }
            if (usuario.rol == RolUsuario.ADMINISTRADOR && _estado.value.directorio == null) actualizarDirectorio()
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

    private fun actualizarSolicitud(
        solicitud: SolicitudResponse,
        cambiarVista: (EstadoSolicitudesRemotas) -> EstadoSolicitudesRemotas = { it }
    ) {
        _estado.update { actual ->
            val coincide = actual.filtros.incluye(solicitud)
            val estabaEnLista = actual.solicitudes.any { it.id == solicitud.id }
            val lista = when {
                !coincide -> actual.solicitudes.filterNot { it.id == solicitud.id }
                estabaEnLista -> actual.solicitudes.map { if (it.id == solicitud.id) solicitud else it }
                else -> (actual.solicitudes + solicitud).sortedByDescending { it.fechaCreacion }
            }
            cambiarVista(actual.copy(detalle = solicitud, solicitudes = lista, detallePorComprobar = false))
        }
    }

    private fun ocupado() = _estado.value.cargando || sesionInvalida

    private fun ejecutar(
        solicitudId: String? = null,
        escritura: Boolean = false,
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
                            solicitudes = actual.solicitudes.filterNot { it.id == solicitudId }
                        )
                    }
                    FalloRemoto.CONEXION -> _estado.update {
                        it.copy(
                            error = if (escritura) ErrorRemoto(
                                FalloRemoto.CONEXION,
                                if (solicitudId == null) "No se recibió confirmación. Comprueba en el listado si se creó."
                                else "No se recibió confirmación. Comprueba si se guardó antes de volver a enviar."
                            ) else error,
                            detallePorComprobar = it.detallePorComprobar || (escritura && solicitudId != null),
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
