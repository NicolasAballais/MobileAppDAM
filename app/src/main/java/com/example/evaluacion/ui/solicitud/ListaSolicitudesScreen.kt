package com.example.evaluacion.ui.solicitud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import com.example.evaluacion.notification.AvisosSolicitudes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaSolicitudesScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onNuevaSolicitud: () -> Unit,
    onEditarSolicitud: (Int) -> Unit,
    demo: Boolean = false
) {

    val solicitudes by viewModel.solicitudes.collectAsState()

    var solicitudSeleccionadaId by remember {
        mutableStateOf<Int?>(null)
    }

    var confirmarEliminacion by remember {
        mutableStateOf(false)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (demo) {
                        Column {
                            Text("Demostración local")
                            Text("Sin conexión · Usa datos ficticios", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Text(text = "Solicitudes")
                    }
                },

                navigationIcon = {

                    IconButton(
                        onClick = onVolver
                    ) {

                        Icon(
                            imageVector =
                                Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription =
                                if (demo) "Volver al inicio de sesión" else "Volver al menú principal"
                        )
                    }
                }
            )
        },


        bottomBar = { AvisosSolicitudes() },
        floatingActionButton = {

            FloatingActionButton(
                onClick = onNuevaSolicitud
            ) {

                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Nueva solicitud"
                )
            }
        }

    ) { innerPadding ->

        if (solicitudes.isEmpty()) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),

                verticalArrangement =
                    Arrangement.Center
            ) {

                Text(
                    text =
                        "No existen solicitudes registradas.",
                    style =
                        MaterialTheme.typography.titleMedium
                )

                Text(
                    text =
                        "Presiona + para crear la primera solicitud.",
                    modifier =
                        Modifier.padding(top = 8.dp)
                )
            }

        } else {

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),

                contentPadding =
                    PaddingValues(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {


                items(
                    items = solicitudes,
                    key = { solicitud ->
                        solicitud.id
                    }
                ) { solicitud ->


                    Card(
                        modifier = Modifier
                            .fillMaxWidth()

                            .animateContentSize()

                            .clickable {

                                solicitudSeleccionadaId =
                                    if (
                                        solicitudSeleccionadaId ==
                                        solicitud.id
                                    ) {
                                        null
                                    } else {
                                        solicitud.id
                                    }
                            }
                    ) {


                        Column(
                            modifier =
                                Modifier.padding(16.dp),

                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {

                            Text(
                                text = solicitud.codigo,
                                style =
                                    MaterialTheme.typography.labelLarge
                            )

                            Text(
                                text = solicitud.titulo,
                                style =
                                    MaterialTheme.typography.titleMedium
                            )

                            Text(
                                text =
                                    "Categoría: ${solicitud.categoria}"
                            )

                            Text(
                                text =
                                    "Estado: ${solicitud.estado}"
                            )

                            AnimatedVisibility(

                                visible =
                                    solicitudSeleccionadaId ==
                                            solicitud.id,

                                enter =
                                    fadeIn() +
                                            expandVertically(),

                                exit =
                                    fadeOut() +
                                            shrinkVertically()

                            ) {


                                Column(
                                    verticalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {

                                    Button(
                                        onClick = {

                                            onEditarSolicitud(
                                                solicitud.id
                                            )
                                        },

                                        modifier =
                                            Modifier.fillMaxWidth()
                                    ) {

                                        Icon(
                                            imageVector =
                                                Icons.Default.Edit,
                                            contentDescription =
                                                null
                                        )

                                        Text(
                                            text =
                                                "  Editar solicitud"
                                        )
                                    }

                                    Button(
                                        onClick = {

                                            confirmarEliminacion =
                                                true
                                        },

                                        modifier =
                                            Modifier.fillMaxWidth()
                                    ) {

                                        Icon(
                                            imageVector =
                                                Icons.Default.Delete,
                                            contentDescription =
                                                null
                                        )

                                        Text(
                                            text =
                                                "  Eliminar solicitud"
                                        )
                                    }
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

            onDismissRequest = {
                confirmarEliminacion = false
            },

            title = {
                Text(text = "Eliminar solicitud")
            },

            text = {

                Text(
                    text =
                        "¿Seguro que quieres eliminar esta solicitud? " +
                                "Esta acción no se puede deshacer."
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {

                        solicitudSeleccionadaId?.let(
                            viewModel::eliminarSolicitud
                        )

                        solicitudSeleccionadaId = null

                        confirmarEliminacion = false
                    }
                ) {

                    Icon(
                        imageVector =
                            Icons.Default.Delete,
                        contentDescription = null
                    )

                    Text(text = "  Eliminar")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        confirmarEliminacion = false
                    }
                ) {

                    Text(text = "Cancelar")
                }
            }
        )
    }
}
