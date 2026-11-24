package com.example.evaluacion.ui.qr

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clipToBounds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrFormScreen(
    onVolver: () -> Unit,
    onConsultarSolicitud: (String) -> Unit,
    remoto: Boolean = false,
    cargando: Boolean = false,
    mensaje: String? = null,
    lector: @Composable ((String) -> Unit) -> Unit = { QrScanner(onQrScanned = it) }
) {

    val context = LocalContext.current

    var escaneando by remember {
        mutableStateOf(false)
    }

    var contenidoEscaneado by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var permisoDenegado by remember {
        mutableStateOf(false)
    }

    fun comenzarEscaneo() {
        contenidoEscaneado = null
        permisoDenegado = false
        escaneando = true
    }

    val permisoCamaraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->

            if (concedido) {
                comenzarEscaneo()
            } else {
                permisoDenegado = true
            }
        }

    fun solicitarEscaneo() {

        val tienePermiso =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

        if (tienePermiso) {
            comenzarEscaneo()
        } else {
            permisoCamaraLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (remoto) "Consultar solicitud remota por QR" else "Consultar solicitud por QR")
                },
                navigationIcon = {
                    TextButton(
                        onClick = onVolver
                    ) {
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {
            if (cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            when {

                escaneando -> {

                    Text(
                        text = "Escanea el código de seguimiento",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        if (remoto) "El QR debe contener SOL- y 24 caracteres hexadecimales."
                        else "El QR debe contener el código de una solicitud, por ejemplo SOL-ABC12345."
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clipToBounds(),
                        contentAlignment = Alignment.Center
                    ) {

                        lector { contenido ->
                            contenidoEscaneado = contenido.trim()
                            escaneando = false
                        }

                        Surface(
                            modifier = Modifier.size(250.dp),
                            color = Color.Transparent,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                2.dp,
                                MaterialTheme.colorScheme.primary
                            )
                        ) {}
                    }

                    TextButton(
                        onClick = {
                            escaneando = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar escaneo")
                    }
                }

                contenidoEscaneado != null -> {

                    Text(
                        text = "Código detectado",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text(
                            text = contenidoEscaneado.orEmpty(),
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    Button(
                        enabled = !cargando,
                        onClick = {
                            contenidoEscaneado?.let(
                                onConsultarSolicitud
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Consultar solicitud")
                    }

                    Button(
                        enabled = !cargando,
                        onClick = {
                            solicitarEscaneo()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Escanear otro código")
                    }
                }

                else -> {

                    Text(
                        text = "Escanea el QR asociado a una solicitud para consultar su información."
                    )

                    Button(
                        onClick = {
                            solicitarEscaneo()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Escanear código QR")
                    }

                    if (permisoDenegado) {

                        Text(
                            text = "Se necesita permiso de cámara para leer códigos QR.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
