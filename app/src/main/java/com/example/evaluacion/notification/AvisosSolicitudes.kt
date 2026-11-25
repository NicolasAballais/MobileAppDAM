package com.example.evaluacion.notification

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal fun AvisosSolicitudes() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val contexto = LocalContext.current
    val permiso = Manifest.permission.POST_NOTIFICATIONS
    fun concedido() = ContextCompat.checkSelfPermission(contexto, permiso) == PackageManager.PERMISSION_GRANTED
    var activo by remember(contexto) { mutableStateOf(concedido()) }
    var rechazado by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { activo = concedido() }
    val solicitar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { aceptado ->
        activo = aceptado
        rechazado = !aceptado
    }
    if (!activo) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            TextButton(onClick = { solicitar.launch(permiso) }) { Text("Activar avisos de guardado") }
            if (rechazado) Text("Puedes seguir usando tus solicitudes sin avisos.", Modifier.padding(bottom = 8.dp))
        }
    }
}
