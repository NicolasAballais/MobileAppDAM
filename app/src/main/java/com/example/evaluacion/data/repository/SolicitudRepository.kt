package com.example.evaluacion.data.repository

import com.example.evaluacion.data.local.SolicitudDao
import com.example.evaluacion.data.local.SolicitudEntity
import kotlinx.coroutines.flow.Flow


// Repository funciona como intermediario entre el ViewModel y la capa de persistencia.
// El ViewModel no necesita conocer cómo Room obtiene los datos.
// Solamente solicita operaciones al Repository.
// Arquitectura:
// ViewModel
//    ↓
// Repository
//    ↓
// DAO
//    ↓
// Room
class SolicitudRepository(
    private val solicitudDao: SolicitudDao
) {

    // Expone continuamente las solicitudes almacenadas.
    // Como el DAO entrega un Flow, cualquier modificación en Room
    // puede producir automáticamente una nueva lista.
    val solicitudes: Flow<List<SolicitudEntity>> =
        solicitudDao.obtenerTodas()

    // Solicita al DAO una solicitud específica mediante su ID.
    // Se utilizará principalmente cuando el usuario
    // quiera consultar o editar una solicitud existente.
    suspend fun obtenerPorId(id: Int): SolicitudEntity? {
        return solicitudDao.obtenerPorId(id)
    }

    // Solicita al DAO guardar una nueva solicitud.
    // Retorna el ID generado automáticamente por Room.
    suspend fun insertar(solicitud: SolicitudEntity): Long {
        return solicitudDao.insertar(solicitud)
    }

    // Solicita al DAO actualizar los datos
    // de una solicitud existente.
    suspend fun actualizar(solicitud: SolicitudEntity) {
        solicitudDao.actualizar(solicitud)
    }

    suspend fun eliminarPorId(id: Int) {
        solicitudDao.eliminarPorId(id)
    }
}
