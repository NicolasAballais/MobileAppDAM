package com.example.evaluacion

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.ui.theme.EvaluacionTheme
import com.example.evaluacion.ui.usuarios.GenerarRecuperacionScreen
import com.example.evaluacion.ui.usuarios.RecuperacionViewModel
import com.example.evaluacion.ui.usuarios.RecuperarContrasenaScreen
import com.google.gson.JsonParser
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@RunWith(AndroidJUnit4::class)
class RecuperacionScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val codigo = "r".repeat(22)
    private val clave = UUID.randomUUID().toString()

    @Test
    fun formularioValidaConfirmaElCanjeYPermiteVolverAlLogin() {
        val volvio = AtomicBoolean(false)
        val envios = AtomicInteger()
        val claveAnterior = UUID.randomUUID().toString()
        val modelo = modelo { cadena ->
            val peticion = cadena.request()
            assertEquals("/api/v1/recuperaciones/restablecer", peticion.url.encodedPath)
            assertNull(peticion.header("Authorization"))
            val json = JsonParser.parseString(Buffer().also { requireNotNull(peticion.body).writeTo(it) }.readUtf8()).asJsonObject
            assertEquals("cliente-prueba", json.get("usuarioId").asString)
            assertTrue(codigo == json.get("codigo").asString)
            val primero = envios.incrementAndGet() == 1
            val enviada = if (primero) claveAnterior else clave
            assertTrue(enviada == json.get("nuevaContrasena").asString && enviada == json.get("confirmacion").asString)
            if (primero) respuesta(cadena, 422, "{}") else respuesta(cadena, 204, "")
        }
        compose.setContent { EvaluacionTheme { RecuperarContrasenaScreen(modelo) { volvio.set(true) } } }

        boton("Restablecer contraseña").performClick()
        compose.onNodeWithText("Ingresa un nombre de usuario de hasta 64 caracteres.").performScrollTo().assertIsDisplayed()
        campo("Nombre de usuario").performTextInput("cliente-prueba")
        campo("Código de recuperación").performTextInput(codigo)
        campo("Nueva contraseña").performTextInput(claveAnterior)
        campo("Confirmar nueva contraseña").performTextInput(claveAnterior)
        boton("Restablecer contraseña").performClick()
        esperar("Usa una contraseña distinta de la anterior.")
        campo("Nueva contraseña").performTextReplacement(clave)
        campo("Confirmar nueva contraseña").performTextReplacement(clave)
        boton("Restablecer contraseña").performClick()

        esperar("Ir a iniciar sesión")
        compose.onNodeWithText("Contraseña restablecida. Ya puedes iniciar sesión con la nueva contraseña.")
            .performScrollTo().assertIsDisplayed()
        boton("Ir a iniciar sesión").performClick()
        assertTrue(volvio.get())
    }

    @Test
    fun administradorDebeConfirmarLaIdentidadParaVerElCodigo() {
        val modelo = modelo { cadena ->
            val peticion = cadena.request()
            assertEquals("/api/v1/recuperaciones", peticion.url.encodedPath)
            assertEquals("Bearer autorizacion-ficticia", peticion.header("Authorization"))
            val json = JsonParser.parseString(Buffer().also { requireNotNull(peticion.body).writeTo(it) }.readUtf8()).asJsonObject
            assertTrue(json.get("identidadVerificada").asBoolean)
            respuesta(cadena, 201, """{"codigo":"$codigo","expiraEn":"2026-12-16T00:00:00Z"}""")
        }
        compose.setContent { EvaluacionTheme { GenerarRecuperacionScreen(modelo) {} } }

        campo("Nombre de usuario").performTextInput("cliente-prueba")
        boton("Emitir código").performClick()
        compose.onNodeWithText("Confirma que verificaste la identidad ficticia.").performScrollTo().assertIsDisplayed()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        boton("Emitir código").performClick()

        esperar("Finalizar")
        compose.onNodeWithText(codigo).performScrollTo().assertIsDisplayed()
    }

    private fun modelo(interceptor: Interceptor): RecuperacionViewModel {
        val cliente = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val api = Retrofit.Builder().baseUrl("https://prueba.invalid/").client(cliente)
            .addConverterFactory(GsonConverterFactory.create()).build().create(UsuariosApi::class.java)
        return RecuperacionViewModel(CuentasRepository(api, { true }) { "Bearer autorizacion-ficticia" })
    }

    private fun respuesta(cadena: Interceptor.Chain, estado: Int, cuerpo: String) = Response.Builder()
        .request(cadena.request()).protocol(Protocol.HTTP_1_1).code(estado).message("Respuesta simulada")
        .body(cuerpo.toResponseBody()).build()

    private fun campo(etiqueta: String) = compose.onNode(hasSetTextAction() and hasText(etiqueta)).performScrollTo()

    private fun boton(etiqueta: String) = compose.onNodeWithText(etiqueta).performScrollTo()

    private fun esperar(texto: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    }
}
