package com.example.evaluacion

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudEntity
import com.example.evaluacion.data.repository.EvidenciaRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import com.example.evaluacion.ui.solicitud.ListaSolicitudesScreen
import com.example.evaluacion.ui.solicitud.SolicitudFormScreen
import com.example.evaluacion.ui.qr.QrFormScreen
import com.example.evaluacion.ui.solicitud.SolicitudUiState
import com.example.evaluacion.ui.solicitud.SolicitudViewModel
import com.example.evaluacion.ui.solicitud.SolicitudViewModelFactory
import com.example.evaluacion.ui.theme.EvaluacionTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SolicitudEvidenciasTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var database: AppDatabase
    private lateinit var carpeta: File
    private val almacenes = mutableListOf<ViewModelStore>()

    @Before
    fun preparar() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        carpeta = File(context.cacheDir, "solicitud-test-${UUID.randomUUID()}")
        check(carpeta.mkdir())
    }

    @After
    fun liberar() {
        compose.runOnUiThread { almacenes.forEach { it.clear() } }
        database.close()
        carpeta.deleteRecursively()
    }

    @Test
    fun denegarAvisosPermiteCrearYGuardarUnaSolicitudLocal() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val (formulario) = crearFormulario()
        val contexto = object : ContextWrapper(compose.activity) {
            override fun checkPermission(permission: String, pid: Int, uid: Int): Int =
                if (permission == Manifest.permission.POST_NOTIFICATIONS) PackageManager.PERMISSION_DENIED
                else super.checkPermission(permission, pid, uid)
        }
        var peticiones = 0
        val permisos = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I,
                options: ActivityOptionsCompat?) {
                assertEquals(Manifest.permission.POST_NOTIFICATIONS, input)
                peticiones++
                dispatchResult(requestCode, false)
            }
        }
        val propietario = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = permisos
        }
        compose.setContent {
            var editando by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalContext provides contexto, LocalActivityResultRegistryOwner provides propietario) {
                EvaluacionTheme {
                    if (editando) SolicitudFormScreen(formulario, { editando = false }, { editando = false })
                    else ListaSolicitudesScreen(formulario, onVolver = {}, onNuevaSolicitud = { editando = true },
                        onEditarSolicitud = {})
                }
            }
        }

        compose.runOnIdle { assertEquals(0, peticiones) }
        compose.onNodeWithText("Activar avisos de guardado").performClick()
        compose.onNodeWithText("Puedes seguir usando tus solicitudes sin avisos.").assertExists()
        compose.onNodeWithContentDescription("Nueva solicitud").performClick()
        enPantalla { formulario.completarCampos() }
        compose.onNodeWithText("Guardar solicitud").performClick()
        val guardada = withTimeout(5_000) { formulario.solicitudes.first { it.isNotEmpty() }.single() }

        assertEquals("Solicitud de prueba", guardada.titulo)
        compose.runOnIdle { assertEquals(1, peticiones) }
    }

    @Test
    fun conservaFotoGuardadaAlAbrirOtraSolicitud() = runBlocking {
        val (formulario, almacen) = crearFormulario()
        val guardada = enPantalla {
            formulario.completarCampos()
            agregarFoto(formulario).also { formulario.guardarSolicitud() }
        }
        val resultado = esperarEstado(formulario) { it.guardadoExitosamente }
        val evidencia = resultado.evidencias.single()
        assertTrue(evidencia.id > 0)
        assertEquals(guardada.absolutePath, evidencia.rutaImagen)

        enPantalla { almacen.clear() }
        val (otroFormulario) = crearFormulario()
        val temporal = enPantalla {
            agregarFoto(otroFormulario).also { assertTrue(otroFormulario.descartarBorrador()) }
        }

        assertFalse(temporal.exists())
        assertTrue(guardada.isFile)
        assertEquals(listOf(evidencia), database.evidenciaDao().obtenerPorSolicitud(evidencia.solicitudId))
    }

    @Test
    fun lectorLocalConsultaCodigoDeOchoCaracteresEnRoom() = runBlocking {
        val instrumentacion = InstrumentationRegistry.getInstrumentation()
        instrumentacion.uiAutomation.grantRuntimePermission(
            instrumentacion.targetContext.packageName, Manifest.permission.CAMERA
        )
        val solicitud = SolicitudEntity(
            codigo = "SOL-A1B2C3D4", titulo = "Caso local", descripcion = "Descripción",
            categoria = "Soporte", servicio = "Mantenimiento", fechaCreacion = 1L
        )
        database.solicitudDao().insertar(solicitud)
        val (formulario) = crearFormulario()
        val resultado = CompletableDeferred<SolicitudEntity?>()
        compose.setContent {
            EvaluacionTheme {
                QrFormScreen(
                    onVolver = {},
                    onConsultarSolicitud = { codigo ->
                        formulario.buscarSolicitudPorCodigo(codigo) { resultado.complete(it) }
                    },
                    lector = { leido ->
                        LaunchedEffect(Unit) { leido(" sol-a1b2c3d4 ") }
                    }
                )
            }
        }
        compose.onNodeWithText("Escanear código QR").performClick()
        compose.onNodeWithText("Consultar solicitud").performClick()
        assertEquals(solicitud.codigo, withTimeout(5_000) { resultado.await() }?.codigo)
    }

    @Test
    fun volverYAtrasDescartanFotosNuevasYConservanLasGuardadas() = runBlocking {
        val persistida = insertarEvidencia()
        val (formulario) = crearFormulario(persistida.solicitudId)
        esperarEstado(formulario) { it.puedeEditar }
        var salidas = 0

        compose.setContent {
            EvaluacionTheme {
                SolicitudFormScreen(formulario, onVolver = { salidas++ }, onGuardadoExitoso = {})
            }
        }
        val fotoVolver = compose.runOnIdle {
            formulario.eliminarEvidencia(persistida)
            agregarFoto(formulario)
        }
        compose.onNodeWithText("Volver").performClick()
        val fotoAtras = compose.runOnIdle {
            assertEquals(1, salidas)
            assertFalse(fotoVolver.exists())
            agregarFoto(formulario)
        }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.runOnIdle {
            assertEquals(2, salidas)
            assertFalse(fotoAtras.exists())
        }

        assertTrue(File(persistida.rutaImagen).isFile)
        assertEquals(listOf(persistida), database.evidenciaDao().obtenerPorSolicitud(persistida.solicitudId))
    }

    @Test
    fun cancelaCapturaYQuitaAdjuntoSinDejarTemporales() = runBlocking {
        val (formulario, almacen) = crearFormulario()
        enPantalla {
            val cancelada = checkNotNull(formulario.prepararCaptura(carpeta))
            formulario.completarCaptura(exito = false)
            assertFalse(cancelada.exists())

            val adjuntada = agregarFoto(formulario)
            formulario.eliminarEvidencia(formulario.uiState.value.evidencias.single())
            assertFalse(adjuntada.exists())

            val pendiente = checkNotNull(formulario.prepararCaptura(carpeta))
            assertTrue(pendiente.isFile)
            almacen.clear()
            assertFalse(pendiente.exists())
        }
    }

    @Test
    fun falloEnSegundaEvidenciaRevierteTodaElAltaYPermiteReintentar() = runBlocking {
        bloquearInsercionEvidencias(
            "WHEN EXISTS (SELECT 1 FROM evidencias WHERE solicitudId = NEW.solicitudId)"
        )
        val (formulario) = crearFormulario()
        val fotos = enPantalla {
            formulario.completarCampos()
            listOf(agregarFoto(formulario), agregarFoto(formulario))
                .also { formulario.guardarSolicitud() }
        }
        val fallo = esperarEstado(formulario) { it.mensajeError != null }

        assertFalse(fallo.guardando)
        assertFalse(fallo.guardadoExitosamente)
        assertTrue(database.solicitudDao().obtenerTodas().first().isEmpty())
        assertEquals(0, contarEvidencias())
        assertTrue(fotos.all { it.isFile })

        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fallo_evidencia")
        enPantalla { formulario.guardarSolicitud() }
        esperarEstado(formulario) { it.guardadoExitosamente }
        assertEquals(1, database.solicitudDao().obtenerTodas().first().size)
        assertEquals(2, contarEvidencias())
    }

    @Test
    fun falloAlEditarConservaLosDatosYLaFotoAnterior() = runBlocking {
        val anterior = insertarEvidencia()
        val rutaAnterior = File(anterior.rutaImagen)
        bloquearInsercionEvidencias()
        val (formulario) = crearFormulario(anterior.solicitudId)
        esperarEstado(formulario) { it.puedeEditar }
        val temporal = enPantalla {
            formulario.onTituloChange("Nuevo título")
            formulario.eliminarEvidencia(anterior)
            agregarFoto(formulario).also { formulario.guardarSolicitud() }
        }
        esperarEstado(formulario) { it.mensajeError != null }

        assertEquals("Solicitud de prueba", database.solicitudDao().obtenerPorId(anterior.solicitudId)?.titulo)
        assertEquals(listOf(anterior), database.evidenciaDao().obtenerPorSolicitud(anterior.solicitudId))
        assertTrue(rutaAnterior.isFile)
        assertTrue(temporal.isFile)

        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fallo_evidencia")
        enPantalla { formulario.guardarSolicitud() }
        esperarEstado(formulario) { it.guardadoExitosamente }
        assertEquals("Nuevo título", database.solicitudDao().obtenerPorId(anterior.solicitudId)?.titulo)
        assertEquals(temporal.absolutePath, database.evidenciaDao().obtenerPorSolicitud(anterior.solicitudId).single().rutaImagen)
        assertFalse(rutaAnterior.exists())
        assertTrue(temporal.isFile)
    }

    @Test
    fun retirarUnaReferenciaConservaFotoUsadaPorOtraSolicitud() = runBlocking {
        val primera = insertarEvidencia()
        val segunda = insertarEvidencia(File(primera.rutaImagen))
        val (formulario) = crearFormulario(primera.solicitudId)
        esperarEstado(formulario) { it.puedeEditar }
        enPantalla {
            formulario.eliminarEvidencia(primera)
            formulario.guardarSolicitud()
        }
        esperarEstado(formulario) { it.guardadoExitosamente }

        assertTrue(database.evidenciaDao().obtenerPorSolicitud(primera.solicitudId).isEmpty())
        assertEquals(listOf(segunda), database.evidenciaDao().obtenerPorSolicitud(segunda.solicitudId))
        assertTrue(File(primera.rutaImagen).isFile)
    }

    @Test
    fun cerrarPropietarioDuranteGuardadoEsperaLaTransaccion() = runBlocking {
        val (formulario, almacen) = crearFormulario()
        val bloqueoIniciado = CompletableDeferred<Unit>()
        val liberarBloqueo = CompletableDeferred<Unit>()
        val bloqueo = launch {
            database.withTransaction {
                bloqueoIniciado.complete(Unit)
                liberarBloqueo.await()
            }
        }
        val foto = try {
            withTimeout(5_000) { bloqueoIniciado.await() }
            enPantalla {
                formulario.completarCampos()
                agregarFoto(formulario).also {
                    formulario.guardarSolicitud()
                    assertFalse(formulario.descartarBorrador())
                    almacen.clear()
                    assertTrue(it.isFile)
                }
            }
        } finally {
            liberarBloqueo.complete(Unit)
        }
        val guardada = esperarEstado(formulario) { it.guardadoExitosamente }.evidencias.single()
        bloqueo.join()
        assertEquals(foto.absolutePath, guardada.rutaImagen)
        assertTrue(foto.isFile)
    }

    private suspend fun crearFormulario(id: Int = 0): Pair<SolicitudViewModel, ViewModelStore> =
        enPantalla {
            val propietario = object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
            almacenes.add(propietario.viewModelStore)
            val fabrica = SolicitudViewModelFactory(
                SolicitudRepository(database),
                EvidenciaRepository(database.evidenciaDao()),
                id
            )
            val formulario = ViewModelProvider(propietario, fabrica)[SolicitudViewModel::class.java]
            formulario to propietario.viewModelStore
        }

    private suspend fun insertarEvidencia(
        foto: File = File.createTempFile("guardada_", ".jpg", carpeta).apply { writeText("foto") }
    ): EvidenciaEntity {
        val solicitud = SolicitudEntity(
            codigo = "SOL-${UUID.randomUUID()}",
            titulo = "Solicitud de prueba",
            descripcion = "Descripción de prueba",
            categoria = "Soporte",
            servicio = "Mantenimiento",
            fechaCreacion = 1L
        )
        val evidencia = EvidenciaEntity(
            solicitudId = 0,
            rutaImagen = foto.absolutePath,
            fechaCreacion = 2L
        )
        return SolicitudRepository(database)
            .guardarConEvidencias(solicitud, listOf(evidencia), emptyList())
            .evidencias.single()
    }

    private fun agregarFoto(formulario: SolicitudViewModel): File {
        val foto = checkNotNull(formulario.prepararCaptura(carpeta))
        foto.writeText("evidencia de prueba")
        formulario.completarCaptura(exito = true)
        return foto
    }

    private fun SolicitudViewModel.completarCampos() {
        onTituloChange("Solicitud de prueba")
        onDescripcionChange("Descripción de prueba")
        onCategoriaChange("Soporte")
        onServicioChange("Mantenimiento")
    }

    private fun bloquearInsercionEvidencias(condicion: String = "") {
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fallo_evidencia BEFORE INSERT ON evidencias
            $condicion
            BEGIN SELECT RAISE(ABORT, 'Fallo de inserción simulado'); END
            """.trimIndent()
        )
    }

    private fun contarEvidencias(): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM evidencias").use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private suspend fun esperarEstado(
        formulario: SolicitudViewModel,
        condicion: (SolicitudUiState) -> Boolean
    ): SolicitudUiState = withTimeout(5_000) { formulario.uiState.first(condicion) }

    private suspend fun <T> enPantalla(accion: () -> T): T =
        withContext(Dispatchers.Main) { accion() }
}
