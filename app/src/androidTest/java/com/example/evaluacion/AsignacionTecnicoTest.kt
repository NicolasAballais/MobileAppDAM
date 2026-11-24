package com.example.evaluacion

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasScreen
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasViewModel
import com.example.evaluacion.ui.theme.EvaluacionTheme
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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

    @After
    fun liberar() {
        compose.runOnUiThread { almacen.clear() }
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

    private fun mostrarPantalla() {
        val retrofit = Retrofit.Builder()
            .baseUrl("https://solicitudes.invalid/")
            .client(OkHttpClient.Builder().addInterceptor(api).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val repository = SolicitudesRemotasRepository(
            retrofit.create(SolicitudesApi::class.java),
            retrofit.create(CatalogoApi::class.java),
            autorizacion = { "Bearer sesion-ficticia" }
        )
        val factory = viewModelFactory {
            initializer {
                SolicitudesRemotasViewModel(ADMIN, repository) { error("Sesión ficticia rechazada.") }
            }
        }
        compose.runOnUiThread {
            viewModel = ViewModelProvider.create(almacen, factory)[SolicitudesRemotasViewModel::class]
        }
        compose.setContent {
            EvaluacionTheme {
                SolicitudesRemotasScreen(viewModel, onSalir = {})
            }
        }
    }

    private fun esperarLista() {
        compose.waitUntil(5_000) { viewModel.estado.value.directorio != null && !viewModel.estado.value.cargando }
    }

    private fun abrirDetalle() {
        compose.onNodeWithText("Solicitud de prueba").performClick()
        compose.waitUntil(5_000) { viewModel.estado.value.detalle != null && !viewModel.estado.value.cargando }
    }

    private class ApiSimulada : Interceptor {
        val asignaciones = CopyOnWriteArrayList<String>()
        val lecturasLista = AtomicInteger()
        val lecturasDetalle = AtomicInteger()
        val lecturasCatalogo = AtomicInteger()
        var tecnicos = listOf(TECNICO_DEMO)
        var esperaRespuesta: CountDownLatch? = null
        var codigoAsignacion = 200
        var sinConexion = false
        @Volatile var sinConexionLista = false
        private val gson = Gson()
        @Volatile var solicitud = SolicitudResponse(
            ID, "SOL-PRUEBA-3C", "cliente-prueba", null, "srv-prueba", "Solicitud de prueba",
            "Descripción", "Soporte", EstadoRemoto.EN_REVISION, PrioridadRemota.ALTA,
            "2026-11-23T10:00:00Z", "2026-11-23T10:00:00Z", emptyList(), emptyList(), emptyList()
        )

        override fun intercept(chain: Interceptor.Chain): Response {
            val peticion = chain.request()
            var codigo = 200
            val contenido = when (peticion.method to peticion.url.encodedPath) {
                "GET" to "/api/v1/usuarios" -> tecnicos
                "GET" to "/api/v1/servicios" -> {
                    lecturasCatalogo.incrementAndGet()
                    listOf(ServicioCatalogoResponse("srv-prueba", "Soporte técnico", "Soporte", "Prueba"))
                }
                "GET" to "/api/v1/solicitudes" -> {
                    lecturasLista.incrementAndGet()
                    if (sinConexionLista) throw IOException("Listado sin conexión en la prueba.")
                    listOf(solicitud)
                }
                "GET" to "/api/v1/solicitudes/$ID" -> {
                    lecturasDetalle.incrementAndGet()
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
                else -> error("Petición inesperada en la prueba.")
            }
            return Response.Builder().request(peticion).protocol(Protocol.HTTP_1_1).code(codigo)
                .message("Respuesta simulada")
                .body(gson.toJson(contenido).toResponseBody("application/json".toMediaType())).build()
        }
    }

    private companion object {
        const val ID = "sol-3c"
        const val CONFLICTO = "La solicitud cambió en el servidor simulado."
        val ADMIN = UsuarioAutenticado("admin-prueba", "Admin de prueba", RolUsuario.ADMINISTRADOR)
        val TECNICO_DEMO = UsuarioResponse("demo-tecnico", "Técnico Demo", "TECNICO")
    }
}
