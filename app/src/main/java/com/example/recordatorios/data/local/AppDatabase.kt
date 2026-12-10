package com.example.recordatorios.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RecordatorioEntity::class],
    version = 2,            // v2 (Actividad 4): columna uid para asociar cada registro a una cuenta
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun recordatorioDao(): RecordatorioDao

    companion object {
        @Volatile
        private var instancia: AppDatabase? = null

        /** Única instancia de la base de datos en toda la aplicación. */
        fun obtener(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "recordatorios.db"
                )
                    // Los datos de la v1 no tenían dueño (uid): se descartan y la nube
                    // vuelve a llenar Room al iniciar sesión.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { instancia = it }
            }
    }
}
