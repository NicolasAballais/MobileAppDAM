package com.example.evaluacion.data.repository

import com.example.evaluacion.data.local.QrDao
import com.example.evaluacion.data.local.QrEntity
import kotlinx.coroutines.flow.Flow

class QrRepository(
    private val qrDao: QrDao
) {
    val qrs: Flow<List<QrEntity>> =
        qrDao.obtenerTodas()
    suspend fun obtenerPorId(id: Int): QrEntity? {
        return qrDao.obtenerPorId(id)
    }
    suspend fun insertar(qr: QrEntity): Long {
        return qrDao.insertar(qr)
    }
    suspend fun actualizar(qr: QrEntity) {
        qrDao.actualizar(qr)
    }

    suspend fun eliminarPorId(id: Int) {
        qrDao.eliminarPorId(id)
    }
}
