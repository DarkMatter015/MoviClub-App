package com.moviclub.app.features.profile.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSubScreenScaffold

@Composable
fun EditProfileView(
    uiState: EditProfileUiState,
    onAction: (EditProfileAction) -> Unit,
    modifier: Modifier = Modifier
) {
    ProfileSubScreenScaffold(
        title = "Editar Perfil",
        onNavigateBack = { onAction(EditProfileAction.Back) },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserAvatar(
                    displayName = uiState.displayName.ifBlank { "Atleta MoviClub" },
                    photoUrl = uiState.photoUrl,
                    size = 76.dp
                )
                Text(
                    text = "Avatar sincronizado com sua conta Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.displayName,
                        onValueChange = { onAction(EditProfileAction.DisplayNameChanged(it)) },
                        label = { Text("Nome de exibição") },
                        singleLine = true,
                        enabled = !uiState.isSaving,
                        isError = uiState.displayNameError != null,
                        supportingText = {
                            uiState.displayNameError?.let { Text(it) }
                                ?: Text("Como seus amigos veem você nos rankings.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.username,
                        onValueChange = { onAction(EditProfileAction.UsernameChanged(it)) },
                        label = { Text("Nome de usuário") },
                        prefix = { Text("@") },
                        singleLine = true,
                        enabled = !uiState.isSaving,
                        isError = uiState.usernameError != null,
                        supportingText = {
                            uiState.usernameError?.let { Text(it) }
                                ?: Text("Único no clube • letras minúsculas, números e _")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    uiState.saveError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { onAction(EditProfileAction.Save) },
                enabled = uiState.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                } else {
                    Text("Salvar alterações", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditProfileViewPreview() {
    MoviClubTheme {
        EditProfileView(
            uiState = EditProfileUiState(
                displayName = "Allan Silva",
                username = "allan_movi"
            ),
            onAction = {}
        )
    }
}
