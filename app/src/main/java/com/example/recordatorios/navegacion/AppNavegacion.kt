package com.example.recordatorios.navegacion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.recordatorios.data.auth.EstadoSesion
import com.example.recordatorios.ui.ajustes.AjustesScreen
import com.example.recordatorios.ui.auth.LoginScreen
import com.example.recordatorios.ui.auth.SesionViewModel
import com.example.recordatorios.ui.crear.CrearScreen
import com.example.recordatorios.ui.detalle.DetalleScreen
import com.example.recordatorios.ui.lista.ListaScreen

object Rutas {
    const val LISTA = "lista"
    const val CREAR = "crear"
    const val ARG_ID = "id"
    const val DETALLE = "detalle/{$ARG_ID}"
    const val EDITAR = "editar/{$ARG_ID}"
    const val AJUSTES = "ajustes"
    fun detalle(id: Int) = "detalle/$id"
    fun editar(id: Int) = "editar/$id"
}

/**
 * Punto de entrada de la interfaz.
 * - Sin sesión: solo se muestra la pantalla de acceso.
 * - Con sesión: se crea un NavHost NUEVO por cada uid (key). Así, si otra cuenta
 *   inicia sesión en el mismo teléfono, no reutiliza pantallas ni ViewModels de la anterior.
 */
@Composable
fun AppNavegacion(sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)) {
    val sesion by sesionViewModel.estado.collectAsStateWithLifecycle()

    when (val actual = sesion) {
        is EstadoSesion.SinSesion -> LoginScreen(aviso = actual.mensaje)
        is EstadoSesion.Activa -> key(actual.usuario.uid) {
            NavegacionPrincipal()
        }
    }
}

@Composable
private fun NavegacionPrincipal() {
    // El NavController vive aquí, en el nivel más alto; las pantallas solo reciben lambdas
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Rutas.LISTA) {

        composable(Rutas.LISTA) {
            ListaScreen(
                onCrearRecordatorio = { navController.navigate(Rutas.CREAR) },
                onRecordatorioClick = { id -> navController.navigate(Rutas.detalle(id)) },
                onAjustes = { navController.navigate(Rutas.AJUSTES) }
            )
        }

        composable(Rutas.CREAR) {
            CrearScreen(
                onGuardar = { navController.popBackStack() },
                onCancelar = { navController.popBackStack() }
            )
        }

        composable(
            route = Rutas.EDITAR,
            arguments = listOf(navArgument(Rutas.ARG_ID) { type = NavType.IntType })
        ) {
            CrearScreen(
                onGuardar = { navController.popBackStack() },
                onCancelar = { navController.popBackStack() }
            )
        }

        composable(
            route = Rutas.DETALLE,
            arguments = listOf(navArgument(Rutas.ARG_ID) { type = NavType.IntType })
        ) {
            DetalleScreen(
                onVolver = { navController.popBackStack() },
                onEditar = { id -> navController.navigate(Rutas.editar(id)) }
            )
        }

        composable(Rutas.AJUSTES) {
            AjustesScreen(onVolver = { navController.popBackStack() })
        }
    }
}
