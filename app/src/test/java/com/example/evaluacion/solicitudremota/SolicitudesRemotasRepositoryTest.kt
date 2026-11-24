package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.remote.backend.AccionRemota
import com.example.evaluacion.data.remote.backend.CatalogoApi
import com.example.evaluacion.data.remote.backend.CrearSolicitudRequest
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.EscriturasSinReenvio
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudesApi
import com.example.evaluacion.data.remote.backend.TransicionRequest
import com.example.evaluacion.data.repository.ErrorRemoto
import com.example.evaluacion.data.repository.FalloRemoto
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class SolicitudesRemotasRepositoryTest {
    private val peticiones = mutableListOf<Request>()
    private var codigo = 200
    private var sinConexion = false
    private var fallosTemporales = 0
    private var autorizacion: String? = "Bearer token-simulado"
    private var permiso = true
    private val cliente = OkHttpClient.Builder().addInterceptor { cadena ->
        val peticion = cadena.request()
        peticiones.add(peticion)
        val falloTemporal = fallosTemporales > 0
        if (falloTemporal) fallosTemporales--
        if (sinConexion || falloTemporal) throw SocketException("Conexión interrumpida en la prueba")
        val json = when {
            codigo >= 400 -> """{"detail":"Detalle del servidor simulado."}"""
            peticion.method == "GET" && peticion.url.pathSegments.size == 3 -> "[]"
            else -> RESPUESTA
        }
        Response.Builder()
            .request(peticion).protocol(Protocol.HTTP_1_1).code(codigo).message("Simulada")
            .body(json.toResponseBody("application/json".toMediaType())).build()
    }.build()
    private val repository = SolicitudesRemotasRepository(
        retrofit(8082).create(SolicitudesApi::class.java),
        retrofit(8081).create(CatalogoApi::class.java),
        autorizacion = { autorizacion },
        permisoRed = { permiso }
    )

    @Test
    fun usaLosPuertosFiltrosYCabecerasDelContrato() = runBlocking {
        repository.listar(FiltrosRemotos())
        repository.listar(FiltrosRemotos("cliente", EstadoRemoto.EN_REVISION, PrioridadRemota.ALTA, "tecnico"))
        val detalle = repository.detalle("sol-1")
        repository.servicios()
        repository.directorio()

        assertNull(peticiones[0].url.query)
        assertEquals("clienteId=cliente&estado=EN_REVISION&prioridad=ALTA&tecnicoId=tecnico", peticiones[1].url.query)
        assertEquals(listOf(8082, 8082, 8082, 8081, 8081), peticiones.map { it.url.port })
        assertEquals(
            listOf("/api/v1/solicitudes", "/api/v1/solicitudes", "/api/v1/solicitudes/sol-1",
                "/api/v1/servicios", "/api/v1/usuarios"),
            peticiones.map { it.url.encodedPath }
        )
        assertTrue(peticiones.all { it.header("Authorization") == autorizacion })
        assertEquals("sol-1", detalle.id)
        assertEquals(EstadoRemoto.EN_REVISION, detalle.estado)
        assertNull(detalle.historial.single().estadoAnterior)
        assertEquals("cliente", detalle.historial.single().actorId)
        assertEquals("2026-11-23T10:00:00Z", detalle.comentarios.single().fecha)
    }

    @Test
    fun enviaSoloLosCamposAdmitidosYConsumeLaRespuestaDeEscritura() = runBlocking {
        codigo = 201
        val alta = repository.crear(CrearSolicitudRequest("srv", "Título", "Descripción", "Soporte"))
        codigo = 200
        repository.priorizar(alta.id, PrioridadRemota.ALTA)
        repository.asignar(alta.id, "tecnico")
        repository.transicionar(alta.id, TransicionRequest(AccionRemota.REVISAR, "Revisión", "Soporte"))
        repository.comentar(alta.id, "Avance")
        repository.transicionar(alta.id, TransicionRequest(AccionRemota.CONFIRMAR))

        assertEquals(listOf("POST", "PUT", "PUT", "POST", "POST", "POST"), peticiones.map { it.method })
        assertEquals(
            listOf("solicitudes", "prioridad", "asignacion", "transiciones", "comentarios", "transiciones"),
            peticiones.map { it.url.pathSegments.last() }
        )
        verificarCuerpo(0, """{"servicioId":"srv","titulo":"Título","descripcion":"Descripción","categoria":"Soporte"}""")
        verificarCuerpo(1, """{"prioridad":"ALTA"}""")
        verificarCuerpo(2, """{"tecnicoId":"tecnico"}""")
        verificarCuerpo(3, """{"accion":"REVISAR","comentario":"Revisión","categoria":"Soporte"}""")
        verificarCuerpo(4, """{"texto":"Avance"}""")
        verificarCuerpo(5, """{"accion":"CONFIRMAR"}""")
    }

    @Test
    fun traduceErroresHttpYDeConexion() = runBlocking {
        for ((http, fallo) in mapOf(
            400 to FalloRemoto.INVALIDA, 401 to FalloRemoto.SESION, 403 to FalloRemoto.PERMISO,
            404 to FalloRemoto.NO_ENCONTRADA, 409 to FalloRemoto.CONFLICTO, 503 to FalloRemoto.SERVICIO
        )) {
            codigo = http
            val error = verificarFallo(fallo) { repository.detalle("sol-1") }
            if (http == 409) assertEquals("Detalle del servidor simulado.", error.mensaje)
        }
        sinConexion = true
        verificarFallo(FalloRemoto.CONEXION) { repository.detalle("sol-1") }
        Unit
    }

    @Test
    fun peticionesNoSalenSinSesionOPermiso() = runBlocking {
        autorizacion = null
        verificarFallo(FalloRemoto.SESION) { repository.servicios() }
        permiso = false
        verificarFallo(FalloRemoto.RED_LOCAL) { repository.listar(FiltrosRemotos()) }
        assertTrue(peticiones.isEmpty())
    }

    @Test
    fun lecturaSeRecuperaConUnSoloSegundoIntento() = runBlocking {
        fallosTemporales = 1
        assertEquals("sol-1", repository.detalle("sol-1").id)
        assertEquals(2, peticiones.size)

        sinConexion = true
        verificarFallo(FalloRemoto.CONEXION) { repository.listar(FiltrosRemotos()) }
        assertEquals(4, peticiones.size)
    }

    @Test
    fun erroresHttpYSolicitudesDeEscrituraNoSeReintentan() = runBlocking {
        codigo = 503
        verificarFallo(FalloRemoto.SERVICIO) { repository.detalle("sol-1") }
        sinConexion = true
        verificarFallo(FalloRemoto.CONEXION) {
            repository.crear(CrearSolicitudRequest("srv", "Título", "Descripción", "Soporte"))
        }
        verificarFallo(FalloRemoto.CONEXION) { repository.asignar("sol-1", "demo-tecnico") }
        assertEquals(listOf("GET", "POST", "PUT"), peticiones.map { it.method })
    }

    @Test
    fun okhttpNoReenviaEscrituraAunqueEl503IncluyaRetryAfterCero() = runBlocking {
        val recibidas = AtomicInteger()
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/api/v1/solicitudes/sol-1/asignacion") { intercambio ->
            intercambio.use {
                it.requestBody.readBytes()
                recibidas.incrementAndGet()
                it.responseHeaders.add("Retry-After", "0")
                it.sendResponseHeaders(503, -1)
            }
        }
        servidor.start()
        try {
            val api = Retrofit.Builder().baseUrl("http://127.0.0.1:${servidor.address.port}/")
                .client(
                    OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(EscriturasSinReenvio).build()
                )
                .addConverterFactory(GsonConverterFactory.create()).build()
                .create(SolicitudesApi::class.java)
            val repo = SolicitudesRemotasRepository(api, null, autorizacion = { autorizacion })
            verificarFallo(FalloRemoto.SERVICIO) { repo.asignar("sol-1", "demo-tecnico") }
            assertEquals(1, recibidas.get())
        } finally {
            servidor.stop(0)
        }
    }

    private fun retrofit(puerto: Int) = Retrofit.Builder().baseUrl("http://10.0.2.2:$puerto/")
        .client(cliente).addConverterFactory(GsonConverterFactory.create()).build()

    private fun verificarCuerpo(indice: Int, esperado: String) {
        val buffer = Buffer()
        requireNotNull(peticiones[indice].body).writeTo(buffer)
        assertEquals(JsonParser.parseString(esperado), JsonParser.parseString(buffer.readUtf8()))
    }

    private suspend fun verificarFallo(fallo: FalloRemoto, peticion: suspend () -> Unit): ErrorRemoto {
        try {
            peticion()
        } catch (error: ErrorRemoto) {
            assertEquals(fallo, error.fallo)
            return error
        }
        fail("Faltó el error $fallo")
        error("Faltó el error")
    }

    private companion object {
        const val RESPUESTA = """
            {"id":"sol-1","codigo":"SOL-1","clienteId":"cliente","tecnicoId":null,"servicioId":"srv",
             "titulo":"Título","descripcion":"Descripción","categoria":"Soporte","estado":"EN_REVISION",
             "prioridad":"MEDIA","fechaCreacion":"2026-11-23T10:00:00Z","fechaActualizacion":"2026-11-23T10:00:00Z",
             "historial":[{"id":"e1","actorId":"cliente","tipo":"CREADA","estadoAnterior":null,
                           "estadoNuevo":"RECIBIDA","comentario":null,"fecha":"2026-11-23T10:00:00Z"}],
             "comentarios":[{"id":"c1","autorId":"tecnico","texto":"Avance","fecha":"2026-11-23T10:00:00Z"}],
             "evidencias":[]}
        """
    }
}
