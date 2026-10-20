package com.example.evaluacion.ui.solicitud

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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudFormScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var categoriasAbiertas by remember { mutableStateOf(false) }

    LaunchedEffect(state.guardadoExitosamente) {
        if (state.guardadoExitosamente) {
            viewModel.onGuardadoConsumido()
            onGuardadoExitoso()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (state.id == 0) "Nueva solicitud" else "Editar solicitud")
                },
                navigationIcon = {
                    TextButton(onClick = onVolver) { Text("Volver") }
                }
            )
        },
        bottomBar = {
            Button(
                onClick = viewModel::guardarSolicitud,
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
                    Text(if (state.id == 0) "Guardar solicitud" else "Guardar cambios")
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

            ExposedDropdownMenuBox(
                expanded = categoriasAbiertas,
                onExpandedChange = { categoriasAbiertas = !categoriasAbiertas }
            ) {
                OutlinedTextField(
                    value = state.categoria,
                    onValueChange = {},
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    label = { Text("Categoría") },
                    readOnly = true,
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoriasAbiertas)
                    },
                    isError = state.categoriaError != null,
                    supportingText = { state.categoriaError?.let { Text(it) } },
                    singleLine = true
                )
                ExposedDropdownMenu(
                    expanded = categoriasAbiertas,
                    onDismissRequest = { categoriasAbiertas = false }
                ) {
                    CategoriaSolicitud.entries.forEach { categoria ->
                        DropdownMenuItem(
                            text = { Text(categoria.nombre) },
                            onClick = {
                                viewModel.onCategoriaChange(categoria.nombre)
                                categoriasAbiertas = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.servicio,
                onValueChange = viewModel::onServicioChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Servicio relacionado") },
                isError = state.servicioError != null,
                supportingText = { state.servicioError?.let { Text(it) } },
                singleLine = true
            )
        }
    }
}
