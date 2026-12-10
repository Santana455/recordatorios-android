package com.example.recordatorios

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.recordatorios.data.DatosSimulados
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.data.preferencias.Preferencias
import com.example.recordatorios.data.preferencias.Tema
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.model.crearRecordatorio
import com.example.recordatorios.navegacion.AppNavegacion
import com.example.recordatorios.ui.theme.RecordatoriosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        probarValidaciones()

        setContent {
            // El tema se lee desde DataStore y se conserva entre sesiones
            val prefs by ServiceLocator.preferencias.preferencias
                .collectAsStateWithLifecycle(initialValue = Preferencias())
            val oscuro = when (prefs.tema) {
                Tema.SISTEMA -> isSystemInDarkTheme()
                Tema.CLARO -> false
                Tema.OSCURO -> true
            }
            RecordatoriosTheme(darkTheme = oscuro) {
                AppNavegacion()
            }
        }
    }

    private fun probarValidaciones() {
        val cat = Categoria(1, "Trabajo")
        val pruebas = listOf(
            crearRecordatorio(10, "Válido", cat, Prioridad.Media),
            crearRecordatorio(11, "", cat, Prioridad.Alta),
            crearRecordatorio(0, "Id inválido", cat, Prioridad.Baja),
            crearRecordatorio(12, "Fecha mala", cat, Prioridad.Baja, fechaLimite = "16/11/2026")
        )
        pruebas.forEach { r ->
            r.onSuccess { Log.d("VALIDACION", "OK: ${it.titulo}") }
             .onFailure { Log.e("VALIDACION", "Rechazado: ${it.message}") }
        }
        Log.d("VALIDACION", "Categorías únicas (Set): ${DatosSimulados.categorias.size}")
    }
}
