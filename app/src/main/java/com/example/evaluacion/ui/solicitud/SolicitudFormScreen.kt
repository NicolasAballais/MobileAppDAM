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


// Pantalla utilizada tanto para crear como para editar solicitudes.
//
// La pantalla NO contiene las reglas de validación
// ni guarda directamente en Room.
//
// Solamente:
// - Muestra el estado entregado por el ViewModel.
// - Envía al ViewModel las acciones del usuario.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudFormScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {


    // Observa el estado actual del formulario.
    //
    // Cuando el ViewModel modifica UiState,
    // Compose actualiza automáticamente la interfaz.
    val state by viewModel.uiState.collectAsState()


    // Controla solamente la apertura visual
    // del selector de categorías.
    //
    // No corresponde a lógica de negocio,
    // por eso puede mantenerse con remember.
    var categoriasAbiertas by remember {
        mutableStateOf(false)
    }


    // Cuando el ViewModel informa que el guardado
    // terminó correctamente, se vuelve a la lista.
    LaunchedEffect(
        state.guardadoExitosamente
    ) {

        if (state.guardadoExitosamente) {

            // Limpia el evento para evitar que
            // vuelva a ejecutarse posteriormente.
            viewModel.onGuardadoConsumido()

            // Solicita regresar a la lista.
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

                                "Nueva solicitud"

                            } else {

                                "Editar solicitud"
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
            // CATEGORÍA
            // =========================================================
            // Componente Material 3 diseñado específicamente
            // para campos con opciones desplegables.
            ExposedDropdownMenuBox(

                expanded = categoriasAbiertas,

                onExpandedChange = {

                    categoriasAbiertas =
                        !categoriasAbiertas
                }

            ) {

                // Campo visible del selector.
                //
                // Es readOnly porque el usuario
                // no puede escribir una categoría cualquiera.
                OutlinedTextField(

                    value = state.categoria,

                    onValueChange = {},

                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),

                    label = {

                        Text(
                            text = "Categoría"
                        )
                    },

                    readOnly = true,

                    // Flecha visual que indica
                    // que existe un menú desplegable.
                    trailingIcon = {
                        ExposedDropdownMenuDefaults
                            .TrailingIcon(
                                expanded =
                                    categoriasAbiertas
                            )
                    },

                    isError =
                        state.categoriaError != null,
                    supportingText = {
                        state.categoriaError?.let { error ->
                            Text(
                                text = error
                            )
                        }
                    },

                    singleLine = true
                )

                // Menú que contiene el catálogo completo.
                ExposedDropdownMenu(
                    expanded = categoriasAbiertas,
                    onDismissRequest = {
                        categoriasAbiertas = false
                    }

                ) {

                    // Recorre todos los valores
                    // definidos en CategoriaSolicitud.
                    CategoriaSolicitud.entries
                        .forEach { categoria ->

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text =
                                            categoria.nombre
                                    )
                                },

                                onClick = {
                                    // Envía al ViewModel
                                    // la categoría elegida.
                                    viewModel
                                        .onCategoriaChange(
                                            categoria.nombre
                                        )

                                    // Cierra el menú.
                                    categoriasAbiertas = false
                                }
                            )
                        }
                }
            }

            // =========================================================
            // SERVICIO RELACIONADO
            // =========================================================

            OutlinedTextField(
                value = state.servicio,
                onValueChange =
                    viewModel::onServicioChange,
                modifier =
                    Modifier.fillMaxWidth(),
                label = {
                    Text(
                        text =
                            "Servicio relacionado"
                    )
                },

                isError =
                    state.servicioError != null,
                supportingText = {
                    state.servicioError?.let { error ->
                        Text(
                            text = error
                        )
                    }
                },

                singleLine = true
            )

            // =========================================================
            // EVIDENCIA
            // =========================================================
            // Esta sección será reemplazada posteriormente
            // por la integración real con la cámara.
            Text(
                text =
                    if (state.evidenciaUri == null) {
                        "Sin evidencia fotográfica"
                    } else {
                        "Evidencia fotográfica asociada"
                    }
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

                    viewModel.guardarSolicitud()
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

                                "Guardar solicitud"

                            } else {

                                "Guardar cambios"
                            }
                    )
                }
            }
        }
    }
}