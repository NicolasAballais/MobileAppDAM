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
import com.example.evaluacion.data.local.AlmacenSolicitudesLocales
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
import com.example.evaluacion.ui.usuarios.GenerarRecuperacionScreen
import com.example.evaluacion.ui.usuarios.GestionUsuariosScreen
import com.example.evaluacion.ui.usuarios.PerfilScreen
import com.example.evaluacion.ui.usuarios.RecuperacionViewModel
import com.example.evaluacion.ui.usuarios.RecuperarContrasenaScreen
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
    val repository = recordarCuentasRepository(sesion, autenticacion, api)
    val factory = remember(vista, sesion, repository, login) {
        viewModelFactory {
            initializer { CuentasViewModel(vista, repository) { sesion?.let(login::invalidarSesion) } }
        }
    }
    return viewModel(factory = factory)
}

@Composable
private fun recuperacionViewModel(
    sesion: SesionActiva?, autenticacion: AutenticacionRepository, login: LoginViewModel, api: UsuariosApi?
): RecuperacionViewModel {
    val repository = recordarCuentasRepository(sesion, autenticacion, api)
    val factory = remember(sesion, repository, login) {
        viewModelFactory {
            initializer { RecuperacionViewModel(repository) { sesion?.let(login::invalidarSesion) } }
        }
    }
    return viewModel(factory = factory)
}

@Composable
private fun recordarCuentasRepository(
    sesion: SesionActiva?, autenticacion: AutenticacionRepository, api: UsuariosApi?
): CuentasRepository {
    val contexto = LocalContext.current.applicationContext
    return remember(sesion, autenticacion, contexto, api) {
        CuentasRepository(api, permisoRed = { AccesoRedDesarrollo.concedido(contexto) },
            autorizacion = { sesion?.let { autenticacion.autorizacionPara(it) } })
    }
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

    NavHost(
        navController = navController,
        startDestination = "login"
    ) {
        // -------------------------
        // LOGIN
        // -------------------------
        composable(route = "login") { entrada ->
            if (estadoLogin.sesion == null) {
                LoginScreen(estadoLogin, loginViewModel::iniciarSesion, loginViewModel::restaurarSesion,
                    onRegistrarse = { navController.navegarDesde(entrada, "registro") },
                    onRecuperar = { navController.navegarDesde(entrada, "recuperar_contrasena") },
                    onDemoLocal = { navController.navegarDesde(entrada, "demo_local") })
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

        composable("recuperar_contrasena") { entrada ->
            if (estadoLogin.sesion != null || estadoLogin.cargando) {
                TransicionSesion(estadoLogin)
            } else {
                val recuperacion = recuperacionViewModel(null, autenticacion, loginViewModel, cuentasApi)
                RecuperarContrasenaScreen(recuperacion) { navController.volverDesde(entrada) }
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
            GestionUsuariosScreen(cuentas, onGenerarRecuperacion = {
                navController.navegarDesde(entrada, "emitir_recuperacion")
            }) { navController.volverDesde(entrada) }
        }

        conSesion("emitir_recuperacion", { estadoLogin }) { entrada, sesion ->
            val recuperacion = recuperacionViewModel(sesion, autenticacion, loginViewModel, cuentasApi)
            GenerarRecuperacionScreen(recuperacion) { navController.volverDesde(entrada) }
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

        flujoSolicitudesLocales(navController, { estadoLogin }, demo = false)
        flujoSolicitudesLocales(navController, { estadoLogin }, demo = true)

        conSesion("qrs", { estadoLogin }) { entrada, sesionCliente ->
            val solicitudViewModel = modeloSolicitudLocal(entrada, almacenDeCuenta(sesionCliente))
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

private fun NavGraphBuilder.flujoSolicitudesLocales(
    navController: NavHostController, estadoLogin: () -> EstadoLogin, demo: Boolean
) {
    val lista = if (demo) "demo_local" else "solicitudes"
    val formulario = if (demo) "demo_form" else "solicitud_form"
    fun almacen(estado: EstadoLogin) = if (demo) AlmacenSolicitudesLocales.demo
        else estado.sesion?.takeIf { it.usuario.rol == RolUsuario.CLIENTE }?.let(::almacenDeCuenta)

    composable(lista) { entrada ->
        val estado = estadoLogin()
        val acceso = almacen(estado)
        if (acceso == null) {
            TransicionSesion(estado)
        } else {
            ListaSolicitudesScreen(modeloSolicitudLocal(entrada, acceso),
                onVolver = { navController.volverDesde(entrada) },
                onNuevaSolicitud = { navController.navegarDesde(entrada, "$formulario/0") },
                onEditarSolicitud = { id -> navController.navegarDesde(entrada, "$formulario/$id") }, demo = demo)
        }
    }
    composable("$formulario/{solicitudId}",
        arguments = listOf(navArgument("solicitudId") { type = NavType.IntType })) { entrada ->
        val estado = estadoLogin()
        val acceso = almacen(estado)
        if (acceso == null) {
            TransicionSesion(estado)
        } else {
            val contexto = LocalContext.current
            val id = entrada.arguments?.getInt("solicitudId") ?: 0
            SolicitudFormScreen(modeloSolicitudLocal(entrada, acceso, id),
                onVolver = { navController.volverDesde(entrada) },
                onGuardadoExitoso = { navController.volverDesde(entrada) },
                carpetaEvidencias = acceso.carpetaEvidencias(contexto), demo = demo)
        }
    }
}

@Composable
private fun modeloSolicitudLocal(entrada: NavBackStackEntry, almacen: AlmacenSolicitudesLocales,
    id: Int = 0): SolicitudViewModel {
    val contexto = LocalContext.current.applicationContext
    val factory = remember(contexto, almacen, id) {
        val database = AppDatabase.getDatabase(contexto, almacen)
        SolicitudViewModelFactory(SolicitudRepository(database), EvidenciaRepository(database.evidenciaDao()), id)
    }
    return viewModel(viewModelStoreOwner = entrada, key = "${almacen.nombreBase}:$id", factory = factory)
}

private fun almacenDeCuenta(sesion: SesionActiva) =
    AlmacenSolicitudesLocales.cuenta(BuildConfig.USUARIOS_BASE_URL, sesion.usuario.id)

private val rutasLocales = setOf("solicitudes", "solicitud_form/{solicitudId}", "qrs")
private val rutasDemo = setOf("demo_local", "demo_form/{solicitudId}")
private val rutasPublicas = setOf("login", "registro", "recuperar_contrasena")
private val rutasAdministrativas = setOf("gestionar_usuarios", "emitir_recuperacion")

private fun destinoSegunSesion(ruta: String, sesion: SesionActiva?): String? {
    val publica = ruta in rutasPublicas
    val rol = sesion?.usuario?.rol
    return when {
        ruta in rutasDemo -> null
        rol == null && !publica -> "login"
        rol != null && publica -> "menu"
        ruta in rutasAdministrativas && rol != RolUsuario.ADMINISTRADOR -> "menu"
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
