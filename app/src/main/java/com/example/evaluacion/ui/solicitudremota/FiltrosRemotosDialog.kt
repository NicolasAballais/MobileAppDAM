package com.example.evaluacion.ui.solicitudremota

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.UsuarioResponse

@Composable
internal fun FiltrosRemotosDialog(
    estado: EstadoSolicitudesRemotas,
    viewModel: SolicitudesRemotasViewModel,
    cerrar: () -> Unit
) {
    val filtros = estado.filtros
    var clienteId by rememberSaveable { mutableStateOf(filtros.clienteId) }
    var estadoElegido by rememberSaveable { mutableStateOf(filtros.estado) }
    var prioridad by rememberSaveable { mutableStateOf(filtros.prioridad) }
    var tecnicoId by rememberSaveable { mutableStateOf(filtros.tecnicoId) }
    var soloAtrasadas by rememberSaveable { mutableStateOf(estado.soloAtrasadas) }
    val clientes = estado.usuarios(RolUsuario.CLIENTE)
    val tecnicos = estado.usuarios(RolUsuario.TECNICO)
    val habilitado = !estado.cargando
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Filtrar solicitudes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectorRemoto(
                    "Cliente", estado.nombreUsuario(clienteId) ?: "Todos",
                    listOf(null) + clientes, { it?.opcionDirectorio() ?: "Todos" }, habilitado
                ) { clienteId = it?.id }
                SelectorRemoto(
                    "Estado", estadoElegido?.etiqueta ?: "Todos",
                    listOf(null) + EstadoRemoto.entries, { it?.etiqueta ?: "Todos" }, habilitado
                ) { estadoElegido = it }
                SelectorRemoto(
                    "Prioridad", prioridad?.etiqueta ?: "Todas",
                    listOf(null) + PrioridadRemota.entries, { it?.etiqueta ?: "Todas" }, habilitado
                ) { prioridad = it }
                SelectorRemoto(
                    "Técnico", estado.nombreUsuario(tecnicoId) ?: "Todos",
                    listOf(null) + tecnicos, { it?.opcionDirectorio() ?: "Todos" }, habilitado
                ) { tecnicoId = it?.id }
                FilterChip(selected = soloAtrasadas, onClick = { soloAtrasadas = !soloAtrasadas },
                    label = { Text("Solo atrasadas") }, enabled = habilitado)
                if (estado.directorio == null) {
                    estado.error?.let { Text(it.mensaje) }
                    TextButton(onClick = viewModel::cargarDirectorio, enabled = habilitado) {
                        Text("Cargar directorio")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = habilitado,
                onClick = {
                    viewModel.aplicarFiltros(FiltrosRemotos(clienteId, estadoElegido, prioridad, tecnicoId), soloAtrasadas)
                    cerrar()
                }
            ) { Text("Aplicar filtros") }
        },
        dismissButton = {
            TextButton(
                enabled = habilitado,
                onClick = {
                    viewModel.aplicarFiltros(FiltrosRemotos())
                    cerrar()
                }
            ) { Text("Limpiar") }
        }
    )
}

internal fun EstadoSolicitudesRemotas.usuarios(rol: RolUsuario): List<UsuarioResponse> =
    directorio.orEmpty().filter { !it.id.isNullOrBlank() && it.rol == rol.name }

internal fun EstadoSolicitudesRemotas.nombreUsuario(id: String?): String? =
    directorio.orEmpty().firstOrNull { it.id == id }?.nombre ?: id

internal fun UsuarioResponse.opcionDirectorio(): String = "${nombre ?: id} · $id"
