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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.recordatorios.model.Recordatorio
import com.example.recordatorios.ui.componentes.EstadoPantalla
import com.example.recordatorios.ui.componentes.PuntoCategoria
import com.example.recordatorios.ui.componentes.TipoEstado
import com.example.recordatorios.ui.componentes.textoEstado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleScreen(
    onVolver: () -> Unit,
    viewModel: DetalleViewModel = viewModel(factory = DetalleViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
                modifier = contenidoModifier
            )
        }
    }
}

@Composable
fun DetalleContenido(
    recordatorio: Recordatorio,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            }
        }
        Button(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver al listado") }
    }
}

@Composable
fun FilaDetalle(etiqueta: String, valor: String, modifier: Modifier = Modifier) {
    Row(modifier) {
        Text("$etiqueta: ", fontWeight = FontWeight.SemiBold)
        Text(valor)
    }
}