package com.moviclub.app.features.social.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme

/** Bottom sheet modal para ingresso em grupo privado ou público via código de convite de 6 caracteres. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinGroupCodeSheet(
    codeInput: String,
    isJoining: Boolean,
    onCodeChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "ENTRAR COM CÓDIGO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Digite o código de 6 caracteres",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Ao entrar em um grupo, você inicia com 0 pts nele e passa a pontuar a partir dos próximos treinos sincronizados.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = codeInput,
                onValueChange = onCodeChanged,
                singleLine = true,
                placeholder = { Text("Ex.: MOVI42") },
                textStyle = MoviClubTheme.telemetry.large,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onSubmit,
                enabled = codeInput.length == 6 && !isJoining,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(if (isJoining) "Validando..." else "Entrar no Grupo")
            }
        }
    }
}
