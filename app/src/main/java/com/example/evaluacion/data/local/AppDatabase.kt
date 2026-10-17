package com.example.evaluacion.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// AppDatabase crea y administra la base local de Room. Conecta SolicitudEntity con SolicitudDao
// y mantiene una única instancia de la base de datos durante la ejecución.

// @Database indica a Room que esta clase representa la base de datos local de la aplicación.
// entities indica qué entidades o tablas contiene.
// En este caso, SolicitudEntity representa la tabla "solicitudes".
// version permite controlar futuros cambios en la estructura de la BD.
// exportSchema = false evita exportar por ahora el historial del esquema de Room.
@Database(
    entities = [SolicitudEntity::class],
    version = 1,
    exportSchema = false
)

// Clase principal de la base de datos.
// Hereda de RoomDatabase para obtener las funcionalidades de Room.
// Se declara abstract porque Room genera automáticamente la implementación concreta al compilar el proyecto.
abstract class AppDatabase : RoomDatabase() {

    // Permite acceder al DAO de solicitudes.
    // Desde SolicitudDao podremos insertar, consultar y actualizar registros de la tabla "solicitudes".
    abstract fun solicitudDao(): SolicitudDao

    // companion object permite utilizar estas propiedades y funciones sin crear manualmente un objeto AppDatabase
    // Lo utilizamos para implementar una única instancia de la BD.
    companion object {

        // Guarda la instancia actual de la base de datos.
        // @Volatile ayuda a que distintos hilos de ejecución siempre puedan observar su valor actualizado.
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Entrega la base de datos al resto de la aplicación.
        // Si la base todavía no existe, la crea.
        // Si ya existe, reutiliza la misma instancia.
        fun getDatabase(context: Context): AppDatabase {

            // Primero intenta devolver la instancia existente.
            // Si INSTANCE es null se ejecuta synchronized,
            // evitando que dos hilos creen la base simultáneamente.
            return INSTANCE ?: synchronized(this) {

                // Construye la base de datos local mediante Room.
                // applicationContext se utiliza para evitar mantener
                // innecesariamente una Activity en memoria.
                // "solicitudes_database" es el nombre de nuestra BD.
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "solicitudes_database"
                ).build()

                // Guarda la instancia para reutilizarla posteriormente.
                INSTANCE = instance

                // Devuelve la instancia creada.
                instance
            }
        }
    }
}