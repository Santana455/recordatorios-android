package com.example.recordatorios

import android.app.Application
import com.example.recordatorios.data.ServiceLocator

/** Punto de arranque: crea las instancias únicas de Room, DataStore y Firebase. */
class RecordatoriosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.inicializar(this)
    }
}
