package com.example.evaluacion

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.remote.backend.UsuarioResponse
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.ui.theme.EvaluacionTheme
import com.example.evaluacion.ui.usuarios.CuentasViewModel
import com.example.evaluacion.ui.usuarios.PerfilScreen
import com.example.evaluacion.ui.usuarios.RegistroScreen
import com.example.evaluacion.ui.usuarios.VistaCuentas
import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class CuentasScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun registroMuestraConfirmacionSinEnviarRolNiSesion() {
        presentar(VistaCuentas.REGISTRO) { cadena ->
            val peticion = cadena.request()
            assertEquals("POST", peticion.method)
            assertEquals("/api/v1/usuarios/registro", peticion.url.encodedPath)
            assertNull(peticion.header("Authorization"))
            val cuerpo = Buffer().also { requireNotNull(peticion.body).writeTo(it) }
            val json = JsonParser.parseString(cuerpo.readUtf8()).asJsonObject
            assertEquals(setOf("usuarioId", "nombre", "correo", "contrasena", "empresa"), json.keySet())
            responder(cadena, UsuarioResponse("cliente-nuevo", "Persona Ficticia", "CLIENTE"), 201)
        }
        llenarRegistro()
        compose.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        esperarTexto("Cuenta creada. Ya puedes iniciar sesión.")
        compose.onNodeWithText("Ir a iniciar sesión").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun formularioVacioMuestraTodosLosErroresYLosQuitaAlCorregir() {
        presentar(VistaCuentas.REGISTRO) { error("El formulario vacío no debe consultar la API") }
        val mensajes = listOf("Ingresa un nombre de usuario.", "Ingresa tu nombre.",
            "Ingresa el correo electrónico.", "Ingresa una contraseña.", "Confirma la contraseña.")
        mensajes.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

        compose.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        mensajes.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        campo("Nombre de usuario").performScrollTo().performTextInput("cliente-nuevo")

        compose.onNodeWithText(mensajes.first()).assertDoesNotExist()
        mensajes.drop(1).forEach { compose.onNodeWithText(it).assertExists() }
        campo("Nombre de usuario").assertTextContains("cliente-nuevo")
    }

    @Test
    fun duplicadoConservaLosDatosYDesapareceAlEditarNombreDeUsuario() {
        val intentos = AtomicInteger()
        presentar(VistaCuentas.REGISTRO) { cadena ->
            if (intentos.incrementAndGet() == 1) {
                responder(cadena, emptyMap<String, String>(), 409)
            } else {
                responder(cadena, UsuarioResponse("cliente-nuevo-2", "Persona Ficticia", "CLIENTE"), 201)
            }
        }
        llenarRegistro()
        compose.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        val duplicado = "Ese nombre de usuario ya está en uso."
        esperarTexto(duplicado)
        compose.onNodeWithText(duplicado).performScrollTo().assertIsDisplayed()
        campo("Nombre").assertTextContains("Persona Ficticia")
        campo("Nombre de usuario").performScrollTo().performTextReplacement("cliente-nuevo-2")
        compose.onNodeWithText(duplicado).assertDoesNotExist()
        compose.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        esperarTexto("Cuenta creada. Ya puedes iniciar sesión.")
        assertEquals(2, intentos.get())
    }

    @Test
    fun miPerfilDemoMuestraLosDatosOpcionalesVaciosSinOfrecerEdicion() {
        presentar(VistaCuentas.PERFIL) { cadena ->
            assertEquals("/api/v1/usuarios/me", cadena.request().url.encodedPath)
            assertEquals("Bearer sesion-ficticia", cadena.request().header("Authorization"))
            responder(cadena, UsuarioResponse("demo-tecnico", "Técnico Demo", "TECNICO", editable = false))
        }

        esperarTexto("Nombre de usuario: demo-tecnico")
        compose.onNodeWithText("Perfil: Técnico").assertIsDisplayed()
        compose.onNodeWithText("Correo: Sin registrar").assertIsDisplayed()
        compose.onNodeWithText("Empresa: Sin registrar").assertIsDisplayed()
        compose.onNodeWithText("Editar perfil").assertDoesNotExist()
    }

    @Test
    fun miPerfilEditableMantieneElRolYActualizaElNombre() {
        val perfil = UsuarioResponse("cliente-nuevo", "Nombre anterior", "CLIENTE", "persona@example.invalid", editable = true)
        presentar(VistaCuentas.PERFIL) { cadena ->
            val peticion = cadena.request()
            assertEquals("/api/v1/usuarios/me", peticion.url.encodedPath)
            if (peticion.method == "PATCH") {
                val cuerpo = Buffer().also { requireNotNull(peticion.body).writeTo(it) }
                val json = JsonParser.parseString(cuerpo.readUtf8()).asJsonObject
                assertEquals(setOf("nombre", "correo"), json.keySet())
                responder(cadena, perfil.copy(nombre = json["nombre"].asString))
            } else {
                responder(cadena, perfil)
            }
        }
        esperarTexto("Nombre: Nombre anterior")
        compose.onNodeWithText("Editar perfil").performClick()
        campo("Nombre").performTextReplacement("Nombre nuevo")
        compose.onNodeWithText("Guardar perfil").performScrollTo().performClick()

        esperarTexto("Nombre: Nombre nuevo")
        compose.onNodeWithText("Perfil: Cliente").assertIsDisplayed()
        compose.onNodeWithText("Perfil actualizado.").assertIsDisplayed()
    }

    private fun presentar(vista: VistaCuentas, interceptor: Interceptor) {
        val api = Retrofit.Builder().baseUrl("https://usuarios.invalid/")
            .client(OkHttpClient.Builder().addInterceptor(interceptor).build())
            .addConverterFactory(GsonConverterFactory.create()).build().create(UsuariosApi::class.java)
        val repo = CuentasRepository(api, permisoRed = { true }) { "Bearer sesion-ficticia" }
        compose.setContent {
            EvaluacionTheme {
                val cuentas = viewModel { CuentasViewModel(vista, repo) }
                if (vista == VistaCuentas.REGISTRO) RegistroScreen(cuentas) {} else PerfilScreen(cuentas) {}
            }
        }
    }

    private fun campo(etiqueta: String) = compose.onNode(hasText(etiqueta) and hasSetTextAction())

    private fun llenarRegistro() {
        val clave = "clave ficticia segura"
        listOf("Nombre de usuario" to "cliente-nuevo", "Nombre" to "Persona Ficticia",
            "Correo electrónico" to "persona@example.invalid", "Empresa (opcional)" to "Pyme inventada",
            "Contraseña" to clave, "Confirmar contraseña" to clave).forEach { (etiqueta, valor) ->
            campo(etiqueta).performScrollTo().performTextInput(valor)
        }
    }

    private fun esperarTexto(texto: String) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun responder(cadena: Interceptor.Chain, respuesta: Any, codigo: Int = 200) = Response.Builder()
        .request(cadena.request()).protocol(Protocol.HTTP_1_1).code(codigo).message("Respuesta simulada")
        .body(Gson().toJson(respuesta).toResponseBody()).build()
}
