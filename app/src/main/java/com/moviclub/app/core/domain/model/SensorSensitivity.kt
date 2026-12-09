package com.moviclub.app.core.domain.model

/** Sensibilidade do detector de passos em fallback por pico de acelerômetro (limiar em m/s²). */
enum class SensorSensitivity(val stepThreshold: Float) {
    STANDARD(stepThreshold = 3.2f),
    HIGH(stepThreshold = 2.2f);

    companion object {
        fun fromNameOrDefault(value: String?): SensorSensitivity =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STANDARD
    }
}
