package com.moviclub.app.navigation

/**
 * Abas raiz da barra de navegação inferior.
 *
 * A ordem dos valores define diretamente a disposição esquerda-direita do dock principal.
 */
enum class BottomNavItem(val route: String, val label: String) {
    HOME("home", "Início"),
    TRAINING("training", "Treinos"),
    SOCIAL("social", "Social"),
    PROFILE("profile", "Perfil")
}
