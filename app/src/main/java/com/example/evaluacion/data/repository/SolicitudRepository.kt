package com.example.evaluacion.data.repository

import com.example.evaluacion.data.local.SolicitudDao
import com.example.evaluacion.data.local.SolicitudEntity
import kotlinx.coroutines.flow.Flow

class SolicitudRepository(
    private val solicitudDao: SolicitudDao
) {

    val solicitudes: Flow<List<SolicitudEntity>> =
        solicitudDao.obtenerTodas()

    suspend fun obtenerPorId(id: Int): SolicitudEntity? {
        return solicitudDao.obtenerPorId(id)
    }

    suspend fun insertar(solicitud: SolicitudEntity): Long {
        return solicitudDao.insertar(solicitud)
    }

    suspend fun actualizar(solicitud: SolicitudEntity) {
        solicitudDao.actualizar(solicitud)
    }

    suspend fun eliminarPorId(id: Int) {
        solicitudDao.eliminarPorId(id)
    }
}
