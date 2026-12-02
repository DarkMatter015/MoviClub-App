package com.moviclub.app.core.data

import com.moviclub.app.core.domain.model.WorkoutRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

object WorkoutRepository {
    private val _history = MutableStateFlow<List<WorkoutRecord>>(emptyList())
    val history: StateFlow<List<WorkoutRecord>> = _history

    fun save(record: WorkoutRecord) = _history.update { listOf(record) + it }
}