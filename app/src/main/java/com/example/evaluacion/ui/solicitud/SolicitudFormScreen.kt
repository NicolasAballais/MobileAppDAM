package com.example.evaluacion.ui.solicitud

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.evaluacion.notification.NotificacionHelper
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudFormScreen(
    viewModel: SolicitudViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {

    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var categoriasAbiertas by remember {
        mutableStateOf(false)
    }

    val tomarFotoLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicture()
        ) { exito ->
            viewModel.completarCaptura(exito)
        }

    fun abrirCamara() {
        val archivo = viewModel.prepararCaptura(File(context.filesDir, "evidencias")) ?: return
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                archivo
            )
            tomarFotoLauncher.launch(uri)
        } catch (error: RuntimeException) {
            viewModel.completarCaptura(
                exito = false,
                mensajeError = "No se pudo abrir la cámara."
            )
        }
    }

    val permisoCamaraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { permitido ->

            if (permitido) {
                abrirCamara()
            }
        }

    val cerrarFormulario: () -> Unit = {
        if (viewModel.descartarBorrador()) onVolver()
    }
    BackHandler(onBack = cerrarFormulario)

    LaunchedEffect(
        state.guardadoExitosamente
    ) {

        if (state.guardadoExitosamente) {

            val esEdicion =
                state.id != 0

            NotificacionHelper
                .mostrarSolicitudGuardada(
                    context = context,
                    esEdicion = esEdicion
                )

            viewModel.onGuardadoConsumido()

            onGuardadoExitoso()
        }
    }


    Scaffold(

        topBar = {

            TopAppBar(

                title = {

                    Text(
                        if (state.id == 0) {
                            "Nueva solicitud"
                        } else {
                            "Editar solicitud"
                        }
                    )
                },

                navigationIcon = {

                    TextButton(
                        onClick = cerrarFormulario,
                        enabled = !state.guardando && !state.guardadoExitosamente
                    ) {

                        Text("Volver")
                    }
                }
            )
        },


        bottomBar = {

            Button(
                onClick =
                    viewModel::guardarSolicitud,

                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 12.dp
                    ),

                enabled = state.puedeEditar
            ) {

                if (state.guardando) {

                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        CircularProgressIndicator()

                        Text("Guardando...")
                    }

                } else {

                    Text(
                        if (state.id == 0) {
                            "Guardar solicitud"
                        } else {
                            "Guardar cambios"
                        }
                    )
                }
            }
        }

    ) { innerPadding ->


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
            if (state.cargando) {
                CircularProgressIndicator()
                return@Column
            }
            state.errorCarga?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
                return@Column
            }
            state.mensajeError?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }

            OutlinedTextField(
                value = state.titulo,
                onValueChange =
                    viewModel::onTituloChange,
                modifier =
                    Modifier.fillMaxWidth(),
                enabled = state.puedeEditar,
                label = {
                    Text("Título")
                },
                isError =
                    state.tituloError != null,
                supportingText = {

                    state.tituloError
                        ?.let {
                            Text(it)
                        }
                },
                singleLine = true
            )


            OutlinedTextField(
                value = state.descripcion,
                onValueChange =
                    viewModel::onDescripcionChange,
                modifier =
                    Modifier.fillMaxWidth(),
                enabled = state.puedeEditar,
                label = {
                    Text("Descripción")
                },
                isError =
                    state.descripcionError != null,
                supportingText = {

                    state.descripcionError
                        ?.let {
                            Text(it)
                        }
                },
                minLines = 3
            )


            ExposedDropdownMenuBox(
                expanded = categoriasAbiertas && state.puedeEditar,

                onExpandedChange = {
                    if (state.puedeEditar) categoriasAbiertas = it
                }
            ) {

                OutlinedTextField(
                    value =
                        state.categoria,
                    onValueChange = {},
                    modifier = Modifier
                        .menuAnchor(
                            ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                            enabled = state.puedeEditar
                        )
                        .fillMaxWidth(),
                    enabled = state.puedeEditar,
                    label = {
                        Text("Categoría")
                    },
                    readOnly = true,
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

                        state.categoriaError
                            ?.let {
                                Text(it)
                            }
                    },
                    singleLine = true
                )


                ExposedDropdownMenu(
                    expanded = categoriasAbiertas && state.puedeEditar,

                    onDismissRequest = {
                        categoriasAbiertas =
                            false
                    }
                ) {

                    CategoriaSolicitud
                        .entries
                        .forEach { categoria ->

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        categoria.nombre
                                    )
                                },

                                onClick = {

                                    viewModel
                                        .onCategoriaChange(
                                            categoria.nombre
                                        )

                                    categoriasAbiertas =
                                        false
                                }
                            )
                        }
                }
            }


            OutlinedTextField(
                value = state.servicio,
                onValueChange =
                    viewModel::onServicioChange,
                modifier =
                    Modifier.fillMaxWidth(),
                enabled = state.puedeEditar,
                label = {
                    Text(
                        "Servicio relacionado"
                    )
                },
                isError =
                    state.servicioError != null,
                supportingText = {

                    state.servicioError
                        ?.let {
                            Text(it)
                        }
                },
                singleLine = true
            )


            // EVIDENCIAS FOTOGRÁFICAS

            Text(
                text = "Evidencias fotográficas",
                style =
                    MaterialTheme.typography.titleMedium
            )


            if (state.evidencias.isEmpty()) {

                Text(
                    text =
                        "La solicitud no tiene fotografías adjuntas.",
                    style =
                        MaterialTheme.typography.bodyMedium
                )

            } else {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(
                            rememberScrollState()
                        ),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {


                    state.evidencias
                        .forEach { evidencia ->


                            Box(
                                modifier =
                                    Modifier.size(140.dp)
                            ) {


                                AsyncImage(
                                    model =
                                        File(
                                            evidencia.rutaImagen
                                        ),
                                    contentDescription =
                                        "Evidencia fotográfica",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(
                                            RoundedCornerShape(
                                                12.dp
                                            )
                                        ),
                                    contentScale =
                                        ContentScale.Crop
                                )


                                IconButton(
                                    enabled = state.puedeEditar,
                                    onClick = {

                                        viewModel
                                            .eliminarEvidencia(
                                                evidencia
                                            )
                                    },

                                    modifier =
                                        Modifier.align(
                                            Alignment.TopEnd
                                        )
                                ) {

                                    Icon(
                                        imageVector =
                                            Icons.Default.Delete,
                                        contentDescription =
                                            "Eliminar evidencia"
                                    )
                                }
                            }
                        }
                }
            }


            Button(
                enabled = state.puedeEditar,
                onClick = {

                    val tienePermiso =
                        ContextCompat
                            .checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) ==
                                PackageManager
                                    .PERMISSION_GRANTED


                    if (tienePermiso) {

                        abrirCamara()

                    } else {

                        permisoCamaraLauncher
                            .launch(
                                Manifest.permission.CAMERA
                            )
                    }
                },

                modifier =
                    Modifier.fillMaxWidth()
            ) {

                Icon(
                    imageVector =
                        Icons.Default.CameraAlt,
                    contentDescription = null
                )

                Text(
                    text =
                        "  Agregar evidencia fotográfica"
                )
            }
        }
    }
}
