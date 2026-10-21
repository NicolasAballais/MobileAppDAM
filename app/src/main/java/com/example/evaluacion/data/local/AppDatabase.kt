package com.example.evaluacion.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase


@Database(
    entities = [
        SolicitudEntity::class,
        QrEntity::class,
        EvidenciaEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun solicitudDao(): SolicitudDao

    abstract fun qrDao(): QrDao

    abstract fun evidenciaDao(): EvidenciaDao


    companion object {

        private val MIGRATION_1_2 =
            object : Migration(1, 2) {

                override fun migrate(
                    db: SupportSQLiteDatabase
                ) {

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `qrs` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `codigo` TEXT NOT NULL,
                            `titulo` TEXT NOT NULL,
                            `descripcion` TEXT NOT NULL,
                            `estado` TEXT NOT NULL,
                            `fechaCreacion` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }
            }


        // Agrega evidencias sin eliminar las solicitudes existentes.
        private val MIGRATION_2_3 =
            object : Migration(2, 3) {

                override fun migrate(
                    db: SupportSQLiteDatabase
                ) {

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `evidencias` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `solicitudId` INTEGER NOT NULL,
                            `rutaImagen` TEXT NOT NULL,
                            `fechaCreacion` INTEGER NOT NULL,
                            FOREIGN KEY(`solicitudId`)
                                REFERENCES `solicitudes`(`id`)
                                ON UPDATE NO ACTION
                                ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )

                    db.execSQL(
                        """
                        CREATE INDEX IF NOT EXISTS
                        `index_evidencias_solicitudId`
                        ON `evidencias` (`solicitudId`)
                        """.trimIndent()
                    )
                }
            }


        @Volatile
        private var INSTANCE: AppDatabase? = null


        fun getDatabase(
            context: Context
        ): AppDatabase {

            return INSTANCE ?: synchronized(this) {

                val instance =
                    Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "solicitudes_database"
                    )
                        .addMigrations(
                            MIGRATION_1_2,
                            MIGRATION_2_3
                        )
                        .build()

                INSTANCE = instance

                instance
            }
        }
    }
}