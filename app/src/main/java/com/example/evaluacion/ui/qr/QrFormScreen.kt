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
fun QrFormScreen(
    viewModel: QrViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {

    val state by viewModel.uiState.collectAsState()

    // Cuando el ViewModel informa que el guardado
    // terminó correctamente, se vuelve a la lista.
    LaunchedEffect(
        state.guardadoExitosamente
    ) {

        if (state.guardadoExitosamente) {

            viewModel.onGuardadoConsumido()

            onGuardadoExitoso()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                // El título cambia según si
                // estamos creando o editando.
                title = {

                    Text(
                        text =
                            if (state.id == 0) {

                                "Nuevo Qr"

                            } else {

                                "Editar Qr"
                            }
                    )
                },


                navigationIcon = {
                    // Permite regresar a la lista
                    // sin guardar los cambios.
                    TextButton(
                        onClick = onVolver
                    ) {

                        Text(
                            text = "Volver"
                        )
                    }
                }
            )
        }

    ) { innerPadding ->
        // El formulario puede desplazarse verticalmente
        // cuando no cabe completo en la pantalla.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(
                    rememberScrollState()
                ),

            verticalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            // =========================================================
            // TÍTULO
            // =========================================================
            OutlinedTextField(
                value = state.titulo,
                // Cada modificación se envía al ViewModel.
                onValueChange =
                    viewModel::onTituloChange,
                modifier =
                    Modifier.fillMaxWidth(),
                label = {
                    Text(text = "Título")
                },

                // La pantalla no decide si existe error.
                // Solamente muestra el valor entregado por UiState.
                isError =
                    state.tituloError != null,
                supportingText = {
                    state.tituloError?.let { error ->
                        Text(
                            text = error
                        )
                    }
                },

                singleLine = true
            )

            // =========================================================
            // DESCRIPCIÓN
            // =========================================================
            OutlinedTextField(
                value = state.descripcion,
                onValueChange =
                    viewModel::onDescripcionChange,
                modifier =
                    Modifier.fillMaxWidth(),
                label = {
                    Text(
                        text = "Descripción"
                    )
                },

                isError =
                    state.descripcionError != null,
                supportingText = {
                    state.descripcionError?.let { error ->
                        Text(
                            text = error
                        )
                    }
                },
                minLines = 3
            )

            // =========================================================
            // GUARDAR
            // =========================================================

            Button(
                // La pantalla no realiza validaciones.
                //
                // Toda la validación y persistencia
                // se ejecuta desde el ViewModel.
                onClick = {

                    viewModel.guardarQr()
                },
                modifier =
                    Modifier.fillMaxWidth(),
                enabled =
                    !state.guardando
            ) {


                if (state.guardando) {
                    // Retroalimentación visual
                    // durante el guardado.
                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text =
                                "Guardando..."
                        )
                    }
                } else {
                    // Cambia el texto según
                    // creación o edición.
                    Text(
                        text =
                            if (state.id == 0) {

                                "Guardar qr"

                            } else {

                                "Guardar cambios"
                            }
                    )
                }
            }
        }
    }
}