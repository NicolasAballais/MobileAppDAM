
package com.example.evaluacion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QrDao {

    @Query("SELECT * FROM qrs ORDER BY fechaCreacion DESC")
    fun obtenerTodas(): Flow<List<QrEntity>>

    @Query("SELECT * FROM qrs WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Int): QrEntity?

    @Insert
    suspend fun insertar(qr: QrEntity): Long

    @Update
    suspend fun actualizar(qr: QrEntity)

    @Query("DELETE FROM qrs WHERE id = :id")
    suspend fun eliminarPorId(id: Int)
}
