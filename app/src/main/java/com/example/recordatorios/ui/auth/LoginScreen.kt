package com.example.recordatorios.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.recordatorios.BuildConfig

@Composable
fun LoginScreen(
    aviso: String?,     // motivo por el que no hay sesión (ej. sesión invalidada)
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory)
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Recordatorios", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (estado.modoRegistro) "Crea tu cuenta para guardar tus recordatorios en la nube"
                else "Inicia sesión para ver tus recordatorios",
                style = MaterialTheme.typography.bodyMedium
            )

            // Aviso de sesión perdida o invalidada
            aviso?.let { aviso ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Text(aviso, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }

            OutlinedTextField(
                value = estado.email,
                onValueChange = viewModel::cambiarEmail,
                label = { Text("Correo electrónico") },
                singleLine = true,
                isError = estado.email.isNotEmpty() && !estado.emailValido,
                supportingText = {
                    if (estado.email.isNotEmpty() && !estado.emailValido) Text("Error: correo no válido")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                enabled = !estado.enCurso,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = estado.contrasena,
                onValueChange = viewModel::cambiarContrasena,
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = estado.contrasena.isNotEmpty() && !estado.contrasenaValida,
                supportingText = { Text("Mínimo 6 caracteres") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                enabled = !estado.enCurso,
                modifier = Modifier.fillMaxWidth()
            )

            // Error de autenticación
            estado.error?.let { error ->
                Text(
                    "Error: $error",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Button(
                onClick = viewModel::enviar,
                enabled = estado.puedeEnviar,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (estado.enCurso) {
                    // Autenticación en curso
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  Verificando...")
                } else {
                    Text(if (estado.modoRegistro) "Crear cuenta" else "Iniciar sesión")
                }
            }

            TextButton(
                onClick = viewModel::alternarModo,
                enabled = !estado.enCurso,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    if (estado.modoRegistro) "¿Ya tienes cuenta? Inicia sesión"
                    else "¿No tienes cuenta? Regístrate"
                )
            }

            Text(
                "Versión ${BuildConfig.VERSION_NAME} · ${BuildConfig.AMBIENTE}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
