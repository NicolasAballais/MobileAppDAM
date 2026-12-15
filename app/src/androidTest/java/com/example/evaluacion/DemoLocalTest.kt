package com.example.evaluacion

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.evaluacion.data.auth.AlmacenSesion
import com.example.evaluacion.data.auth.SesionGuardada
import com.example.evaluacion.data.local.AlmacenSolicitudesLocales
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.ui.navigation.AppNavigation
import com.example.evaluacion.ui.theme.EvaluacionTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoLocalTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun demoSinApiHaceCrudVuelveAlLoginYNoAbreElFlujoRemoto() {
        val contexto = compose.activity.applicationContext
        val sufijo = UUID.randomUUID().toString().take(6)
        val titulo = "Demo ficticia $sufijo"
        val editado = "Demo editada $sufijo"
        val tituloLegado = "Legado privado $sufijo"
        val tituloCuenta = "Cuenta ficticia $sufijo"
        val cuenta = AlmacenSolicitudesLocales.cuenta(BuildConfig.USUARIOS_BASE_URL, "cliente-prueba")
        conBaseLegada { legado ->
            legado.solicitudDao().insertar(ficticia(tituloLegado))
            AppDatabase.getDatabase(contexto, cuenta).solicitudDao().insertar(ficticia(tituloCuenta))
        }
        val autenticacion = AutenticacionRepository(null, SinSesion)
        lateinit var nav: NavHostController
        compose.setContent {
            EvaluacionTheme {
                nav = rememberNavController()
                AppNavigation(autenticacion, nav, cuentasApi = null)
            }
        }

        compose.onNodeWithText("Demostración local sin conexión").performClick()
        compose.onNodeWithText("Demostración local").assertIsDisplayed()
        compose.onNodeWithText(tituloLegado).assertDoesNotExist()
        compose.onNodeWithText(tituloCuenta).assertDoesNotExist()
        compose.onNodeWithContentDescription("Nueva solicitud").performClick()
        campo("Título").performTextInput(titulo)
        campo("Descripción").performTextInput("Descripción ficticia")
        compose.onNodeWithText("Categoría").performScrollTo().performClick()
        compose.onNodeWithText("Desarrollo web").performClick()
        campo("Servicio relacionado").performTextInput("Servicio de prueba")
        compose.onNodeWithText("Guardar solicitud").performClick()
        esperarTexto(titulo)
        capturar()

        compose.onNodeWithContentDescription("Volver al inicio de sesión").performClick()
        compose.onNodeWithText("Ingresar").assertIsDisplayed()
        compose.onNodeWithText("Demostración local sin conexión").performClick()
        esperarTexto(titulo)
        compose.onNodeWithText(titulo).performClick()
        compose.onNodeWithText("Editar solicitud", substring = true).performClick()
        campo("Título").performTextReplacement(editado)
        compose.onNodeWithText("Guardar cambios").performClick()
        esperarTexto(editado)
        compose.onNodeWithText(editado).performClick()
        compose.onNodeWithText("Eliminar solicitud", substring = true).performClick()
        compose.onNodeWithText("Eliminar solicitud").assertIsDisplayed()
        compose.onNodeWithText("  Eliminar").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(editado)).fetchSemanticsNodes().isEmpty() }

        compose.runOnIdle { nav.navigate("solicitudes_remotas") }
        esperarTexto("Ingresar")
        compose.runOnIdle { assertEquals("login", nav.currentDestination?.route) }
        assertEquals(null, runBlocking { autenticacion.restaurar() })
        conBaseLegada { legado ->
            assertTrue(legado.solicitudDao().obtenerTodas().first().any { it.titulo == tituloLegado })
        }
        val cuentaGuardada = runBlocking { AppDatabase.getDatabase(contexto, cuenta).solicitudDao().obtenerTodas().first() }
        assertTrue(cuentaGuardada.any { it.titulo == tituloCuenta })
        assertFalse(cuentaGuardada.any { it.titulo == editado || it.titulo == titulo })
    }

    @Test
    fun datosDeUnaCuentaPersistenAlReabrirRoomYSiguenFueraDeLaOtraCuenta() = runBlocking {
        val contexto = compose.activity.applicationContext
        val usuario = UUID.randomUUID().toString()
        val primera = AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", usuario)
        val segunda = AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", "otro-$usuario")
        val entrada = ficticia("Registro de $usuario")
        val abierta = Room.databaseBuilder(contexto, AppDatabase::class.java, primera.nombreBase).build()
        try {
            abierta.solicitudDao().insertar(entrada)
        } finally {
            abierta.close()
        }
        val reabierta = AppDatabase.getDatabase(contexto, primera).solicitudDao().obtenerTodas().first()
        assertEquals(entrada.titulo, reabierta.single().titulo)
        assertTrue(AppDatabase.getDatabase(contexto, segunda).solicitudDao().obtenerTodas().first().isEmpty())
        assertFalse(AppDatabase.getDatabase(contexto, AlmacenSolicitudesLocales.demo).solicitudDao()
            .obtenerTodas().first().any { it.titulo == entrada.titulo })
        assertEquals(3, setOf(primera.carpetaEvidencias(contexto), segunda.carpetaEvidencias(contexto),
            AlmacenSolicitudesLocales.demo.carpetaEvidencias(contexto)).size)
    }

    private fun campo(texto: String) = compose.onNode(hasSetTextAction() and hasText(texto)).performScrollTo()

    private fun esperarTexto(texto: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ficticia(titulo: String) = SolicitudEntity(codigo = "SOL-1234ABCD", titulo = titulo,
        descripcion = "Datos ficticios", categoria = "Desarrollo web", servicio = "Prueba", fechaCreacion = 1)

    private fun conBaseLegada(operacion: suspend (AppDatabase) -> Unit) = runBlocking {
        val base = Room.databaseBuilder(compose.activity.applicationContext, AppDatabase::class.java,
            "solicitudes_database").build()
        try {
            operacion(base)
        } finally {
            base.close()
        }
    }

    private fun capturar() {
        if (InstrumentationRegistry.getArguments().getString("capturarEft") != "true") return
        val imagen = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "demo-local-2b.png").outputStream().use {
            check(imagen.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private object SinSesion : AlmacenSesion {
        override fun leer(): SesionGuardada? = null
        override fun guardar(sesion: SesionGuardada) = error("La demo no guarda sesiones")
        override fun borrar() = Unit
    }
}
