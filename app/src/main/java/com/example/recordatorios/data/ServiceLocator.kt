package com.example.recordatorios.data

import android.content.Context
import com.example.recordatorios.BuildConfig
import com.example.recordatorios.data.local.AppDatabase
import com.example.recordatorios.data.preferencias.PreferenciasRepository
import com.example.recordatorios.data.remote.MonitorRed
import com.example.recordatorios.data.remote.RecordatoriosApi
import com.example.recordatorios.data.remote.ServidorSimulado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Crea UNA sola instancia de cada pieza (base de datos, DataStore, Retrofit, repositorio).
 * Se inicializa una vez en RecordatoriosApp.onCreate().
 */
object ServiceLocator {

    lateinit var preferencias: PreferenciasRepository
        private set
    lateinit var repositorio: RecordatorioRepository
        private set
    lateinit var monitorRed: MonitorRed
        private set
    var servidorSimulado: ServidorSimulado? = null
        private set

    val urlBase: String = BuildConfig.API_BASE_URL

    private val alcanceApp = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun inicializar(context: Context) {
        val app = context.applicationContext

        preferencias = PreferenciasRepository(app)
        monitorRed = MonitorRed(app)
        val dao = AppDatabase.obtener(app).recordatorioDao()

        // ---- OkHttp + Retrofit ----
        val registro = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val clienteBuilder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor(registro)

        if (BuildConfig.USAR_SERVIDOR_SIMULADO) {
            val servidor = ServidorSimulado(
                archivo = File(app.filesDir, "servidor_simulado.json"),
                hayConexion = { monitorRed.hayConexion.value }
            )
            servidorSimulado = servidor
            clienteBuilder.addInterceptor(servidor)
        }

        val api = Retrofit.Builder()
            .baseUrl(urlBase)
            .client(clienteBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(RecordatoriosApi::class.java)

        repositorio = RepositorioLocalFirst(
            dao = dao,
            api = api,
            preferencias = preferencias,
            hayConexion = monitorRed.hayConexion,
            alcance = alcanceApp
        )

        // Sincroniza al abrir la app y cada vez que vuelve la conexión
        alcanceApp.launch {
            monitorRed.hayConexion.collect { conectado ->
                if (conectado) repositorio.sincronizar()
            }
        }
    }
}
