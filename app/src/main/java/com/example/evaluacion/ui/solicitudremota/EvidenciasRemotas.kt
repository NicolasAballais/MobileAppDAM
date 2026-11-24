package com.example.evaluacion.ui.solicitudremota

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.solicitud.recordarCapturaFoto

@Composable
internal fun EvidenciasRemotas(
    solicitud: SolicitudResponse,
    estado: EstadoSolicitudesRemotas,
    viewModel: SolicitudesRemotasViewModel
) {
    val capturar = recordarCapturaFoto(
        preparar = viewModel::prepararFoto,
        completar = { viewModel.completarFoto(it) },
        informarError = { viewModel.completarFoto(false, it) },
        permisoDenegado = { viewModel.informarErrorFoto("Autoriza el uso de la cámara para adjuntar una foto.") }
    )
    val puedeAdjuntar = solicitud.permiteAdjuntar(viewModel.usuario)
    val disponible = !estado.cargando && !estado.capturandoFoto
    HorizontalDivider()
    Text("Evidencias fotográficas", style = MaterialTheme.typography.titleMedium)
    if (solicitud.evidencias.isEmpty()) Text("Todavía no hay fotos adjuntas.")
    solicitud.evidencias.forEach { evidencia ->
        TextButton(onClick = { viewModel.verFoto(evidencia) }, enabled = disponible) {
            Text("Ver ${evidencia.nombre}")
        }
        estado.fotoConsultada?.takeIf { it.id == evidencia.id }?.let { foto ->
            ImagenRemota(foto.contenido, "Evidencia ${evidencia.nombre}")
            TextButton(onClick = viewModel::ocultarFoto) { Text("Cerrar foto") }
        }
    }
    val pendiente = estado.fotoPendiente
    if (pendiente != null && !estado.capturandoFoto) {
        ImagenRemota(pendiente.archivo, "Foto pendiente")
        if (!puedeAdjuntar) Text("El estado actual no permite subir esta foto.")
        Button(onClick = viewModel::subirFoto, enabled = disponible && puedeAdjuntar && !estado.detallePorComprobar) {
            Text("Subir foto")
        }
        TextButton(onClick = viewModel::descartarFoto, enabled = disponible) { Text("Descartar foto") }
    } else if (puedeAdjuntar) {
        Button(onClick = capturar, enabled = disponible && !estado.detallePorComprobar) {
            Text("Tomar foto")
        }
    }
}

@Composable
private fun ImagenRemota(datos: Any, descripcion: String) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(datos)
            .memoryCachePolicy(CachePolicy.DISABLED).diskCachePolicy(CachePolicy.DISABLED).build(),
        contentDescription = descripcion,
        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
    )
}
