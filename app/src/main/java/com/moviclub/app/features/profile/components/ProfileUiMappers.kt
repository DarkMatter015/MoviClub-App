package com.moviclub.app.features.profile.components

/** Gera até 2 iniciais a partir do nome de exibição (ex.: "Allan Silva" -> "AS"). */
internal fun formatInitials(displayName: String): String = displayName
    .trim()
    .split(" ")
    .filter { it.isNotBlank() }
    .take(2)
    .joinToString("") { it.first().uppercase() }
    .ifEmpty { "MC" }

/** Subtítulo dinâmico da opção "Sincronização Offline". */
internal fun formatSyncSubtitle(pendingCount: Int): String = when {
    pendingCount <= 0 -> "Tudo sincronizado"
    pendingCount == 1 -> "1 treino na fila"
    else -> "$pendingCount treinos na fila"
}

/** Formatação curta para o indicador "Melhor Streak" (ex.: 14 -> "14d"). */
internal fun formatStreak(days: Int): String = "${days.coerceAtLeast(0)}d"

/** Subtítulo dinâmico do switch de privacidade no Ranking Global. */
internal fun formatPrivacySubtitle(isPublic: Boolean): String = if (isPublic) {
    "Seu perfil aparece na classificação global"
} else {
    "Seu perfil está oculto no Ranking Global"
}

/** Mensagem oficial da regra de segurança no logout quando há treinos PENDING. */
internal fun formatLogoutWarningMessage(pendingCount: Int): String {
    val label = if (pendingCount == 1) "treino salvo" else "treinos salvos"
    return "Você tem $pendingCount $label apenas neste dispositivo. " +
            "Sair agora descartará dados locais não enviados. Deseja sincronizar antes?"
}