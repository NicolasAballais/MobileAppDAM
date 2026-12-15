package com.example.evaluacion

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.auth.AlmacenSesion
import com.example.evaluacion.data.auth.SesionGuardada
import com.example.evaluacion.data.local.AlmacenSolicitudesLocales
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.ui.navigation.AppNavigation
import com.example.evaluacion.ui.theme.EvaluacionTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.UUID
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var nav: NavHostController

    @Test
    fun muestraCargaEnRutaProtegidaYRedirigeAlLoginCuandoNoHaySesion() {
        val restauracion = CountDownLatch(1)
        try {
            mostrarApp {
                check(restauracion.await(20, TimeUnit.SECONDS))
                null
            }
            compose.runOnIdle { nav.navigate("mi_perfil") }

            compose.onNodeWithText("Comprobando sesión…").assertIsDisplayed()
            compose.onNodeWithText("Mi perfil").assertDoesNotExist()

            restauracion.countDown()
            esperarRuta("login")
            compose.onNodeWithText("Ingresar").assertIsDisplayed()

            // Cambia la ruta sin cambiar la sesión. El destino protegido vuelve a quedar fuera de la pila.
            compose.runOnIdle { nav.navigate("mi_perfil") }
            esperarRuta("login")
            compose.runOnIdle { assertNull(nav.previousBackStackEntry) }
        } finally {
            restauracion.countDown()
        }
    }

    @Test
    fun vuelveDesdePerfilQrYFormularioSinPerderLaSesion() {
        val sesion = SesionGuardada("x".repeat(43), System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5))
        mostrarApp { sesion }
        esperarRuta("menu")

        // El usuario sigue siendo Cliente, incluso si se intenta navegar directamente a una ruta de Administrador.
        compose.runOnIdle { nav.navigate("gestionar_usuarios") }
        esperarRuta("menu")
        compose.onNodeWithText("Menú principal").assertIsDisplayed()

        compose.runOnIdle { nav.navigate("emitir_recuperacion") }
        esperarRuta("menu")
        compose.onNodeWithText("Generar código de recuperación").assertDoesNotExist()

        compose.onNodeWithText("Mi perfil").performClick()
        esperarRuta("mi_perfil")
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        esperarRuta("mi_perfil")
        compose.onNodeWithText("Mi perfil").assertIsDisplayed()
        val volver = requireNotNull(compose.onNodeWithText("Volver").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action)
        compose.runOnIdle {
            volver()
            volver()
            assertEquals("menu", nav.currentDestination?.route)
        }

        compose.onNodeWithText("Consultar solicitud local por QR (Room)").performClick()
        compose.onNodeWithText("Consultar solicitud por QR").assertIsDisplayed()
        compose.onNodeWithText("Volver").performClick()
        esperarRuta("menu")

        compose.onNodeWithText("Solicitudes locales (Room) — Demostración").performClick()
        compose.onNodeWithContentDescription("Nueva solicitud").performClick()
        esperarRuta("solicitud_form/{solicitudId}")
        compose.onNodeWithText("Volver").performClick()
        esperarRuta("solicitudes")
        compose.onNodeWithContentDescription("Volver al menú principal").performClick()
        esperarRuta("menu")
        compose.onNodeWithText("Cliente de prueba · Cliente").assertIsDisplayed()
    }

    @Test
    fun clienteSoloVeSuBaseRoomAlEntrarDesdeElMenu() {
        val sufijo = UUID.randomUUID().toString().take(6)
        val propio = "Solicitud propia $sufijo"
        val ajeno = "Otro cliente $sufijo"
        val demo = "Registro demo $sufijo"
        val origen = BuildConfig.USUARIOS_BASE_URL
        val contexto = compose.activity.applicationContext
        runBlocking {
            listOf(AlmacenSolicitudesLocales.cuenta(origen, "cliente-prueba") to propio,
                AlmacenSolicitudesLocales.cuenta(origen, "otro-cliente") to ajeno,
                AlmacenSolicitudesLocales.demo to demo).forEach { (almacen, titulo) ->
                AppDatabase.getDatabase(contexto, almacen).solicitudDao().insertar(SolicitudEntity(
                    codigo = "SOL-1234ABCD", titulo = titulo, descripcion = "Prueba", categoria = "Consulta",
                    servicio = "Prueba", fechaCreacion = System.currentTimeMillis()))
            }
        }
        val sesion = SesionGuardada("x".repeat(43), System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5))
        mostrarApp { sesion }
        esperarRuta("menu")
        compose.onNodeWithText("Solicitudes locales (Room) — Demostración").performClick()
        esperarRuta("solicitudes")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(propio)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(propio).assertIsDisplayed()
        compose.onNodeWithText(ajeno).assertDoesNotExist()
        compose.onNodeWithText(demo).assertDoesNotExist()
    }

    private fun mostrarApp(leerSesion: () -> SesionGuardada?) {
        val api = Retrofit.Builder().baseUrl("https://usuarios.invalid/")
            .client(OkHttpClient.Builder().addInterceptor { cadena ->
                val peticion = cadena.request()
                check(peticion.method == "GET" && peticion.url.encodedPath == "/api/v1/usuarios/me")
                Response.Builder().request(peticion).protocol(Protocol.HTTP_1_1).code(200).message("Simulado")
                    .body("""{"id":"cliente-prueba","nombre":"Cliente de prueba","rol":"CLIENTE"}""".toResponseBody())
                    .build()
            }.build())
            .addConverterFactory(GsonConverterFactory.create()).build().create(UsuariosApi::class.java)
        val autenticacion = AutenticacionRepository(api, object : AlmacenSesion {
            override fun leer() = leerSesion()
            override fun guardar(sesion: SesionGuardada) = error("La prueba solo restaura la sesión simulada.")
            override fun borrar() = error("La prueba solo restaura la sesión simulada.")
        })
        compose.setContent {
            EvaluacionTheme {
                nav = rememberNavController()
                AppNavigation(autenticacion, nav, cuentasApi = api)
            }
        }
    }

    private fun esperarRuta(ruta: String) {
        compose.waitUntil(5_000) { compose.runOnUiThread { nav.currentDestination?.route == ruta } }
    }
}
