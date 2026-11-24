package com.example.evaluacion.ui.solicitud

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

@Composable
internal fun recordarCapturaFoto(
    preparar: () -> File?,
    completar: (Boolean) -> Unit,
    informarError: (String) -> Unit,
    permisoDenegado: () -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    val tomarFoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), completar)
    val abrir = abrir@{
        val archivo = preparar() ?: return@abrir
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
            tomarFoto.launch(uri)
        } catch (_: RuntimeException) {
            informarError("No se pudo abrir la cámara.")
        }
    }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido ->
        if (permitido) abrir() else permisoDenegado()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            abrir()
        } else {
            pedirPermiso.launch(Manifest.permission.CAMERA)
        }
    }
}
