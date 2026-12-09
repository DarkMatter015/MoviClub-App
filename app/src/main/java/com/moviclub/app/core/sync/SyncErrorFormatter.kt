package com.moviclub.app.core.sync

/**
 * Sanitiza mensagens de erro de sincronização salvas em `WorkoutEntity.lastSyncError`
 * (incluindo registros legados com texto técnico de exceções Firebase/rede) para exibição segura na UI.
 */
fun sanitizeSyncErrorForUser(rawError: String?): String? {
    if (rawError.isNullOrBlank()) return null

    val trimmed = rawError.trim()
    return when {
        trimmed.contains("internet", ignoreCase = true) ||
            trimmed.contains("offline", ignoreCase = true) ||
            trimmed.contains("network", ignoreCase = true) ||
            trimmed.contains("unable to resolve host", ignoreCase = true) ->
            "Sem conexão com a internet durante o envio."

        trimmed.contains("timeout", ignoreCase = true) ||
            trimmed.contains("tempo esgotado", ignoreCase = true) ||
            trimmed.contains("deadline", ignoreCase = true) ->
            "A conexão demorou mais que o esperado. Tente novamente."

        trimmed.contains("unavailable", ignoreCase = true) ||
            trimmed.contains("indisponível", ignoreCase = true) ->
            "Serviço temporariamente indisponível. Tente novamente em instantes."

        trimmed.contains("permission", ignoreCase = true) ||
            trimmed.contains("permissão", ignoreCase = true) ||
            trimmed.contains("unauthenticated", ignoreCase = true) ->
            "Não foi possível confirmar sua sessão. Tente entrar novamente na sua conta."

        trimmed.contains("firebase", ignoreCase = true) ||
            trimmed.contains("firestore", ignoreCase = true) ||
            trimmed.contains("invalid_argument", ignoreCase = true) ||
            trimmed.contains("rejeitados", ignoreCase = true) ->
            "Não foi possível sincronizar no momento. Tente novamente em instantes."

        else -> trimmed
    }
}
