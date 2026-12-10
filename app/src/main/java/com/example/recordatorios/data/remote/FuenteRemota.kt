package com.example.recordatorios.data.remote

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.withTimeout

/**
 * Contrato de la fuente remota. El repositorio solo conoce esta interfaz,
 * así que el proveedor (Firebase) no se filtra hacia ViewModel ni Compose.
 */
interface FuenteRemotaRecordatorios {
    suspend fun listar(uid: String): ResultadoRemoto<List<RecordatorioRemoto>>
    suspend fun guardar(uid: String, recordatorio: RecordatorioRemoto): ResultadoRemoto<Unit>
    suspend fun eliminar(uid: String, id: String): ResultadoRemoto<Unit>
}

/**
 * Implementación con Cloud Firestore.
 * Estructura: {coleccionUsuarios}/{uid}/reminders/{id}
 *   - prod: users/{uid}/reminders/{id}
 *   - dev:  users_dev/{uid}/reminders/{id}
 *
 * set() con el mismo id es idempotente: un reintento REEMPLAZA el documento, no crea una copia.
 */
class FirestoreFuenteRemota(
    private val db: FirebaseFirestore,
    private val coleccionUsuarios: String,
    private val tiempoMaximoMs: Long = 10_000
) : FuenteRemotaRecordatorios {

    private fun recordatorios(uid: String) =
        db.collection(coleccionUsuarios).document(uid).collection("reminders")

    override suspend fun listar(uid: String) = llamadaSegura {
        withTimeout(tiempoMaximoMs) {
            // Source.SERVER: se lee siempre de la nube; la copia local la maneja Room
            val resultado = recordatorios(uid).get(Source.SERVER).esperar()
            resultado?.documents.orEmpty().mapNotNull { it.aRemoto() }
        }
    }

    override suspend fun guardar(uid: String, recordatorio: RecordatorioRemoto) = llamadaSegura {
        withTimeout(tiempoMaximoMs) {
            recordatorios(uid).document(recordatorio.id).set(recordatorio.aMapa()).esperar()
            Unit
        }
    }

    override suspend fun eliminar(uid: String, id: String) = llamadaSegura {
        withTimeout(tiempoMaximoMs) {
            recordatorios(uid).document(id).delete().esperar()
            Unit
        }
    }
}

// ---------- Mapeo Firestore <-> modelo remoto (sin reflexión) ----------

private fun RecordatorioRemoto.aMapa(): Map<String, Any?> = mapOf(
    "id" to id,
    "uid" to uid,
    "titulo" to titulo,
    "descripcion" to descripcion,
    "categoriaId" to categoriaId,
    "categoriaNombre" to categoriaNombre,
    "prioridad" to prioridad,
    "estado" to estado,
    "diasAtraso" to diasAtraso,
    "fechaLimite" to fechaLimite,
    "actualizadoEn" to actualizadoEn
)

private fun DocumentSnapshot.aRemoto(): RecordatorioRemoto? {
    val titulo = getString("titulo") ?: return null   // documento incompleto: se ignora
    return RecordatorioRemoto(
        id = id,
        uid = getString("uid") ?: "",
        titulo = titulo,
        descripcion = getString("descripcion"),
        categoriaId = (getLong("categoriaId") ?: 0L).toInt(),
        categoriaNombre = getString("categoriaNombre") ?: "General",
        prioridad = getString("prioridad") ?: "MEDIA",
        estado = getString("estado") ?: "PENDIENTE",
        diasAtraso = (getLong("diasAtraso") ?: 0L).toInt(),
        fechaLimite = getString("fechaLimite"),
        actualizadoEn = getLong("actualizadoEn") ?: 0L
    )
}
