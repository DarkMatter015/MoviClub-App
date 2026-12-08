package com.moviclub.app.features.profile.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme
import java.util.Locale

private val ReminderTimePresets: List<Pair<Int, Int>> = listOf(
    7 to 0,
    12 to 0,
    18 to 0,
    19 to 0,
    21 to 0
)

@Composable
fun DailyReminderNotificationGroup(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    formattedTime: String,
    isExpanded: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    onConfirmTime: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Nível 1: Controle principal do lembrete diário
        ProfileSwitchRow(
            title = "Lembrete diário de treino",
            subtitle = if (enabled) {
                "Avisa se você ainda não treinou no dia"
            } else {
                "Ative para escolher um horário diário de lembrete"
            },
            leadingIcon = Icons.Outlined.NotificationsActive,
            checked = enabled,
            onCheckedChange = onToggleEnabled
        )

        // Nível 2: Sub-opção hierarquizada de horário agrupada ao controle acima
        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onToggleExpanded)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "Horário do lembrete",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isExpanded) {
                                    "Toque nos números ou use os botões"
                                } else {
                                    "Toque para alterar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = formattedTime,
                            style = MoviClubTheme.telemetry.medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )

                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Outlined.ExpandLess
                            } else {
                                Icons.Outlined.ExpandMore
                            },
                            contentDescription = if (isExpanded) "Recolher seletor" else "Expandir seletor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Nível 3: Seletor inline dentro da própria sub-opção de horário
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        InlineTimeSelectorContent(
                            initialHour = hour,
                            initialMinute = minute,
                            onCancel = onCollapse,
                            onConfirm = onConfirmTime
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineTimeSelectorContent(
    initialHour: Int,
    initialMinute: Int,
    onCancel: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    var hourText by remember(initialHour, initialMinute) {
        mutableStateOf(String.format(Locale.US, "%02d", initialHour))
    }
    var minuteText by remember(initialHour, initialMinute) {
        mutableStateOf(String.format(Locale.US, "%02d", initialMinute))
    }

    val parsedHour = hourText.toIntOrNull()
    val parsedMinute = minuteText.toIntOrNull()
    val isHourValid = parsedHour != null && parsedHour in 0..23
    val isMinuteValid = parsedMinute != null && parsedMinute in 0..59
    val canConfirm = isHourValid && isMinuteValid

    val submitIfValid = {
        if (parsedHour != null && parsedHour in 0..23 && parsedMinute != null && parsedMinute in 0..59) {
            onConfirm(parsedHour, parsedMinute)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "ATALHOS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReminderTimePresets.forEach { (presetHour, presetMinute) ->
                    val selected = parsedHour == presetHour && parsedMinute == presetMinute
                    val label = String.format(Locale.US, "%02d:%02d", presetHour, presetMinute)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            hourText = String.format(Locale.US, "%02d", presetHour)
                            minuteText = String.format(Locale.US, "%02d", presetMinute)
                        },
                        label = {
                            Text(
                                text = label,
                                style = MoviClubTheme.telemetry.small
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditableTimeUnitStepper(
                label = "HORA",
                valueText = hourText,
                isError = hourText.isNotEmpty() && !isHourValid,
                imeAction = ImeAction.Next,
                onValueChange = { raw ->
                    hourText = raw.filter { it.isDigit() }.take(2)
                },
                onDecrement = {
                    val base = (parsedHour ?: initialHour).coerceIn(0, 23)
                    hourText = String.format(Locale.US, "%02d", (base + 23) % 24)
                },
                onIncrement = {
                    val base = (parsedHour ?: initialHour).coerceIn(0, 23)
                    hourText = String.format(Locale.US, "%02d", (base + 1) % 24)
                },
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ":",
                style = MoviClubTheme.telemetry.large,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            EditableTimeUnitStepper(
                label = "MINUTO",
                valueText = minuteText,
                isError = minuteText.isNotEmpty() && !isMinuteValid,
                imeAction = ImeAction.Done,
                onDone = submitIfValid,
                onValueChange = { raw ->
                    minuteText = raw.filter { it.isDigit() }.take(2)
                },
                onDecrement = {
                    val base = (parsedMinute ?: initialMinute).coerceIn(0, 59)
                    minuteText = String.format(Locale.US, "%02d", (base + 59) % 60)
                },
                onIncrement = {
                    val base = (parsedMinute ?: initialMinute).coerceIn(0, 59)
                    minuteText = String.format(Locale.US, "%02d", (base + 1) % 60)
                },
                modifier = Modifier.weight(1f)
            )
        }

        if ((hourText.isNotEmpty() && !isHourValid) || (minuteText.isNotEmpty() && !isMinuteValid)) {
            Text(
                text = "Informe uma hora entre 00 e 23 e minutos entre 00 e 59.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text(
                    text = "Cancelar",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = submitIfValid,
                enabled = canConfirm,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(
                    text = "Salvar horário",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EditableTimeUnitStepper(
    label: String,
    valueText: String,
    isError: Boolean,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {}
) {
    val borderColor = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.outline
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isError) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Diminuir $label",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .widthIn(min = 44.dp, max = 56.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = valueText,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MoviClubTheme.telemetry.large.copy(
                            color = if (isError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = imeAction
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onDone() }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (valueText.isEmpty()) {
                                    Text(
                                        text = "00",
                                        style = MoviClubTheme.telemetry.large,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Aumentar $label",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DailyReminderNotificationGroupExpandedPreview() {
    MoviClubTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            DailyReminderNotificationGroup(
                enabled = true,
                hour = 19,
                minute = 0,
                formattedTime = "19:00",
                isExpanded = true,
                onToggleEnabled = {},
                onToggleExpanded = {},
                onCollapse = {},
                onConfirmTime = { _, _ -> }
            )
        }
    }
}
