package com.example.evaluacion.ui.qr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrFormScreen(
    viewModel: QrViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.guardadoExitosamente) {
        if (state.guardadoExitosamente) {
            viewModel.onGuardadoConsumido()
            onGuardadoExitoso()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.id == 0) "Nuevo QR" else "Editar QR") },
                navigationIcon = {
                    TextButton(onClick = onVolver) { Text("Volver") }
                }
            )
        },
        bottomBar = {
            Button(
                onClick = viewModel::guardarQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                enabled = !state.guardando
            ) {
                if (state.guardando) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text("Guardando...")
                    }
                } else {
                    Text(if (state.id == 0) "Guardar QR" else "Guardar cambios")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = state.titulo,
                onValueChange = viewModel::onTituloChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Título") },
                isError = state.tituloError != null,
                supportingText = { state.tituloError?.let { Text(it) } },
                singleLine = true
            )

            OutlinedTextField(
                value = state.descripcion,
                onValueChange = viewModel::onDescripcionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descripción") },
                isError = state.descripcionError != null,
                supportingText = { state.descripcionError?.let { Text(it) } },
                minLines = 3
            )
        }
    }
}
