package com.example.evaluacion.ui.qr

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QrFormScreen(
    viewModel: QrViewModel,
    onVolver: () -> Unit,
    onGuardadoExitoso: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var escaneando by remember { mutableStateOf(false) }
    var contenidoEscaneado by remember { mutableStateOf<String?>(null) }
    var permisoDenegado by remember { mutableStateOf(false) }

    val tienePermisoCamara = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    val permisoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        permisoDenegado = !concedido
        if (concedido) escaneando = true
    }

    fun comenzarEscaneo() {
        contenidoEscaneado = null
        permisoDenegado = false
        if (tienePermisoCamara) {
            escaneando = true
        } else {
            permisoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    fun abrirQrEscaneado(contenido: String) {
        val texto = contenido.trim()
        val url = if ("://" in texto) texto else "https://$texto"
        val uri = Uri.parse(url)
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            Toast.makeText(context, "El QR escaneado no contiene un enlace web.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una aplicación para abrir este enlace.", Toast.LENGTH_SHORT).show()
        }
    }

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
                navigationIcon = { TextButton(onClick = onVolver) { Text("Volver") } }
            )
        },
        bottomBar = {
            when {
                contenidoEscaneado != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = ::comenzarEscaneo,
                            modifier = Modifier.weight(1f),
                            enabled = !state.guardando
                        ) {
                            Text("Volver a escanear")
                        }
                        Button(
                            onClick = {
                                contenidoEscaneado?.let(viewModel::guardarQrEscaneado)
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !state.guardando
                        ) {
                            if (state.guardando) {
                                CircularProgressIndicator()
                            } else {
                                Text("Guardar QR")
                            }
                        }
                    }
                }

                escaneando -> {
                    TextButton(
                        onClick = { escaneando = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) { Text("Cancelar escaneo") }
                }

                else -> {
                    Button(
                        onClick = if (state.id == 0) {
                            { viewModel.guardarQr() }
                        } else {
                            viewModel::guardarQr
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        enabled = !state.guardando && state.id != 0
                    ) {
                        if (state.guardando) {
                            CircularProgressIndicator()
                        } else if (state.id == 0) {
                            Text("Escanea un QR antes de guardar")
                        } else {
                            Text("Guardar cambios")
                        }
                    }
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
            if (escaneando) {
                Text(
                    "Enfoca un código QR dentro del recuadro",
                    style = MaterialTheme.typography.titleMedium
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    contentAlignment = Alignment.Center
                ) {
                    QrScanner(
                        onQrScanned = { contenido ->
                            contenidoEscaneado = contenido
                            escaneando = false
                            permisoDenegado = false
                        }
                    )
                    Surface(
                        modifier = Modifier.size(250.dp),
                        color = Color.Transparent,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    ) {}
                }
            } else {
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

                if (contenidoEscaneado == null) {
                    Button(
                        onClick = ::comenzarEscaneo,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Escanear QR")
                    }
                }

                if (permisoDenegado) {
                    Text(
                        "Se necesita permiso para usar la cámara y escanear un QR.",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                contenidoEscaneado?.let { contenido ->
                    Text("QR detectado", style = MaterialTheme.typography.titleMedium)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = contenido,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    Button(
                        onClick = { abrirQrEscaneado(contenido) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ir al QR escaneado")
                    }
                }

                state.errorGuardado?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
