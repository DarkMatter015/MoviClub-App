package com.moviclub.app.features.auth.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviclub.app.R
import com.moviclub.app.core.designsystem.components.MoviClubLogo
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.auth.login.components.GoogleSignInButton
import com.moviclub.app.features.auth.login.components.LoginPillarItem

@Composable
fun LoginView(
    uiState: LoginUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (LoginAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Brand identity (Logo + App Name + Subtitle)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MoviClubLogo(size = 84.dp)

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = buildAnnotatedString {
                        append(stringResource(id = R.string.app_name))
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.secondary)) {
                            append(".")
                        }
                    },
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Seu clube em constante movimento",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Clean preview of the 3 core pillars
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "COMO FUNCIONA",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.secondary
                )

                LoginPillarItem(
                    icon = Icons.Outlined.Sensors,
                    title = "Sensores em tempo real",
                    subtitle = "Acelerômetro, passos e GPS transformam cada treino em pontos."
                )

                LoginPillarItem(
                    icon = Icons.Outlined.LocalFireDepartment,
                    title = "Constância que recompensa",
                    subtitle = "Mantenha sua ofensiva diária, bata metas semanais e funcione offline."
                )

                LoginPillarItem(
                    icon = Icons.Outlined.EmojiEvents,
                    title = "Ligas e rankings mensais",
                    subtitle = "Suba de liga a cada temporada e dispute rankings com seus amigos."
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // 3. Exclusive Google Sign-In CTA + 4. Discreet privacy note
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GoogleSignInButton(
                    isLoading = uiState.isLoading,
                    isRestoringData = uiState.isRestoringData,
                    onClick = { onAction(LoginAction.ContinueWithGoogleClicked) }
                )

                Text(
                    text = "Acesso exclusivo via conta Google. Usamos seu nome e foto apenas para identificar seu perfil e sua posição nos rankings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginViewPreview() {
    MoviClubTheme {
        LoginView(
            uiState = LoginUiState(),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginViewLoadingPreview() {
    MoviClubTheme {
        LoginView(
            uiState = LoginUiState(isLoading = true, isRestoringData = true),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}
