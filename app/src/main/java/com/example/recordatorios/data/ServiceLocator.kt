package com.example.recordatorios.data

import android.content.Context
import android.util.Log
import com.example.recordatorios.BuildConfig
import com.example.recordatorios.data.auth.AuthRepository
import com.example.recordatorios.data.auth.EstadoSesion
import com.example.recordatorios.data.local.AppDatabase
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.remote.FirestoreFuenteRemota
import com.example.recordatorios.data.remote.MonitorRed
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Crea UNA sola instancia de cada pieza (Room, DataStore, Firebase, repositorios).
 * Se inicializa una vez en RecordatoriosApp.onCreate().
 * Es el único lugar que conoce Firebase además de la capa de datos.
 */
object ServiceLocator {

    lateinit var preferencias: PreferenciasRepository
        private set
    lateinit var repositorio: RecordatorioRepository
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var monitorRed: MonitorRed
        private set

    /** Ambiente de la compilación (dev / prod), definido por el Product Flavor. */
    val ambiente: String = BuildConfig.AMBIENTE
    val coleccionUsuarios: String = BuildConfig.COLECCION_USUARIOS

    private val alcanceApp = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun inicializar(context: Context) {
        val app = context.applicationContext

        preferencias = PreferenciasRepository(app)
        monitorRed = MonitorRed(app)
        val dao = AppDatabase.obtener(app).recordatorioDao()

        // ---- Firebase ----
        auth = AuthRepository(FirebaseAuth.getInstance())
        val firestore = FirebaseFirestore.getInstance().apply {
            // Room es la ÚNICA copia local: la caché de Firestore queda solo en memoria
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
        val remota = FirestoreFuenteRemota(firestore, coleccionUsuarios)

        repositorio = RepositorioLocalFirst(
            dao = dao,
            remota = remota,
            preferencias = preferencias,
            auth = auth,
            hayConexion = monitorRed.hayConexion,
            alcance = alcanceApp
        )

        Log.d("AMBIENTE", "Ambiente: $ambiente · colección: $coleccionUsuarios · versión ${BuildConfig.VERSION_NAME}")

        // Al reabrir con una sesión guardada, verifica que siga siendo válida
        alcanceApp.launch { auth.verificarSesion() }

        // Sincroniza al volver la conexión
        alcanceApp.launch {
            monitorRed.hayConexion.collect { conectado ->
                if (conectado) repositorio.sincronizar()
            }
        }
        // Sincroniza al iniciar sesión (recupera los datos de la cuenta en este dispositivo)
        alcanceApp.launch {
            auth.estado
                .map { (it as? EstadoSesion.Activa)?.usuario?.uid }
                .distinctUntilChanged()
                .collect { uid -> if (uid != null) repositorio.sincronizar() }
        }
    }
}
