package com.example.evaluacion.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey


// Entidad que representa un código QR almacenado en Room.
//
// Cada objeto QrEntity corresponde a una fila
// de la tabla "qrs" de la base de datos local.
@Entity(tableName = "qrs")
data class QrEntity(

    // Identificador interno generado automáticamente por Room.
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Contenido leído directamente desde el código QR.
    // Puede ser una URL, texto u otro contenido.
    val codigo: String,

    // Título utilizado para identificar visualmente el QR.
    val titulo: String,

    // Información descriptiva asociada al código QR.
    val descripcion: String,

    // Estado actual del registro.
    val estado: String,

    // Fecha de creación almacenada como timestamp.
    val fechaCreacion: Long
)