package com.example.evaluacion.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "evidencias",
    foreignKeys = [
        ForeignKey(
            entity = SolicitudEntity::class,
            parentColumns = ["id"],
            childColumns = ["solicitudId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["solicitudId"])
    ]
)
data class EvidenciaEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val solicitudId: Int,

    val rutaImagen: String,

    val fechaCreacion: Long
)