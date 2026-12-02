package com.moviclub.app.features.workout.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.moviclub.app.core.domain.model.ExerciseCatalog
import com.moviclub.app.core.domain.model.GymExercise

/** Lista de exercícios do treino + botão que abre o pop-up de seleção. */
@Composable
fun GymExercises(exercises: List<GymExercise>, onChange: (List<GymExercise>) -> Unit) {
    var picking by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        exercises.forEachIndexed { i, e ->
            ExerciseCard(e.name) {
                NumberField(e.sets, "Séries") { n -> onChange(exercises.mapIndexed { j, x -> if (j == i) x.copy(sets = n) else x }) }
                NumberField(e.reps, "Reps") { n -> onChange(exercises.mapIndexed { j, x -> if (j == i) x.copy(reps = n) else x }) }
            }
        }
        Button(
            onClick = { picking = true },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            Text("SELECIONAR EXERCÍCIO", fontWeight = FontWeight.Bold)
        }
    }

    if (picking) ExercisePicker(onDismiss = { picking = false }) {
        onChange(exercises + GymExercise(it))
        picking = false
    }
}

@Composable
private fun ExercisePicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Pesquisar exercício") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true
                )
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExerciseCatalog.all.filter { it.contains(query, ignoreCase = true) }) { name ->
                        ExerciseCard(name, onClick = { onPick(name) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseCard(name: String, onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    OutlinedCard(Modifier.fillMaxWidth().let { m -> onClick?.let { m.clickable(onClick = it) } ?: m }) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ícone genérico: trocar pela imagem do exercício no futuro
            Icon(
                Icons.Outlined.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(12.dp)
            )
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            trailing()
        }
    }
}

@Composable
private fun NumberField(value: Int, label: String, onChange: (Int) -> Unit) = OutlinedTextField(
    value = if (value == 0) "" else value.toString(),
    onValueChange = { onChange(it.filter(Char::isDigit).take(3).toIntOrNull() ?: 0) },
    modifier = Modifier.width(84.dp),
    label = { Text(label) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
)