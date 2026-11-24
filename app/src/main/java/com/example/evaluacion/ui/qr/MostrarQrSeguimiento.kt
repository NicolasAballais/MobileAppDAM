package com.example.evaluacion.ui.qr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MostrarQrSeguimiento(codigo: String) {
    if (!esCodigoSeguimientoRemoto(codigo)) return
    var visible by rememberSaveable(codigo) { mutableStateOf(false) }
    TextButton(onClick = { visible = true }) { Text("Mostrar QR") }
    if (visible) QrSeguimientoDialog(codigo) { visible = false }
}

@Composable
private fun QrSeguimientoDialog(codigo: String, cerrar: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagen by produceState<Bitmap?>(null, codigo) {
        value = withContext(Dispatchers.Default) { generarQrSeguimiento(codigo) }
    }
    var preparando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Código QR") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val qr = imagen
                if (qr == null) {
                    CircularProgressIndicator()
                } else {
                    Image(qr.asImageBitmap(), "QR de seguimiento", Modifier.size(240.dp))
                }
                Text(codigo)
                if (error) Text("No se pudo compartir el QR.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = imagen != null && !preparando, onClick = {
                val qr = imagen ?: return@TextButton
                preparando = true
                error = false
                scope.launch {
                    try {
                        val compartir = withContext(Dispatchers.IO) { prepararCompartirQr(context, qr) }
                        context.startActivity(Intent.createChooser(compartir, "Compartir QR"))
                    } catch (_: IOException) {
                        error = true
                    } catch (_: ActivityNotFoundException) {
                        error = true
                    } finally {
                        preparando = false
                    }
                }
            }) { Text("Compartir QR") }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text("Cerrar") } }
    )
}
