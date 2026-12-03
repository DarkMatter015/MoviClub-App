package com.moviclub.app.features.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.features.auth.splash.SplashEffect
import com.moviclub.app.features.auth.splash.SplashView
import com.moviclub.app.features.auth.splash.SplashViewModel
import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

fun NavGraphBuilder.authGraph(
    onNavigateToHome: () -> Unit
) {
    composable<SplashRoute> {
        SplashScreenRoute(onNavigateToHome = onNavigateToHome)
    }
}

@Composable
private fun SplashScreenRoute(
    onNavigateToHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SplashEffect.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    SplashView(
        uiState = uiState,
        onAction = viewModel::onAction
    )
}
