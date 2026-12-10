package com.example.recordatorios.ui.crear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.model.Categoria
import com.example.recordatorios.model.Prioridad
import com.example.recordatorios.ui.componentes.CampoTexto
import com.example.recordatorios.ui.componentes.SelectorOpciones

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrearScreen(
    onGuardar: () -> Unit,      // se llama cuando el guardado terminó con éxito
    onCancelar: () -> Unit,
    viewModel: CrearViewModel = viewModel(factory = CrearViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.guardadoExitoso) {
        if (uiState.guardadoExitoso) onGuardar()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.esEdicion) "Editar recordatorio" else "Nuevo recordatorio") },
                navigationIcon = {
                    TextButton(onClick = onCancelar, enabled = !uiState.enviando) { Text("Volver") }
                }
            )
        }
    ) { innerPadding ->
        FormularioRecordatorio(
            estado = uiState,
            onTituloChange = viewModel::onTituloChange,
            onDescripcionChange = viewModel::onDescripcionChange,
            onCategoriaChange = viewModel::onCategoriaChange,
            onPrioridadChange = viewModel::onPrioridadChange,
            onGuardar = viewModel::guardar,
            onCancelar = onCancelar,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
fun FormularioRecordatorio(
    estado: CrearUiState,
    onTituloChange: (String) -> Unit,
    onDescripcionChange: (String) -> Unit,
    onCategoriaChange: (Categoria) -> Unit,
    onPrioridadChange: (Prioridad) -> Unit,
    onGuardar: () -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CampoTexto(
            valor = estado.titulo,
            onValorChange = onTituloChange,
            etiqueta = "Título *",
            mensajeError = estado.errorTitulo,
            ayuda = "Mínimo 4 caracteres",
            habilitado = !estado.enviando
        )
        CampoTexto(
            valor = estado.descripcion,
            onValorChange = onDescripcionChange,
            etiqueta = "Descripción (opcional)",
            mensajeError = estado.errorDescripcion,
            ayuda = "${estado.descripcion.length}/200",
            lineas = 3,
            habilitado = !estado.enviando
        )
        SelectorOpciones(
            titulo = "Categoría *",
            opciones = estado.categorias,
            seleccionada = estado.categoria,
            textoOpcion = { it.nombre },
            onSeleccionar = onCategoriaChange,
            mensajeError = estado.errorCategoria,
            habilitado = !estado.enviando
        )
        SelectorOpciones(
            titulo = "Prioridad *",
            opciones = estado.prioridades,
            seleccionada = estado.prioridad,
            textoOpcion = { it.nombre },
            onSeleccionar = onPrioridadChange,
            mensajeError = estado.errorPrioridad,
            habilitado = !estado.enviando
        )

        if (estado.errorGeneral != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Assertive }
            ) {
                Text(
                    "Error: ${estado.errorGeneral}",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
        ) {
            OutlinedButton(onClick = onCancelar, enabled = !estado.enviando) { Text("Cancelar") }
            Button(onClick = onGuardar, enabled = estado.puedeGuardar) {
                if (estado.enviando) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Guardando...")
                } else {
                    Text("Guardar")
                }
            }
        }
    }
}
