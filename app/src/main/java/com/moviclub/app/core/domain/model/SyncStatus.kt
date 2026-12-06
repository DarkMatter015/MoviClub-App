package com.moviclub.app.core.domain.model

enum class SyncStatus {
    /** Salvo no Room, aguardando WorkManager. */
    PENDING,

    /** Em envio no momento. */
    SYNCING,

    /** Confirmado no Firestore. */
    SYNCED,

    /** Erro permanente (ex.: permissão/validação). */
    FAILED;

    companion object {
        fun fromNameOrDefault(value: String?): SyncStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PENDING
    }
}
