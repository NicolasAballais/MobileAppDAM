package com.example.evaluacion.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.BuildConfig
import com.example.evaluacion.data.auth.AlmacenSesionCifrado
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.remote.backend.AccesoRedDesarrollo
import com.example.evaluacion.data.remote.backend.BackendSolicitudes
import com.example.evaluacion.data.remote.backend.BackendUsuarios
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.login.LoginScreen
import com.example.evaluacion.ui.login.LoginViewModel
import com.example.evaluacion.ui.menu.MenuScreen
import com.example.evaluacion.ui.solicitud.ListaSolicitudesScreen
import com.example.evaluacion.ui.solicitud.SolicitudFormScreen
import com.example.evaluacion.ui.solicitud.SolicitudViewModel
import com.example.evaluacion.ui.solicitud.SolicitudViewModelFactory
import com.example.evaluacion.ui.qr.QrFormScreen
import com.example.evaluacion.ui.post.PostScreen
import com.example.evaluacion.ui.post.PostViewModel
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasScreen
import com.example.evaluacion.ui.solicitudremota.SolicitudesRemotasViewModel
import android.widget.Toast
import com.example.evaluacion.data.repository.EvidenciaRepository
import java.io.File

@Composable
fun AppNavigation() {


    val navController = rememberNavController()

    val context = LocalContext.current
    val appContext = context.applicationContext
    val autenticacion = remember(appContext) {
        AutenticacionRepository(
            BackendUsuarios.api,
            AlmacenSesionCifrado(appContext, BuildConfig.USUARIOS_BASE_URL),
            permisoRed = { AccesoRedDesarrollo.concedido(appContext) }
        )
    }
    val loginFactory = remember(autenticacion) {
        viewModelFactory {
            initializer { LoginViewModel(autenticacion) }
        }
    }
    val loginViewModel: LoginViewModel = viewModel(factory = loginFactory)
    val estadoLogin by loginViewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(estadoLogin.sesion?.usuario, estadoLogin.cargando) {
        val ruta = navController.currentDestination?.route ?: return@LaunchedEffect
        if (estadoLogin.cargando) return@LaunchedEffect
        val usuario = estadoLogin.sesion?.usuario
        val destino = when {
            usuario == null && ruta != "login" -> "login"
            usuario != null && ruta == "login" -> "menu"
            usuario != null && usuario.rol != RolUsuario.CLIENTE &&
                    ruta in listOf("solicitudes", "solicitud_form/{solicitudId}", "qrs") -> "menu"
            else -> return@LaunchedEffect
        }
        navController.navigate(destino) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    val database = remember {
        AppDatabase.getDatabase(context)
    }

    val repository = remember {
        SolicitudRepository(database)
    }

    val evidenciaRepository = remember {
        EvidenciaRepository(
            database.evidenciaDao()
        )
    }

    val factory = remember {
        SolicitudViewModelFactory(
            solicitudRepository = repository,
            evidenciaRepository = evidenciaRepository
        )
    }


    val solicitudViewModel: SolicitudViewModel =
        viewModel(factory = factory)

    NavHost(
        navController = navController,
        startDestination = "login"
    ) {
        // -------------------------
        // LOGIN
        // -------------------------
        composable(route = "login") {
            if (estadoLogin.sesion == null) {
                LoginScreen(estadoLogin, loginViewModel::iniciarSesion, loginViewModel::restaurarSesion)
            }
        }
        // -------------------------
        // MENÚ PRINCIPAL
        // -------------------------
        composable(route = "menu") {
            val usuario = estadoLogin.sesion?.usuario ?: return@composable
            MenuScreen(
                usuario = usuario,
                cerrandoSesion = estadoLogin.cerrando,
                onSolicitudesRemotas = { navController.navigate("solicitudes_remotas") },
                onSolicitudes = {
                    navController.navigate("solicitudes")
                },
                onQrs = {
                    navController.navigate("qrs")
                },
                onCerrarSesion = loginViewModel::cerrarSesion,
                onPosts = {
                    navController.navigate("posts")
                }
            )
        }

        composable(route = "solicitudes_remotas") { entrada ->
            val sesion = estadoLogin.sesion ?: return@composable
            val remotasFactory = remember(sesion, autenticacion, loginViewModel) {
                viewModelFactory {
                    initializer {
                        SolicitudesRemotasViewModel(
                            sesion.usuario,
                            SolicitudesRemotasRepository(
                                BackendSolicitudes.api,
                                BackendUsuarios.catalogo,
                                autorizacion = { autenticacion.autorizacionPara(sesion) },
                                permisoRed = { AccesoRedDesarrollo.concedido(appContext) }
                            ),
                            carpetaFotos = File(appContext.filesDir, "evidencias-remotas"),
                            onSesionInvalida = { loginViewModel.invalidarSesion(sesion) }
                        )
                    }
                }
            }
            val remotasViewModel: SolicitudesRemotasViewModel =
                viewModel(viewModelStoreOwner = entrada, factory = remotasFactory)
            SolicitudesRemotasScreen(remotasViewModel) { navController.popBackStack() }
        }

        // -------------------------
        // LISTA DE SOLICITUDES
        // -------------------------
        composable(route = "solicitudes") {
            if (estadoLogin.sesion?.usuario?.rol != RolUsuario.CLIENTE) return@composable

            ListaSolicitudesScreen(

                viewModel = solicitudViewModel,

                onVolver = {
                    navController.popBackStack()
                },
                onNuevaSolicitud = {

                    navController.navigate(
                        "solicitud_form/0"
                    )
                },

                onEditarSolicitud = { solicitudId ->

                    navController.navigate(
                        "solicitud_form/$solicitudId"
                    )
                }
            )
        }


        // -------------------------
        // FORMULARIO
        // -------------------------

        composable(
            route = "solicitud_form/{solicitudId}",
            arguments = listOf(
                navArgument("solicitudId") {

                    type = NavType.IntType
                }
            )

        ) { backStackEntry ->
            if (estadoLogin.sesion?.usuario?.rol != RolUsuario.CLIENTE) return@composable

            val solicitudId =
                backStackEntry.arguments
                    ?.getInt("solicitudId")
                    ?: 0

            val formularioFactory = remember(solicitudId) {
                SolicitudViewModelFactory(repository, evidenciaRepository, solicitudId)
            }
            val formularioViewModel: SolicitudViewModel =
                viewModel(viewModelStoreOwner = backStackEntry, factory = formularioFactory)

            SolicitudFormScreen(
                viewModel = formularioViewModel,

                onVolver = {
                    navController.popBackStack()
                },

                onGuardadoExitoso = {

                    navController.popBackStack()
                }
            )
        }

        composable(route = "qrs") {
            if (estadoLogin.sesion?.usuario?.rol != RolUsuario.CLIENTE) return@composable

            QrFormScreen(

                onVolver = {
                    navController.popBackStack()
                },

                onConsultarSolicitud = { codigo ->

                    solicitudViewModel.buscarSolicitudPorCodigo(
                        codigo = codigo
                    ) { solicitud ->

                        if (solicitud != null) {

                            navController.navigate(
                                "solicitud_form/${solicitud.id}"
                            )

                        } else {

                            Toast.makeText(
                                context,
                                "No existe una solicitud con el código $codigo",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }

        composable(route = "posts") {
            if (estadoLogin.sesion == null) return@composable
            val postViewModel: PostViewModel = viewModel()
            PostScreen(
                viewModel = postViewModel,
                onVolver = { navController.popBackStack() }
            )
        }
    }
}

