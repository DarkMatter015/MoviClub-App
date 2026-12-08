package com.moviclub.app.core.domain.model

enum class SensorSensitivity(val stepThreshold: Float) {
    STANDARD(stepThreshold = 3.2f),
    HIGH(stepThreshold = 2.2f);

    companion object {
        fun fromNameOrDefault(value: String?): SensorSensitivity =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STANDARD
    }
}
