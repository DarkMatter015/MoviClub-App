package com.moviclub.app.core.domain.model

enum class SensorSensitivity(
    val displayName: String,
    val stepThreshold: Float
) {
    STANDARD("Padrão", stepThreshold = 1.8f),
    HIGH("Alta", stepThreshold = 1.2f);

    companion object {
        fun fromNameOrDefault(value: String?): SensorSensitivity =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STANDARD
    }
}
