package com.example.recordatorios.navegacion

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.recordatorios.ui.crear.CrearScreen
import com.example.recordatorios.ui.detalle.DetalleScreen
import com.example.recordatorios.ui.lista.ListaScreen

object Rutas {
    const val LISTA = "lista"
    const val CREAR = "crear"
    const val ARG_ID = "id"
    const val DETALLE = "detalle/{$ARG_ID}"
    fun detalle(id: Int) = "detalle/$id"
}

@Composable
fun AppNavegacion() {
    // El NavController vive aquí, en el nivel más alto; las pantallas solo reciben lambdas
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Rutas.LISTA) {

        composable(Rutas.LISTA) {
            ListaScreen(
                onCrearRecordatorio = { navController.navigate(Rutas.CREAR) },
                onRecordatorioClick = { id -> navController.navigate(Rutas.detalle(id)) }
            )
        }

        composable(Rutas.CREAR) {
            CrearScreen(
                onGuardar = { navController.popBackStack() },
                onCancelar = { navController.popBackStack() }
            )
        }

        composable(
            route = Rutas.DETALLE,
            arguments = listOf(navArgument(Rutas.ARG_ID) { type = NavType.IntType })
        ) {
            DetalleScreen(onVolver = { navController.popBackStack() })
        }
    }
}