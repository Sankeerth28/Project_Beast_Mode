package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BeastCalculations
import com.example.core.CultCommandEngine
import com.example.core.ExerciseTimerEngine
import com.example.core.ExerciseTrackingTypes
import com.example.data.db.*
import com.example.ui.components.AscensionStatCard
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.LocalAscensionGraphicsConfig
import com.example.ui.three_d.AscensionExercise3DCard
import com.example.ui.three_d.Exercise3DAssetManifest
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Isolated 1-second timestamp-synced Mission Header for Active Workout.
 */
@Composable
fun ActiveSessionClockHeader(
    session: WorkoutSessionEntity,
    completedWorkingSets: Int,
    totalWorkingSets: Int,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onDiscardRequest: () -> Unit,
    onFinishRequest: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    var nowMs by remember(session.id) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(session.id, session.pausedAtMs) {
        while (session.pausedAtMs == null) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    val elapsedSec = TrainPresenters.computeLiveElapsedSeconds(session, nowMs)
    val isPaused = session.pausedAtMs != null
    val progress = if (totalWorkingSets > 0) {
        (completedWorkingSets.toFloat() / totalWorkingSets.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = cs.surface,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Train")
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.templateTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("active_workout_heading")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = TrainPresenters.formatDurationClock(elapsedSec),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isPaused) colors.spartanGold else cs.primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("active_elapsed_clock")
                        )
                        Text(
                            text = if (isPaused) "PAUSED • ${session.mode}" else "${session.mode} • $completedWorkingSets/$totalWorkingSets sets",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pause_resume_workout_btn")
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (isPaused) "Resume workout timer" else "Pause workout timer",
                        tint = if (isPaused) colors.spartanGold else cs.onSurface
                    )
                }

                IconButton(
                    onClick = onDiscardRequest,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("discard_workout_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Discard workout draft",
                        tint = cs.error
                    )
                }

                Button(
                    onClick = onFinishRequest,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("finish_workout_btn")
                ) {
                    Text("Finish", fontWeight = FontWeight.Bold)
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = cs.primary,
                trackColor = cs.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

/**
 * Isolated timestamp-synced Rest Timer Bar.
 */
@Composable
fun ActiveRestTimerBanner(
    session: WorkoutSessionEntity,
    onSetRestSeconds: (Int?) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var nowMs by remember(session.id, session.restTimerEndAtMs) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(session.id, session.restTimerEndAtMs) {
        while (session.restTimerEndAtMs != null && System.currentTimeMillis() < session.restTimerEndAtMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val remaining = TrainPresenters.computeRestRemainingSeconds(session, nowMs)
    val totalRest = session.restTimerDurationSec.coerceAtLeast(30)
    val frac = if (remaining > 0) (remaining.toFloat() / totalRest.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        color = if (remaining > 0) cs.primary.copy(alpha = 0.14f) else cs.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_rest_timer_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = if (remaining > 0) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (remaining > 0) "REST ${TrainPresenters.formatDurationClock(remaining.toLong())}" else "Rest Timer Ready",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (remaining > 0) cs.primary else cs.onSurface,
                        modifier = Modifier.testTag("active_rest_countdown_text")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(60, 90, 120, 180).forEach { sec ->
                        AssistChip(
                            onClick = { onSetRestSeconds(sec) },
                            label = { Text("${sec}s", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("rest_preset_$sec")
                        )
                    }
                    if (remaining > 0) {
                        TextButton(
                            onClick = { onSetRestSeconds(null) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.testTag("rest_skip_btn")
                        ) {
                            Text("Skip", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (remaining > 0) {
                LinearProgressIndicator(
                    progress = { frac },
                    color = cs.primary,
                    trackColor = cs.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

/**
 * Gym-proof working-set row with stable keyboard focus.
 */
@Composable
fun ActiveWorkoutSetRow(
    setItem: WorkoutSetEntity,
    previousHint: String?,
    defaultRestSec: Int,
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    onToggleComplete: (WorkoutSetEntity, Int) -> Unit,
    onDuplicate: (WorkoutSetEntity) -> Unit,
    onDelete: (WorkoutSetEntity) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    var weightText by remember(setItem.id) {
        mutableStateOf(
            if (setItem.weightKg <= 0.0) ""
            else if (setItem.weightKg == setItem.weightKg.roundToInt().toDouble()) "${setItem.weightKg.roundToInt()}"
            else "${BeastCalculations.round1(setItem.weightKg)}"
        )
    }
    var repsText by remember(setItem.id) {
        mutableStateOf(if (setItem.reps <= 0) "" else "${setItem.reps}")
    }
    var rirText by remember(setItem.id) {
        mutableStateOf("${setItem.rir}")
    }

    val rowBg = if (setItem.isCompleted) {
        cs.primary.copy(alpha = 0.12f)
    } else if (setItem.isWarmup) {
        cs.tertiary.copy(alpha = 0.08f)
    } else {
        cs.surfaceVariant.copy(alpha = 0.35f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .border(
                width = 1.dp,
                color = if (setItem.isCompleted) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (setItem.isWarmup) "WARMUP ${setItem.setNumber}" else "SET ${setItem.setNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (setItem.isWarmup) cs.tertiary else cs.primary
                )
                Text(
                    text = "Target ${setItem.targetRepMin}–${setItem.targetRepMax} reps",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
            if (previousHint != null) {
                Text(
                    text = previousHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spartanGold,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = weightText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it == '.' }
                    weightText = cleaned
                    val parsed = cleaned.toDoubleOrNull()
                    if (parsed != null && parsed >= 0.0 && parsed <= 1000.0) {
                        onUpdateSet(setItem.copy(weightKg = parsed))
                    }
                },
                label = { Text("kg", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("set_weight_${setItem.id}")
            )

            OutlinedTextField(
                value = repsText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }
                    repsText = cleaned
                    val parsed = cleaned.toIntOrNull()
                    if (parsed != null && parsed in 0..200) {
                        onUpdateSet(setItem.copy(reps = parsed))
                    }
                },
                label = { Text("Reps", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("set_reps_${setItem.id}")
            )

            OutlinedTextField(
                value = rirText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }
                    rirText = cleaned
                    val parsed = cleaned.toIntOrNull()
                    if (parsed != null && parsed in 0..10) {
                        onUpdateSet(setItem.copy(rir = parsed))
                    }
                },
                label = { Text("RIR", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(0.85f)
                    .testTag("set_rir_${setItem.id}")
            )

            FilledIconToggleButton(
                checked = setItem.isCompleted,
                onCheckedChange = {
                    val synced = setItem.copy(
                        weightKg = weightText.toDoubleOrNull() ?: setItem.weightKg,
                        reps = repsText.toIntOrNull() ?: setItem.reps,
                        rir = rirText.toIntOrNull() ?: setItem.rir
                    )
                    onToggleComplete(synced, defaultRestSec)
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("complete_set_${setItem.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = if (setItem.isCompleted) "Mark set incomplete" else "Mark set complete"
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { onDuplicate(setItem) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.testTag("duplicate_set_${setItem.id}")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Duplicate", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(
                onClick = { onDelete(setItem) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                modifier = Modifier.testTag("delete_set_${setItem.id}")
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Remove", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Per-Exercise Card inside Active Workout with collapsible 3D demo (collapsed by default).
 */
@Composable
fun ActiveExerciseSectionCard(
    index: Int,
    totalExercises: Int,
    exerciseId: String,
    exerciseName: String,
    exercise: ExerciseEntity?,
    setsForExercise: List<WorkoutSetEntity>,
    previousBestBySetNum: Map<Int, WorkoutSetEntity>,
    overloadSuggestion: String?,
    equipmentSubstitution: CultCommandEngine.EquipmentSubstitution?,
    latestTrainerFeedback: TrainerFeedbackEntity?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onReplace: () -> Unit,
    onQuickSwapEquipment: () -> Unit,
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    onToggleComplete: (WorkoutSetEntity, Int) -> Unit,
    onDuplicateSet: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (WorkoutSetEntity) -> Unit,
    onAddWorkingSet: (WorkoutSetEntity) -> Unit,
    onAddWarmupSet: (WorkoutSetEntity) -> Unit,
    onGenerateRampUpSets: (() -> Unit)? = null,
    is3DExpanded: Boolean? = null,
    onToggle3DExpanded: (() -> Unit)? = null,
    onGraphicsQualityChange: ((AscensionGraphicsQuality) -> Unit)? = null,
    timerStatesByKey: Map<String, ExerciseTimerStateEntity> = emptyMap(),
    timerCallbacks: ExerciseTimerCallbacks? = null
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val has3DAsset = remember(exerciseId) { Exercise3DAssetManifest.hasAsset(exerciseId) }
    var localShow3DDemo by remember(exerciseId) { mutableStateOf(false) } // Collapsed by default!
    val show3DDemo = is3DExpanded ?: localShow3DDemo
    var showTechniqueCues by remember(exerciseId) { mutableStateOf(false) }

    val defaultRestSec = exercise?.defaultRestSec ?: 120
    val completedCount = setsForExercise.count { !it.isWarmup && it.isCompleted }
    val workingCount = setsForExercise.count { !it.isWarmup }

    AscensionSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_ex_card_$exerciseId"),
        accentColor = if (workingCount > 0 && completedCount == workingCount) cs.primary else null
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#${index + 1}/$totalExercises",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "$completedCount/$workingCount sets",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                        if (has3DAsset) {
                            Text(
                                text = "3D READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(cs.primary)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    if (exercise != null) {
                        Text(
                            text = "${exercise.primaryMuscle}${if (exercise.secondaryMuscles.isNotBlank()) " • ${exercise.secondaryMuscles}" else ""} • ${exercise.equipment}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index > 0) {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move exercise up")
                        }
                    }
                    if (index < totalExercises - 1) {
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move exercise down")
                        }
                    }
                    IconButton(
                        onClick = onReplace,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("replace_ex_$exerciseId")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Replace exercise")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = show3DDemo,
                    onClick = {
                        if (onToggle3DExpanded != null) onToggle3DExpanded() else localShow3DDemo = !localShow3DDemo
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ViewInAr,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (show3DDemo) "Hide 3D Demo" else if (has3DAsset) "Show 3D Demo" else "Form Guide",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_3d_ex_$exerciseId")
                )
                if (exercise != null && exercise.techniqueCues.isNotBlank()) {
                    FilterChip(
                        selected = showTechniqueCues,
                        onClick = { showTechniqueCues = !showTechniqueCues },
                        leadingIcon = {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(if (showTechniqueCues) "Hide Cues" else "Form Cues") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            // Direct conditional mount guarantees instant synchronous Filament disposal
            // so two GPU viewports never overlap during animated exit transitions.
            if (show3DDemo) {
                val trainerText = latestTrainerFeedback?.let {
                    it.formCorrections.ifBlank { it.techniqueReminders.ifBlank { it.feedbackSummary } }
                }
                AscensionExercise3DCard(
                    exerciseId = exerciseId,
                    exerciseName = exerciseName,
                    primaryMuscle = exercise?.primaryMuscle ?: setsForExercise.firstOrNull()?.primaryMuscle.orEmpty(),
                    secondaryMuscles = exercise?.secondaryMuscles.orEmpty(),
                    equipment = exercise?.equipment ?: "Gym Equipment",
                    techniqueCues = exercise?.techniqueCues.orEmpty(),
                    commonMistakes = exercise?.commonMistakes.orEmpty(),
                    safetyNotes = exercise?.safetyNotes.orEmpty(),
                    trainerCue = trainerText,
                    onGraphicsQualityChange = onGraphicsQualityChange,
                    viewportHeight = 200.dp,
                    compactControls = true
                )
            }

            AnimatedVisibility(visible = showTechniqueCues && exercise != null) {
                if (exercise != null) {
                    Surface(
                        color = cs.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Technique: ${exercise.techniqueCues}", style = MaterialTheme.typography.bodySmall)
                            if (exercise.commonMistakes.isNotBlank()) {
                                Text("Avoid: ${exercise.commonMistakes}", style = MaterialTheme.typography.labelSmall, color = colors.spartanGold)
                            }
                        }
                    }
                }
            }

            if (!overloadSuggestion.isNullOrBlank()) {
                Surface(
                    color = cs.primary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = overloadSuggestion,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface
                        )
                    }
                }
            }

            if (equipmentSubstitution != null) {
                Surface(
                    color = colors.spartanGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = equipmentSubstitution.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.spartanGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onQuickSwapEquipment,
                            modifier = Modifier.testTag("quick_swap_eq_$exerciseId")
                        ) {
                            Text("Quick Swap", color = colors.spartanGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (latestTrainerFeedback != null) {
                val cueText = latestTrainerFeedback.formCorrections.ifBlank {
                    latestTrainerFeedback.techniqueReminders.ifBlank { latestTrainerFeedback.feedbackSummary }
                }
                Text(
                    text = "Trainer Cue: $cueText",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary
                )
            }

            setsForExercise.forEach { setItem ->
                val prevHint = if (!setItem.isWarmup) {
                    TrainPresenters.formatPreviousSetHint(previousBestBySetNum[setItem.setNumber], exercise)
                } else null
                val timerKey = ExerciseTimerEngine.createKey(setItem.sessionId, setItem.id)

                AdaptiveExerciseSetRow(
                    setItem = setItem,
                    exercise = exercise,
                    previousHint = prevHint,
                    defaultRestSec = defaultRestSec,
                    timerState = timerStatesByKey[timerKey],
                    timerCallbacks = timerCallbacks,
                    onUpdateSet = onUpdateSet,
                    onToggleComplete = onToggleComplete,
                    onDuplicate = onDuplicateSet,
                    onDelete = onDeleteSet
                )
            }

            val templateSet = setsForExercise.lastOrNull()
            if (templateSet != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onAddWorkingSet(templateSet) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_set_$exerciseId")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Working Set")
                    }
                    OutlinedButton(
                        onClick = { onAddWarmupSet(templateSet) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_warmup_$exerciseId")
                    ) {
                        Text("+ Warmup")
                    }
                }
                if (onGenerateRampUpSets != null && setsForExercise.none { it.isWarmup }) {
                    FilledTonalButton(
                        onClick = onGenerateRampUpSets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("generate_rampup_$exerciseId")
                    ) {
                        Icon(Icons.Default.Whatshot, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate Smart Ramp-Up Sets (Excluded from PRs)")
                    }
                }
            }
        }
    }
}

/**
 * Enhanced Workout Completion Summary Dialog (Ascension 3.0 Phase 3).
 */
@Composable
fun WorkoutCompletionSummaryDialog(
    sessionTitle: String,
    preview: WorkoutCompletionPreview,
    notes: String,
    onNotesChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmFinish: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val graphicsConfig = LocalAscensionGraphicsConfig.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (preview.estimatedNewPrCount > 0) colors.spartanGold else cs.primary
                )
                Column {
                    Text(
                        text = if (preview.completedWorkingSets > 0) "Mission Complete?" else "Save Workout?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = sessionTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AscensionStatCard(
                        label = "SETS",
                        value = "${preview.completedWorkingSets}/${preview.totalWorkingSets}",
                        accentColor = cs.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (preview.totalReps > 0 || preview.totalTimedSec <= 0) {
                        AscensionStatCard(
                            label = "REPS",
                            value = "${preview.totalReps}",
                            accentColor = cs.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        AscensionStatCard(
                            label = "HOLD / TIME",
                            value = TrainPresenters.formatDurationClock(preview.totalTimedSec.toLong()),
                            accentColor = cs.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (preview.totalVolumeKg > 0.0) {
                        AscensionStatCard(
                            label = "TONNAGE",
                            value = "${preview.totalVolumeKg.roundToInt()} kg",
                            accentColor = cs.primary,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (preview.totalTimedSec > 0 && preview.totalReps > 0) {
                        AscensionStatCard(
                            label = "TIMED WORK",
                            value = TrainPresenters.formatDurationClock(preview.totalTimedSec.toLong()),
                            accentColor = cs.primary,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        AscensionStatCard(
                            label = "COMPLETED",
                            value = "${preview.completedWorkingSets} sets",
                            accentColor = cs.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AscensionStatCard(
                        label = "SESSION TIME",
                        value = TrainPresenters.formatDurationClock(preview.elapsedSec),
                        accentColor = colors.spartanGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    color = cs.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (preview.totalExpectedXp > 0) {
                                "+${preview.totalExpectedXp} XP Reward Preview"
                            } else {
                                "Today's Workout XP already claimed (duplicate-safe)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (preview.estimatedNewPrCount > 0) {
                            Text(
                                text = "New Personal Record(s): ${preview.newPrExerciseNames.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.spartanGold,
                                fontWeight = FontWeight.Bold
                            )
                        } else if (!graphicsConfig.reducedMotion) {
                            Text(
                                text = "Consistency logged • Metrics saved locally to Room.",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = onNotesChange,
                    label = { Text("Session Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmFinish,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_finish_workout_btn")
            ) {
                Text("Save & Complete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Training")
            }
        }
    )
}
