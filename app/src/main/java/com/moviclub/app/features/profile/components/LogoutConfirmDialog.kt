package com.moviclub.app.features.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme

@Composable
fun LogoutConfirmDialog(
    pendingSyncCount: Int,
    onSyncBeforeLogout: () -> Unit,
    onConfirmLogout: () -> Unit,
    onDismiss: () -> Unit,
    isSigningOut: Boolean = false
) {
    if (pendingSyncCount > 0) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Treinos não sincronizados") },
            text = { Text(formatLogoutWarningMessage(pendingSyncCount)) },
            confirmButton = {
                Button(
                    onClick = onSyncBeforeLogout,
                    enabled = !isSigningOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Sincronizar antes")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onDismiss, enabled = !isSigningOut) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = onConfirmLogout,
                        enabled = !isSigningOut,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(if (isSigningOut) "Saindo..." else "Sair mesmo assim")
                    }
                }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Sair da conta") },
            text = {
                Text(
                    "Seus treinos estão sincronizados. Os dados locais de cache serão limpos " +
                        "neste aparelho e você precisará entrar novamente com sua conta Google."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmLogout,
                    enabled = !isSigningOut,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (isSigningOut) "Saindo..." else "Sair")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss, enabled = !isSigningOut) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LogoutDialogWithPendingPreview() {
    MoviClubTheme {
        LogoutConfirmDialog(
            pendingSyncCount = 2,
            onSyncBeforeLogout = {},
            onConfirmLogout = {},
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LogoutDialogSyncedPreview() {
    MoviClubTheme {
        LogoutConfirmDialog(
            pendingSyncCount = 0,
            onSyncBeforeLogout = {},
            onConfirmLogout = {},
            onDismiss = {}
        )
    }
}
