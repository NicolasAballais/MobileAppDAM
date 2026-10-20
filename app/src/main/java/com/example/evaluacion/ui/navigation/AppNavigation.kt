package com.example.evaluacion.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.repository.SolicitudRepository
import com.example.evaluacion.ui.login.LoginScreen
import com.example.evaluacion.ui.menu.MenuScreen
import com.example.evaluacion.ui.solicitud.ListaSolicitudesScreen
import com.example.evaluacion.ui.solicitud.SolicitudFormScreen
import com.example.evaluacion.ui.solicitud.SolicitudViewModel
import com.example.evaluacion.ui.solicitud.SolicitudViewModelFactory
import com.example.evaluacion.data.repository.QrRepository
import com.example.evaluacion.ui.qr.ListaQrScreen
import com.example.evaluacion.ui.qr.QrFormScreen
import com.example.evaluacion.ui.qr.QrViewModel
import com.example.evaluacion.ui.qr.QrViewModelFactory


// Centraliza la navegación de toda la aplicación.
// Define:
// - Qué pantallas existen.
// - Cuál es la pantalla inicial.
// - Cómo se navega entre las distintas vistas.
// También crea las dependencias necesarias para que
// ListaSolicitudesScreen y SolicitudFormScreen
// compartan el mismo SolicitudViewModel.
@Composable
fun AppNavigation() {

    // Controlador encargado de manejar el historial
    // y los cambios entre pantallas.
    val navController = rememberNavController()

    // Obtiene el contexto actual de Android.
    // Se necesita para crear/acceder a la base de datos Room.
    val context = LocalContext.current

    // Obtiene una única instancia de nuestra base de datos.
    // remember evita volver a solicitar esta referencia
    // innecesariamente durante recomposiciones de Compose.
    val database = remember {
        AppDatabase.getDatabase(context)
    }

    // Crea el Repository entregándole el DAO de solicitudes.
    val repository = remember {
        SolicitudRepository(
            database.solicitudDao()
        )
    }

    // La Factory sabe cómo crear SolicitudViewModel
    // entregándole su Repository.
    val factory = remember {
        SolicitudViewModelFactory(repository)
    }

    // Crea una instancia compartida del ViewModel.
    // Tanto la lista como el formulario utilizarán
    // este mismo ViewModel y, por lo tanto,
    // observarán el mismo estado y los mismos datos.
    val solicitudViewModel: SolicitudViewModel =
        viewModel(factory = factory)

    val qrRepository = remember {
        QrRepository(database.qrDao())
    }
    val qrFactory = remember {
        QrViewModelFactory(qrRepository)
    }
    val qrViewModel: QrViewModel = viewModel(factory = qrFactory)


    // NavHost contiene todas las rutas disponibles.
    // startDestination indica que la primera pantalla
    // al iniciar la aplicación será LoginScreen.
    NavHost(
        navController = navController,
        startDestination = "login"
    ) {

        // -------------------------
        // LOGIN
        // -------------------------
        composable(route = "login") {

            LoginScreen(

                onIngresar = {
                    // Navega hacia el menú principal.
                    navController.navigate("menu") {

                        // Elimina Login del historial.
                        // De esta forma, al presionar atrás
                        // desde el menú no volvemos al login.
                        popUpTo("login") {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // -------------------------
        // MENÚ PRINCIPAL
        // -------------------------
        composable(route = "menu") {
            MenuScreen(
                // Accede al módulo de solicitudes.
                onSolicitudes = {
                    navController.navigate("solicitudes")
                },
                onQrs = {
                    navController.navigate("qrs")
                },
                // Cierra la sesión simulada y regresa al Login.
                onCerrarSesion = {

                    navController.navigate("login") {

                        // Elimina el menú del historial.
                        // Así, después de cerrar sesión,
                        // Atrás no vuelve al menú anterior.
                        popUpTo("menu") {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // -------------------------
        // LISTA DE SOLICITUDES
        // -------------------------
        composable(route = "solicitudes") {

            ListaSolicitudesScreen(

                viewModel = solicitudViewModel,

                // Regresa desde Solicitudes al menú principal.
                onVolver = {
                    navController.popBackStack()
                },
                // Navega al formulario para crear
                // una nueva solicitud.
                // El número 0 representa que todavía
                // no existe un ID de Room.
                onNuevaSolicitud = {

                    navController.navigate(
                        "solicitud_form/0"
                    )
                },

                // Navega al mismo formulario,
                // pero enviando el ID de una solicitud existente.
                onEditarSolicitud = { solicitudId ->

                    navController.navigate(
                        "solicitud_form/$solicitudId"
                    )
                }
            )
        }

        composable(route = "qrs") {
            ListaQrScreen(
                viewModel = qrViewModel,
                onVolver = { navController.popBackStack() },
                onNuevoQr = { navController.navigate("qr_form/0") },
                onEditarQr = { qrId -> navController.navigate("qr_form/$qrId") }
            )
        }

        composable(
            route = "qr_form/{qrId}",
            arguments = listOf(
                navArgument("qrId") { type = NavType.IntType }
            )
        ) { backStackEntry ->
            val qrId = backStackEntry.arguments?.getInt("qrId") ?: 0
            LaunchedEffect(qrId) {
                if (qrId == 0) qrViewModel.nuevoQr() else qrViewModel.cargarQr(qrId)
            }
            QrFormScreen(
                viewModel = qrViewModel,
                onVolver = { navController.popBackStack() },
                onGuardadoExitoso = { navController.popBackStack() }
            )
        }

        // -------------------------
        // FORMULARIO
        // -------------------------
        // Esta ruta recibe un parámetro:
        // solicitud_form/{solicitudId}
        // Ejemplos:
        // solicitud_form/0
        // → crear nueva solicitud
        // solicitud_form/5
        // → editar solicitud cuyo ID es 5
        composable(
            route = "solicitud_form/{solicitudId}",
            arguments = listOf(
                navArgument("solicitudId") {

                    // Indicamos que el parámetro recibido
                    // corresponde a un número entero.
                    type = NavType.IntType
                }
            )

        ) { backStackEntry ->

            // Recupera el ID recibido mediante navegación.
            // Si por algún motivo no existe, utiliza 0 como valor predeterminado.
            val solicitudId =
                backStackEntry.arguments
                    ?.getInt("solicitudId")
                    ?: 0

            // Se ejecuta cuando cambia el ID recibido.
            //
            // Si id == 0:
            // limpia el formulario para una solicitud nueva.
            //
            // Si id != 0:
            // recupera desde Room los datos de la solicitud
            // para permitir su edición.
            LaunchedEffect(solicitudId) {
                if (solicitudId == 0) {
                    solicitudViewModel.nuevaSolicitud()
                } else {
                    solicitudViewModel.cargarSolicitud(
                        solicitudId
                    )
                }
            }

            SolicitudFormScreen(
                viewModel = solicitudViewModel,
                // Regresa a la pantalla anterior
                // sin realizar el guardado.
                onVolver = {
                    navController.popBackStack()
                },
                // Después de guardar correctamente,
                // vuelve automáticamente a la lista.
                onGuardadoExitoso = {

                    navController.popBackStack()
                }
            )
        }
    }
}

