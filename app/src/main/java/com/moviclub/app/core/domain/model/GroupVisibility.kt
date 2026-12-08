package com.moviclub.app.core.domain.model

enum class GroupVisibility {
    PRIVATE,
    PUBLIC;

    companion object {
        fun fromNameOrDefault(value: String?): GroupVisibility =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PRIVATE
    }
}
