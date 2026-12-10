package com.example.recordatorios.ui.detalle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.model.EstadoRecordatorio
import com.example.recordatorios.model.Recordatorio
import com.example.recordatorios.ui.componentes.EstadoPantalla
import com.example.recordatorios.ui.componentes.EtiquetaSync
import com.example.recordatorios.ui.componentes.PuntoCategoria
import com.example.recordatorios.ui.componentes.TipoEstado
import com.example.recordatorios.ui.componentes.textoEstado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleScreen(
    onVolver: () -> Unit,
    onEditar: (Int) -> Unit,
    viewModel: DetalleViewModel = viewModel(factory = DetalleViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val eliminado by viewModel.eliminado.collectAsStateWithLifecycle()
    var confirmarEliminar by remember { mutableStateOf(false) }

    LaunchedEffect(eliminado) {
        if (eliminado) onVolver()
    }

    if (confirmarEliminar) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            title = { Text("Eliminar recordatorio") },
            text = { Text("¿Seguro que quieres eliminarlo? Se borrará del teléfono y del servidor.") },
            confirmButton = {
                TextButton(onClick = { confirmarEliminar = false; viewModel.eliminar() }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle") },
                navigationIcon = { TextButton(onClick = onVolver) { Text("Volver") } }
            )
        }
    ) { innerPadding ->
        val contenidoModifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()

        when (val estado = uiState) {
            is DetalleUiState.Cargando -> EstadoPantalla(
                tipo = TipoEstado.Carga,
                mensaje = "Cargando recordatorio...",
                modifier = contenidoModifier
            )
            is DetalleUiState.Error -> EstadoPantalla(
                tipo = TipoEstado.Error,
                mensaje = estado.mensaje,
                modifier = contenidoModifier,
                textoAccion = "Reintentar",
                onAccion = viewModel::cargar
            )
            is DetalleUiState.Encontrado -> DetalleContenido(
                recordatorio = estado.recordatorio,
                onVolver = onVolver,
                onEditar = { onEditar(estado.recordatorio.id) },
                onAlternarCompletado = viewModel::alternarCompletado,
                onEliminar = { confirmarEliminar = true },
                modifier = contenidoModifier
            )
        }
    }
}

@Composable
fun DetalleContenido(
    recordatorio: Recordatorio,
    onVolver: () -> Unit,
    onEditar: () -> Unit,
    onAlternarCompletado: () -> Unit,
    onEliminar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completado = recordatorio.estado is EstadoRecordatorio.Completado
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    recordatorio.titulo,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(recordatorio.descripcion ?: "Sin descripción", style = MaterialTheme.typography.bodyLarge)
                HorizontalDivider()
                FilaDetalle("Identificador", "#${recordatorio.id}")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Categoría: ", fontWeight = FontWeight.SemiBold)
                    PuntoCategoria(recordatorio)
                    Spacer(Modifier.width(6.dp))
                    Text(recordatorio.categoria.nombre)
                }
                FilaDetalle("Prioridad", recordatorio.prioridad.nombre)
                FilaDetalle("Estado", textoEstado(recordatorio.estado))
                FilaDetalle("Fecha límite", recordatorio.fechaLimite ?: "Sin fecha")
                FilaDetalle("Ubicación", recordatorio.ubicacion?.nombre ?: "Sin ubicación")
                EtiquetaSync(recordatorio.estadoSync)
                recordatorio.ultimoErrorSync?.let {
                    Text("Último error: $it", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Button(onClick = onAlternarCompletado, modifier = Modifier.fillMaxWidth()) {
            Text(if (completado) "Marcar como pendiente" else "Marcar como completado")
        }
        OutlinedButton(onClick = onEditar, modifier = Modifier.fillMaxWidth()) { Text("Editar") }
        OutlinedButton(
            onClick = onEliminar,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) { Text("Eliminar") }
        TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver al listado") }
    }
}

@Composable
fun FilaDetalle(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Row(modifier) {
        Text("$etiqueta: ", fontWeight = FontWeight.SemiBold)
        Text(valor)
    }
}
