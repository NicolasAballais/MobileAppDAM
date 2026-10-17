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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp


// Pantalla encargada de mostrar las solicitudes almacenadas.
//
// Recibe el ViewModel para observar la lista reactiva de Room.
//
// Los callbacks permiten que la navegación se mantenga fuera
// de la lógica visual de esta pantalla.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaSolicitudesScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onNuevaSolicitud: () -> Unit,
    onEditarSolicitud: (Int) -> Unit
) {

    // Observa el StateFlow del ViewModel.
    //
    // Cuando Room cambia y el ViewModel recibe una nueva lista,
    // Compose vuelve a dibujar automáticamente esta pantalla.
    val solicitudes by viewModel.solicitudes.collectAsState()


    // Scaffold entrega una estructura base Material 3.
    // Contiene:
    // - Barra superior.
    // - Contenido principal.
    // - Botón flotante para agregar solicitudes.
    Scaffold(

        topBar = {

            TopAppBar(

                title = {
                    Text(text = "Solicitudes")
                },

                // Botón compacto para regresar al menú principal.
                //
                // Se utiliza una flecha para mantener el patrón
                // habitual de navegación de Android.
                navigationIcon = {

                    IconButton(
                        onClick = onVolver
                    ) {

                        Text(
                            text = "←",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            )
        },


        floatingActionButton = {

            // Botón para comenzar el registro
            // de una nueva solicitud.
            FloatingActionButton(

                onClick = {

                    // Limpia el formulario anterior.
                    viewModel.nuevaSolicitud()

                    // Solicita navegar al formulario.
                    onNuevaSolicitud()
                }

            ) {

                Text(text = "+")
            }
        }

    ) { innerPadding ->


        // Si no existen solicitudes todavía,
        // se muestra un mensaje informativo.
        if (solicitudes.isEmpty()) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),

                verticalArrangement = Arrangement.Center
            ) {

                Text(
                    text = "No existen solicitudes registradas.",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = "Presiona el botón + para crear la primera solicitud.",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }


        } else {


            // Lista vertical eficiente para mostrar
            // las solicitudes almacenadas.
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),

                contentPadding = PaddingValues(16.dp),

                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {


                // Genera una tarjeta por cada solicitud.
                // El ID de Room permite identificar
                // cada elemento de forma estable.
                items(
                    items = solicitudes,
                    key = { solicitud ->
                        solicitud.id
                    }
                ) { solicitud ->


                    // Al tocar una tarjeta se envía
                    // el ID de la solicitud para editarla.
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {

                                onEditarSolicitud(
                                    solicitud.id
                                )
                            }
                    ) {


                        Column(
                            modifier = Modifier.padding(16.dp),

                            verticalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {


                            // Código único.
                            Text(
                                text = solicitud.codigo,
                                style = MaterialTheme.typography.labelLarge
                            )


                            // Título de la solicitud.
                            Text(
                                text = solicitud.titulo,
                                style = MaterialTheme.typography.titleMedium
                            )


                            // Categoría seleccionada.
                            Text(
                                text = "Categoría: ${solicitud.categoria}",
                                style = MaterialTheme.typography.bodyMedium
                            )


                            // Estado actual.
                            Text(
                                text = "Estado: ${solicitud.estado}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}