package com.example.evaluacion.ui.qr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaQrScreen(
    viewModel: QrViewModel,
    onVolver: () -> Unit,
    onNuevoQr: () -> Unit,
    onEditarQr: (Int) -> Unit
) {
    val qrs by viewModel.qrs.collectAsState()
    var qrSeleccionadoId by remember { mutableStateOf<Int?>(null) }
    var confirmarEliminacion by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun abrirQr(contenido: String) {
        val texto = contenido.trim()
        val uri = Uri.parse(if ("://" in texto) texto else "https://$texto")
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            Toast.makeText(context, "Este QR no contiene un enlace web.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación para abrir el enlace.", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Códigos QR") },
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
                    viewModel.nuevoQr()
                    onNuevoQr()
                }
            ) {
                Text("+")
            }
        }
    ) { innerPadding ->
        if (qrs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("Todavía no hay códigos QR.", style = MaterialTheme.typography.titleMedium)
                Text("Presiona + para crear el primero.", modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(qrs, key = { it.id }) { qr ->
                    Card(
                        onClick = { qrSeleccionadoId = qr.id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(qr.titulo, style = MaterialTheme.typography.titleMedium)
                            Text("Código: ${qr.codigo}")
                            Text(qr.descripcion)
                            Text("Estado: ${qr.estado}")
                            if (qrSeleccionadoId == qr.id) {
                                Button(
                                    onClick = { abrirQr(qr.codigo) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Ir al QR")
                                }
                                Button(
                                    onClick = { onEditarQr(qr.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Editar QR")
                                }
                                Button(
                                    onClick = { confirmarEliminacion = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Eliminar QR")
                                }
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
            title = { Text("Eliminar QR") },
            text = { Text("¿Seguro que quieres eliminar este QR? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        qrSeleccionadoId?.let(viewModel::eliminarQr)
                        qrSeleccionadoId = null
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
