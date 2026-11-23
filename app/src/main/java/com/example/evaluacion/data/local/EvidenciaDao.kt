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

    @Query("SELECT EXISTS(SELECT 1 FROM evidencias WHERE rutaImagen = :rutaImagen)")
    suspend fun tieneReferencia(rutaImagen: String): Boolean

    @Query(
        "DELETE FROM evidencias WHERE id = :id"
    )
    suspend fun eliminarPorId(
        id: Int
    )
}
