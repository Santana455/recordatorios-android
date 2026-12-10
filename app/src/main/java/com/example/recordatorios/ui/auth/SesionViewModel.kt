package com.example.recordatorios.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.recordatorios.data.ServiceLocator
import com.example.recordatorios.data.auth.AuthRepository
import com.example.recordatorios.data.auth.EstadoSesion
import kotlinx.coroutines.flow.StateFlow

/** Expone el estado de la sesión a la navegación (decide qué pantallas mostrar). */
class SesionViewModel(auth: AuthRepository) : ViewModel() {
    val estado: StateFlow<EstadoSesion> = auth.estado

    companion object {
        val Factory = viewModelFactory {
            initializer { SesionViewModel(ServiceLocator.auth) }
        }
    }
}
