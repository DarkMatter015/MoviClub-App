package com.moviclub.app.core.domain.model

enum class SensorSensitivity(
    val displayName: String,
    val stepThreshold: Float
) {
    STANDARD("Padrão", stepThreshold = 1.8f),
    HIGH("Alta", stepThreshold = 1.2f)
}
