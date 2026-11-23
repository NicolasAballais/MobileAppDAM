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
import com.example.evaluacion.ui.qr.QrFormScreen
import com.example.evaluacion.ui.post.PostScreen
import com.example.evaluacion.ui.post.PostViewModel
import android.widget.Toast
import com.example.evaluacion.data.repository.EvidenciaRepository

@Composable
fun AppNavigation() {


    val navController = rememberNavController()

    val context = LocalContext.current

    val database = remember {
        AppDatabase.getDatabase(context)
    }

    val repository = remember {
        SolicitudRepository(
            database.solicitudDao()
        )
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

            LoginScreen(
                onIngresar = {
                    navController.navigate("menu") {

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
                onSolicitudes = {
                    navController.navigate("solicitudes")
                },
                onQrs = {
                    navController.navigate("qrs")
                },
                onCerrarSesion = {

                    navController.navigate("login") {

                        popUpTo("menu") {
                            inclusive = true
                        }
                    }
                },
                onPosts = {
                    navController.navigate("posts")
                }
            )
        }

        // -------------------------
        // LISTA DE SOLICITUDES
        // -------------------------
        composable(route = "solicitudes") {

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

            val solicitudId =
                backStackEntry.arguments
                    ?.getInt("solicitudId")
                    ?: 0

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

                onVolver = {
                    navController.popBackStack()
                },

                onGuardadoExitoso = {

                    navController.popBackStack()
                }
            )
        }

        composable(route = "qrs") {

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
            val postViewModel: PostViewModel = viewModel()
            PostScreen(
                viewModel = postViewModel,
                onVolver = { navController.popBackStack() }
            )
        }
    }
}

