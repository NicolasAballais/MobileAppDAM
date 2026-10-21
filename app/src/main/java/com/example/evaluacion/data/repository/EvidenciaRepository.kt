package com.example.evaluacion.data.repository

import com.example.evaluacion.data.local.EvidenciaDao
import com.example.evaluacion.data.local.EvidenciaEntity

class EvidenciaRepository(
    private val evidenciaDao: EvidenciaDao
) {

    suspend fun obtenerPorSolicitud(
        solicitudId: Int
    ): List<EvidenciaEntity> {
        return evidenciaDao.obtenerPorSolicitud(
            solicitudId
        )
    }

    suspend fun insertar(
        evidencia: EvidenciaEntity
    ): Long {
        return evidenciaDao.insertar(
            evidencia
        )
    }

    suspend fun eliminarPorId(
        id: Int
    ) {
        evidenciaDao.eliminarPorId(id)
    }
}