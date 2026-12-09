package com.moviclub.app.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/**
 * Casca visual principal do app com barra inferior fixa nas 4 abas raiz e espaço reservado
 * para o banner persistente de treino em andamento.
 */
@Composable
fun MoviClubAppScaffold(
    navController: NavHostController = rememberNavController(),
    activeWorkoutBanner: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit
) {
    val backStackEntry = navController.currentBackStackEntryAsState().value
    val currentDestination = backStackEntry?.destination
    // Remove query params (ex.: "social?tab=rankings") para reconhecer a aba raiz corretamente.
    val currentBaseRoute = currentDestination?.route?.substringBefore("?")
    val showBottomBar = currentBaseRoute in BottomNavItem.entries.map { it.route }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    BottomNavItem.entries.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route?.substringBefore("?") == item.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                val liveBaseRoute = navController.currentDestination?.route?.substringBefore("?")
                                if (liveBaseRoute == item.route) return@NavigationBarItem

                                // Mantém uma pilha plana tendo HOME como âncora:
                                // - Voltar para Início apenas desempilha até HOME.
                                // - Trocar para outras abas limpa até HOME sem saveState/restoreState para
                                //   evitar conflitos de estado restaurado com rotas com query params (ex.: Social).
                                if (item == BottomNavItem.HOME) {
                                    val popped = navController.popBackStack(
                                        route = BottomNavItem.HOME.route,
                                        inclusive = false
                                    )
                                    if (!popped) {
                                        navController.navigate(BottomNavItem.HOME.route) {
                                            popUpTo(0) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                } else {
                                    navController.navigate(item.route) {
                                        popUpTo(BottomNavItem.HOME.route) {
                                            inclusive = false
                                            saveState = false
                                        }
                                        launchSingleTop = true
                                        restoreState = false
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = when (item) {
                                        BottomNavItem.HOME -> Icons.Outlined.Home
                                        BottomNavItem.TRAINING -> Icons.Outlined.DirectionsRun
                                        BottomNavItem.SOCIAL -> Icons.Outlined.Groups
                                        BottomNavItem.PROFILE -> Icons.Outlined.PersonOutline
                                    },
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.secondary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            activeWorkoutBanner()
            content(Modifier.fillMaxSize())
        }
    }
}
