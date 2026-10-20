package com.example.evaluacion.ui.qr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Códigos QR") },
                navigationIcon = {
                    TextButton(onClick = onVolver) {
                        Text("Volver")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onNuevoQr,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Nuevo QR")
            }

            if (qrs.isEmpty()) {
                Text("Todavía no hay códigos QR.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qrs, key = { it.id }) { qr ->
                        Card(
                            onClick = { onEditarQr(qr.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(qr.titulo)
                                Text("Código: ${qr.codigo}")
                                Text(qr.descripcion)
                                Text("Estado: ${qr.estado}")
                            }
                        }
                    }
                }
            }
        }
    }
}

