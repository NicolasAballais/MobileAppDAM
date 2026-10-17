package com.example.evaluacion.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// SolicitudEntity: Información permanente almacenada en Room

// @Entity indica que esta data class representa una tabla de Room.
// La tabla dentro de la base de datos se llamará "solicitudes".
@Entity(tableName = "solicitudes")
data class SolicitudEntity(

    // Clave primaria interna de la tabla.
    // autoGenerate = true permite que Room genere automáticamente valores 1, 2, 3, etc.
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Código único visible para el usuario.
    // Es diferente al id interno de Room.
    val codigo: String,

    // Información principal almacenada de la solicitud.
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val servicio: String,

    // Referencia a una posible fotografía utilizada como evidencia.
    // Puede no existir, por eso acepta null.
    val evidenciaUri: String? = null,

    // Estado actual de la solicitud.
    // Las nuevas solicitudes comienzan como "Recibida".
    val estado: String = "Recibida",

    // Fecha y hora de creación almacenada en milisegundos.
    // Posteriormente se puede transformar en una fecha legible en la UI.
    val fechaCreacion: Long
)