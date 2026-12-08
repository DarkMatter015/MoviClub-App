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
    onDismiss: () -> Unit
) {
    if (pendingSyncCount > 0) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Treinos não sincronizados") },
            text = { Text(formatLogoutWarningMessage(pendingSyncCount)) },
            confirmButton = {
                Button(
                    onClick = onSyncBeforeLogout,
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
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    TextButton(
                        onClick = onConfirmLogout,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Sair mesmo assim")
                    }
                }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Sair da conta") },
            text = { Text("Seus treinos estão sincronizados. Deseja encerrar sua sessão no MoviClub?") },
            confirmButton = {
                TextButton(
                    onClick = onConfirmLogout,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Sair")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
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