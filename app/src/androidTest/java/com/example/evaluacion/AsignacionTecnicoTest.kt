package com.example.evaluacion

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EvidenciaResponse
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.qr.generarQrSeguimiento
import com.example.evaluacion.ui.solicitudremota.BorradorRemoto
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasScreen
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasViewModel
import com.example.evaluacion.ui.theme.EvaluacionTheme
import com.example.evaluacion.ui.usuarios.CuentasViewModel
import com.example.evaluacion.ui.usuarios.GestionUsuariosScreen
import com.example.evaluacion.ui.usuarios.VistaCuentas
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.UUID
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@RunWith(AndroidJUnit4::class)
class AsignacionTecnicoTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val almacen = ViewModelStore()
    private val api = ApiSimulada()
    private lateinit var viewModel: SolicitudesRemotasViewModel
    private lateinit var carpetaFotos: File

    @After
    fun liberar() {
        compose.runOnUiThread { almacen.clear() }
        if (::carpetaFotos.isInitialized) carpetaFotos.deleteRecursively()
    }

    @Test
    fun confirmaTecnicoPorDefectoUnaVezYActualizaDetalle() {
        val respuesta = CountDownLatch(1)
        api.esperaRespuesta = respuesta
        abrirAsignacion()

        confirmar().assertIsEnabled()
        compose.onNodeWithText("Técnico Demo").assertIsDisplayed()
        confirmar().performClick()
        try {
            enDialogo("Asignando…").assertIsNotEnabled()
            compose.waitUntil(5_000) { api.asignaciones.isNotEmpty() }
            compose.runOnIdle { viewModel.asignar("demo-tecnico") }
            assertEquals(listOf("demo-tecnico"), api.asignaciones.toList())
        } finally {
            respuesta.countDown()
        }

        comprobarAsignada("Técnico Demo")
    }

    @Test
    fun eligeDeLaListaYEnviaElIdElegido() {
        api.tecnicos = listOf(TECNICO_DEMO, UsuarioResponse("otro-tecnico", "Otro Técnico", "TECNICO"))
        abrirAsignacion()
        confirmar().assertIsNotEnabled()
        enDialogo("Técnico").performClick()
        compose.onNodeWithText("Otro Técnico · otro-tecnico").performClick()
        compose.onNodeWithText("Otro Técnico").assertIsDisplayed()
        confirmar().assertIsEnabled().performClick()

        comprobarAsignada("Otro Técnico")
        assertEquals(listOf("otro-tecnico"), api.asignaciones.toList())
    }

    @Test
    fun tecnicoRecienRegistradoApareceYSePuedeAsignar() {
        mostrarPantalla(abrirGestionUsuarios = true)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Técnico Demo · demo-tecnico")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crear técnico").performClick()
        val clave = "clave ficticia segura"
        listOf("Nombre de usuario" to "tecnico-nuevo", "Nombre" to "Técnico Nuevo",
            "Correo electrónico" to "tecnico@example.invalid", "Contraseña" to clave, "Confirmar contraseña" to clave)
            .forEach { (etiqueta, valor) ->
                compose.onNode(hasText(etiqueta) and hasSetTextAction()).performScrollTo().performTextInput(valor)
            }
        compose.onNodeWithText("Registrar técnico").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Técnico Nuevo · tecnico-nuevo")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Técnico registrado.").assertIsDisplayed()
        compose.onNodeWithText("Volver").performScrollTo().performClick()

        esperarLista()
        abrirDetalle()
        compose.onNodeWithText("Asignar técnico").performClick()
        enDialogo("Técnico").performClick()
        compose.onNodeWithText("Técnico Nuevo · tecnico-nuevo").performClick()
        confirmar().performClick()

        comprobarAsignada("Técnico Nuevo")
        assertEquals(listOf("tecnico-nuevo"), api.asignaciones.toList())
    }

    @Test
    fun cancelaConElTecnicoPorDefectoSinEnviar() {
        abrirAsignacion()
        confirmar().assertIsEnabled()
        enDialogo("Cancelar").performClick()

        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Técnico: Sin asignar").assertIsDisplayed()
        assertTrue(api.asignaciones.isEmpty())
    }

    @Test
    fun muestraElConflictoYPermiteComprobarEstadoAntesDeReintentar() {
        api.codigoAsignacion = 409
        abrirAsignacion()
        confirmar().performClick()

        compose.waitUntil(5_000) { viewModel.estado.value.error != null }
        enDialogo(CONFLICTO).assertIsDisplayed()
        assertEquals(listOf("demo-tecnico"), api.asignaciones.toList())
        enDialogo("Comprobar estado").assertIsEnabled().performClick()
        compose.waitUntil(5_000) { !viewModel.estado.value.detallePorComprobar && !viewModel.estado.value.cargando }
        enDialogo("Estado comprobado: En revisión").assertIsDisplayed()
        confirmar().assertIsEnabled()
        compose.onNodeWithText("Técnico Demo").assertIsDisplayed()
        enDialogo("Cancelar").performClick()
        assertEquals(1, api.asignaciones.size)
    }

    @Test
    fun informaLaFaltaDeConexionYPermiteSalirDelDialogo() {
        api.sinConexion = true
        abrirAsignacion()
        confirmar().performClick()

        compose.waitUntil(5_000) { viewModel.estado.value.error != null }
        enDialogo("No se recibió confirmación. Comprueba si se guardó antes de volver a enviar.")
            .assertIsDisplayed()
        enDialogo("Cancelar").assertIsEnabled().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Técnico: Sin asignar").assertIsDisplayed()
        assertEquals(1, api.asignaciones.size)
    }

    @Test
    fun actualizaAlEntrarVolverDeSegundoPlanoYRegresarAlListado() {
        mostrarPantalla()
        esperarLista()
        compose.onNodeWithText("Recargar").assertDoesNotExist()
        compose.onNodeWithText("Reintentar").assertDoesNotExist()
        assertEquals(1, api.lecturasLista.get())

        abrirDetalle()
        compose.onNodeWithText("Servicio: Soporte técnico").assertIsDisplayed()
        compose.onNodeWithText("Recargar").assertDoesNotExist()
        assertEquals(1, api.lecturasDetalle.get())

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        api.solicitud = api.solicitud.copy(estado = EstadoRemoto.ASIGNADA, tecnicoId = "demo-tecnico")
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.estado == EstadoRemoto.ASIGNADA }
        compose.onNodeWithText("Técnico: Técnico Demo").assertIsDisplayed()
        assertEquals(2, api.lecturasDetalle.get())
        assertEquals(1, api.lecturasCatalogo.get())

        api.solicitud = api.solicitud.copy(estado = EstadoRemoto.EN_PROCESO)
        compose.onNodeWithText("Volver").performClick()
        esperarLista()
        compose.onNodeWithText("En proceso · Prioridad Alta").assertIsDisplayed()
        assertEquals(2, api.lecturasLista.get())
    }

    @Test
    fun administradorVeResumenCompletoYFechaEnElDetalle() {
        mostrarPantalla()
        esperarLista()
        compose.onNodeWithText("Resumen general").assertIsDisplayed()
        compose.onNodeWithText("Todas las solicitudes · 1").assertIsDisplayed()
        compose.onNodeWithText("Cancelada").assertIsDisplayed()
        compose.onNodeWithText("Actualizar").performClick()
        esperarLista()
        assertEquals(2, api.lecturasLista.get())
        capturarEft("resumen-administrativo")

        abrirDetalle()
        compose.onNodeWithText("Última actualización:", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Compartir seguimiento").assertIsDisplayed()
        capturarEft("detalle-seguimiento")
    }

    @Test
    fun clienteNoVeElResumenAdministrativo() {
        mostrarPantalla(CLIENTE)
        esperarLista()
        compose.onNodeWithText("Solicitud de prueba").assertIsDisplayed()
        compose.onNodeWithText("Resumen general").assertDoesNotExist()
        compose.onNodeWithText("Actualizar").assertDoesNotExist()
    }

    @Test
    fun confirmaBajaDeCanceladaYElResumenSeActualiza() {
        api.solicitud = api.solicitud.copy(estado = EstadoRemoto.CANCELADA)
        mostrarPantalla()
        esperarLista()
        abrirDetalle()
        compose.onNodeWithText("Dar de baja").performScrollTo().performClick()
        assertEquals(0, api.bajas.get())
        enDialogo("La solicitud $CODIGO saldrá del listado. Se conservarán su historial y evidencias.")
            .assertIsDisplayed()
        capturarEft("baja-confirmacion-2b", dialogo = true)
        confirmar().performClick()
        esperarLista()
        assertEquals(1, api.bajas.get())
        compose.onNodeWithText("Solicitud dada de baja.").assertIsDisplayed()
        compose.onNodeWithText("Todas las solicitudes · 0").assertIsDisplayed()
        compose.onNodeWithText("Solicitud de prueba").assertDoesNotExist()
    }

    @Test
    fun administradorVeYFiltraLasSolicitudesAtrasadas() {
        api.solicitud = api.solicitud.copy(fechaCreacion = "2000-01-01T00:00:00Z")
        mostrarPantalla()
        esperarLista()
        compose.onNodeWithText("Atrasadas: 1").assertIsDisplayed()
        compose.onNodeWithText("Atrasada").assertIsDisplayed()
        compose.onNodeWithText("Filtros", substring = false).performClick()
        enDialogo("Solo atrasadas").performScrollTo().performClick()
        enDialogo("Aplicar filtros").performClick()
        esperarLista()
        compose.onNodeWithText("Filtros del listado: Solo atrasadas").assertIsDisplayed()
        compose.onNodeWithText("Solicitud de prueba").assertIsDisplayed()
        capturarEft("atrasadas-2b")
    }

    @Test
    fun muestraReintentarSoloTrasAgotarLosIntentosDeLectura() {
        api.sinConexionLista = true
        mostrarPantalla()
        compose.waitUntil(5_000) { viewModel.estado.value.error != null && !viewModel.estado.value.cargando }
        assertEquals(2, api.lecturasLista.get())
        compose.onNodeWithText("No se pudo conectar con el backend. Comprueba que el servicio esté disponible.")
            .assertIsDisplayed()
        compose.onNodeWithText("Recargar").assertDoesNotExist()

        api.sinConexionLista = false
        compose.onNodeWithText("Reintentar").assertIsEnabled().performClick()
        esperarLista()
        compose.onNodeWithText("Solicitud de prueba").assertIsDisplayed()
        compose.onNodeWithText("Reintentar").assertDoesNotExist()
        assertEquals(3, api.lecturasLista.get())
    }

    @Test
    fun revisionOfreceCategoriasDelProyectoYRespetaElValorGuardado() {
        api.solicitud = api.solicitud.copy(estado = EstadoRemoto.RECIBIDA, categoria = "Soporte anterior")
        mostrarPantalla()
        esperarLista()
        abrirDetalle()
        compose.onNodeWithText("Revisar y clasificar").performClick()
        enDialogo("Soporte anterior").assertIsDisplayed()
        enDialogo("Categoría").performClick()
        compose.onNodeWithText("Incidente técnico").performClick()
        enDialogo("Incidente técnico").assertIsDisplayed()
        enDialogo("Volver").performClick()
        compose.onNodeWithText("Categoría: Soporte anterior").assertIsDisplayed()
    }

    @Test
    fun qrRemotoAbreElDetalleDevueltoPorCodigo() {
        val leido = leerQrConMlKit(generarQrSeguimiento(CODIGO))
        assertEquals(CODIGO, leido)
        mostrarPantalla(codigoEscaneado = leido)
        esperarLista()
        consultarCodigoEscaneado()
        compose.waitUntil(5_000) {
            val estado = viewModel.estado.value
            estado.detalle?.codigo == CODIGO && !estado.cargando
        }
        compose.onNodeWithText("Código: $CODIGO").assertIsDisplayed()
        compose.onNodeWithText("Compartir seguimiento").assertIsDisplayed()
        assertEquals(listOf("Bearer ${ADMIN.id}"), api.qrAutorizaciones)
        assertEquals(0, api.lecturasDetalle.get())
        comprobarDialogoQr(CODIGO)
    }

    @Test
    fun clientePuedeMostrarQrConElCodigoDeUnaSolicitudRecienCreada() {
        mostrarPantalla(CLIENTE)
        esperarLista()
        compose.onNodeWithText("Crear solicitud").performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.catalogo.isNotEmpty() && !viewModel.estado.value.cargando }
        compose.runOnIdle {
            viewModel.cambiarBorrador(BorradorRemoto("Solicitud nueva", "Descripción de la solicitud", "srv-prueba"))
            viewModel.crear()
        }
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.codigo == CODIGO_NUEVO }
        comprobarDialogoQr(CODIGO_NUEVO)
    }

    @Test
    fun qrAjenoMantieneElLectorYNoAbreUnDetalle() {
        api.qrAjeno = true
        mostrarPantalla(CLIENTE)
        esperarLista()
        consultarCodigoEscaneado()
        compose.waitUntil(5_000) { viewModel.estado.value.error != null }
        compose.onNodeWithText("La solicitud no existe o ya no está disponible para tu perfil.").assertIsDisplayed()
        compose.onNodeWithText("Detalle de solicitud").assertDoesNotExist()
    }

    @Test
    fun qrDesconocidoMuestraErrorYPermiteEscanearOtro() {
        mostrarPantalla(CLIENTE, codigoEscaneado = CODIGO_NUEVO)
        esperarLista()
        consultarCodigoEscaneado()
        compose.waitUntil(5_000) { viewModel.estado.value.error != null }
        compose.onNodeWithText("La solicitud no existe o ya no está disponible para tu perfil.").assertIsDisplayed()
        compose.onNodeWithText("Escanear otro código").assertIsEnabled()
        compose.onNodeWithText("Detalle de solicitud").assertDoesNotExist()
    }

    private fun comprobarDialogoQr(codigo: String) {
        compose.onNodeWithText("Mostrar QR").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        enDialogo("Código QR").assertIsDisplayed()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("QR de seguimiento").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("QR de seguimiento").assertIsDisplayed()
        enDialogo(codigo).assertIsDisplayed()
        enDialogo("Compartir QR").assertIsEnabled()
        enDialogo("Cerrar").performClick()
    }

    @Test
    fun tecnicoAdjuntaYRecuperaFotoSinUsarArchivoLocalComoRespuesta() {
        api.solicitud = api.solicitud.copy(estado = EstadoRemoto.EN_PROCESO, tecnicoId = TECNICO.id)
        mostrarPantalla(TECNICO)
        esperarLista()
        abrirDetalle()
        val archivo = simularCaptura()
        compose.onNodeWithText("Subir foto").performScrollTo().performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.evidencias?.size == 1 }
        assertEquals(TECNICO.id, viewModel.estado.value.detalle?.evidencias?.single()?.autorId)
        assertTrue(!archivo.exists())
        compose.onNodeWithText("Ver foto.jpg").performScrollTo().performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.fotoConsultada != null }
        assertTrue(requireNotNull(viewModel.estado.value.fotoConsultada).contenido.contentEquals(api.fotoRecibida))
    }

    @Test
    fun clienteConservaFotoYReintentaConElMismoIdentificadorDespuesDeComprobar() {
        api.fallarPrimeraFoto = true
        mostrarPantalla(CLIENTE)
        esperarLista()
        abrirDetalle()
        val archivo = simularCaptura()
        compose.onNodeWithText("Subir foto").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            viewModel.estado.value.detallePorComprobar && !viewModel.estado.value.cargando
        }
        assertTrue(archivo.isFile)
        assertEquals(1, api.subidas.size)
        compose.onNodeWithText("Subir foto").assertIsNotEnabled()
        compose.onNodeWithText("Comprobar estado").performClick()
        compose.waitUntil(5_000) {
            !viewModel.estado.value.detallePorComprobar && !viewModel.estado.value.cargando
        }
        assertTrue(archivo.isFile)
        compose.onNodeWithText("Subir foto").performScrollTo().performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.evidencias?.size == 1 }
        assertEquals(2, api.subidas.size)
        assertEquals(1, api.subidas.distinct().size)
        assertTrue(!archivo.exists())
    }

    @Test
    fun clienteCompruebaFotoYaGuardadaSiSePierdeLaRespuesta() {
        api.perderRespuestaFoto = true
        mostrarPantalla(CLIENTE)
        esperarLista()
        abrirDetalle()
        val archivo = simularCaptura()
        compose.onNodeWithText("Subir foto").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            viewModel.estado.value.detallePorComprobar && !viewModel.estado.value.cargando
        }
        assertTrue(archivo.isFile)
        compose.onNodeWithText("Comprobar estado").performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.evidencias?.size == 1 }
        assertEquals(1, api.subidas.size)
        assertTrue(!archivo.exists())
        compose.onNodeWithText("Subir foto").assertDoesNotExist()
    }

    private fun consultarCodigoEscaneado() {
        val instrumentacion = InstrumentationRegistry.getInstrumentation()
        instrumentacion.uiAutomation.grantRuntimePermission(
            instrumentacion.targetContext.packageName, Manifest.permission.CAMERA
        )
        compose.onNodeWithText("Consultar por QR").performClick()
        compose.onNodeWithText("Escanear código QR").performClick()
        compose.onNodeWithText("Consultar solicitud").performClick()
    }

    private fun simularCaptura(): File = compose.runOnIdle {
        val archivo = requireNotNull(viewModel.prepararFoto())
        val imagen = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        archivo.outputStream().use { assertTrue(imagen.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
        imagen.recycle()
        api.fotoRecibida = archivo.readBytes()
        viewModel.completarFoto(exito = true)
        archivo
    }

    private fun confirmar() = enDialogo("Confirmar")

    private fun enDialogo(texto: String) = compose.onNode(hasAnyAncestor(isDialog()) and hasText(texto))

    private fun comprobarAsignada(nombre: String) {
        compose.waitUntil(5_000) { viewModel.estado.value.detalle?.estado == EstadoRemoto.ASIGNADA }
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Asignada · Prioridad Alta").assertIsDisplayed()
        compose.onNodeWithText("Técnico: $nombre").assertIsDisplayed()
        compose.onNodeWithText("Técnico asignado.").assertIsDisplayed()
    }

    private fun abrirAsignacion() {
        mostrarPantalla()
        esperarLista()
        abrirDetalle()
        compose.onNodeWithText("Asignar técnico").performClick()
    }

    private fun mostrarPantalla(
        usuario: UsuarioAutenticado = ADMIN, codigoEscaneado: String = " ${CODIGO.lowercase()} ",
        abrirGestionUsuarios: Boolean = false
    ) {
        carpetaFotos = File(compose.activity.cacheDir, "evidencias-test-${UUID.randomUUID()}")
        val retrofit = Retrofit.Builder()
            .baseUrl("https://solicitudes.invalid/")
            .client(OkHttpClient.Builder().addInterceptor(api).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val repository = SolicitudesRemotasRepository(
            retrofit.create(SolicitudesApi::class.java),
            retrofit.create(CatalogoApi::class.java),
            autorizacion = { "Bearer ${usuario.id}" }
        )
        val factory = viewModelFactory {
            initializer {
                SolicitudesRemotasViewModel(usuario, repository, carpetaFotos) { error("Sesión ficticia rechazada.") }
            }
        }
        fun abrirSolicitudes() {
            viewModel = ViewModelProvider.create(almacen, factory)[SolicitudesRemotasViewModel::class]
        }
        val gestionFactory = viewModelFactory {
            initializer {
                CuentasViewModel(VistaCuentas.TECNICOS,
                    CuentasRepository(retrofit.create(UsuariosApi::class.java), permisoRed = { true }) { "Bearer ${usuario.id}" })
            }
        }
        val gestion = compose.runOnUiThread {
            if (abrirGestionUsuarios) ViewModelProvider.create(almacen, gestionFactory)[CuentasViewModel::class]
            else { abrirSolicitudes(); null }
        }
        compose.setContent {
            EvaluacionTheme {
                var gestiona by remember { mutableStateOf(gestion != null) }
                if (gestiona) {
                    GestionUsuariosScreen(requireNotNull(gestion)) { abrirSolicitudes(); gestiona = false }
                } else {
                    SolicitudesRemotasScreen(
                        viewModel,
                        lectorQr = { recibido -> LaunchedEffect(Unit) { recibido(codigoEscaneado) } },
                        onSalir = {}
                    )
                }
            }
        }
    }

    private fun esperarLista() {
        compose.waitUntil(5_000) {
            val estado = viewModel.estado.value
            !estado.cargando && (viewModel.usuario.rol != RolUsuario.ADMINISTRADOR || estado.directorio != null)
        }
    }

    private fun abrirDetalle() {
        compose.onNodeWithText("Solicitud de prueba").performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.detalle != null && !viewModel.estado.value.cargando }
    }

    private fun capturarEft(nombre: String, dialogo: Boolean = false) {
        if (InstrumentationRegistry.getArguments().getString("capturarEft") != "true") return
        val imagen = if (dialogo) {
            checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        } else compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "$nombre.png").outputStream().use { salida ->
            check(imagen.compress(Bitmap.CompressFormat.PNG, 100, salida))
        }
    }

    private class ApiSimulada : Interceptor {
        val asignaciones = CopyOnWriteArrayList<String>()
        val lecturasLista = AtomicInteger()
        val lecturasDetalle = AtomicInteger()
        val lecturasCatalogo = AtomicInteger()
        val bajas = AtomicInteger()
        val qrAutorizaciones = CopyOnWriteArrayList<String>()
        val subidas = CopyOnWriteArrayList<String>()
        var qrAjeno = false
        var fallarPrimeraFoto = false
        var perderRespuestaFoto = false
        @Volatile var fotoRecibida = byteArrayOf()
        @Volatile var tecnicos = listOf(TECNICO_DEMO)
        var esperaRespuesta: CountDownLatch? = null
        var codigoAsignacion = 200
        var sinConexion = false
        @Volatile var sinConexionLista = false
        private val gson = Gson()
        @Volatile var solicitud = SolicitudResponse(
            ID, CODIGO, CLIENTE.id, null, "srv-prueba", "Solicitud de prueba",
            "Descripción", "Soporte", EstadoRemoto.EN_REVISION, PrioridadRemota.ALTA,
            "2026-11-23T10:00:00Z", "2026-11-23T10:00:00Z", emptyList(), emptyList(), emptyList()
        )

        override fun intercept(chain: Interceptor.Chain): Response {
            val peticion = chain.request()
            var codigo = 200
            val contenido = when (peticion.method to peticion.url.encodedPath) {
                "GET" to "/api/v1/usuarios" -> tecnicos
                "POST" to "/api/v1/usuarios/tecnicos" -> {
                    assertEquals("Bearer ${ADMIN.id}", peticion.header("Authorization"))
                    val buffer = Buffer()
                    requireNotNull(peticion.body).writeTo(buffer)
                    val datos = JsonParser.parseString(buffer.readUtf8()).asJsonObject
                    assertEquals(setOf("usuarioId", "nombre", "correo", "contrasena"), datos.keySet())
                    val nuevo = UsuarioResponse(datos["usuarioId"].asString, datos["nombre"].asString, "TECNICO")
                    tecnicos += nuevo
                    codigo = 201
                    nuevo
                }
                "GET" to "/api/v1/servicios" -> {
                    lecturasCatalogo.incrementAndGet()
                    listOf(ServicioCatalogoResponse("srv-prueba", "Soporte técnico", "Soporte", "Prueba"))
                }
                "GET" to "/api/v1/solicitudes" -> {
                    lecturasLista.incrementAndGet()
                    if (sinConexionLista) throw IOException("Listado sin conexión en la prueba.")
                    if (qrAjeno || bajas.get() > 0) emptyList() else listOf(solicitud)
                }
                "GET" to "/api/v1/solicitudes/por-codigo/$CODIGO" -> {
                    qrAutorizaciones += requireNotNull(peticion.header("Authorization"))
                    if (qrAjeno) codigo = 404
                    if (qrAjeno) emptyMap<String, String>() else solicitud
                }
                "GET" to "/api/v1/solicitudes/por-codigo/$CODIGO_NUEVO" -> {
                    codigo = 404
                    emptyMap<String, String>()
                }
                "POST" to "/api/v1/solicitudes" -> {
                    codigo = 201
                    solicitud.copy(id = "sol-nueva", codigo = CODIGO_NUEVO, estado = EstadoRemoto.RECIBIDA)
                }
                "GET" to "/api/v1/solicitudes/$ID" -> {
                    lecturasDetalle.incrementAndGet()
                    solicitud
                }
                "DELETE" to "/api/v1/solicitudes/$ID" -> {
                    assertEquals("Bearer ${ADMIN.id}", peticion.header("Authorization"))
                    assertEquals(EstadoRemoto.CANCELADA, solicitud.estado)
                    bajas.incrementAndGet()
                    return Response.Builder().request(peticion).protocol(Protocol.HTTP_1_1)
                        .code(204).message("Baja simulada").body("".toResponseBody()).build()
                }
                "POST" to "/api/v1/solicitudes/$ID/evidencias" -> {
                    val clave = requireNotNull(peticion.header("Idempotency-Key"))
                    subidas += clave
                    val cuerpo = Buffer()
                    requireNotNull(peticion.body).writeTo(cuerpo)
                    assertTrue(cuerpo.readUtf8().contains("name=\"foto\""))
                    if (fallarPrimeraFoto && subidas.size == 1) throw IOException("Subida interrumpida.")
                    if (solicitud.evidencias.none { it.id == clave }) {
                        val autor = peticion.header("Authorization")?.removePrefix("Bearer ")
                        solicitud = solicitud.copy(
                            evidencias = solicitud.evidencias +
                                EvidenciaResponse(clave, autor, "foto.jpg", "image/jpeg", checkNotNull(solicitud.fechaCreacion))
                        )
                    }
                    if (perderRespuestaFoto && subidas.size == 1) throw IOException("Respuesta de subida perdida.")
                    solicitud
                }
                "PUT" to "/api/v1/solicitudes/$ID/asignacion" -> {
                    val buffer = Buffer()
                    requireNotNull(peticion.body).writeTo(buffer)
                    val entrada = JsonParser.parseString(buffer.readUtf8()).asJsonObject
                    assertEquals(setOf("tecnicoId"), entrada.keySet())
                    val tecnicoId = entrada["tecnicoId"].asString
                    asignaciones += tecnicoId
                    esperaRespuesta?.let { check(it.await(15, TimeUnit.SECONDS)) }
                    if (sinConexion) throw IOException("Conexión interrumpida en la prueba.")
                    codigo = codigoAsignacion
                    if (codigo == 200) {
                        solicitud = solicitud.copy(tecnicoId = tecnicoId, estado = EstadoRemoto.ASIGNADA)
                        solicitud
                    } else {
                        mapOf("detail" to CONFLICTO)
                    }
                }
                else -> {
                    val foto = solicitud.evidencias.singleOrNull()
                    if (foto != null && peticion.method == "GET" &&
                        peticion.url.encodedPath == "/api/v1/solicitudes/$ID/evidencias/${foto.id}"
                    ) {
                        return Response.Builder().request(peticion).protocol(Protocol.HTTP_1_1).code(200)
                            .message("Foto simulada").body(fotoRecibida.toResponseBody("image/jpeg".toMediaType())).build()
                    }
                    error("Petición inesperada en la prueba.")
                }
            }
            return Response.Builder().request(peticion).protocol(Protocol.HTTP_1_1).code(codigo)
                .message("Respuesta simulada")
                .body(gson.toJson(contenido).toResponseBody("application/json".toMediaType())).build()
        }
    }

    private companion object {
        const val ID = "sol-3c"
        const val CODIGO = "SOL-0123456789ABCDEF01234567"
        const val CODIGO_NUEVO = "SOL-ABCDEFABCDEFABCDEFABCDEF"
        const val CONFLICTO = "La solicitud cambió en el servidor simulado."
        val ADMIN = UsuarioAutenticado("admin-prueba", "Admin de prueba", RolUsuario.ADMINISTRADOR)
        val CLIENTE = UsuarioAutenticado("cliente-prueba", "Cliente de prueba", RolUsuario.CLIENTE)
        val TECNICO = UsuarioAutenticado("demo-tecnico", "Técnico de prueba", RolUsuario.TECNICO)
        val TECNICO_DEMO = UsuarioResponse("demo-tecnico", "Técnico Demo", "TECNICO")
    }
}
