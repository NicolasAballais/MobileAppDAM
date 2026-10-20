package com.example.evaluacion.ui.solicitud

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaSolicitudesScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onNuevaSolicitud: () -> Unit,
    onEditarSolicitud: (Int) -> Unit
) {
    val solicitudes by viewModel.solicitudes.collectAsState()
    var solicitudSeleccionadaId by remember { mutableStateOf<Int?>(null) }
    var confirmarEliminacion by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Solicitudes") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Text("←", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.nuevaSolicitud()
                    onNuevaSolicitud()
                }
            ) { Text("+") }
        }
    ) { innerPadding ->
        if (solicitudes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("No existen solicitudes registradas.", style = MaterialTheme.typography.titleMedium)
                Text("Presiona + para crear la primera solicitud.", modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(solicitudes, key = { it.id }) { solicitud ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { solicitudSeleccionadaId = solicitud.id }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(solicitud.codigo, style = MaterialTheme.typography.labelLarge)
                            Text(solicitud.titulo, style = MaterialTheme.typography.titleMedium)
                            Text("Categoría: ${solicitud.categoria}")
                            Text("Estado: ${solicitud.estado}")
                            if (solicitudSeleccionadaId == solicitud.id) {
                                Button(
                                    onClick = { onEditarSolicitud(solicitud.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Editar solicitud") }
                                Button(
                                    onClick = { confirmarEliminacion = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Eliminar solicitud") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmarEliminacion) {
        AlertDialog(
            onDismissRequest = { confirmarEliminacion = false },
            title = { Text("Eliminar solicitud") },
            text = { Text("¿Seguro que quieres eliminar esta solicitud? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        solicitudSeleccionadaId?.let(viewModel::eliminarSolicitud)
                        solicitudSeleccionadaId = null
                        confirmarEliminacion = false
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminacion = false }) { Text("Cancelar") }
            }
        )
    }
}
