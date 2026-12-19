package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.data.db.*
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.three_d.AscensionGraphicsPreferences

@Composable
fun TrainScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onOpenActiveWorkout: () -> Unit,
    onNavigate: (BeastRoute) -> Unit = {}
) {
    val onOpenCultHub: () -> Unit = { onNavigate(BeastRoute.CULT_HUB) }
    val onOpenGymPrep: () -> Unit = { onNavigate(BeastRoute.GYM_PREP) }
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 Program, 1 Library, 2 History & PRs, 3 Muscle Sets
    var selectedMode by remember { mutableStateOf("BEAST") }
    var libraryFilter by remember { mutableStateOf(ExerciseLibraryFilter()) }
    var selectedExerciseDetail by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showAddCustomExercise by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<WorkoutSessionEntity?>(null) }

    val draft = state.activeDraftSession

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("train_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TRAINING ARENA",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Program, 3D Form & PRs",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                }
                IconButton(
                    onClick = onOpenCultHub,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("train_open_cult_btn")
                ) {
                    Icon(Icons.Default.LocationCity, contentDescription = "Open Cult Command Centre", tint = cs.primary)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenGymPrep,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("train_gym_prep_btn")
                ) {
                    Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gym Prep", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenCultHub,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("train_cult_hub_btn")
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cult Centre", maxLines = 1)
                }
            }
        }

        if (draft != null) {
            item {
                AscensionSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    accentColor = cs.primary
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ACTIVE SESSION IN PROGRESS",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = draft.templateTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${draft.mode} Mode • Autosaved locally",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenActiveWorkout,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("train_resume_draft_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Resume")
                        }
                    }
                }
            }
        }

        item {
            val tabLabels = listOf("Program", "Library", "History", "Muscles")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(4.dp)
                    .testTag("train_tab_bar")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val isSelected = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) cs.primary else cs.surface.copy(alpha = 0f))
                                .clickable(role = Role.Tab) { selectedTab = idx }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .testTag("train_tab_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) cs.onPrimary else cs.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            when (selectedTab) {
                0 -> TrainProgramTabSection(
                    state = state,
                    viewModel = viewModel,
                    selectedMode = selectedMode,
                    onSelectMode = { selectedMode = it },
                    onOpenActiveWorkout = onOpenActiveWorkout,
                    onOpenGymPrep = onOpenGymPrep
                )
                1 -> TrainLibraryTabSection(
                    exercises = state.exercises,
                    filter = libraryFilter,
                    onFilterChange = { libraryFilter = it },
                    onSelectExercise = { selectedExerciseDetail = it },
                    onRequestAddCustom = { showAddCustomExercise = true }
                )
                2 -> TrainHistoryAndPrsTabSection(
                    state = state,
                    onEditSession = { editingSession = it }
                )
                else -> TrainWeeklyMuscleSetsTabSection(
                    state = state,
                    onExploreMuscleInLibrary = { muscle ->
                        libraryFilter = ExerciseLibraryFilter(muscleGroup = muscle)
                        selectedTab = 1
                    }
                )
            }
        }
    }

    selectedExerciseDetail?.let { ex ->
        TrainExerciseDetailSheet(
            exercise = ex,
            allSets = state.allSets,
            completedSessions = state.sessions.filter { it.isCompleted },
            trainerFeedback = state.trainerFeedback,
            onGraphicsQualityChange = { tier ->
                AscensionGraphicsPreferences.setQuality(context, tier)
            },
            onDismiss = { selectedExerciseDetail = null }
        )
    }

    if (showAddCustomExercise) {
        AddCustomExerciseDialog(
            onDismiss = { showAddCustomExercise = false },
            onSave = { newExercise ->
                viewModel.addCustomExercise(newExercise)
                showAddCustomExercise = false
            }
        )
    }

    editingSession?.let { session ->
        EditCompletedSessionDialog(
            session = session,
            onDismiss = { editingSession = null },
            onSaveNotes = { notes ->
                viewModel.saveEditedCompletedSession(session.id, notes)
                editingSession = null
            },
            onDelete = {
                viewModel.deleteCompletedSession(session.id)
                editingSession = null
            }
        )
    }
}

@Composable
private fun AddCustomExerciseDialog(
    onDismiss: () -> Unit,
    onSave: (ExerciseEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var primary by remember { mutableStateOf("Chest") }
    var secondary by remember { mutableStateOf("") }
    var equipment by remember { mutableStateOf("Dumbbells") }
    var trackingType by remember { mutableStateOf(ExerciseTrackingType.WEIGHTED_STRENGTH) }
    var defaultDurText by remember { mutableStateOf("45") }
    var isUnilateral by remember { mutableStateOf(false) }
    var isCompound by remember { mutableStateOf(true) }
    var cues by remember { mutableStateOf("") }
    val descriptor = ExerciseTrackingTypes.descriptorFor(trackingType)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Exercise") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tracking Modality", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExerciseTrackingType.entries.forEach { t ->
                        val d = ExerciseTrackingTypes.descriptorFor(t)
                        FilterChip(
                            selected = trackingType == t,
                            onClick = {
                                trackingType = t
                                if (t == ExerciseTrackingType.UNILATERAL_REPS || t == ExerciseTrackingType.UNILATERAL_TIMED) {
                                    isUnilateral = true
                                }
                            },
                            label = { Text(d.shortBadge, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text(
                    text = "${descriptor.displayName} · ${descriptor.progressionRuleLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = { Text("Primary Muscle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secondary,
                    onValueChange = { secondary = it },
                    label = { Text("Secondary Muscles (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = equipment,
                    onValueChange = { equipment = it },
                    label = { Text("Equipment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (descriptor.supportsTimer) {
                    OutlinedTextField(
                        value = defaultDurText,
                        onValueChange = { raw -> defaultDurText = raw.filter { it.isDigit() } },
                        label = { Text("Default Target Duration (sec)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Unilateral (Left / Right)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isUnilateral, onCheckedChange = { isUnilateral = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Compound Movement", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isCompound, onCheckedChange = { isCompound = it })
                }
                OutlinedTextField(
                    value = cues,
                    onValueChange = { cues = it },
                    label = { Text("Technique Cues (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && primary.isNotBlank(),
                onClick = {
                    val slug = "custom_" + name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_") + "_" + (System.currentTimeMillis() % 10000)
                    val resolvedLoadType = when (trackingType) {
                        ExerciseTrackingType.INDEPENDENT_WEIGHTS, ExerciseTrackingType.LOADED_CARRY -> "DUMBBELL_PER_HAND"
                        ExerciseTrackingType.BODYWEIGHT_REPS, ExerciseTrackingType.STATIC_STRETCH,
                        ExerciseTrackingType.DYNAMIC_MOBILITY, ExerciseTrackingType.BREATHING_RECOVERY -> "BODYWEIGHT"
                        ExerciseTrackingType.ISOMETRIC_HOLD, ExerciseTrackingType.UNILATERAL_TIMED -> "ISOMETRIC"
                        ExerciseTrackingType.CARDIO_DURATION_DISTANCE -> "DISTANCE"
                        else -> if (equipment.contains("dumbbell", ignoreCase = true)) "DUMBBELL_PER_HAND" else "MACHINE"
                    }
                    onSave(
                        ExerciseEntity(
                            id = slug,
                            name = name.trim(),
                            primaryMuscle = primary.trim(),
                            secondaryMuscles = secondary.trim(),
                            equipment = equipment.trim().ifBlank { "Gym Equipment" },
                            loadType = resolvedLoadType,
                            isCompound = isCompound,
                            defaultRestSec = if (descriptor.supportsTonnage && isCompound) 120 else 60,
                            techniqueCues = cues.trim().ifBlank { "Control tempo and maintain steady breathing." },
                            commonMistakes = "",
                            safetyNotes = "",
                            alternatives = "",
                            isCustom = true,
                            trackingType = trackingType.key,
                            defaultDurationSec = if (descriptor.supportsTimer) defaultDurText.toIntOrNull()?.coerceIn(5, 3600) ?: 45 else null,
                            isUnilateral = isUnilateral
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditCompletedSessionDialog(
    session: WorkoutSessionEntity,
    onDismiss: () -> Unit,
    onSaveNotes: (String) -> Unit,
    onDelete: () -> Unit
) {
    var notesText by remember(session.id) { mutableStateOf(session.notes) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${session.templateTitle} (${session.localDate})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val statsParts = buildList {
                    add("${session.totalWorkingSets} sets")
                    if (session.totalReps > 0) add("${session.totalReps} reps")
                    if (session.totalVolumeKg > 0.0) add("${session.totalVolumeKg.toInt()} kg tonnage")
                }.joinToString(" • ")
                Text(
                    text = statsParts,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Session Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                if (confirmDelete) {
                    Text(
                        text = "Confirm permanent deletion of this workout session and its sets?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveNotes(notesText) }) {
                Text("Save Notes")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (confirmDelete) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Confirm Delete")
                    }
                } else {
                    TextButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
