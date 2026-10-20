package com.example.evaluacion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow


// DAO: Data Access Object.
// Define las operaciones que pueden realizarse sobre la tabla "solicitudes" de Room.
// La UI y el ViewModel no deberían ejecutar SQL directamente.
// Las consultas a la base de datos quedan centralizadas aquí.
@Dao
interface SolicitudDao {

    // Obtiene todas las solicitudes almacenadas.
    // Flow permite observar los cambios de la tabla.
    // Cuando se inserta o modifica una solicitud, Room puede emitir automáticamente una nueva lista.
    // ORDER BY fechaCreacion DESC hace que las solicitudes más recientes aparezcan primero.
    @Query("SELECT * FROM solicitudes ORDER BY fechaCreacion DESC")
    fun obtenerTodas(): Flow<List<SolicitudEntity>>

    // Busca una solicitud específica utilizando su ID interno.
    // :id representa el valor recibido como parámetro por la función.
    // LIMIT 1 indica que solamente necesitamos un resultado.
    // Es suspend porque la consulta se ejecutará mediante corrutinas sin bloquear la interfaz.
    @Query("SELECT * FROM solicitudes WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Int): SolicitudEntity?

    // Inserta una nueva solicitud en Room.
    // Devuelve un Long correspondiente al ID generado por Room.
    @Insert
    suspend fun insertar(solicitud: SolicitudEntity): Long

    // Actualiza una solicitud que ya existe en la base de datos.
    // Room reconoce qué registro modificar mediante su PrimaryKey.
    @Update
    suspend fun actualizar(solicitud: SolicitudEntity)

    @Query("DELETE FROM solicitudes WHERE id = :id")
    suspend fun eliminarPorId(id: Int)
}
