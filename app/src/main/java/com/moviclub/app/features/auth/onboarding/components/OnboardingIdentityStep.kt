package com.moviclub.app.features.auth.onboarding.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.auth.onboarding.UsernameAvailability

@Composable
fun OnboardingIdentityStep(
    displayName: String,
    photoUrl: String?,
    username: String,
    usernameAvailability: UsernameAvailability,
    isOnline: Boolean,
    isDisplayNameValid: Boolean,
    onDisplayNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onRetryUsernameCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Sua identidade no clube",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Escolha como amigos e rivais de liga vão encontrar você nos rankings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                UserAvatar(
                    displayName = displayName.ifBlank { "MC" },
                    photoUrl = photoUrl,
                    size = 60.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = displayName.ifBlank { "Seu nome de atleta" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (username.isBlank()) "@seu_username" else "@$username",
                        style = MoviClubTheme.telemetry.small,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        if (!isOnline) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MoviClubTheme.colors.warning.copy(alpha = 0.35f)),
                colors = CardDefaults.cardColors(
                    containerColor = MoviClubTheme.colors.warning.copy(alpha = 0.10f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MoviClubTheme.colors.warning
                    )
                    Text(
                        text = "Você está offline. Conecte-se à internet para validar e reservar seu @username único.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = onDisplayNameChange,
            label = { Text("Nome de exibição") },
            placeholder = { Text("Ex.: Lucas Silva") },
            singleLine = true,
            isError = displayName.isNotEmpty() && !isDisplayNameValid,
            supportingText = {
                if (displayName.isNotEmpty() && !isDisplayNameValid) {
                    Text("Informe entre 2 e 40 caracteres.")
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = { Text("Nome de usuário único") },
            prefix = { Text("@", fontWeight = FontWeight.SemiBold) },
            placeholder = { Text("lucas_run") },
            singleLine = true,
            isError = usernameAvailability is UsernameAvailability.InvalidFormat ||
                usernameAvailability is UsernameAvailability.Taken ||
                usernameAvailability is UsernameAvailability.Error,
            trailingIcon = {
                when (usernameAvailability) {
                    UsernameAvailability.Checking -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    UsernameAvailability.Available -> {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Disponível",
                            tint = MoviClubTheme.colors.success
                        )
                    }

                    UsernameAvailability.Taken,
                    UsernameAvailability.InvalidFormat,
                    is UsernameAvailability.Error -> {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = "Indisponível",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }

                    UsernameAvailability.Offline -> {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = "Offline",
                            tint = MoviClubTheme.colors.warning
                        )
                    }

                    UsernameAvailability.Idle -> Unit
                }
            },
            supportingText = {
                UsernameSupportingMessage(
                    availability = usernameAvailability,
                    onRetry = onRetryUsernameCheck
                )
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                keyboardType = KeyboardType.Ascii,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun UsernameSupportingMessage(
    availability: UsernameAvailability,
    onRetry: () -> Unit
) {
    when (availability) {
        UsernameAvailability.Idle -> {
            Text(
                text = "3 a 20 caracteres: letras minúsculas, números e underline (_).",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UsernameAvailability.InvalidFormat -> {
            Text(
                text = "Use de 3 a 20 caracteres (apenas a-z, 0-9 e _).",
                color = MaterialTheme.colorScheme.error
            )
        }

        UsernameAvailability.Checking -> {
            Text(
                text = "Verificando disponibilidade no clube...",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        UsernameAvailability.Available -> {
            Text(
                text = "@username disponível!",
                color = MoviClubTheme.colors.success,
                fontWeight = FontWeight.Medium
            )
        }

        UsernameAvailability.Taken -> {
            Text(
                text = "Este @username já está em uso. Tente outra combinação.",
                color = MaterialTheme.colorScheme.error
            )
        }

        UsernameAvailability.Offline -> {
            Text(
                text = "Sem conexão para verificar disponibilidade agora.",
                color = MoviClubTheme.colors.warning
            )
        }

        is UsernameAvailability.Error -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = availability.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TextButton(onClick = onRetry) {
                    Text("Tentar novamente")
                }
            }
        }
    }
}
