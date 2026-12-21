package com.example.ui.screens

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BandTensionLevel
import com.example.core.BeastCalculations
import com.example.core.BodySide
import com.example.core.ExerciseTimerEngine
import com.example.core.ExerciseTimerMode
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.data.db.ExerciseEntity
import com.example.data.db.ExerciseTimerStateEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.theme.AscensionTheme
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Callback bundle for persistent per-set exercise timers inside Active Workout.
 */
data class ExerciseTimerCallbacks(
    val onStartOrResume: (WorkoutSetEntity, ExerciseEntity?, ExerciseTimerMode?, Int?) -> Unit,
    val onPause: (String) -> Unit,
    val onReset: (String) -> Unit,
    val onSetMode: (WorkoutSetEntity, ExerciseEntity?, ExerciseTimerMode) -> Unit,
    val onAdjustTarget: (WorkoutSetEntity, ExerciseEntity?, Int) -> Unit,
    val onSwitchSide: (String) -> Unit,
    val onToggleAutoSwitch: (WorkoutSetEntity, ExerciseEntity?) -> Unit,
    val onToggleSound: (WorkoutSetEntity, ExerciseEntity?) -> Unit,
    val onCommitToSet: (set: WorkoutSetEntity, timerKey: String, actualSec: Int, leftSec: Int?, rightSec: Int?, restSec: Int) -> Unit
)

/**
 * Adaptive Set Row supporting all 13 ExerciseTrackingType modalities cleanly.
 * Never requests weight or reps for isometric holds, static stretches, mobility, or breathing recovery.
 */
@Composable
fun AdaptiveExerciseSetRow(
    setItem: WorkoutSetEntity,
    exercise: ExerciseEntity?,
    previousHint: String?,
    defaultRestSec: Int,
    timerState: ExerciseTimerStateEntity?,
    timerCallbacks: ExerciseTimerCallbacks?,
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    onToggleComplete: (WorkoutSetEntity, Int) -> Unit,
    onDuplicate: (WorkoutSetEntity) -> Unit,
    onDelete: (WorkoutSetEntity) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val trackingType = remember(setItem.trackingType, exercise?.trackingType, exercise?.id) {
        ExerciseTrackingTypes.resolveForSet(setItem, exercise)
    }
    val descriptor = remember(trackingType) { ExerciseTrackingTypes.descriptorFor(trackingType) }

    var showTimerPanel by remember(setItem.id) {
        mutableStateOf(
            timerState?.isRunning == true ||
                trackingType in setOf(
                    ExerciseTrackingType.ISOMETRIC_HOLD,
                    ExerciseTrackingType.UNILATERAL_TIMED,
                    ExerciseTrackingType.STATIC_STRETCH,
                    ExerciseTrackingType.BREATHING_RECOVERY
                )
        )
    }

    // Standard editable fields (keyed by setItem.id + values when updated externally by timer)
    var weightText by remember(setItem.id, setItem.weightKg) {
        mutableStateOf(formatCleanDouble(setItem.weightKg))
    }
    var assistText by remember(setItem.id, setItem.assistanceKg) {
        mutableStateOf(formatCleanDouble(setItem.assistanceKg ?: 0.0))
    }
    var repsText by remember(setItem.id, setItem.reps) {
        mutableStateOf(if (setItem.reps <= 0) "" else "${setItem.reps}")
    }
    var leftRepsText by remember(setItem.id, setItem.leftReps) {
        mutableStateOf(setItem.leftReps?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var rightRepsText by remember(setItem.id, setItem.rightReps) {
        mutableStateOf(setItem.rightReps?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var rirText by remember(setItem.id, setItem.rir) {
        mutableStateOf(setItem.rir?.toString().orEmpty())
    }
    var durationSecState by remember(setItem.id, setItem.durationSec, setItem.targetDurationSec) {
        mutableIntStateOf(setItem.durationSec ?: 0)
    }
    var leftDurState by remember(setItem.id, setItem.leftDurationSec, setItem.targetDurationSec) {
        mutableIntStateOf(setItem.leftDurationSec ?: 0)
    }
    var rightDurState by remember(setItem.id, setItem.rightDurationSec, setItem.targetDurationSec) {
        mutableIntStateOf(setItem.rightDurationSec ?: 0)
    }
    var distanceMetersText by remember(setItem.id, setItem.distanceMeters) {
        mutableStateOf(setItem.distanceMeters?.takeIf { it > 0.0 }?.let { formatCleanDouble(it) }.orEmpty())
    }
    var speedKmhText by remember(setItem.id, setItem.speedKmh) {
        mutableStateOf(setItem.speedKmh?.takeIf { it > 0.0 }?.let { formatCleanDouble(it) }.orEmpty())
    }
    var inclinePctText by remember(setItem.id, setItem.inclinePct) {
        mutableStateOf(setItem.inclinePct?.takeIf { it >= 0.0 }?.let { formatCleanDouble(it) }.orEmpty())
    }
    var roundsText by remember(setItem.id, setItem.rounds) {
        mutableStateOf(setItem.rounds?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var workSecText by remember(setItem.id, setItem.workSec) {
        mutableStateOf(setItem.workSec?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var restIntervalText by remember(setItem.id, setItem.restSecInterval) {
        mutableStateOf(setItem.restSecInterval?.takeIf { it >= 0 }?.toString().orEmpty())
    }
    var cyclesText by remember(setItem.id, setItem.breathingCycles) {
        mutableStateOf(setItem.breathingCycles?.takeIf { it > 0 }?.toString().orEmpty())
    }

    val rowBg = when {
        setItem.isCompleted -> cs.primary.copy(alpha = 0.12f)
        setItem.isWarmup -> cs.tertiary.copy(alpha = 0.08f)
        else -> cs.surfaceVariant.copy(alpha = 0.35f)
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
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("set_row_${setItem.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header: Set # + Target Summary + Modality Badge + Prev Hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (setItem.isWarmup) "WARMUP ${setItem.setNumber}" else "SET ${setItem.setNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (setItem.isWarmup) cs.tertiary else cs.primary
                )
                Surface(
                    color = cs.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = descriptor.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = ExerciseTrackingTypes.formatTarget(setItem, exercise),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1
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

        // Modality-Specific Input Section
        when (trackingType) {
            ExerciseTrackingType.WEIGHTED_STRENGTH,
            ExerciseTrackingType.INDEPENDENT_WEIGHTS -> {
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
                            cleaned.toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }?.let {
                                onUpdateSet(setItem.copy(weightKg = it))
                            }
                        },
                        label = {
                            Text(
                                if (trackingType == ExerciseTrackingType.INDEPENDENT_WEIGHTS) "kg/hand" else "kg",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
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
                            cleaned.toIntOrNull()?.takeIf { it in 0..200 }?.let {
                                onUpdateSet(setItem.copy(reps = it))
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
                            val parsed = if (cleaned.isBlank()) null else cleaned.toIntOrNull()?.coerceIn(0, 10)
                            onUpdateSet(setItem.copy(rir = parsed))
                        },
                        label = { Text("RIR", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("set_rir_${setItem.id}")
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                weightKg = weightText.toDoubleOrNull() ?: 0.0,
                                reps = repsText.toIntOrNull() ?: 0,
                                rir = rirText.toIntOrNull()
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                var showLoadOptions by remember(setItem.id) {
                    mutableStateOf(setItem.weightKg > 0.0 || (setItem.assistanceKg ?: 0.0) > 0.0)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            repsText = cleaned
                            cleaned.toIntOrNull()?.takeIf { it in 0..300 }?.let {
                                onUpdateSet(setItem.copy(reps = it))
                            }
                        },
                        label = { Text("Reps", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("set_reps_${setItem.id}")
                    )
                    OutlinedTextField(
                        value = rirText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            rirText = cleaned
                            onUpdateSet(setItem.copy(rir = if (cleaned.isBlank()) null else cleaned.toIntOrNull()?.coerceIn(0, 10)))
                        },
                        label = { Text("RIR", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("set_rir_${setItem.id}")
                    )
                    FilterChip(
                        selected = showLoadOptions,
                        onClick = { showLoadOptions = !showLoadOptions },
                        label = { Text("+/- kg", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                reps = repsText.toIntOrNull() ?: 0,
                                weightKg = weightText.toDoubleOrNull() ?: 0.0,
                                assistanceKg = assistText.toDoubleOrNull()?.takeIf { it > 0.0 },
                                rir = rirText.toIntOrNull()
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
                AnimatedVisibility(visible = showLoadOptions) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { raw ->
                                val cleaned = raw.filter { it.isDigit() || it == '.' }
                                weightText = cleaned
                                onUpdateSet(setItem.copy(weightKg = cleaned.toDoubleOrNull() ?: 0.0))
                            },
                            label = { Text("+Added (kg)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("set_weight_${setItem.id}")
                        )
                        OutlinedTextField(
                            value = assistText,
                            onValueChange = { raw ->
                                val cleaned = raw.filter { it.isDigit() || it == '.' }
                                assistText = cleaned
                                onUpdateSet(setItem.copy(assistanceKg = cleaned.toDoubleOrNull()?.takeIf { it > 0.0 }))
                            },
                            label = { Text("-Assist (kg)", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            ExerciseTrackingType.UNILATERAL_REPS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(BodySide.BOTH, BodySide.LEFT, BodySide.RIGHT, BodySide.ALTERNATING).forEach { s ->
                        FilterChip(
                            selected = BodySide.fromKey(setItem.side) == s,
                            onClick = { onUpdateSet(setItem.copy(side = s.key)) },
                            label = { Text(s.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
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
                            cleaned.toDoubleOrNull()?.let { onUpdateSet(setItem.copy(weightKg = it)) }
                        },
                        label = { Text("kg", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_weight_${setItem.id}")
                    )
                    OutlinedTextField(
                        value = leftRepsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            leftRepsText = cleaned
                            val l = cleaned.toIntOrNull()
                            val r = rightRepsText.toIntOrNull() ?: 0
                            onUpdateSet(setItem.copy(leftReps = l, reps = max(l ?: 0, r)))
                        },
                        label = { Text("L Reps", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("set_left_reps_${setItem.id}")
                    )
                    OutlinedTextField(
                        value = rightRepsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            rightRepsText = cleaned
                            val r = cleaned.toIntOrNull()
                            val l = leftRepsText.toIntOrNull() ?: 0
                            onUpdateSet(setItem.copy(rightReps = r, reps = max(l, r ?: 0)))
                        },
                        label = { Text("R Reps", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("set_right_reps_${setItem.id}")
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val l = leftRepsText.toIntOrNull()
                            val r = rightRepsText.toIntOrNull()
                            val synced = setItem.copy(
                                weightKg = weightText.toDoubleOrNull() ?: 0.0,
                                leftReps = l,
                                rightReps = r,
                                reps = 0
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.ISOMETRIC_HOLD -> {
                val devField = com.example.BuildConfig.BUILD_TYPE == "dev"
                val field: @Composable (Modifier) -> Unit = { fieldModifier ->
                    DurationStepperControl(
                        label = if (devField) "Actual hold (seconds)" else "Hold",
                        seconds = durationSecState,
                        onChangeSeconds = { next ->
                            durationSecState = next
                            onUpdateSet(setItem.copy(durationSec = next))
                        },
                        modifier = fieldModifier,
                        testTagPrefix = "hold_sec_${setItem.id}"
                    )
                }
                if (devField) field(Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!devField) field(Modifier.weight(1.4f))
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            weightText = cleaned
                            onUpdateSet(setItem.copy(weightKg = cleaned.toDoubleOrNull() ?: 0.0))
                        },
                        label = { Text("+kg", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.75f)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                durationSec = durationSecState.takeIf { it > 0 },
                                weightKg = weightText.toDoubleOrNull() ?: 0.0
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.UNILATERAL_TIMED -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DurationStepperControl(
                        label = "Left",
                        seconds = leftDurState,
                        onChangeSeconds = { next ->
                            leftDurState = next
                            onUpdateSet(setItem.copy(leftDurationSec = next, durationSec = next + rightDurState))
                        },
                        modifier = Modifier.weight(1f),
                        testTagPrefix = "left_sec_${setItem.id}"
                    )
                    DurationStepperControl(
                        label = "Right",
                        seconds = rightDurState,
                        onChangeSeconds = { next ->
                            rightDurState = next
                            onUpdateSet(setItem.copy(rightDurationSec = next, durationSec = leftDurState + next))
                        },
                        modifier = Modifier.weight(1f),
                        testTagPrefix = "right_sec_${setItem.id}"
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                leftDurationSec = leftDurState,
                                rightDurationSec = rightDurState,
                                durationSec = leftDurState + rightDurState,
                                side = BodySide.BOTH.key
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.STATIC_STRETCH -> {
                val isUnilateral = exercise?.isUnilateral == true ||
                    setItem.side == BodySide.BOTH.key ||
                    setItem.leftDurationSec != null || setItem.rightDurationSec != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isUnilateral) {
                        DurationStepperControl(
                            label = "Left",
                            seconds = leftDurState,
                            onChangeSeconds = { next ->
                                leftDurState = next
                                onUpdateSet(setItem.copy(leftDurationSec = next, durationSec = next + rightDurState))
                            },
                            modifier = Modifier.weight(1f),
                            testTagPrefix = "stretch_left_${setItem.id}"
                        )
                        DurationStepperControl(
                            label = "Right",
                            seconds = rightDurState,
                            onChangeSeconds = { next ->
                                rightDurState = next
                                onUpdateSet(setItem.copy(rightDurationSec = next, durationSec = leftDurState + next))
                            },
                            modifier = Modifier.weight(1f),
                            testTagPrefix = "stretch_right_${setItem.id}"
                        )
                    } else {
                        DurationStepperControl(
                            label = "Stretch Hold",
                            seconds = durationSecState,
                            onChangeSeconds = { next ->
                                durationSecState = next
                                onUpdateSet(setItem.copy(durationSec = next))
                            },
                            modifier = Modifier.weight(1f),
                            testTagPrefix = "stretch_sec_${setItem.id}"
                        )
                    }
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = if (isUnilateral) {
                                setItem.copy(
                                    leftDurationSec = leftDurState,
                                    rightDurationSec = rightDurState,
                                    durationSec = leftDurState + rightDurState
                                )
                            } else {
                                setItem.copy(durationSec = durationSecState.takeIf { it > 0 })
                            }
                            onToggleComplete(synced, 0)
                        }
                    )
                }
            }

            ExerciseTrackingType.DYNAMIC_MOBILITY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DurationStepperControl(
                        label = "Duration",
                        seconds = durationSecState,
                        onChangeSeconds = { next ->
                            durationSecState = next
                            onUpdateSet(setItem.copy(durationSec = next))
                        },
                        modifier = Modifier.weight(1.3f),
                        testTagPrefix = "mobility_sec_${setItem.id}"
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            repsText = cleaned
                            onUpdateSet(setItem.copy(reps = cleaned.toIntOrNull() ?: 0))
                        },
                        label = { Text("Reps (opt)", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                durationSec = durationSecState.takeIf { it > 0 },
                                reps = repsText.toIntOrNull() ?: 0
                            )
                            onToggleComplete(synced, 0)
                        }
                    )
                }
            }

            ExerciseTrackingType.CARDIO_DURATION_DISTANCE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DurationStepperControl(
                        label = "Time",
                        seconds = durationSecState,
                        stepSec = 30,
                        onChangeSeconds = { next ->
                            durationSecState = next
                            onUpdateSet(setItem.copy(durationSec = next))
                        },
                        modifier = Modifier.weight(1.25f),
                        testTagPrefix = "cardio_sec_${setItem.id}"
                    )
                    OutlinedTextField(
                        value = distanceMetersText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            distanceMetersText = cleaned
                            onUpdateSet(setItem.copy(distanceMeters = cleaned.toDoubleOrNull()))
                        },
                        label = { Text("Dist (m)", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_distance_${setItem.id}")
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                durationSec = durationSecState.takeIf { it > 0 },
                                distanceMeters = distanceMetersText.toDoubleOrNull(),
                                speedKmh = speedKmhText.toDoubleOrNull(),
                                inclinePct = inclinePctText.toDoubleOrNull()
                            )
                            onToggleComplete(synced, 0)
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = speedKmhText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            speedKmhText = cleaned
                            onUpdateSet(setItem.copy(speedKmh = cleaned.toDoubleOrNull()))
                        },
                        label = { Text("Speed km/h", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = inclinePctText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            inclinePctText = cleaned
                            onUpdateSet(setItem.copy(inclinePct = cleaned.toDoubleOrNull()))
                        },
                        label = { Text("Incline %", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            ExerciseTrackingType.LOADED_CARRY -> {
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
                            onUpdateSet(setItem.copy(weightKg = cleaned.toDoubleOrNull() ?: 0.0))
                        },
                        label = { Text("kg/hand", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_weight_${setItem.id}")
                    )
                    OutlinedTextField(
                        value = distanceMetersText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            distanceMetersText = cleaned
                            onUpdateSet(setItem.copy(distanceMeters = cleaned.toDoubleOrNull()))
                        },
                        label = { Text("Dist (m)", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_distance_${setItem.id}")
                    )
                    DurationStepperControl(
                        label = "Time",
                        seconds = durationSecState,
                        onChangeSeconds = { next ->
                            durationSecState = next
                            onUpdateSet(setItem.copy(durationSec = next))
                        },
                        modifier = Modifier.weight(1.1f),
                        testTagPrefix = "carry_sec_${setItem.id}"
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                weightKg = weightText.toDoubleOrNull() ?: 0.0,
                                distanceMeters = distanceMetersText.toDoubleOrNull(),
                                durationSec = durationSecState.takeIf { it > 0 }
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.RESISTANCE_BAND -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BandTensionLevel.entries.forEach { level ->
                        val selected = setItem.bandColorOrTension == level.label
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateSet(setItem.copy(bandColorOrTension = level.label, resistanceLevel = level.label))
                            },
                            label = { Text(level.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            repsText = cleaned
                            onUpdateSet(setItem.copy(reps = cleaned.toIntOrNull() ?: 0))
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
                            onUpdateSet(setItem.copy(rir = cleaned.toIntOrNull()?.coerceIn(0, 10)))
                        },
                        label = { Text("RIR", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                bandColorOrTension = setItem.bandColorOrTension,
                                reps = repsText.toIntOrNull() ?: 0,
                                rir = rirText.toIntOrNull()
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }

            ExerciseTrackingType.BREATHING_RECOVERY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DurationStepperControl(
                        label = "Calm Timer",
                        seconds = durationSecState,
                        stepSec = 15,
                        onChangeSeconds = { next ->
                            durationSecState = next
                            onUpdateSet(setItem.copy(durationSec = next))
                        },
                        modifier = Modifier.weight(1.3f),
                        testTagPrefix = "breath_sec_${setItem.id}"
                    )
                    OutlinedTextField(
                        value = cyclesText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            cyclesText = cleaned
                            onUpdateSet(setItem.copy(breathingCycles = cleaned.toIntOrNull()))
                        },
                        label = { Text("Cycles", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.85f)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val synced = setItem.copy(
                                durationSec = durationSecState.takeIf { it > 0 },
                                breathingCycles = cyclesText.toIntOrNull()
                            )
                            onToggleComplete(synced, 0)
                        }
                    )
                }
            }

            ExerciseTrackingType.CONDITIONING -> {
                DurationStepperControl(
                    label = "Actual work (exclude rest)",
                    seconds = durationSecState,
                    stepSec = 5,
                    onChangeSeconds = { next ->
                        durationSecState = next
                        onUpdateSet(setItem.copy(durationSec = next))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTagPrefix = "actual_work_" + setItem.id
                )
                Text("Completed rounds and planned work/rest intervals")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = roundsText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            roundsText = cleaned
                            onUpdateSet(setItem.copy(rounds = cleaned.toIntOrNull()))
                        },
                        label = { Text("Rds", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.75f)
                    )
                    OutlinedTextField(
                        value = workSecText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            workSecText = cleaned
                            val w = cleaned.toIntOrNull()
                            onUpdateSet(setItem.copy(workSec = w))
                        },
                        label = { Text("Work s", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.85f)
                    )
                    OutlinedTextField(
                        value = restIntervalText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }
                            restIntervalText = cleaned
                            onUpdateSet(setItem.copy(restSecInterval = cleaned.toIntOrNull()))
                        },
                        label = { Text("Rest s", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.85f)
                    )
                    SetCompletionToggleButton(
                        isCompleted = setItem.isCompleted,
                        testTag = "complete_set_${setItem.id}",
                        onClick = {
                            val w = workSecText.toIntOrNull()
                            val synced = setItem.copy(
                                rounds = roundsText.toIntOrNull(),
                                workSec = w,
                                restSecInterval = restIntervalText.toIntOrNull(),
                                durationSec = durationSecState.takeIf { it > 0 }
                            )
                            onToggleComplete(synced, defaultRestSec)
                        }
                    )
                }
            }
        }

        // Inline / Expandable Persistent Exercise Timer Panel
        AnimatedVisibility(visible = showTimerPanel && descriptor.supportsTimer && timerCallbacks != null) {
            if (timerCallbacks != null) {
                ExerciseTimerPanel(
                    setItem = setItem,
                    exercise = exercise,
                    trackingType = trackingType,
                    defaultRestSec = defaultRestSec,
                    timerState = timerState,
                    callbacks = timerCallbacks
                )
            }
        }

        // Footer actions: Timer Toggle + Duplicate + Remove
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (descriptor.supportsTimer && timerCallbacks != null) {
                TextButton(
                    onClick = { showTimerPanel = !showTimerPanel },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_timer_${setItem.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (timerState?.isRunning == true) cs.primary else cs.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            timerState?.isRunning == true -> "Timer Running"
                            showTimerPanel -> "Hide Timer"
                            else -> "Open Timer"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { onDuplicate(setItem) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("duplicate_set_${setItem.id}")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicate", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(
                    onClick = { onDelete(setItem) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_set_${setItem.id}")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun ExerciseTimerPanel(
    setItem: WorkoutSetEntity,
    exercise: ExerciseEntity?,
    trackingType: ExerciseTrackingType,
    defaultRestSec: Int,
    timerState: ExerciseTimerStateEntity?,
    callbacks: ExerciseTimerCallbacks
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val context = LocalContext.current
    val timerKey = remember(setItem.sessionId, setItem.id) {
        ExerciseTimerEngine.createKey(setItem.sessionId, setItem.id)
    }
    val isUnilateral = trackingType == ExerciseTrackingType.UNILATERAL_TIMED ||
        setItem.side == BodySide.BOTH.key || setItem.side == BodySide.LEFT.key || setItem.side == BodySide.RIGHT.key

    val effectiveState = timerState ?: remember(setItem.id, setItem.targetDurationSec) {
        val desc = ExerciseTrackingTypes.descriptorFor(trackingType)
        ExerciseTimerStateEntity(
            timerKey = timerKey,
            sessionId = setItem.sessionId,
            setId = setItem.id,
            exerciseId = setItem.exerciseId,
            mode = if (!desc.supportsTimer) ExerciseTimerMode.COUNTDOWN.key else desc.defaultTimerMode.key,
            targetSec = setItem.targetDurationSec ?: ExerciseTrackingTypes.defaultDurationFor(exercise, trackingType) ?: 45,
            currentSide = if (setItem.side == BodySide.RIGHT.key) BodySide.RIGHT.key else if (isUnilateral) BodySide.LEFT.key else BodySide.NONE.key,
            autoSwitchSide = isUnilateral,
            soundEnabled = false,
            hapticEnabled = true
        )
    }

    val devHold = com.example.BuildConfig.BUILD_TYPE == "dev" &&
        !isUnilateral && trackingType == ExerciseTrackingType.ISOMETRIC_HOLD
    var nowMs by remember(timerKey) { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    var triggeredAlertForCycle by remember(timerKey, effectiveState.currentSide, effectiveState.startedAtMs) {
        mutableStateOf(false)
    }
    var triggerRestOnSave by remember(setItem.id) {
        mutableStateOf(defaultRestSec > 0 && trackingType != ExerciseTrackingType.BREATHING_RECOVERY)
    }

    LaunchedEffect(timerKey, effectiveState.isRunning, effectiveState.startedAtMs, effectiveState.currentSide) {
        while (effectiveState.isRunning) {
            nowMs = android.os.SystemClock.elapsedRealtime()
            val snap = ExerciseTimerEngine.computeSnapshot(effectiveState, nowMs)
            if (snap.shouldSwitchToRight && !triggeredAlertForCycle) {
                triggeredAlertForCycle = true
                emitTimerCue(context, effectiveState.hapticEnabled, effectiveState.soundEnabled)
                callbacks.onSwitchSide(timerKey)
                break
            }
            if (snap.isCompleted && !triggeredAlertForCycle) {
                triggeredAlertForCycle = true
                emitTimerCue(context, effectiveState.hapticEnabled, effectiveState.soundEnabled)
                if (!devHold) {
                    callbacks.onPause(timerKey)
                    break
                }
            }
            delay(250L)
        }
        nowMs = android.os.SystemClock.elapsedRealtime()
    }

    val snapshot = ExerciseTimerEngine.computeSnapshot(effectiveState, nowMs)
    val isCountdown = effectiveState.mode.equals(ExerciseTimerMode.COUNTDOWN.key, ignoreCase = true)
    val hold = if (devHold && isCountdown) holdDisplay(effectiveState.targetSec, snapshot.elapsedSec) else null
    val displayedClock = if (hold?.reached == true) {
        ExerciseTrackingTypes.formatDuration(hold.actual)
    } else if (isCountdown && snapshot.remainingSec != null) {
        ExerciseTrackingTypes.formatDuration(snapshot.remainingSec)
    } else {
        ExerciseTrackingTypes.formatDuration(snapshot.elapsedSec)
    }

    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cs.primary.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .testTag("exercise_timer_panel_${setItem.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (hold?.reached == true) "ACTUAL ELAPSED" else if (isCountdown) "COUNTDOWN" else "STOPWATCH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        if (snapshot.activeSide == BodySide.LEFT || snapshot.activeSide == BodySide.RIGHT) {
                            Surface(
                                color = colors.spartanGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (snapshot.activeSide == BodySide.LEFT) "LEFT SIDE" else "RIGHT SIDE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.spartanGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = displayedClock,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snapshot.isCompleted) cs.primary else cs.onSurface,
                        modifier = Modifier.testTag("exercise_timer_clock_${setItem.id}")
                    )
                    if (isUnilateral) {
                        Text(
                            text = "L ${ExerciseTrackingTypes.formatDuration(snapshot.leftElapsedSec)} · R ${ExerciseTrackingTypes.formatDuration(snapshot.rightElapsedSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    } else if (isCountdown) {
                        Text(
                            text = "Target: ${ExerciseTrackingTypes.formatDuration(effectiveState.targetSec)} · Elapsed: ${ExerciseTrackingTypes.formatDuration(snapshot.elapsedSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { callbacks.onToggleSound(setItem, exercise) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (effectiveState.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (effectiveState.soundEnabled) "Mute timer alert" else "Enable timer tone",
                            tint = if (effectiveState.soundEnabled) cs.primary else cs.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val nextMode = if (isCountdown) ExerciseTimerMode.COUNTUP else ExerciseTimerMode.COUNTDOWN
                            callbacks.onSetMode(setItem, exercise, nextMode)
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Switch countdown/stopwatch mode",
                            tint = cs.onSurface
                        )
                    }
                }
            }

            if (hold?.reached == true) {
                Text("Target reached · Overtime +${hold.overtime} s", color = cs.primary,
                    style = MaterialTheme.typography.titleSmall)
            }
            LinearProgressIndicator(
                progress = { snapshot.progressFraction },
                color = if (snapshot.isCompleted) colors.spartanGold else cs.primary,
                trackColor = cs.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (effectiveState.isRunning) {
                            callbacks.onPause(timerKey)
                        } else {
                            callbacks.onStartOrResume(
                                setItem,
                                exercise,
                                if (isCountdown) ExerciseTimerMode.COUNTDOWN else ExerciseTimerMode.COUNTUP,
                                effectiveState.targetSec
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("timer_play_pause_${setItem.id}")
                ) {
                    Icon(
                        imageVector = if (effectiveState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (effectiveState.isRunning) "Pause"
                        else if (snapshot.elapsedSec > 0) "Resume"
                        else "Start"
                    )
                }

                OutlinedButton(
                    onClick = { callbacks.onReset(timerKey) },
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("timer_reset_${setItem.id}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }

                if (isUnilateral) {
                    FilledTonalButton(
                        onClick = { callbacks.onSwitchSide(timerKey) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("timer_switch_side_${setItem.id}")
                    ) {
                        Text(if (snapshot.activeSide == BodySide.LEFT) "Switch → R" else "Switch → L")
                    }
                }
            }

            // Target Time Adjustments & Auto-Switch Option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(-5 to "-5s", 5 to "+5s", 15 to "+15s").forEach { (delta, lbl) ->
                    AssistChip(
                        onClick = { callbacks.onAdjustTarget(setItem, exercise, delta) },
                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                if (isUnilateral) {
                    FilterChip(
                        selected = effectiveState.autoSwitchSide,
                        onClick = { callbacks.onToggleAutoSwitch(setItem, exercise) },
                        label = { Text("Auto L→R", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            // Commit recorded duration directly to the set
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (defaultRestSec > 0) {
                    FilterChip(
                        selected = triggerRestOnSave,
                        onClick = { triggerRestOnSave = !triggerRestOnSave },
                        label = { Text("Rest ${defaultRestSec}s", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        val recorded = snapshot.elapsedSec
                        if (recorded <= 0 && snapshot.leftElapsedSec <= 0 && snapshot.rightElapsedSec <= 0) return@FilledTonalButton
                        val left = if (isUnilateral) max(snapshot.leftElapsedSec, if (snapshot.activeSide == BodySide.LEFT) recorded else 0) else null
                        val right = if (isUnilateral) max(snapshot.rightElapsedSec, if (snapshot.activeSide == BodySide.RIGHT) recorded else 0) else null
                        val total = if (isUnilateral) ((left ?: 0) + (right ?: 0)).coerceAtLeast(recorded) else recorded
                        callbacks.onCommitToSet(
                            setItem,
                            timerKey,
                            total,
                            left,
                            right,
                            if (triggerRestOnSave) defaultRestSec else 0
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("timer_commit_${setItem.id}")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (devHold) "Complete set · ${snapshot.elapsedSec} s" else "Apply Time & Complete Set")
                }
            }
        }
    }
}

@Composable
private fun DurationStepperControl(
    label: String,
    seconds: Int,
    stepSec: Int = 5,
    onChangeSeconds: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onChangeSeconds((seconds - stepSec).coerceAtLeast(0)) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_dec")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label duration")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                var editing by remember(testTagPrefix, seconds) {
                    mutableStateOf(seconds.takeIf { it > 0 }?.toString().orEmpty())
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = editing,
                    onValueChange = { raw ->
                        if (raw.all(Char::isDigit) && raw.length <= 5 && (raw.toIntOrNull() ?: 0) <= 86400) {
                            editing = raw
                            onChangeSeconds(raw.toIntOrNull() ?: 0)
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = cs.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().then(
                        if (com.example.BuildConfig.BUILD_TYPE == "dev" && testTagPrefix.startsWith("hold_sec_")) Modifier
                            .background(cs.surfaceVariant, RoundedCornerShape(6.dp))
                            .semantics { contentDescription = "$label duration in seconds" }
                            .padding(vertical = 14.dp)
                        else Modifier
                    ).testTag(testTagPrefix + "_seconds")
                )
                Text(
                    text = if (seconds > 0) ExerciseTrackingTypes.formatDuration(seconds) else "Seconds",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("${testTagPrefix}_val")
                )
            }
            IconButton(
                onClick = { onChangeSeconds((seconds + stepSec).coerceAtMost(86400)) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_inc")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label duration")
            }
        }
    }
}

@Composable
private fun SetCompletionToggleButton(
    isCompleted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    FilledIconToggleButton(
        checked = isCompleted,
        onCheckedChange = { onClick() },
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = if (isCompleted) "Mark set incomplete" else "Mark set complete"
        )
    }
}

private fun formatCleanDouble(v: Double): String {
    if (v <= 0.0) return ""
    return if (v == v.roundToInt().toDouble()) "${v.roundToInt()}" else "${BeastCalculations.round1(v)}"
}

private fun emitTimerCue(context: Context, hapticEnabled: Boolean, soundEnabled: Boolean) {
    if (hapticEnabled) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(180L)
                }
            }
        }
    }
    if (soundEnabled) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
        }
    }
}


internal data class HoldDisplay(val actual: Int, val reached: Boolean, val overtime: Int)

internal fun holdDisplay(target: Int, elapsed: Int): HoldDisplay {
    val reached = target > 0 && elapsed >= target
    return HoldDisplay(elapsed, reached, if (reached) elapsed - target else 0)
}
