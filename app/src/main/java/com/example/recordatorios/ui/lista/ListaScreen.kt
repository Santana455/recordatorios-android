package com.example.recordatorios.ui.lista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.data.ModoSimulacion
import com.example.recordatorios.ui.componentes.EstadoPantalla
import com.example.recordatorios.ui.componentes.TarjetaRecordatorio
import com.example.recordatorios.ui.componentes.TipoEstado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaScreen(
    onCrearRecordatorio: () -> Unit,
    onRecordatorioClick: (Int) -> Unit,
    viewModel: ListaViewModel = viewModel(factory = ListaViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val falloGuardado by viewModel.falloGuardado.collectAsStateWithLifecycle()
    var menuAbierto by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis recordatorios") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                actions = {
                    TextButton(onClick = { menuAbierto = true }) { Text("Simular") }
                    DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                        DropdownMenuItem(
                            text = { Text("Datos normales") },
                            onClick = { menuAbierto = false; viewModel.simular(ModoSimulacion.NORMAL) }
                        )
                        DropdownMenuItem(
                            text = { Text("Lista vacía") },
                            onClick = { menuAbierto = false; viewModel.simular(ModoSimulacion.VACIO) }
                        )
                        DropdownMenuItem(
                            text = { Text("Error de carga") },
                            onClick = { menuAbierto = false; viewModel.simular(ModoSimulacion.ERROR) }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (falloGuardado) "Error al guardar: activado" else "Error al guardar: desactivado")
                            },
                            onClick = { menuAbierto = false; viewModel.cambiarFalloGuardado(!falloGuardado) }
                        )
                    }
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
        val contenidoModifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()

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
                        onClick = { onRecordatorioClick(recordatorio.id) }
                    )
                }
            }
        }
    }
}