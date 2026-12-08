package com.example.recordatorios.data

import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.model.Recordatorio
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

// Modos para simular estados sin base de datos ni servidor
enum class ModoSimulacion { NORMAL, VACIO, ERROR }

// Contrato: el ViewModel depende de esta interfaz, no de una lista concreta
interface RecordatorioRepository {
    fun observarRecordatorios(): Flow<List<Recordatorio>>
    suspend fun obtenerPorId(id: Int): Recordatorio?
    suspend fun guardar(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad
    ): Recordatorio
    fun categorias(): List<Categoria>

    // Mecanismo de simulación para probar carga, vacío y error
    var modoSimulacion: ModoSimulacion
    var fallarGuardado: Boolean
}

// Implementación en memoria (se reemplazará por Room o una API en otros módulos)
class RepositorioEnMemoria : RecordatorioRepository {

    private val datos = MutableStateFlow(DatosSimulados.recordatorios)

    override var modoSimulacion: ModoSimulacion = ModoSimulacion.NORMAL
        set(value) {
            field = value
            when (value) {
                ModoSimulacion.VACIO -> datos.value = emptyList()
                ModoSimulacion.NORMAL -> if (datos.value.isEmpty()) datos.value = DatosSimulados.recordatorios
                ModoSimulacion.ERROR -> Unit
            }
        }

    override var fallarGuardado: Boolean = false

    override fun observarRecordatorios(): Flow<List<Recordatorio>> = flow {
        delay(1200) // simula una carga lenta
        if (modoSimulacion == ModoSimulacion.ERROR) {
            modoSimulacion = ModoSimulacion.NORMAL // falla una sola vez, así el reintento funciona
            throw IllegalStateException("No se pudieron cargar los recordatorios. Revisa tu conexión e inténtalo de nuevo.")
        }
        emitAll(datos)
    }

    override suspend fun obtenerPorId(id: Int): Recordatorio? {
        delay(500)
        return datos.value.find { it.id == id }
    }

    override suspend fun guardar(
        titulo: String,
        descripcion: String?,
        categoria: Categoria,
        prioridad: Prioridad
    ): Recordatorio {
        delay(1500) // simula el envío
        if (fallarGuardado) {
            throw IllegalStateException("No se pudo guardar el recordatorio. Inténtalo nuevamente.")
        }
        val nuevo = Recordatorio(
            id = (datos.value.maxOfOrNull { it.id } ?: 0) + 1,
            titulo = titulo,
            categoria = categoria,
            prioridad = prioridad,
            descripcion = descripcion
        )
        datos.update { it + nuevo }
        return nuevo
    }

    override fun categorias(): List<Categoria> = DatosSimulados.categorias.toList()
}

// Punto único donde se crea el repositorio
object ServiceLocator {
    val repositorio: RecordatorioRepository by lazy { RepositorioEnMemoria() }
}