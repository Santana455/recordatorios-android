package com.example.recordatorios.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.recordatorios.data.DatosSimulados
import com.example.recordatorios.model.EstadoRecordatorio
import com.example.recordatorios.model.EstadoSync
import com.example.recordatorios.model.Recordatorio

// ---------- Tarjeta reutilizable de un recordatorio ----------
@Composable
fun TarjetaRecordatorio(
    recordatorio: Recordatorio,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                recordatorio.titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PuntoCategoria(recordatorio)
                Spacer(Modifier.width(6.dp))
                Text(recordatorio.categoria.nombre, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(16.dp))
                Text(
                    "Prioridad ${recordatorio.prioridad.nombre.lowercase()}",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Estado: ${textoEstado(recordatorio.estado)}",
                style = MaterialTheme.typography.bodySmall
            )
            EtiquetaSync(recordatorio.estadoSync)
        }
    }
}

/** Indica si el registro ya está en el servidor, pendiente o con error. */
@Composable
fun EtiquetaSync(estado: EstadoSync, modifier: Modifier = Modifier) {
    val (texto, color) = when (estado) {
        EstadoSync.SINCRONIZADO -> "Sincronizado" to Color(0xFF2E7D32)
        EstadoSync.PENDIENTE -> "Pendiente de sincronizar" to Color(0xFFEF6C00)
        EstadoSync.ERROR -> "Error al sincronizar (se reintentará)" to MaterialTheme.colorScheme.error
    }
    Text(
        texto,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.padding(top = 4.dp)
    )
}

@Composable
fun PuntoCategoria(recordatorio: Recordatorio, modifier: Modifier = Modifier) {
    val color = Color(DatosSimulados.colorPorCategoria[recordatorio.categoria] ?: 0xFF9E9E9E)
    Box(modifier.size(12.dp).background(color, CircleShape))
}

fun textoEstado(estado: EstadoRecordatorio): String = when (estado) {
    is EstadoRecordatorio.Pendiente -> "Pendiente"
    is EstadoRecordatorio.Completado -> "Completado"
    is EstadoRecordatorio.Vencido -> "Vencido (${estado.diasAtraso} días)"
}

// ---------- Barra con el estado de conexión y sincronización ----------
@Composable
fun BarraSincronizacion(
    hayConexion: Boolean,
    pendientes: Int,
    mensaje: String?,
    esError: Boolean,
    enCurso: Boolean,
    modifier: Modifier = Modifier
) {
    val fondo = when {
        !hayConexion -> MaterialTheme.colorScheme.errorContainer
        esError -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    Surface(color = fondo, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (enCurso) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    (if (hayConexion) "En línea" else "Sin conexión (modo offline)") +
                        " · Pendientes: $pendientes",
                    style = MaterialTheme.typography.labelLarge
                )
                if (mensaje != null) {
                    Text(mensaje, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// ---------- Componente para carga, vacío o error ----------
enum class TipoEstado { Carga, Vacio, Error }

@Composable
fun EstadoPantalla(
    tipo: TipoEstado,
    mensaje: String,
    modifier: Modifier = Modifier,
    textoAccion: String? = null,
    onAccion: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        when (tipo) {
            TipoEstado.Carga -> CircularProgressIndicator()
            TipoEstado.Vacio -> Text("Sin recordatorios", style = MaterialTheme.typography.titleLarge)
            TipoEstado.Error -> Text(
                "Ocurrió un error",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            mensaje,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (textoAccion != null && onAccion != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAccion) { Text(textoAccion) }
        }
    }
}

// ---------- Campo de texto controlado ----------
@Composable
fun CampoTexto(
    valor: String,
    onValorChange: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    mensajeError: String? = null,
    ayuda: String? = null,
    lineas: Int = 1,
    habilitado: Boolean = true
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onValorChange,
        label = { Text(etiqueta) },
        isError = mensajeError != null,
        enabled = habilitado,
        singleLine = lineas == 1,
        minLines = lineas,
        supportingText = {
            val texto = mensajeError?.let { "Error: $it" } ?: ayuda
            if (texto != null) Text(texto)
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (mensajeError != null) error(mensajeError) }
    )
}

// ---------- Selector controlado (categoría / prioridad / preferencias) ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SelectorOpciones(
    titulo: String,
    opciones: List<T>,
    seleccionada: T?,
    textoOpcion: (T) -> String,
    onSeleccionar: (T) -> Unit,
    modifier: Modifier = Modifier,
    mensajeError: String? = null,
    habilitado: Boolean = true,
    mostrarObligatorio: Boolean = true
) {
    Column(modifier.fillMaxWidth()) {
        Text(titulo, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opciones.forEach { opcion ->
                FilterChip(
                    selected = opcion == seleccionada,
                    onClick = { onSeleccionar(opcion) },
                    label = { Text(textoOpcion(opcion)) },
                    enabled = habilitado
                )
            }
        }
        if (mensajeError != null) {
            Text(
                "Error: $mensajeError",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { error(mensajeError) }
            )
        } else if (seleccionada == null && mostrarObligatorio) {
            Text("Obligatorio: elige una opción", style = MaterialTheme.typography.bodySmall)
        }
    }
}
