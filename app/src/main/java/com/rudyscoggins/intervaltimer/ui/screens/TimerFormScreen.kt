package com.rudyscoggins.intervaltimer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import com.rudyscoggins.intervaltimer.model.TimerPhase
import com.rudyscoggins.intervaltimer.model.TimerStep
import com.rudyscoggins.intervaltimer.model.calculateTotalTime
import com.rudyscoggins.intervaltimer.model.formatDuration
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerFormScreen(
    initialData: IntervalTimer?,
    onSave: (IntervalTimer) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf(initialData?.name.orEmpty()) }
    var useCustomSteps by remember { mutableStateOf(!initialData?.steps.isNullOrEmpty()) }

    var warmupText by remember { mutableStateOf((initialData?.warmup ?: 0).toString()) }
    var repsText by remember { mutableStateOf((initialData?.reps ?: 1).toString()) }
    var loopsText by remember { mutableStateOf((initialData?.loops ?: 1).toString()) }
    var exerciseText by remember { mutableStateOf((initialData?.exerciseTime ?: 30).toString()) }
    var restText by remember { mutableStateOf((initialData?.restTime ?: 10).toString()) }

    var description by remember { mutableStateOf(initialData?.description.orEmpty()) }
    val customSteps = remember {
        mutableStateListOf<TimerStep>().apply {
            val existing = initialData?.steps
            if (!existing.isNullOrEmpty()) {
                addAll(existing)
            } else {
                add(TimerStep(TimerPhase.EXERCISE, 30, "Hold 1"))
                add(TimerStep(TimerPhase.REST, 10, "Rest"))
            }
        }
    }

    val previewTimer = IntervalTimer(
        id = initialData?.id ?: "preview",
        name = name.ifBlank { "New Timer" },
        warmup = warmupText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        reps = repsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        loops = loopsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        exerciseTime = exerciseText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        restTime = restText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        steps = if (useCustomSteps) customSteps.toList() else null,
        description = if (useCustomSteps) description.ifBlank { null } else null
    )

    val canSave = name.isNotBlank() && (!useCustomSteps || customSteps.any { it.duration > 0 })

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (initialData != null) "Edit Timer" else "New Timer",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Timer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !useCustomSteps,
                        onClick = { useCustomSteps = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Standard")
                    }
                    SegmentedButton(
                        selected = useCustomSteps,
                        onClick = { useCustomSteps = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Custom Steps")
                    }
                }
            }

            item {
                Text(
                    text = "Total Duration: ${formatDuration(calculateTotalTime(previewTimer))}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!useCustomSteps) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NumberField(
                                label = "Warmup (s)",
                                value = warmupText,
                                onValueChange = { warmupText = it },
                                modifier = Modifier.weight(1f)
                            )
                            NumberField(
                                label = "Reps",
                                value = repsText,
                                onValueChange = { repsText = it },
                                modifier = Modifier.weight(1f)
                            )
                            NumberField(
                                label = "Loops",
                                value = loopsText,
                                onValueChange = { loopsText = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NumberField(
                                label = "Exercise (s)",
                                value = exerciseText,
                                onValueChange = { exerciseText = it },
                                modifier = Modifier.weight(1f)
                            )
                            NumberField(
                                label = "Rest (s)",
                                value = restText,
                                onValueChange = { restText = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                itemsIndexed(customSteps) { index, step ->
                    CustomStepEditorCard(
                        index = index,
                        totalCount = customSteps.size,
                        step = step,
                        onUpdate = { updated -> customSteps[index] = updated },
                        onMoveUp = {
                            if (index > 0) {
                                val moved = customSteps.removeAt(index)
                                customSteps.add(index - 1, moved)
                            }
                        },
                        onMoveDown = {
                            if (index < customSteps.lastIndex) {
                                val moved = customSteps.removeAt(index)
                                customSteps.add(index + 1, moved)
                            }
                        },
                        onDelete = {
                            if (customSteps.size > 1) {
                                customSteps.removeAt(index)
                            }
                        }
                    )
                }

                item {
                    OutlinedButton(
                        onClick = {
                            customSteps.add(
                                TimerStep(
                                    phase = TimerPhase.EXERCISE,
                                    duration = 30,
                                    label = "Step ${customSteps.size + 1}"
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Step")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val savedTimer = previewTimer.copy(
                                id = initialData?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                presetVersion = initialData?.presetVersion
                            )
                            onSave(savedTimer)
                        },
                        enabled = canSave,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter { it.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun CustomStepEditorCard(
    index: Int,
    totalCount: Int,
    step: TimerStep,
    onUpdate: (TimerStep) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step ${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = onMoveUp, enabled = index > 0) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
                    }
                    IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
                    }
                    IconButton(onClick = onDelete, enabled = totalCount > 1) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete step",
                            tint = if (totalCount > 1) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimerPhase.entries.forEach { phase ->
                    FilterChip(
                        selected = step.phase == phase,
                        onClick = { onUpdate(step.copy(phase = phase)) },
                        label = { Text(phase.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = step.duration.toString(),
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        onUpdate(step.copy(duration = digits.toIntOrNull() ?: 0))
                    },
                    label = { Text("Seconds") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.4f)
                )
                OutlinedTextField(
                    value = step.label.orEmpty(),
                    onValueChange = { raw -> onUpdate(step.copy(label = raw.ifBlank { null })) },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }
        }
    }
}
