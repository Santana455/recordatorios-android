package com.example.recordatorios.data.preferencias

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

// ---------- Modelo propio de preferencias ----------
enum class Tema(val texto: String) { SISTEMA("Según el sistema"), CLARO("Claro"), OSCURO("Oscuro") }

enum class Orden(val texto: String) { PRIORIDAD("Por prioridad"), TITULO("Por título (A-Z)"), RECIENTES("Más recientes primero") }

data class Preferencias(
    val tema: Tema = Tema.SISTEMA,
    val mostrarCompletados: Boolean = true,
    val orden: Orden = Orden.PRIORIDAD,
    /** Claves que no tenían valor guardado y usan el predeterminado. */
    val predeterminadas: List<String> = emptyList(),
    /** Claves con un valor desconocido que se reemplazó por el predeterminado. */
    val invalidas: List<String> = emptyList()
)

// ---------- ÚNICA instancia de DataStore para toda la app ----------
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preferencias")

/**
 * DataStore guarda SOLO configuraciones simples (tema, orden, mostrar completados).
 * Los recordatorios son datos estructurados y se guardan en Room.
 */
class PreferenciasRepository(context: Context) {

    private val dataStore = context.applicationContext.dataStore

    private object Claves {
        val TEMA = stringPreferencesKey("tema")
        val MOSTRAR_COMPLETADOS = booleanPreferencesKey("mostrar_completados")
        val ORDEN = stringPreferencesKey("orden")
    }

    val preferencias: Flow<Preferencias> = dataStore.data
        .catch { error ->
            // Error de lectura recuperable: se usan los valores predeterminados
            if (error is IOException) {
                Log.w("PREFERENCIAS", "No se pudieron leer las preferencias; se usan valores predeterminados", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { guardadas ->
            val predeterminadas = mutableListOf<String>()
            val invalidas = mutableListOf<String>()

            val tema = leerEnum(guardadas[Claves.TEMA], Tema.SISTEMA, "tema", predeterminadas, invalidas)
            val orden = leerEnum(guardadas[Claves.ORDEN], Orden.PRIORIDAD, "orden", predeterminadas, invalidas)
            val mostrar = guardadas[Claves.MOSTRAR_COMPLETADOS]
                ?: true.also { predeterminadas += "mostrar_completados" }

            Preferencias(tema, mostrar, orden, predeterminadas, invalidas).also {
                Log.d("PREFERENCIAS", "Leídas: $it")
            }
        }

    // Las escrituras son funciones suspendidas: se llaman desde viewModelScope, nunca bloquean el hilo principal
    suspend fun cambiarTema(tema: Tema) {
        dataStore.edit { it[Claves.TEMA] = tema.name }
    }

    suspend fun cambiarMostrarCompletados(mostrar: Boolean) {
        dataStore.edit { it[Claves.MOSTRAR_COMPLETADOS] = mostrar }
    }

    suspend fun cambiarOrden(orden: Orden) {
        dataStore.edit { it[Claves.ORDEN] = orden.name }
    }

    /** SOLO PARA PRUEBAS: guarda un valor que no existe para comprobar la recuperación. */
    suspend fun guardarValorInvalido() {
        dataStore.edit { it[Claves.ORDEN] = "AZUL" }
    }

    /** Borra todas las preferencias: la app vuelve a los valores predeterminados. */
    suspend fun restablecer() {
        dataStore.edit { it.clear() }
    }

    private inline fun <reified T : Enum<T>> leerEnum(
        texto: String?,
        predeterminado: T,
        clave: String,
        predeterminadas: MutableList<String>,
        invalidas: MutableList<String>
    ): T {
        if (texto == null) {
            predeterminadas += clave
            return predeterminado
        }
        return enumValues<T>().firstOrNull { it.name == texto } ?: predeterminado.also {
            invalidas += clave
            Log.w("PREFERENCIAS", "Valor desconocido '$texto' en '$clave'; se usa $predeterminado")
        }
    }
}
