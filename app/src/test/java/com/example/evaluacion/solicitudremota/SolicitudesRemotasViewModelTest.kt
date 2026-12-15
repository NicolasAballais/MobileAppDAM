package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.AccionRemota
import com.example.evaluacion.data.remote.backend.AsignacionRequest
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.ComentarioRequest
import com.example.evaluacion.data.remote.backend.ComentarioResponse
import com.example.evaluacion.data.remote.backend.CrearSolicitudRequest
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EstadoRemoto.*
import com.example.evaluacion.data.remote.backend.EventoResponse
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.PrioridadRequest
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.remote.backend.TransicionRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.solicitud.CategoriaSolicitud
import com.example.evaluacion.ui.solicitudremota.BorradorRemoto
import com.example.evaluacion.ui.solicitudremota.OperacionRemota
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasViewModel
import com.example.evaluacion.ui.solicitudremota.VistaRemota
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class SolicitudesRemotasViewModelTest {
    private val api = ApiSimulada()
    private val borrador = BorradorRemoto("  Equipo sin red  ", "Diagnóstico requerido", api.servicio.id)

    @Before
    fun prepararMain() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun restaurarMain() = Dispatchers.resetMain()

    @Test
    fun circuitoDeTresPerfilesActualizaDetalleListaEHistorial() = runTest {
        val cliente = modelo(CLIENTE)
        runCurrent()
        cliente.abrirCreacion()
        runCurrent()
        cliente.cambiarBorrador(borrador)
        cliente.crear()
        runCurrent()
        val creada = requireNotNull(cliente.estado.value.detalle)
        assertEquals(RECIBIDA, creada.estado)
        assertEquals("Equipo sin red", creada.titulo)
        assertEquals(api.servicio.categoria, creada.categoria)
        assertEquals(creada, cliente.estado.value.solicitudes.single())

        val tecnico = modelo(TECNICO)
        val admin = modelo(ADMIN)
        runCurrent()
        assertTrue(tecnico.estado.value.solicitudes.isEmpty())
        assertEquals(creada, admin.estado.value.solicitudes.single())
        admin.aplicarFiltros(FiltrosRemotos(estado = RECIBIDA))
        runCurrent()
        admin.abrirDetalle(creada.id)
        runCurrent()
        admin.transicionar(OperacionRemota.REVISAR, "Revisión inicial", "Red")
        runCurrent()
        assertEquals("Red", admin.estado.value.detalle?.categoria)
        assertTrue(admin.estado.value.solicitudes.isEmpty())
        admin.priorizar(PrioridadRemota.ALTA)
        runCurrent()
        admin.asignar("id-inventado")
        assertEquals(EN_REVISION, admin.estado.value.detalle?.estado)
        admin.asignar(TECNICO.id)
        runCurrent()
        assertEquals(TECNICO.id, admin.estado.value.detalle?.tecnicoId)
        assertEquals(PrioridadRemota.ALTA, admin.estado.value.detalle?.prioridad)

        tecnico.regresarDeSegundoPlano()
        runCurrent()
        tecnico.abrirDetalle(creada.id)
        runCurrent()
        tecnico.priorizar(PrioridadRemota.BAJA)
        tecnico.aplicarFiltros(FiltrosRemotos(estado = ASIGNADA))
        tecnico.transicionar(OperacionRemota.INICIAR, "", null)
        runCurrent()
        tecnico.comentar(" Se cambió el cable. ")
        runCurrent()
        tecnico.transicionar(OperacionRemota.RESOLVER, "Equipo conectado.", null)
        runCurrent()
        assertEquals(RESUELTA, tecnico.estado.value.detalle?.estado)
        assertEquals("Se cambió el cable.", tecnico.estado.value.detalle?.comentarios?.single()?.texto)
        assertEquals(TECNICO.id, tecnico.estado.value.detalle?.historial?.last()?.actorId)

        cliente.regresarDeSegundoPlano()
        runCurrent()
        cliente.transicionar(OperacionRemota.REABRIR, "Persiste el problema.", null)
        runCurrent()
        assertEquals(EN_REVISION, cliente.estado.value.detalle?.estado)
        assertNull(cliente.estado.value.detalle?.tecnicoId)
        tecnico.volver()
        runCurrent()
        assertTrue(tecnico.estado.value.solicitudes.isEmpty())

        admin.regresarDeSegundoPlano()
        runCurrent()
        admin.asignar(TECNICO.id)
        runCurrent()
        tecnico.regresarDeSegundoPlano()
        runCurrent()
        tecnico.abrirDetalle(creada.id)
        runCurrent()
        tecnico.transicionar(OperacionRemota.INICIAR, "", null)
        runCurrent()
        tecnico.transicionar(OperacionRemota.RESOLVER, "Configuración corregida.", null)
        runCurrent()
        cliente.regresarDeSegundoPlano()
        runCurrent()
        cliente.transicionar(OperacionRemota.CONFIRMAR, "", null)
        runCurrent()
        val final = requireNotNull(cliente.estado.value.detalle)
        assertEquals(CERRADA, final.estado)
        assertEquals(final, cliente.estado.value.solicitudes.single())
        assertEquals(2, final.historial.count { it.tipo == AccionRemota.RESOLVER.name })
        assertEquals(List(4) { null }, api.filtrosTecnico)
    }

    @Test
    fun errorDeConexionConservaBorradorYValidacionEvitaEnviarVacio() = runTest {
        val vm = modelo(CLIENTE)
        runCurrent()
        vm.abrirCreacion()
        runCurrent()
        vm.crear()
        runCurrent()
        assertTrue(vm.estado.value.erroresBorrador.hayErrores)
        assertEquals(0, api.escrituras)

        vm.cambiarBorrador(borrador)
        api.error = IOException()
        vm.crear()
        runCurrent()
        assertEquals(VistaRemota.CREAR, vm.estado.value.vista)
        assertEquals(borrador, vm.estado.value.borrador)
        assertEquals(FalloRemoto.CONEXION, vm.estado.value.error?.fallo)
        assertTrue(vm.estado.value.borradorPorComprobar)

        api.error = null
        vm.crear()
        runCurrent()
        assertEquals(1, api.intentosDeAlta)
        vm.comprobarResultado()
        runCurrent()
        assertEquals(VistaRemota.LISTA, vm.estado.value.vista)
        assertFalse(vm.estado.value.borradorPorComprobar)
        vm.abrirCreacion()
        runCurrent()
        assertEquals(borrador, vm.estado.value.borrador)
    }

    @Test
    fun conflictoExigeComprobarEstadoYSolicitudFueraDeAlcanceDesaparece() = runTest {
        api.solicitud = api.solicitudBase(ASIGNADA, TECNICO.id)
        val vm = modelo(TECNICO)
        runCurrent()
        vm.abrirDetalle("sol-1")
        runCurrent()
        api.error = errorHttp(409)
        vm.transicionar(OperacionRemota.INICIAR, "", null)
        runCurrent()
        assertTrue(vm.estado.value.detallePorComprobar)
        assertEquals(FalloRemoto.CONFLICTO, vm.estado.value.error?.fallo)
        api.error = null
        vm.transicionar(OperacionRemota.INICIAR, "", null)
        runCurrent()
        assertEquals(0, api.escrituras)

        vm.comprobarResultado()
        runCurrent()
        assertFalse(vm.estado.value.detallePorComprobar)
        assertTrue(vm.estado.value.detalleComprobado)
        vm.transicionar(OperacionRemota.INICIAR, "", null)
        runCurrent()
        assertEquals(EN_PROCESO, vm.estado.value.detalle?.estado)
        api.solicitud = api.solicitud?.copy(tecnicoId = "otro")
        vm.regresarDeSegundoPlano()
        runCurrent()
        assertEquals(FalloRemoto.NO_ENCONTRADA, vm.estado.value.error?.fallo)
        assertNull(vm.estado.value.detalle)
        assertTrue(vm.estado.value.solicitudes.isEmpty())
    }

    @Test
    fun http401LimpiaEstadoEInvalidaSesionUnaSolaVez() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        var invalida = 0
        val vm = modelo(CLIENTE) { invalida++ }
        runCurrent()
        api.error = errorHttp(401)
        vm.abrirDetalle("sol-1")
        runCurrent()
        vm.regresarDeSegundoPlano()
        runCurrent()
        assertEquals(1, invalida)
        assertTrue(vm.estado.value.solicitudes.isEmpty())
        assertNull(vm.estado.value.detalle)
    }

    @Test
    fun consultaAlEntrarAbrirDetalleVolverYReanudarSinRepetirCatalogo() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        val vm = modelo(CLIENTE)
        vm.alVolverAPrimerPlano()
        runCurrent()
        assertEquals(1, api.filtrosConsultados.size)
        assertEquals(RECIBIDA, vm.estado.value.solicitudes.single().estado)
        assertEquals(0, api.lecturasCatalogo)

        api.solicitud = api.solicitudBase(EN_REVISION)
        vm.abrirDetalle("sol-1")
        runCurrent()
        assertEquals(1, api.lecturasDetalle)
        assertEquals(EN_REVISION, vm.estado.value.detalle?.estado)
        assertEquals(listOf(api.servicio), vm.estado.value.catalogo)

        api.solicitud = api.solicitudBase(RESUELTA)
        vm.regresarDeSegundoPlano()
        vm.alVolverAPrimerPlano()
        runCurrent()
        assertEquals(2, api.lecturasDetalle)
        assertEquals(RESUELTA, vm.estado.value.detalle?.estado)
        assertEquals(1, api.lecturasCatalogo)

        api.solicitud = api.solicitudBase(CERRADA)
        vm.volver()
        runCurrent()
        assertEquals(2, api.filtrosConsultados.size)
        assertEquals(CERRADA, vm.estado.value.solicitudes.single().estado)
    }

    @Test
    fun volverCancelaDetallePendienteYActualizaListado() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        val vm = modelo(CLIENTE)
        runCurrent()
        val bloqueo = CompletableDeferred<Unit>()
        api.bloqueoDetalle = bloqueo
        vm.abrirDetalle("sol-1")
        runCurrent()
        assertTrue(vm.estado.value.cargando)
        assertFalse(vm.estado.value.guardando)

        vm.regresarDeSegundoPlano()
        runCurrent()
        assertEquals(1, api.lecturasDetalle)
        vm.volver()
        runCurrent()
        bloqueo.complete(Unit)
        runCurrent()
        assertFalse(vm.estado.value.cargando)
        assertEquals(VistaRemota.LISTA, vm.estado.value.vista)
        assertEquals(2, api.filtrosConsultados.size)
        assertNull(vm.estado.value.detalle)
    }

    @Test
    fun falloDefinitivoDeListaConservaDatosYReintentaLosFiltrosSolicitados() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        val vm = modelo(ADMIN)
        runCurrent()
        val filtros = FiltrosRemotos(estado = EN_REVISION)
        api.error = IOException()
        vm.aplicarFiltros(filtros)
        advanceUntilIdle()
        assertEquals(FalloRemoto.CONEXION, vm.estado.value.error?.fallo)
        assertTrue(vm.estado.value.puedeReintentarConsulta)
        assertFalse(vm.estado.value.cargando)
        assertEquals(RECIBIDA, vm.estado.value.solicitudes.single().estado)
        assertEquals(listOf(FiltrosRemotos(), filtros, filtros), api.filtrosConsultados)

        api.error = null
        vm.reintentarConsulta()
        runCurrent()
        assertEquals(filtros, vm.estado.value.filtros)
        assertTrue(vm.estado.value.solicitudes.isEmpty())
        assertFalse(vm.estado.value.puedeReintentarConsulta)
    }

    @Test
    fun consultaRemotaRechazaUnCodigoLocalAntesDeLlamarALaApi() = runTest {
        val vm = modelo(CLIENTE)
        runCurrent()
        vm.abrirLectorQr()

        vm.consultarQr("SOL-ABC12345")
        runCurrent()

        assertEquals(VistaRemota.QR, vm.estado.value.vista)
        assertEquals(FalloRemoto.INVALIDA, vm.estado.value.error?.fallo)
        assertNull(vm.estado.value.detalle)
        assertEquals(0, api.lecturasPorCodigo)
    }

    @Test
    fun unQrAutorizadoAbreElDetalleAunqueElCatalogoOpcionalFalle() = runTest {
        val codigo = "SOL-ABCDEF0123456789ABCDEF01"
        val remota = api.solicitudBase(RECIBIDA).copy(codigo = codigo)
        api.solicitud = remota
        api.errorCatalogo = errorHttp(503)
        val vm = modelo(CLIENTE)
        runCurrent()
        vm.abrirLectorQr()
        vm.regresarDeSegundoPlano()
        vm.comprobarResultado()
        assertEquals(VistaRemota.QR, vm.estado.value.vista)
        assertEquals(0, api.lecturasPorCodigo)

        vm.consultarQr("  ${codigo.lowercase()}  ")
        runCurrent()

        assertEquals(VistaRemota.DETALLE, vm.estado.value.vista)
        assertEquals(remota, vm.estado.value.detalle)
        assertTrue(vm.estado.value.catalogo.isEmpty())
        assertNull(vm.estado.value.error)
        assertEquals(1, api.lecturasPorCodigo)

        api.errorCatalogo = null
        vm.regresarDeSegundoPlano()
        runCurrent()
        assertEquals(listOf(api.servicio), vm.estado.value.catalogo)
        assertEquals(1, api.lecturasDetalle)
    }

    @Test
    fun alReanudarUnAltaRecuperaElCatalogoYConservaElFormulario() = runTest {
        api.errorCatalogo = errorHttp(503)
        val vm = modelo(CLIENTE)
        runCurrent()
        vm.abrirCreacion()
        runCurrent()
        vm.cambiarBorrador(borrador)
        assertTrue(vm.estado.value.puedeReintentarConsulta)

        api.errorCatalogo = null
        vm.regresarDeSegundoPlano()
        runCurrent()
        vm.regresarDeSegundoPlano()
        runCurrent()

        assertEquals(VistaRemota.CREAR, vm.estado.value.vista)
        assertEquals(borrador, vm.estado.value.borrador)
        assertEquals(listOf(api.servicio), vm.estado.value.catalogo)
        assertEquals(2, api.lecturasCatalogo)
    }

    @Test
    fun actualizarElDirectorioSoloCorrespondeAlAdministradorYPermiteReasignar() = runTest {
        api.solicitud = api.solicitudBase(EN_PROCESO, "asignado-anterior")
        val tecnicoNuevo = UsuarioResponse(TECNICO.id, TECNICO.nombre, RolUsuario.TECNICO.name)
        api.directorioDisponible = emptyList()
        val admin = modelo(ADMIN)
        runCurrent()
        assertTrue(admin.estado.value.directorio.orEmpty().isEmpty())
        admin.abrirCreacion()
        assertEquals(VistaRemota.LISTA, admin.estado.value.vista)

        val cliente = modelo(CLIENTE)
        runCurrent()
        cliente.cargarDirectorio()
        runCurrent()
        assertEquals(1, api.lecturasDirectorio)

        api.directorioDisponible = listOf(tecnicoNuevo)
        admin.cargarDirectorio()
        runCurrent()
        assertEquals(listOf(tecnicoNuevo), admin.estado.value.directorio)
        admin.abrirDetalle("sol-1")
        runCurrent()
        admin.asignar(TECNICO.id)
        runCurrent()

        assertEquals(TECNICO.id, admin.estado.value.detalle?.tecnicoId)
        assertEquals(OperacionRemota.REASIGNAR.confirmacion, admin.estado.value.confirmacion)
        assertEquals(2, api.lecturasDirectorio)
    }

    @Test
    fun transicionRechazaCategoriaExcesivaYAceptaLaCategoriaDelProyecto() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        val admin = modelo(ADMIN)
        runCurrent()
        admin.abrirDetalle("sol-1")
        runCurrent()

        admin.transicionar(OperacionRemota.REVISAR, "Diagnóstico", "A".repeat(81))
        assertEquals(FalloRemoto.INVALIDA, admin.estado.value.error?.fallo)
        assertEquals(0, api.escrituras)

        val categoria = CategoriaSolicitud.INCIDENTE_TECNICO.nombre
        admin.transicionar(OperacionRemota.REVISAR, "Diagnóstico", " $categoria ")
        runCurrent()

        assertEquals(EN_REVISION, admin.estado.value.detalle?.estado)
        assertEquals(categoria, admin.estado.value.detalle?.categoria)
        assertEquals(1, api.escrituras)
    }

    @Test
    fun tecnicoNoEnviaComentariosVaciosNiUnaResolucionSinTexto() = runTest {
        api.solicitud = api.solicitudBase(EN_PROCESO, TECNICO.id)
        val vm = modelo(TECNICO)
        runCurrent()
        vm.abrirDetalle("sol-1")
        runCurrent()

        vm.comentar("  ")
        assertEquals(FalloRemoto.INVALIDA, vm.estado.value.error?.fallo)
        vm.transicionar(OperacionRemota.RESOLVER, " ", null)
        runCurrent()

        assertEquals(FalloRemoto.INVALIDA, vm.estado.value.error?.fallo)
        assertEquals(0, api.escrituras)
        assertEquals(EN_PROCESO, vm.estado.value.detalle?.estado)
        assertTrue(vm.estado.value.detalle!!.comentarios.isEmpty())
    }

    private fun SolicitudesRemotasViewModel.regresarDeSegundoPlano() {
        alPasarASegundoPlano()
        alVolverAPrimerPlano()
    }

    @Test
    fun resumenCuentaTodoAunqueElListadoEsteFiltradoEIncluyeEstadosEnCero() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA)
        api.solicitudesAdicionales = listOf(
            api.solicitudBase(RECIBIDA).copy(id = "sol-2"), api.solicitudBase(RESUELTA).copy(id = "sol-3")
        )
        val vm = modelo(ADMIN)
        runCurrent()
        val sinFiltros = FiltrosRemotos()
        val filtros = FiltrosRemotos(estado = RESUELTA)
        val esperado = EstadoRemoto.entries.associateWith { estado ->
            when (estado) {
                RECIBIDA -> 2
                RESUELTA -> 1
                else -> 0
            }
        }
        assertEquals(esperado, vm.estado.value.resumenGeneral)
        vm.aplicarFiltros(filtros)
        runCurrent()
        assertEquals(listOf("sol-3"), vm.estado.value.solicitudes.map { it.id })
        assertEquals(esperado, vm.estado.value.resumenGeneral)
        assertEquals(listOf(sinFiltros, filtros, sinFiltros), api.filtrosConsultados)
    }

    @Test
    fun resumenVacioSeActualizaAlRefrescarYAlRegresarDelDetalle() = runTest {
        val vm = modelo(ADMIN)
        runCurrent()
        assertEquals(EstadoRemoto.entries.associateWith { 0 }, vm.estado.value.resumenGeneral)

        api.solicitud = api.solicitudBase(RECIBIDA)
        vm.actualizarResumen()
        runCurrent()
        assertEquals(1, vm.estado.value.resumenGeneral?.get(RECIBIDA))

        vm.abrirDetalle("sol-1")
        runCurrent()
        api.solicitud = api.solicitud?.copy(estado = EN_REVISION)
        vm.volver()
        runCurrent()
        assertEquals(0, vm.estado.value.resumenGeneral?.get(RECIBIDA))
        assertEquals(1, vm.estado.value.resumenGeneral?.get(EN_REVISION))
    }

    @Test
    fun otrosRolesNoCalculanNiSolicitanUnResumen() = runTest {
        api.solicitud = api.solicitudBase(ASIGNADA, TECNICO.id)
        for (usuario in listOf(CLIENTE, TECNICO)) {
            val vm = modelo(usuario)
            runCurrent()
            assertTrue(vm.estado.value.solicitudes.isNotEmpty())
            vm.actualizarResumen()
            runCurrent()
            assertNull(vm.estado.value.resumenGeneral)
        }
        assertEquals(List(2) { FiltrosRemotos() }, api.filtrosConsultados)
    }

    @Test
    fun bajaConfirmadaRetiraLaSolicitudYRecargaElResumenGeneralConFiltros() = runTest {
        api.solicitud = api.solicitudBase(CANCELADA)
        api.solicitudesAdicionales = listOf(api.solicitudBase(RECIBIDA).copy(id = "sol-2"))
        val vm = modelo(ADMIN)
        runCurrent()
        vm.aplicarFiltros(FiltrosRemotos(estado = CANCELADA))
        runCurrent()
        vm.abrirDetalle("sol-1")
        runCurrent()
        vm.darDeBaja()
        vm.darDeBaja()
        runCurrent()
        assertEquals(1, api.bajas)
        assertEquals(VistaRemota.LISTA, vm.estado.value.vista)
        assertTrue(vm.estado.value.solicitudes.isEmpty())
        assertEquals(0, vm.estado.value.resumenGeneral?.get(CANCELADA))
        assertEquals(1, vm.estado.value.resumenGeneral?.get(RECIBIDA))
        assertEquals("Solicitud dada de baja.", vm.estado.value.confirmacion)
    }

    @Test
    fun bajaNoSaleDelViewModelParaClienteTecnicoNiParaUnaSolicitudActiva() = runTest {
        for (usuario in listOf(CLIENTE, TECNICO, ADMIN)) {
            api.solicitud = api.solicitudBase(if (usuario == ADMIN) EN_PROCESO else CANCELADA, TECNICO.id)
            val vm = modelo(usuario)
            runCurrent()
            vm.abrirDetalle("sol-1")
            runCurrent()
            vm.darDeBaja()
            runCurrent()
        }
        assertEquals(0, api.bajas)
    }

    @Test
    fun bajaNoConfirmadaDejaReintentarSinDuplicarElListado() = runTest {
        api.solicitud = api.solicitudBase(CANCELADA)
        val vm = modelo(ADMIN)
        runCurrent()
        vm.abrirDetalle("sol-1")
        runCurrent()
        api.error = IOException()
        vm.darDeBaja()
        runCurrent()
        assertTrue(vm.estado.value.puedeReintentarConsulta)
        assertFalse(vm.estado.value.detallePorComprobar)
        assertEquals(FalloRemoto.CONEXION, vm.estado.value.error?.fallo)
        api.error = null
        vm.reintentarConsulta()
        runCurrent()
        assertEquals(2, api.bajas)
        assertEquals(0, vm.estado.value.resumenGeneral?.get(CANCELADA))
    }

    @Test
    fun filtroDeAtrasadasSeCombinaConLosExistentesYConservaElTotalGeneral() = runTest {
        api.solicitud = api.solicitudBase(RECIBIDA).copy(fechaCreacion = "2026-11-23T09:59:59.999Z")
        api.solicitudesAdicionales = listOf(
            api.solicitudBase(RECIBIDA).copy(id = "sol-2", fechaCreacion = "2026-11-23T10:00:00Z"),
            api.solicitudBase(ASIGNADA).copy(id = "sol-3", fechaCreacion = "2026-11-22T10:00:00Z"),
            api.solicitudBase(CERRADA).copy(id = "sol-4", fechaCreacion = "2026-11-22T10:00:00Z")
        )
        val vm = SolicitudesRemotasViewModel(ADMIN,
            SolicitudesRemotasRepository(api, api, autorizacion = { "Bearer ${ADMIN.id}" }),
            ahoraMs = { java.time.Instant.parse("2026-11-30T10:00:00Z").toEpochMilli() }) {}
        runCurrent()
        val filtros = FiltrosRemotos(estado = RECIBIDA)
        vm.aplicarFiltros(filtros, soloAtrasadas = true)
        runCurrent()
        assertEquals(setOf("sol-1", "sol-3"), vm.estado.value.atrasadas)
        assertEquals(listOf("sol-1"), vm.estado.value.solicitudesVisibles.map { it.id })
        api.solicitud = api.solicitud?.copy(estado = RESUELTA)
        vm.actualizarResumen()
        runCurrent()
        assertEquals(setOf("sol-3"), vm.estado.value.atrasadas)
        assertTrue(vm.estado.value.solicitudesVisibles.isEmpty())
        assertTrue(vm.estado.value.soloAtrasadas)
    }

    private fun modelo(usuario: UsuarioAutenticado, invalidar: () -> Unit = {}) = SolicitudesRemotasViewModel(
        usuario, SolicitudesRemotasRepository(api, api, autorizacion = { "Bearer ${usuario.id}" }),
        onSesionInvalida = invalidar
    )

    private class ApiSimulada : SolicitudesApi, CatalogoApi {
        val servicio = ServicioCatalogoResponse("srv", "Soporte técnico", "Soporte", "Asistencia")
        val filtrosTecnico = mutableListOf<String?>()
        val filtrosConsultados = mutableListOf<FiltrosRemotos>()
        var solicitud: SolicitudResponse? = null
        var solicitudesAdicionales: List<SolicitudResponse> = emptyList()
        var error: Exception? = null
        var errorCatalogo: Exception? = null
        var escrituras = 0
        var bajas = 0
        var intentosDeAlta = 0
        var lecturasDetalle = 0
        var lecturasPorCodigo = 0
        var lecturasCatalogo = 0
        var lecturasDirectorio = 0
        var directorioDisponible = listOf(CLIENTE, TECNICO).map { UsuarioResponse(it.id, it.nombre, it.rol.name) }
        var bloqueoDetalle: CompletableDeferred<Unit>? = null

        override suspend fun listar(
            autorizacion: String, clienteId: String?, estado: String?, prioridad: String?, tecnicoId: String?
        ): List<SolicitudResponse> {
            val filtros = FiltrosRemotos(
                clienteId, estado?.let(EstadoRemoto::valueOf), prioridad?.let(PrioridadRemota::valueOf), tecnicoId
            )
            filtrosConsultados.add(filtros)
            error?.let { throw it }
            if (autorizacion == "Bearer ${TECNICO.id}") {
                filtrosTecnico.add(estado)
                assertNull(clienteId)
                assertNull(prioridad)
                assertNull(tecnicoId)
            }
            return (listOfNotNull(solicitud) + solicitudesAdicionales).filter { visible(it, autorizacion) && filtros.incluye(it) }
        }

        override suspend fun detalle(autorizacion: String, id: String): SolicitudResponse {
            lecturasDetalle++
            bloqueoDetalle?.await()
            error?.let { throw it }
            return solicitud?.takeIf { it.id == id && visible(it, autorizacion) } ?: throw errorHttp(404)
        }

        override suspend fun darDeBaja(autorizacion: String, id: String) {
            check(autorizacion == "Bearer ${ADMIN.id}")
            bajas++
            error?.let { throw it }
            check(solicitud?.id == id && solicitud?.estado == CANCELADA)
            solicitud = null
        }

        override suspend fun porCodigo(autorizacion: String, codigo: String): SolicitudResponse {
            lecturasPorCodigo++
            return solicitud?.takeIf { it.codigo == codigo && visible(it, autorizacion) } ?: throw errorHttp(404)
        }

        override suspend fun adjuntarEvidencia(
            autorizacion: String, id: String, evidenciaId: String, foto: MultipartBody.Part
        ): SolicitudResponse = error("La subida se prueba con Retrofit simulado en el emulador.")

        override suspend fun descargarEvidencia(autorizacion: String, id: String, evidenciaId: String): ResponseBody =
            error("La descarga se prueba con Retrofit simulado en el emulador.")

        override suspend fun servicios(autorizacion: String): List<ServicioCatalogoResponse> {
            lecturasCatalogo++
            errorCatalogo?.let { throw it }
            return listOf(servicio)
        }

        override suspend fun directorio(autorizacion: String): List<UsuarioResponse> {
            assertEquals("Bearer ${ADMIN.id}", autorizacion)
            lecturasDirectorio++
            return directorioDisponible
        }

        override suspend fun crear(autorizacion: String, entrada: CrearSolicitudRequest): SolicitudResponse {
            intentosDeAlta++
            assertEquals("Bearer ${CLIENTE.id}", autorizacion)
            val nueva = solicitudBase(RECIBIDA).copy(
                servicioId = entrada.servicioId, titulo = entrada.titulo, descripcion = entrada.descripcion,
                categoria = entrada.categoria
            )
            return guardar(nueva, "CREADA", autorizacion)
        }

        override suspend fun priorizar(autorizacion: String, id: String, entrada: PrioridadRequest): SolicitudResponse {
            assertEquals("Bearer ${ADMIN.id}", autorizacion)
            return guardar(detalle(autorizacion, id).copy(prioridad = entrada.prioridad), "PRIORIDAD", autorizacion)
        }

        override suspend fun asignar(autorizacion: String, id: String, entrada: AsignacionRequest): SolicitudResponse {
            assertEquals("Bearer ${ADMIN.id}", autorizacion)
            assertEquals(TECNICO.id, entrada.tecnicoId)
            return guardar(detalle(autorizacion, id).copy(estado = ASIGNADA, tecnicoId = entrada.tecnicoId),
                "ASIGNACION", autorizacion)
        }

        override suspend fun transicionar(
            autorizacion: String, id: String, entrada: TransicionRequest
        ): SolicitudResponse {
            val actual = detalle(autorizacion, id)
            val estado = when (entrada.accion) {
                AccionRemota.REVISAR -> EN_REVISION
                AccionRemota.INICIAR -> EN_PROCESO
                AccionRemota.RESOLVER -> RESUELTA
                AccionRemota.REABRIR -> EN_REVISION
                AccionRemota.CONFIRMAR -> CERRADA
                else -> error("Acción fuera del circuito simulado")
            }
            return guardar(actual.copy(
                estado = estado, categoria = entrada.categoria ?: actual.categoria,
                tecnicoId = if (entrada.accion == AccionRemota.REABRIR) null else actual.tecnicoId
            ), entrada.accion.name, autorizacion)
        }

        override suspend fun comentar(autorizacion: String, id: String, entrada: ComentarioRequest): SolicitudResponse {
            val actual = detalle(autorizacion, id)
            val comentario = ComentarioResponse("c1", TECNICO.id, entrada.texto, FECHA)
            return guardar(actual.copy(comentarios = actual.comentarios + comentario), "AVANCE", autorizacion)
        }

        fun solicitudBase(estado: EstadoRemoto, tecnicoId: String? = null) = SolicitudResponse(
            "sol-1", "SOL-1", CLIENTE.id, tecnicoId, servicio.id, "Equipo sin red", "Diagnóstico requerido",
            servicio.categoria, estado, PrioridadRemota.MEDIA, FECHA, FECHA, emptyList(), emptyList(), emptyList()
        )

        private fun visible(solicitud: SolicitudResponse, autorizacion: String) = when (autorizacion) {
            "Bearer ${ADMIN.id}" -> true
            "Bearer ${CLIENTE.id}" -> solicitud.clienteId == CLIENTE.id
            else -> solicitud.tecnicoId == TECNICO.id
        }

        private fun guardar(actual: SolicitudResponse, tipo: String, autorizacion: String): SolicitudResponse {
            error?.let { throw it }
            escrituras++
            val evento = EventoResponse(
                "e$escrituras", autorizacion.removePrefix("Bearer "), tipo, solicitud?.estado,
                actual.estado, null, FECHA
            )
            return actual.copy(historial = actual.historial + evento).also { solicitud = it }
        }
    }

    private companion object {
        val CLIENTE = UsuarioAutenticado("cliente-prueba", "Cliente", RolUsuario.CLIENTE)
        val ADMIN = UsuarioAutenticado("admin-prueba", "Admin", RolUsuario.ADMINISTRADOR)
        val TECNICO = UsuarioAutenticado("tecnico-prueba-782", "Técnico", RolUsuario.TECNICO)
        const val FECHA = "2026-11-23T10:00:00Z"
        fun errorHttp(codigo: Int) = HttpException(Response.error<Unit>(codigo, "".toResponseBody()))
    }
}
