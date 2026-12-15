package com.example.evaluacion.ui.solicitudremota

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.solicitud.CategoriaSolicitud

@Composable
internal fun GestionDetalleRemoto(
    solicitud: SolicitudResponse,
    estado: EstadoSolicitudesRemotas,
    viewModel: SolicitudesRemotasViewModel
) {
    val opciones = solicitud.operacionesPara(viewModel.usuario)
    var seleccion by rememberSaveable(solicitud.id) { mutableStateOf<OperacionRemota?>(null) }
    LaunchedEffect(solicitud, estado.confirmacion) {
        if (estado.confirmacion != null || seleccion !in opciones) seleccion = null
    }
    opciones.forEach { operacion ->
        OutlinedButton(
            onClick = { seleccion = operacion },
            enabled = !estado.cargando && !estado.detallePorComprobar,
            modifier = Modifier.fillMaxWidth()
        ) { Text(operacion.etiqueta) }
    }
    seleccion?.let { operacion ->
        GestionRemotaDialog(operacion, solicitud, estado, viewModel) { seleccion = null }
    }
}

@Composable
private fun GestionRemotaDialog(
    operacion: OperacionRemota,
    solicitud: SolicitudResponse,
    estado: EstadoSolicitudesRemotas,
    viewModel: SolicitudesRemotasViewModel,
    cerrar: () -> Unit
) {
    var prioridad by rememberSaveable { mutableStateOf<PrioridadRemota?>(null) }
    var tecnicoId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoria by rememberSaveable { mutableStateOf(solicitud.categoria) }
    var texto by rememberSaveable { mutableStateOf("") }
    var enviado by rememberSaveable { mutableStateOf(false) }
    val asignacion = operacion == OperacionRemota.ASIGNAR || operacion == OperacionRemota.REASIGNAR
    val tecnicos = estado.usuarios(RolUsuario.TECNICO).filter { it.id != solicitud.tecnicoId }
    val tecnicoSeleccionado = if (tecnicoId == null) tecnicos.singleOrNull()
        else tecnicos.firstOrNull { it.id == tecnicoId }
    val esRevision = operacion == OperacionRemota.REVISAR
    val categorias = (listOf(solicitud.categoria) + CategoriaSolicitud.entries.map { it.nombre } +
        estado.catalogo.map { it.categoria }).distinct().filter { it.isNotBlank() }
    val editable = !estado.cargando && !estado.detallePorComprobar
    val puedeEnviar = when {
        operacion == OperacionRemota.PRIORIZAR -> prioridad != null && prioridad != solicitud.prioridad
        asignacion -> tecnicoSeleccionado?.id != null
        else -> validarTexto(texto, 2000, operacion.requiereTexto) == null &&
            (!esRevision || categoria == solicitud.categoria || categoria in categorias && validarTexto(categoria, 80) == null)
    }
    AlertDialog(
        onDismissRequest = { if (!estado.guardando) cerrar() },
        title = { Text(operacion.etiqueta) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                when {
                    operacion == OperacionRemota.BAJA_LOGICA ->
                        Text("La solicitud ${solicitud.codigo} saldrá del listado. Se conservarán su historial y evidencias.")
                    operacion == OperacionRemota.PRIORIZAR -> SelectorRemoto(
                        "Nueva prioridad", prioridad?.etiqueta.orEmpty(),
                        PrioridadRemota.entries.filterNot { it == solicitud.prioridad }, { it.etiqueta }, editable
                    ) { prioridad = it }
                    asignacion -> {
                        if (tecnicos.isEmpty()) {
                            Text(if (estado.directorio == null) "Carga el directorio para elegir un técnico."
                                else "No hay otros técnicos disponibles para esta solicitud.")
                            if (estado.directorio == null && !estado.puedeReintentarConsulta) {
                                TextButton(onClick = viewModel::cargarDirectorio, enabled = editable) {
                                    Text("Cargar directorio")
                                }
                            }
                        } else {
                            SelectorRemoto(
                                "Técnico", tecnicoSeleccionado?.nombre ?: tecnicoSeleccionado?.id.orEmpty(), tecnicos,
                                { it.opcionDirectorio() }, editable
                            ) { tecnicoId = it.id }
                            if (tecnicoSeleccionado == null) Text("Selecciona un técnico para continuar.")
                        }
                    }
                    else -> {
                        if (esRevision) {
                            SelectorRemoto("Categoría", categoria, categorias, { it }, editable) { categoria = it }
                        }
                        CampoRemoto(
                            if (operacion.requiereTexto) "Comentario" else "Comentario opcional",
                            texto, { texto = it }, editable,
                            validarTexto(texto, 2000, obligatorio = false), lineas = 3
                        )
                    }
                }
                if (enviado || estado.detallePorComprobar || estado.puedeReintentarConsulta ||
                    (asignacion && estado.directorio == null)
                ) estado.error?.let {
                    Text(it.mensaje, color = MaterialTheme.colorScheme.error)
                }
                if (!estado.detallePorComprobar) RecuperacionRemota(estado, viewModel)
                if (estado.detalleComprobado) {
                    Text("Estado comprobado: ${solicitud.estado.etiqueta}")
                    solicitud.historial.lastOrNull()?.comentario?.let { Text("Último registro: $it") }
                }
            }
        },
        confirmButton = {
            if (estado.detallePorComprobar) {
                RecuperacionRemota(estado, viewModel)
            } else {
                TextButton(
                    enabled = editable && puedeEnviar,
                    onClick = {
                        enviado = true
                        when {
                            operacion == OperacionRemota.BAJA_LOGICA -> viewModel.darDeBaja()
                            operacion == OperacionRemota.PRIORIZAR -> prioridad?.let(viewModel::priorizar)
                            asignacion -> tecnicoSeleccionado?.id?.let(viewModel::asignar)
                            operacion == OperacionRemota.COMENTAR -> viewModel.comentar(texto)
                            else -> viewModel.transicionar(
                                operacion, texto, categoria.takeIf { esRevision && it != solicitud.categoria }
                            )
                        }
                    }
                ) {
                    Text(if (asignacion && estado.cargando && enviado) "Asignando…" else "Confirmar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = cerrar, enabled = !estado.guardando) {
                Text(if (asignacion) "Cancelar" else "Volver")
            }
        }
    )
}
