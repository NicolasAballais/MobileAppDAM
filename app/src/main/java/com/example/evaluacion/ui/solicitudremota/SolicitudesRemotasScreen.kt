package com.example.evaluacion.ui.solicitudremota

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.evaluacion.R
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.qr.MostrarQrSeguimiento
import com.example.evaluacion.ui.qr.QrFormScreen
import com.example.evaluacion.ui.qr.QrScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudesRemotasScreen(
    viewModel: SolicitudesRemotasViewModel,
    lectorQr: @Composable ((String) -> Unit) -> Unit = { QrScanner(onQrScanned = it) },
    onSalir: () -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val rol = viewModel.usuario.rol
    var filtrosAbiertos by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.alPasarASegundoPlano() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.alVolverAPrimerPlano() }
    val volver = {
        if (!estado.guardando && !estado.capturandoFoto) {
            if (estado.vista == VistaRemota.LISTA) onSalir() else viewModel.volver()
        }
    }
    BackHandler(enabled = estado.vista != VistaRemota.LISTA, onBack = volver)
    if (estado.vista == VistaRemota.QR) {
        QrFormScreen(
            onVolver = volver,
            onConsultarSolicitud = viewModel::consultarQr,
            remoto = true,
            cargando = estado.cargando,
            mensaje = estado.error?.mensaje,
            lector = lectorQr
        )
        return
    }
    val titulo = when (estado.vista) {
        VistaRemota.LISTA -> viewModel.usuario.rol.menuSolicitudesRemotas()
        VistaRemota.CREAR -> "Nueva solicitud en línea"
        VistaRemota.DETALLE -> "Detalle de solicitud"
        VistaRemota.QR -> "Consultar solicitud remota por QR"
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    TextButton(onClick = volver, enabled = !estado.guardando && !estado.capturandoFoto) {
                        Text("Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            estado.error?.let {
                Text(it.mensaje, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
            }
            RecuperacionRemota(estado, viewModel)
            estado.confirmacion?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp))
            }
            when (estado.vista) {
                VistaRemota.LISTA -> {
                    TextButton(onClick = viewModel::abrirLectorQr, enabled = !estado.cargando) {
                        Text("Consultar por QR")
                    }
                    if (rol == RolUsuario.CLIENTE) {
                        Button(
                            onClick = viewModel::abrirCreacion,
                            enabled = !estado.cargando && !estado.borradorPorComprobar,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) { Text("Crear solicitud") }
                    }
                    if (rol == RolUsuario.ADMINISTRADOR) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { filtrosAbiertos = true }, enabled = !estado.cargando) {
                                Text("Filtros")
                            }
                            TextButton(onClick = viewModel::actualizarResumen, enabled = !estado.cargando) {
                                Text("Actualizar")
                            }
                        }
                        val filtros = estado.filtros
                        val activos = listOfNotNull(
                            estado.nombreUsuario(filtros.clienteId),
                            filtros.estado?.etiqueta,
                            filtros.prioridad?.let { "Prioridad ${it.etiqueta}" },
                            estado.nombreUsuario(filtros.tecnicoId),
                            "Solo atrasadas".takeIf { estado.soloAtrasadas }
                        )
                        if (activos.isNotEmpty()) {
                            Text("Filtros del listado: ${activos.joinToString(" · ")}",
                                modifier = Modifier.padding(bottom = 8.dp))
                        }
                        if (filtrosAbiertos) FiltrosRemotosDialog(estado, viewModel) { filtrosAbiertos = false }
                    }
                    ListaRemota(estado, rol, viewModel::abrirDetalle)
                }
                VistaRemota.CREAR -> FormularioRemoto(estado, viewModel)
                VistaRemota.DETALLE -> estado.detalle?.let { DetalleRemoto(it, estado, viewModel) }
                VistaRemota.QR -> Unit
            }
        }
    }
}

@Composable
internal fun RecuperacionRemota(estado: EstadoSolicitudesRemotas, viewModel: SolicitudesRemotasViewModel) {
    if (estado.cargando || estado.error == null) return
    when {
        estado.puedeReintentarConsulta ->
            TextButton(onClick = viewModel::reintentarConsulta) { Text("Reintentar") }
        estado.vista == VistaRemota.CREAR && estado.borradorPorComprobar ->
            TextButton(onClick = viewModel::comprobarResultado) { Text("Comprobar en el listado") }
        estado.detallePorComprobar ->
            TextButton(onClick = viewModel::comprobarResultado) { Text("Comprobar estado") }
    }
}

fun RolUsuario.menuSolicitudesRemotas(): String = when (this) {
    RolUsuario.CLIENTE -> "Solicitudes en línea"
    RolUsuario.ADMINISTRADOR -> "Gestionar solicitudes en línea"
    RolUsuario.TECNICO -> "Mis casos asignados"
}

@Composable
private fun ListaRemota(
    estado: EstadoSolicitudesRemotas,
    rol: RolUsuario,
    abrirDetalle: (String) -> Unit
) {
    val solicitudes = estado.solicitudesVisibles
    if (!estado.cargando && estado.error == null && solicitudes.isEmpty()) {
        Text("No hay solicitudes para mostrar.", modifier = Modifier.padding(vertical = 16.dp))
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (rol == RolUsuario.ADMINISTRADOR) {
            item { ResumenAdministrativo(estado.resumenGeneral, estado.atrasadas.size, estado.cargando) }
        }
        items(solicitudes, key = SolicitudResponse::id) { solicitud ->
            Card(
                onClick = { abrirDetalle(solicitud.id) },
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(solicitud.titulo, style = MaterialTheme.typography.titleMedium)
                    Text(solicitud.codigo)
                    EstadoYPrioridad(solicitud)
                    if (rol == RolUsuario.ADMINISTRADOR) {
                        Text("Cliente: ${estado.nombreUsuario(solicitud.clienteId)}")
                        if (solicitud.id in estado.atrasadas) {
                            Text("Atrasada", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumenAdministrativo(cantidades: Map<EstadoRemoto, Int>?, atrasadas: Int, cargando: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Resumen general", style = MaterialTheme.typography.titleMedium)
            if (cantidades == null) {
                Text(if (cargando) "Cargando resumen…" else "Resumen no disponible")
            } else {
                Text("Todas las solicitudes · ${cantidades.values.sum()}", style = MaterialTheme.typography.labelLarge)
                Text("Atrasadas: $atrasadas", style = MaterialTheme.typography.labelLarge)
                cantidades.forEach { (estado, cantidad) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(estado.etiqueta, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(cantidad.toString(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetalleRemoto(
    solicitud: SolicitudResponse,
    estado: EstadoSolicitudesRemotas,
    viewModel: SolicitudesRemotasViewModel
) {
    val context = LocalContext.current
    val nombreApp = stringResource(R.string.app_name)
    val ultimaActualizacion = remember(solicitud.fechaActualizacion) {
        formatearUltimaActualizacion(solicitud.fechaActualizacion)
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(solicitud.titulo, style = MaterialTheme.typography.headlineSmall)
        Text("Código: ${solicitud.codigo}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MostrarQrSeguimiento(solicitud.codigo)
            TextButton(onClick = {
                val compartir = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, mensajeSeguimiento(nombreApp, solicitud))
                context.startActivity(Intent.createChooser(compartir, "Compartir seguimiento"))
            }) { Text("Compartir seguimiento") }
        }
        EstadoYPrioridad(solicitud)
        Text("Última actualización: ${ultimaActualizacion ?: "Sin fecha disponible"}",
            style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text(solicitud.descripcion)
        Text("Categoría: ${solicitud.categoria}")
        val servicio = estado.catalogo.firstOrNull { it.id == solicitud.servicioId }
        Text("Servicio: ${servicio?.nombre ?: solicitud.servicioId}")
        Text("Cliente: ${estado.nombreUsuario(solicitud.clienteId)}")
        Text("Técnico: ${estado.nombreUsuario(solicitud.tecnicoId) ?: "Sin asignar"}")
        GestionDetalleRemoto(solicitud, estado, viewModel)
        EvidenciasRemotas(solicitud, estado, viewModel)
        HistorialRemoto(solicitud, estado)
    }
}

@Composable
private fun EstadoYPrioridad(solicitud: SolicitudResponse) {
    Text(
        "${solicitud.estado.etiqueta} · Prioridad ${solicitud.prioridad.etiqueta}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}
