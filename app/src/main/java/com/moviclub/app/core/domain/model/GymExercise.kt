package com.moviclub.app.core.domain.model

data class GymExercise(val name: String = "", val sets: Int = 3, val reps: Int = 10)

object ExerciseCatalog {
    val all = listOf("Supino", "Agachamento", "Puxada")
}