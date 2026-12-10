package com.example.recordatorios.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
    val email by viewModel.email.collectAsStateWithLifecycle()
    val uid by viewModel.uid.collectAsStateWithLifecycle()
    val cierre by viewModel.cierre.collectAsStateWithLifecycle()
    val prueba by viewModel.prueba.collectAsStateWithLifecycle()

    // Confirmación: hay cambios que no se pudieron subir a la nube
    (cierre as? EstadoCierre.ConfirmarPerdida)?.let { c ->
        AlertDialog(
            onDismissRequest = viewModel::cancelarCierreSesion,
            title = { Text("Cambios sin sincronizar") },
            text = {
                Text("Hay ${c.pendientes} cambio(s) que todavía no llegan a la nube. " +
                    "Si cierras sesión ahora, se borrarán de este teléfono y se perderán.")
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmarCierreSesion) { Text("Cerrar sesión igual") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelarCierreSesion) { Text("Cancelar") }
            }
        )
    }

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
            // ---------- Cuenta (Firebase Authentication) ----------
            Seccion("Cuenta") {
                Text("Sesión activa: $email")
                SelectionContainer {
                    Text("UID: $uid", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Al cerrar sesión se suben los cambios pendientes y se borra la copia local " +
                        "de esta cuenta en el teléfono.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = viewModel::solicitarCierreSesion,
                    enabled = cierre !is EstadoCierre.Preparando
                ) {
                    Text(if (cierre is EstadoCierre.Preparando) "Sincronizando antes de salir..." else "Cerrar sesión")
                }
            }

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

            // ---------- Sincronización con Firestore ----------
            Seccion("Sincronización (Cloud Firestore)") {
                Text("Conexión: " + if (hayConexion) "en línea" else "sin conexión")
                Text("Operaciones pendientes: $pendientes")
                Text("Último resultado: ${estadoSync.mensaje ?: "-"}")
                Text("Ruta en la nube: ${viewModel.rutaNube}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { viewModel.sincronizar() }, enabled = !estadoSync.enCurso) {
                    Text(if (estadoSync.enCurso) "Sincronizando..." else "Sincronizar ahora")
                }
            }

            // ---------- Prueba de autorización ----------
            Seccion("Seguridad: acceso a otra cuenta") {
                Text(
                    "Intenta leer los recordatorios de otro uid directamente en Firestore " +
                        "(sin pasar por la interfaz). Las reglas de seguridad deben rechazarlo.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = prueba.uidAjeno,
                    onValueChange = viewModel::cambiarUidAjeno,
                    label = { Text("UID de otra cuenta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = viewModel::probarAccesoAjeno,
                    enabled = !prueba.enCurso && prueba.uidAjeno.isNotBlank()
                ) {
                    Text(if (prueba.enCurso) "Probando..." else "Probar acceso a otra cuenta")
                }
                prueba.resultado?.let {
                    Text("Resultado: $it", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }

            // ---------- Versión ----------
            Seccion("Versión") {
                Text("Versión: ${viewModel.version}")
                Text("Variante: ${viewModel.variante}")
                Text("Ambiente: ${viewModel.ambiente}")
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
