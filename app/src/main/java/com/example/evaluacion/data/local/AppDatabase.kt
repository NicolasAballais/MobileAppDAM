package com.example.evaluacion.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

// AppDatabase crea y administra la base de datos local de Room.
// Conecta las entidades con sus respectivos DAO y mantiene una única instancia.

@Database(
    entities = [
        SolicitudEntity::class,
        QrEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    // DAO para administrar las solicitudes.
    abstract fun solicitudDao(): SolicitudDao

    // DAO para administrar los códigos QR.
    abstract fun qrDao(): QrDao

    companion object {

        // La versión 1 almacenaba solicitudes. La versión 2 añade la tabla
        // de códigos QR; esta migración conserva los datos existentes.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `qrs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `codigo` TEXT NOT NULL,
                        `titulo` TEXT NOT NULL,
                        `descripcion` TEXT NOT NULL,
                        `estado` TEXT NOT NULL,
                        `fechaCreacion` INTEGER NOT NULL
                    )""".trimIndent()
                )
            }
        }

        // Guarda la instancia de la base de datos.
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Obtiene la instancia existente o crea una nueva.
        fun getDatabase(context: Context): AppDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "solicitudes_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()

                INSTANCE = instance

                instance
            }
        }
    }
}
