package com.example.evaluacion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface EvidenciaDao {

    @Query(
        "SELECT * FROM evidencias " +
                "WHERE solicitudId = :solicitudId " +
                "ORDER BY fechaCreacion ASC"
    )
    suspend fun obtenerPorSolicitud(
        solicitudId: Int
    ): List<EvidenciaEntity>

    @Insert
    suspend fun insertar(
        evidencia: EvidenciaEntity
    ): Long

    @Query(
        "DELETE FROM evidencias WHERE id = :id"
    )
    suspend fun eliminarPorId(
        id: Int
    )
}