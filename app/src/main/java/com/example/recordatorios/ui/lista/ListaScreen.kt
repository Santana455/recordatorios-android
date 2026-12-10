package com.example.recordatorios.ui.lista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.ui.componentes.BarraSincronizacion
import com.example.recordatorios.ui.componentes.EstadoPantalla
import com.example.recordatorios.ui.componentes.TarjetaRecordatorio
import com.example.recordatorios.ui.componentes.TipoEstado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaScreen(
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (Int) -> Unit,
    onAjustes: () -> Unit,
    viewModel: ListaViewModel = viewModel(factory = ListaViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hayConexion by viewModel.hayConexion.collectAsStateWithLifecycle()
    val estadoSync by viewModel.estadoSync.collectAsStateWithLifecycle()
    val pendientes by viewModel.pendientes.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis recordatorios") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                actions = {
                    TextButton(onClick = viewModel::sincronizar, enabled = !estadoSync.enCurso) {
                        Text("Sincronizar")
                    }
                    TextButton(onClick = onAjustes) { Text("Ajustes") }
                }
            )
        },
        floatingActionButton = {
            if (uiState !is ListaUiState.Cargando) {
                FloatingActionButton(
                    onClick = onCrearRecordatorio,
                    modifier = Modifier.semantics { contentDescription = "Crear recordatorio" }
                ) {
                    Text("+", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            BarraSincronizacion(
                hayConexion = hayConexion,
                pendientes = pendientes,
                mensaje = estadoSync.mensaje,
                esError = estadoSync.esError,
                enCurso = estadoSync.enCurso
            )

            val contenidoModifier = Modifier.fillMaxSize()
            when (val estado = uiState) {
                is ListaUiState.Cargando -> EstadoPantalla(
                    tipo = TipoEstado.Carga,
                    mensaje = "Cargando recordatorios...",
                    modifier = contenidoModifier
                )
                is ListaUiState.Vacio -> EstadoPantalla(
                    tipo = TipoEstado.Vacio,
                    mensaje = "Todavía no existen recordatorios. Crea el primero.",
                    modifier = contenidoModifier,
                    textoAccion = "Crear recordatorio",
                    onAccion = onCrearRecordatorio
                )
                is ListaUiState.Error -> EstadoPantalla(
                    tipo = TipoEstado.Error,
                    mensaje = estado.mensaje,
                    modifier = contenidoModifier,
                    textoAccion = "Reintentar",
                    onAccion = viewModel::reintentar
                )
                is ListaUiState.ConDatos -> LazyColumn(
                    modifier = contenidoModifier,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(estado.recordatorios, key = { it.id }) { recordatorio ->
                        TarjetaRecordatorio(
                            recordatorio = recordatorio,
                            onClick = { onRecordatorioClick(recordatorio.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
