package com.example.evaluacion.data.repository

import androidx.room.withTransaction
import com.example.evaluacion.data.local.AppDatabase
import com.example.evaluacion.data.local.EvidenciaEntity
import com.example.evaluacion.data.local.SolicitudEntity
import kotlinx.coroutines.flow.Flow

data class SolicitudGuardada(
    val evidencias: List<EvidenciaEntity>,
    val archivosRetirados: List<String>
)

class SolicitudRepository(
    private val database: AppDatabase
) {
    private val solicitudDao = database.solicitudDao()
    private val evidenciaDao = database.evidenciaDao()

    val solicitudes: Flow<List<SolicitudEntity>> =
        solicitudDao.obtenerTodas()

    suspend fun obtenerPorId(id: Int): SolicitudEntity? {
        return solicitudDao.obtenerPorId(id)
    }

    suspend fun guardarConEvidencias(
        solicitud: SolicitudEntity,
        nuevasEvidencias: List<EvidenciaEntity>,
        evidenciasEliminadas: List<EvidenciaEntity>
    ): SolicitudGuardada = database.withTransaction {
        val solicitudId = if (solicitud.id == 0) {
            solicitudDao.insertar(solicitud).toInt()
        } else {
            val existente = checkNotNull(solicitudDao.obtenerPorId(solicitud.id))
            solicitudDao.actualizar(
                existente.copy(
                    titulo = solicitud.titulo,
                    descripcion = solicitud.descripcion,
                    categoria = solicitud.categoria,
                    servicio = solicitud.servicio
                )
            )
            existente.id
        }

        evidenciasEliminadas.forEach { evidenciaDao.eliminarPorId(it.id) }
        nuevasEvidencias.forEach { evidenciaDao.insertar(it.copy(solicitudId = solicitudId)) }
        SolicitudGuardada(
            evidencias = evidenciaDao.obtenerPorSolicitud(solicitudId),
            archivosRetirados = archivosSinReferencias(evidenciasEliminadas)
        )
    }

    suspend fun eliminarPorId(id: Int): List<String> = database.withTransaction {
        val evidencias = evidenciaDao.obtenerPorSolicitud(id)
        solicitudDao.eliminarPorId(id)
        archivosSinReferencias(evidencias)
    }

    private suspend fun archivosSinReferencias(evidencias: List<EvidenciaEntity>): List<String> =
        evidencias.map { it.rutaImagen }.distinct().filterNot { evidenciaDao.tieneReferencia(it) }
}
