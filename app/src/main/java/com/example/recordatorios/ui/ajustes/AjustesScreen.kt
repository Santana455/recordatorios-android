package com.example.recordatorios.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.data.preferencias.Orden
import com.example.recordatorios.data.preferencias.Tema
import com.example.recordatorios.data.remote.ModoServidor
import com.example.recordatorios.ui.componentes.SelectorOpciones

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesScreen(
    onVolver: () -> Unit,
    viewModel: AjustesViewModel = viewModel(factory = AjustesViewModel.Factory)
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val hayConexion by viewModel.hayConexion.collectAsStateWithLifecycle()
    val estadoSync by viewModel.estadoSync.collectAsStateWithLifecycle()
    val pendientes by viewModel.pendientes.collectAsStateWithLifecycle()
    val modoServidor by viewModel.modoServidor.collectAsStateWithLifecycle()
    val registrosServidor by viewModel.registrosServidor.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { TextButton(onClick = onVolver) { Text("Volver") } }
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------- Preferencias (DataStore) ----------
            Seccion("Preferencias (DataStore)") {
                SelectorOpciones(
                    titulo = "Tema",
                    opciones = Tema.entries,
                    seleccionada = prefs.tema,
                    textoOpcion = { it.texto },
                    onSeleccionar = { viewModel.cambiarTema(it) },
                    mostrarObligatorio = false
                )
                SelectorOpciones(
                    titulo = "Orden del listado",
                    opciones = Orden.entries,
                    seleccionada = prefs.orden,
                    textoOpcion = { it.texto },
                    onSeleccionar = { viewModel.cambiarOrden(it) },
                    mostrarObligatorio = false
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar completados", Modifier.weight(1f))
                    Switch(
                        checked = prefs.mostrarCompletados,
                        onCheckedChange = { viewModel.cambiarMostrarCompletados(it) }
                    )
                }
                Text(
                    "Usan valor predeterminado: " +
                        (prefs.predeterminadas.joinToString().ifEmpty { "ninguna" }),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Valores inválidos corregidos: " +
                        (prefs.invalidas.joinToString().ifEmpty { "ninguno" }),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (prefs.invalidas.isEmpty()) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.error
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.guardarValorInvalido() }) { Text("Probar dato inválido") }
                    OutlinedButton(onClick = { viewModel.restablecer() }) { Text("Restablecer") }
                }
            }

            // ---------- Sincronización ----------
            Seccion("Sincronización") {
                Text("Conexión: " + if (hayConexion) "en línea" else "sin conexión")
                Text("Operaciones pendientes: $pendientes")
                Text("Último resultado: ${estadoSync.mensaje ?: "-"}")
                Text("URL base: ${viewModel.urlBase}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { viewModel.sincronizar() }, enabled = !estadoSync.enCurso) {
                    Text(if (estadoSync.enCurso) "Sincronizando..." else "Sincronizar ahora")
                }
            }

            // ---------- Servidor simulado ----------
            if (viewModel.usaServidorSimulado) {
                Seccion("Servidor simulado (pruebas)") {
                    Text("Registros en el servidor: $registrosServidor")
                    SelectorOpciones(
                        titulo = "Respuesta del servidor",
                        opciones = ModoServidor.entries,
                        seleccionada = modoServidor,
                        textoOpcion = { it.descripcion },
                        onSeleccionar = { viewModel.cambiarModoServidor(it) },
                        mostrarObligatorio = false
                    )
                    Text(
                        "Para probar sin conexión, activa el modo avión del emulador.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            contenido()
        }
    }
}
