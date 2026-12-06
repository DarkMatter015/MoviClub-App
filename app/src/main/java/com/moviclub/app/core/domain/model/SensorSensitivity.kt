package com.moviclub.app.core.domain.model

enum class SensorSensitivity(val stepThreshold: Float) {
    STANDARD(stepThreshold = 1.8f),
    HIGH(stepThreshold = 1.2f);

    companion object {
        fun fromNameOrDefault(value: String?): SensorSensitivity =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STANDARD
    }
}
