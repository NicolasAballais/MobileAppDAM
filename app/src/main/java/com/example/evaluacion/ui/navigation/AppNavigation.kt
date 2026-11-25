package com.example.evaluacion.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.BuildConfig
import com.example.evaluacion.data.auth.AlmacenSesionCifrado
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.SesionActiva
import com.example.evaluacion.data.remote.backend.AccesoRedDesarrollo
import com.example.evaluacion.data.remote.backend.BackendSolicitudes
import com.example.evaluacion.data.remote.backend.BackendUsuarios
import com.example.evaluacion.data.remote.backend.UsuariosApi
import com.example.evaluacion.data.repository.AutenticacionRepository
import com.example.evaluacion.data.repository.CuentasRepository
import com.example.evaluacion.data.repository.SolicitudRepository
import com.example.evaluacion.data.repository.SolicitudesRemotasRepository
import com.example.evaluacion.ui.login.LoginScreen
import com.example.evaluacion.ui.login.EstadoLogin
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
import com.example.evaluacion.ui.usuarios.CuentasViewModel
import com.example.evaluacion.ui.usuarios.GestionUsuariosScreen
import com.example.evaluacion.ui.usuarios.PerfilScreen
import com.example.evaluacion.ui.usuarios.RegistroScreen
import com.example.evaluacion.ui.usuarios.VistaCuentas
import android.widget.Toast
import com.example.evaluacion.data.repository.EvidenciaRepository
import java.io.File

@Composable
private fun cuentasViewModel(
    vista: VistaCuentas,
    sesion: SesionActiva?,
    autenticacion: AutenticacionRepository,
    login: LoginViewModel,
    api: UsuariosApi?
): CuentasViewModel {
    val contexto = LocalContext.current.applicationContext
    val factory = remember(vista, sesion, autenticacion, login, contexto, api) {
        viewModelFactory {
            initializer {
                CuentasViewModel(vista, CuentasRepository(
                    api,
                    permisoRed = { AccesoRedDesarrollo.concedido(contexto) },
                    autorizacion = { sesion?.let { autenticacion.autorizacionPara(it) } }
                )) { sesion?.let(login::invalidarSesion) }
            }
        }
    }
    return viewModel(factory = factory)
}

@Composable
fun AppNavigation() {
    val appContext = LocalContext.current.applicationContext
    val autenticacion = remember(appContext) {
        AutenticacionRepository(
            BackendUsuarios.api,
            AlmacenSesionCifrado(appContext, BuildConfig.USUARIOS_BASE_URL),
            permisoRed = { AccesoRedDesarrollo.concedido(appContext) }
        )
    }
    AppNavigation(autenticacion, rememberNavController(), BackendUsuarios.api)
}

@Composable
internal fun AppNavigation(
    autenticacion: AutenticacionRepository,
    navController: NavHostController,
    cuentasApi: UsuariosApi?
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val loginFactory = remember(autenticacion) {
        viewModelFactory {
            initializer { LoginViewModel(autenticacion) }
        }
    }
    val loginViewModel: LoginViewModel = viewModel(factory = loginFactory)
    val estadoLogin by loginViewModel.estado.collectAsStateWithLifecycle()

    val entradaActual by navController.currentBackStackEntryAsState()
    val sesion = estadoLogin.sesion
    val comprobando = estadoLogin.cargando
    LaunchedEffect(entradaActual, sesion, comprobando) {
        val entrada = entradaActual ?: return@LaunchedEffect
        if (comprobando || navController.currentBackStackEntry !== entrada) return@LaunchedEffect
        val destino = destinoSegunSesion(entrada.destination.route.orEmpty(), sesion) ?: return@LaunchedEffect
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
        composable(route = "login") { entrada ->
            if (estadoLogin.sesion == null) {
                LoginScreen(estadoLogin, loginViewModel::iniciarSesion, loginViewModel::restaurarSesion) {
                    navController.navegarDesde(entrada, "registro")
                }
            } else {
                TransicionSesion(estadoLogin)
            }
        }

        composable("registro") { entrada ->
            if (estadoLogin.sesion != null || estadoLogin.cargando) {
                TransicionSesion(estadoLogin)
            } else {
                val cuentas = cuentasViewModel(VistaCuentas.REGISTRO, null, autenticacion, loginViewModel, cuentasApi)
                RegistroScreen(cuentas) { navController.volverDesde(entrada) }
            }
        }
        // -------------------------
        // MENÚ PRINCIPAL
        // -------------------------
        conSesion("menu", { estadoLogin }) { entrada, sesionActiva ->
            MenuScreen(
                usuario = sesionActiva.usuario,
                cerrandoSesion = estadoLogin.cerrando,
                onSolicitudesRemotas = { navController.navegarDesde(entrada, "solicitudes_remotas") },
                onSolicitudes = { navController.navegarDesde(entrada, "solicitudes") },
                onQrs = { navController.navegarDesde(entrada, "qrs") },
                onPerfil = { navController.navegarDesde(entrada, "mi_perfil") },
                onGestionUsuarios = { navController.navegarDesde(entrada, "gestionar_usuarios") },
                onCerrarSesion = loginViewModel::cerrarSesion,
                onPosts = { navController.navegarDesde(entrada, "posts") }
            )
        }

        conSesion("mi_perfil", { estadoLogin }) { entrada, sesion ->
            val cuentas = cuentasViewModel(VistaCuentas.PERFIL, sesion, autenticacion, loginViewModel, cuentasApi)
            PerfilScreen(cuentas) { navController.volverDesde(entrada) }
        }

        conSesion("gestionar_usuarios", { estadoLogin }) { entrada, sesion ->
            val cuentas = cuentasViewModel(VistaCuentas.TECNICOS, sesion, autenticacion, loginViewModel, cuentasApi)
            GestionUsuariosScreen(cuentas) { navController.volverDesde(entrada) }
        }

        conSesion("solicitudes_remotas", { estadoLogin }) { entrada, sesion ->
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
            SolicitudesRemotasScreen(remotasViewModel) { navController.volverDesde(entrada) }
        }

        conSesion("solicitudes", { estadoLogin }) { entrada, _ ->
            ListaSolicitudesScreen(
                viewModel = solicitudViewModel,
                onVolver = { navController.volverDesde(entrada) },
                onNuevaSolicitud = { navController.navegarDesde(entrada, "solicitud_form/0") },
                onEditarSolicitud = { id -> navController.navegarDesde(entrada, "solicitud_form/$id") }
            )
        }

        conSesion(
            route = "solicitud_form/{solicitudId}",
            estado = { estadoLogin },
            arguments = listOf(navArgument("solicitudId") { type = NavType.IntType })
        ) { entrada, _ ->
            val solicitudId = entrada.arguments?.getInt("solicitudId") ?: 0
            val formularioFactory = remember(solicitudId) {
                SolicitudViewModelFactory(repository, evidenciaRepository, solicitudId)
            }
            val formularioViewModel: SolicitudViewModel =
                viewModel(viewModelStoreOwner = entrada, factory = formularioFactory)

            SolicitudFormScreen(
                viewModel = formularioViewModel,
                onVolver = { navController.volverDesde(entrada) },
                onGuardadoExitoso = { navController.volverDesde(entrada) }
            )
        }

        conSesion("qrs", { estadoLogin }) { entrada, _ ->
            QrFormScreen(
                onVolver = { navController.volverDesde(entrada) },
                onConsultarSolicitud = { codigo ->
                    solicitudViewModel.buscarSolicitudPorCodigo(codigo) { solicitud ->
                        if (navController.currentBackStackEntry !== entrada) return@buscarSolicitudPorCodigo
                        if (solicitud != null) {
                            navController.navegarDesde(entrada, "solicitud_form/${solicitud.id}")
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

        conSesion("posts", { estadoLogin }) { entrada, _ ->
            val postViewModel: PostViewModel = viewModel()
            PostScreen(
                viewModel = postViewModel,
                onVolver = { navController.volverDesde(entrada) }
            )
        }
    }
}

private val rutasLocales = setOf("solicitudes", "solicitud_form/{solicitudId}", "qrs")

private fun destinoSegunSesion(ruta: String, sesion: SesionActiva?): String? {
    val publica = ruta == "login" || ruta == "registro"
    val rol = sesion?.usuario?.rol
    return when {
        rol == null && !publica -> "login"
        rol != null && publica -> "menu"
        ruta == "gestionar_usuarios" && rol != RolUsuario.ADMINISTRADOR -> "menu"
        ruta in rutasLocales && rol != RolUsuario.CLIENTE -> "menu"
        else -> null
    }
}

private fun NavGraphBuilder.conSesion(
    route: String,
    estado: () -> EstadoLogin,
    arguments: List<NamedNavArgument> = emptyList(),
    contenido: @Composable (NavBackStackEntry, SesionActiva) -> Unit
) {
    composable(route, arguments) { entrada ->
        val actual = estado()
        val sesion = actual.sesion
        if (sesion != null && destinoSegunSesion(route, sesion) == null) {
            contenido(entrada, sesion)
        } else {
            TransicionSesion(actual)
        }
    }
}

@Composable
private fun TransicionSesion(estado: EstadoLogin) {
    val mensaje = when {
        estado.cargando -> "Comprobando sesión…"
        estado.sesion == null -> "Volviendo al inicio de sesión…"
        else -> "Abriendo el menú principal…"
    }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(mensaje)
    }
}

private fun NavHostController.navegarDesde(entrada: NavBackStackEntry, ruta: String) {
    if (currentBackStackEntry === entrada) navigate(ruta)
}

private fun NavHostController.volverDesde(entrada: NavBackStackEntry) {
    if (currentBackStackEntry === entrada && previousBackStackEntry != null) popBackStack()
}
