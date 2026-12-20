package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BeastGuardianSafetyEngine
import com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState
import com.example.core.BeastGuardianSafetyEngine.SafetyRedFlag
import com.example.core.BodySide
import com.example.core.DateUtils
import com.example.core.ExerciseTimerEngine
import com.example.core.ExerciseTimerMode
import com.example.core.ExerciseTrackingTypes
import com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement
import com.example.core.PrimeWarmupEngine
import com.example.core.ResetCooldownAndRecoveryEngine
import com.example.data.db.ExerciseEntity
import com.example.data.db.ExerciseTimerStateEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.BeastAppState
import com.example.ui.components.BeastCard
import com.example.ui.theme.LocalBeastColors
import kotlinx.coroutines.delay

/**
 * Phase 5.8F Stage F5 — Lifecycle Stepper Bar inside ActiveWorkoutScreen.
 * Supports switching seamlessly across READINESS -> PRIME -> TRAIN -> RESET without losing draft sets,
 * plus a persistent Guardian Safety Shield button.
 */
@Composable
fun WorkoutLifecyclePhaseBar(
    activePhase: String,
    stoppedForSafety: Boolean,
    activeDiscomfortCount: Int,
    onSelectPhase: (String) -> Unit,
    onOpenGuardian: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val beast = LocalBeastColors.current
    val phases = listOf(
        "READINESS" to "Check-In",
        "PRIME" to "PRIME",
        "MAIN" to "TRAIN",
        "RESET" to "RESET"
    )
    val normalized = when (activePhase.uppercase()) {
        "READINESS" -> "READINESS"
        "PRIME" -> "PRIME"
        "RESET", "RECOVER" -> "RESET"
        else -> "MAIN"
    }

    Surface(
        color = cs.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_lifecycle_phase_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            phases.forEach { (key, label) ->
                val selected = normalized == key
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPhase(key) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("lifecycle_phase_${key.lowercase()}")
                )
            }

            AssistChip(
                onClick = onOpenGuardian,
                leadingIcon = {
                    Icon(
                        imageVector = if (stoppedForSafety || activeDiscomfortCount > 0) Icons.Default.Warning else Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (stoppedForSafety) cs.error else if (activeDiscomfortCount > 0) beast.gold else cs.primary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = if (stoppedForSafety) "GUARDIAN · PAUSED"
                        else if (activeDiscomfortCount > 0) "GUARDIAN ($activeDiscomfortCount)"
                        else "GUARDIAN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("open_guardian_centre_btn")
            )
        }
    }
}

/**
 * Pre-workout Readiness Check-In & Beast Guardian Safety Screening Panel.
 * Clearly separates imported sleep vs self-reported inputs vs missing data, never claims clearance,
 * and immediately escalates medical red flags without encouraging warm-up or workout continuation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadinessCheckinPanel(
    state: BeastAppState,
    session: WorkoutSessionEntity,
    plannedExercises: List<ExerciseEntity>,
    onSubmitCheckin: (
        energy: Int,
        soreness: Int,
        fatigue: Int,
        sleepSelfReported: Double?,
        availableMinutes: Int,
        redFlags: Set<SafetyRedFlag>
    ) -> Unit,
    onProceedToPrime: () -> Unit,
    onOpenGuardian: () -> Unit,
    onStopSafely: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    val importedSleep = remember(state.sleepLogs, today) {
        state.sleepLogs.firstOrNull { it.localDate == today } ?: state.sleepLogs.firstOrNull()
    }
    val existingRecovery = remember(state.recoveryLogs, today) {
        state.recoveryLogs.firstOrNull { it.localDate == today }
    }

    var sleepInput by remember(importedSleep?.id) { mutableStateOf("") }
    var energy by remember(existingRecovery?.localDate) { mutableIntStateOf(existingRecovery?.energyRating ?: 3) }
    var soreness by remember(existingRecovery?.localDate) { mutableIntStateOf(existingRecovery?.sorenessRating ?: 2) }
    var fatigue by remember(existingRecovery?.localDate) { mutableIntStateOf(existingRecovery?.stressRating ?: 2) }
    var availableMin by remember { mutableIntStateOf(45) }
    var selectedRedFlags by remember { mutableStateOf<Set<SafetyRedFlag>>(emptySet()) }
    var showAllRedFlags by remember { mutableStateOf(false) }

    val activeReports = remember(state.bodyDiscomfortReports) {
        state.bodyDiscomfortReports.filter { it.isActive }
    }

    val evaluation = remember(
        sleepInput, importedSleep, existingRecovery, energy, soreness, fatigue,
        availableMin, selectedRedFlags, activeReports, plannedExercises, state.exercises, state.personalizationProfile
    ) {
        BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
            input = BeastGuardianSafetyEngine.ReadinessInput(
                localDate = today,
                sleepHoursSelfReported = sleepInput.toDoubleOrNull(),
                importedSleepLog = importedSleep,
                existingRecoveryLog = existingRecovery,
                energyRating = energy,
                sorenessRating = soreness,
                fatigueRating = fatigue,
                jointDiscomfortPresent = activeReports.isNotEmpty(),
                availableMinutes = availableMin,
                reportedRedFlags = selectedRedFlags.toList(),
                activeDiscomfortReports = activeReports,
                profile = state.personalizationProfile
            ),
            plannedExercises = plannedExercises,
            allExercises = state.exercises
        )
    }

    val statusColor = guardianDecisionColor(evaluation.decisionState, cs, beast.gold)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("readiness_checkin_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Guardian Decision Banner (Non-color-only: icon + explicit decision label)
        Surface(
            color = statusColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("guardian_decision_banner")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (evaluation.decisionState) {
                            GuardianDecisionState.EMERGENCY_GUIDANCE,
                            GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT -> Icons.Default.LocalHospital
                            GuardianDecisionState.STOP_AFFECTED_ACTIVITY,
                            GuardianDecisionState.MODIFICATION_SUGGESTED -> Icons.Default.Warning
                            GuardianDecisionState.NO_REPORTED_CONCERN -> Icons.Default.Shield
                        },
                        contentDescription = evaluation.decisionState.label,
                        tint = statusColor
                    )
                    Text(
                        text = evaluation.decisionState.label.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
                Text(
                    text = evaluation.headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = evaluation.guidanceBody,
                    style = MaterialTheme.typography.bodySmall
                )
                evaluation.urgentActionNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
                Text(
                    text = evaluation.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        // Sleep source honesty & quick self-report
        BeastCard {
            val sleepBadge = when (evaluation.resolvedSleepSource) {
                "SELF_REPORTED" -> "Self-Reported (${evaluation.resolvedSleepHours?.let { "%.1fh".format(it) } ?: "--"})"
                "IMPORTED" -> "Imported Log (${evaluation.resolvedSleepHours?.let { "%.1fh".format(it) } ?: "--"})"
                else -> "Missing — Not Assumed Rested"
            }
            Text("PRE-WORKOUT CHECK-IN", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Text("Sleep Source: $sleepBadge", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = sleepInput,
                onValueChange = { sleepInput = it },
                label = { Text("Override Sleep Hours Today (optional)") },
                placeholder = { Text(importedSleep?.let { "Logged ${it.durationHours}h" } ?: "e.g. 7.5") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("readiness_sleep_input")
            )
            Spacer(Modifier.height(8.dp))
            CompactRatingRow("Energy (1=Low, 5=High)", energy) { energy = it }
            CompactRatingRow("Soreness (1=Fresh, 5=Very Sore)", soreness) { soreness = it }
            CompactRatingRow("Fatigue / Strain (1=Low, 5=High)", fatigue) { fatigue = it }
            Spacer(Modifier.height(6.dp))
            Text("Available Time Today:", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(20, 30, 45, 60).forEach { mins ->
                    FilterChip(
                        selected = availableMin == mins,
                        onClick = { availableMin = mins },
                        label = { Text("${mins}m") }
                    )
                }
            }
        }

        // Body Map Quick Link & Active Restrictions
        BeastCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("BODY DISCOMFORT & RESTRICTIONS", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    Text(
                        text = if (activeReports.isEmpty()) "No active regions logged (unreported ≠ cleared)."
                        else "${activeReports.size} active region(s) logged — modifications applied below.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(
                    onClick = onOpenGuardian,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("readiness_open_bodymap_btn")
                ) {
                    Text("Body Map")
                }
            }

            if (evaluation.safeModifications.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                evaluation.safeModifications.forEach { mod ->
                    Surface(
                        color = beast.gold.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "${mod.originalExerciseName} — ${mod.actionLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(mod.rationale, style = MaterialTheme.typography.bodySmall)
                            if (mod.safeAlternativeNames.isNotEmpty()) {
                                Text(
                                    "Unaffected options: ${mod.safeAlternativeNames.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Safety Red-Flag Screening
        BeastCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SAFETY RED-FLAG SCREENING", style = MaterialTheme.typography.labelSmall, color = cs.error)
                TextButton(onClick = { showAllRedFlags = !showAllRedFlags }) {
                    Text(if (showAllRedFlags) "Show Less" else "Show All (${SafetyRedFlag.entries.size})")
                }
            }
            Text(
                "Tap any symptom present right now — Guardian will immediately pause training with zero streak penalty.",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            val displayedFlags = if (showAllRedFlags) SafetyRedFlag.entries else SafetyRedFlag.entries.take(4)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                displayedFlags.forEach { flag ->
                    val checked = flag in selectedRedFlags
                    FilterChip(
                        selected = checked,
                        onClick = {
                            selectedRedFlags = if (checked) selectedRedFlags - flag else selectedRedFlags + flag
                        },
                        label = { Text(flag.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("red_flag_${flag.key.lowercase()}")
                    )
                }
            }
        }

        // Action Buttons — NEVER encourages continuing if red flag blocks training
        if (!evaluation.allowProceedWithTraining) {
            Button(
                onClick = {
                    onSubmitCheckin(energy, soreness, fatigue, sleepInput.toDoubleOrNull(), availableMin, selectedRedFlags)
                    onStopSafely(evaluation.headline)
                },
                colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("readiness_safety_stop_btn")
            ) {
                Icon(Icons.Default.LocalHospital, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Stop Session Safely (Streak Protected)")
            }
        } else {
            Button(
                onClick = {
                    onSubmitCheckin(energy, soreness, fatigue, sleepInput.toDoubleOrNull(), availableMin, selectedRedFlags)
                    onProceedToPrime()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("readiness_save_proceed_btn")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save Check-In & Start PRIME Warm-Up")
            }
            OutlinedButton(
                onClick = { onStopSafely("User opted to rest / stop safely during readiness check-in.") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("readiness_opt_rest_btn")
            ) {
                Text("Take a Protected Rest Day Instead")
            }
        }
    }
}

/**
 * PRIME Personalized Pre-Workout Warm-Up Panel (5–10 min).
 * Includes interactive step completion checklist, countdown timer with L/R cue, and 3D Demo preview.
 */
@Composable
fun PrimeWarmupPanel(
    state: BeastAppState,
    session: WorkoutSessionEntity,
    plannedExercises: List<ExerciseEntity>,
    onPreview3D: (PrepRecoveryMovement) -> Unit,
    onCompleteWarmup: (durationSec: Int, summary: String, completedIds: List<String>) -> Unit,
    onSkipWarmup: () -> Unit,
    onOpenGuardian: () -> Unit,
    onUpsertPhaseTimer: (ExerciseTimerStateEntity) -> Unit = {},
    onDeletePhaseTimer: (String) -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    var budgetMin by remember { mutableIntStateOf(45) }
    val activeReports = remember(state.bodyDiscomfortReports) { state.bodyDiscomfortReports.filter { it.isActive } }

    val plan = remember(plannedExercises, session.templateTitle, budgetMin, state.personalizationProfile, activeReports) {
        PrimeWarmupEngine.generateWarmupPlan(
            plannedExercises = plannedExercises,
            workoutTitle = session.templateTitle,
            availableTotalSessionMin = budgetMin,
            profile = state.personalizationProfile,
            activeDiscomfortReports = activeReports
        )
    }

    var completedIds by remember(session.id) { mutableStateOf<Set<String>>(emptySet()) }
    var soundEnabled by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val timerMap = remember(state.exerciseTimerStates) {
        state.exerciseTimerStates.associateBy { it.timerKey }
    }
    val hasAnyRunning = remember(plan.steps, timerMap, session.id) {
        plan.steps.any { step ->
            val key = ExerciseTimerEngine.createMovementKey(session.id, "PRIME", step.movement.id)
            timerMap[key]?.isRunning == true
        }
    }

    LaunchedEffect(hasAnyRunning, timerMap, plan.steps) {
        while (hasAnyRunning) {
            nowMs = android.os.SystemClock.elapsedRealtime()
            plan.steps.forEach { step ->
                val mov = step.movement
                val key = ExerciseTimerEngine.createMovementKey(session.id, "PRIME", mov.id)
                val ts = timerMap[key]
                if (ts != null && ts.isRunning) {
                    val snap = ExerciseTimerEngine.computeSnapshot(ts, nowMs)
                    if (snap.isCompleted || snap.shouldSwitchToRight) {
                        if (soundEnabled) triggerPhaseTimerFeedback(context)
                        if (mov.isBilateralPerSide && ts.autoSwitchSide && ts.currentSide == BodySide.LEFT.key) {
                            onUpsertPhaseTimer(ExerciseTimerEngine.switchLeftToRight(ts, continueRunning = true, nowMs = nowMs))
                        } else {
                            onUpsertPhaseTimer(ExerciseTimerEngine.pause(ts, nowMs))
                        }
                    }
                }
            }
            delay(250L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("prime_warmup_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BeastCard(accentBorder = cs.primary) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "PRIME WARM-UP · ${plan.splitPattern.label.uppercase()} (${plan.environmentLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { soundEnabled = !soundEnabled },
                    modifier = Modifier.testTag("prime_sound_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute cue" else "Enable cue",
                        tint = if (soundEnabled) cs.primary else cs.onSurfaceVariant
                    )
                }
            }
            Text(
                "${plan.estimatedMinutes} min • ${completedIds.size}/${plan.steps.size} steps checked",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(plan.rationaleSummary, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            plan.safetyAdaptationNote?.let { note ->
                Spacer(Modifier.height(4.dp))
                Text(note, style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = budgetMin <= 30, onClick = { budgetMin = 25 }, label = { Text("Quick 5m") })
                FilterChip(selected = budgetMin > 30, onClick = { budgetMin = 45 }, label = { Text("Full 7–10m") })
                AssistChip(onClick = onOpenGuardian, label = { Text("Report Discomfort") })
            }
        }

        plan.steps.forEachIndexed { idx, step ->
            val mov = step.movement
            val isDone = mov.id in completedIds
            val timerKey = ExerciseTimerEngine.createMovementKey(session.id, "PRIME", mov.id)
            val persisted = timerMap[timerKey]
            val perSideTarget = if (mov.isBilateralPerSide) (step.prescribedDurationSec / 2).coerceAtLeast(10) else step.prescribedDurationSec
            val effectiveState = persisted ?: ExerciseTimerStateEntity(
                timerKey = timerKey,
                sessionId = session.id,
                setId = 0L,
                exerciseId = mov.id,
                mode = ExerciseTimerMode.COUNTDOWN.key,
                targetSec = perSideTarget,
                currentSide = if (mov.isBilateralPerSide) BodySide.LEFT.key else BodySide.NONE.key,
                autoSwitchSide = mov.isBilateralPerSide,
                soundEnabled = soundEnabled
            )
            val snap = ExerciseTimerEngine.computeSnapshot(effectiveState, nowMs)

            Surface(
                color = if (isDone) cs.primary.copy(alpha = 0.10f) else cs.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prime_step_${mov.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(step.subPhase, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                            Text(
                                "${idx + 1}. ${mov.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${step.prescribedCue}${if (mov.isBilateralPerSide) " • L → R (${perSideTarget}s/side)" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { checked ->
                                completedIds = if (checked) completedIds + mov.id else completedIds - mov.id
                            },
                            modifier = Modifier.testTag("prime_check_${mov.id}")
                        )
                    }
                    Text(mov.coachingCue, style = MaterialTheme.typography.bodySmall)

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onPreview3D(mov) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("prime_3d_${mov.id}")
                        ) {
                            Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("3D Demo")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (effectiveState.isRunning) {
                                    onUpsertPhaseTimer(ExerciseTimerEngine.pause(effectiveState))
                                } else {
                                    onUpsertPhaseTimer(ExerciseTimerEngine.startOrResume(effectiveState))
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("prime_timer_${mov.id}")
                        ) {
                            Icon(if (effectiveState.isRunning) Icons.Default.Pause else Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            val sidePrefix = if (mov.isBilateralPerSide) "${BodySide.fromKey(effectiveState.currentSide).shortLabel} " else ""
                            Text("$sidePrefix${ExerciseTrackingTypes.formatDuration(snap.remainingSec ?: snap.elapsedSec)}")
                        }
                        OutlinedButton(
                            onClick = {
                                val nextTarget = (effectiveState.targetSec + 10).coerceIn(5, 600)
                                onUpsertPhaseTimer(effectiveState.copy(targetSec = nextTarget, updatedAt = System.currentTimeMillis()))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("+10s") }
                        if (mov.isBilateralPerSide) {
                            OutlinedButton(
                                onClick = {
                                    onUpsertPhaseTimer(
                                        ExerciseTimerEngine.switchLeftToRight(effectiveState, continueRunning = effectiveState.isRunning)
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (effectiveState.currentSide == BodySide.LEFT.key) "L → R" else "R → L")
                            }
                        }
                        if (snap.elapsedSec > 0 || effectiveState.isRunning) {
                            IconButton(
                                onClick = { onDeletePhaseTimer(timerKey) },
                                modifier = Modifier.testTag("prime_timer_reset_${mov.id}")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset timer")
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSkipWarmup,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("prime_skip_btn")
            ) {
                Text("Skip to Train")
            }
            Button(
                enabled = completedIds.isNotEmpty() && !hasAnyRunning,
                onClick = {
                    val checked = completedIds.intersect(plan.steps.map { it.movement.id }.toSet())
                    if (checked.isEmpty()) return@Button
                    val sec = ExerciseTimerEngine.measuredPhaseSeconds(session.id, "PRIME", checked, timerMap)
                    onCompleteWarmup(sec, plan.rationaleSummary, checked.toList())
                },
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("prime_complete_btn")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Complete PRIME")
            }
        }
    }
}

/**
 * RESET Post-Workout Cooldown Panel matched strictly to actual completed working sets.
 * Automatically suppresses mandatory stretching when the session was stopped for pain/safety.
 */
@Composable
fun ResetCooldownPanel(
    state: BeastAppState,
    session: WorkoutSessionEntity,
    sessionSets: List<WorkoutSetEntity>,
    stoppedForSafety: Boolean,
    onPreview3D: (PrepRecoveryMovement) -> Unit,
    onCompleteCooldown: (durationSec: Int, summary: String, completedIds: List<String>) -> Unit,
    onSkipCooldown: () -> Unit,
    onOpenGuardian: () -> Unit,
    onUpsertPhaseTimer: (ExerciseTimerStateEntity) -> Unit = {},
    onDeletePhaseTimer: (String) -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val exercisesById = remember(state.exercises) { state.exercises.associateBy { it.id } }
    val activeReports = remember(state.bodyDiscomfortReports) { state.bodyDiscomfortReports.filter { it.isActive } }
    var holdSeconds by remember { mutableIntStateOf(25) }

    val plan = remember(sessionSets, exercisesById, holdSeconds, stoppedForSafety, activeReports) {
        ResetCooldownAndRecoveryEngine.generateCooldownPlan(
            completedSets = sessionSets,
            exercisesById = exercisesById,
            holdSeconds = holdSeconds,
            stoppedForSafety = stoppedForSafety,
            guardianDecision = if (stoppedForSafety) GuardianDecisionState.STOP_AFFECTED_ACTIVITY else GuardianDecisionState.NO_REPORTED_CONCERN,
            activeDiscomfortReports = activeReports
        )
    }

    var completedIds by remember(session.id) { mutableStateOf<Set<String>>(emptySet()) }
    var soundEnabled by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val timerMap = remember(state.exerciseTimerStates) {
        state.exerciseTimerStates.associateBy { it.timerKey }
    }
    val hasAnyRunning = remember(plan.steps, timerMap, session.id) {
        plan.steps.any { step ->
            val key = ExerciseTimerEngine.createMovementKey(session.id, "RESET", step.movement.id)
            timerMap[key]?.isRunning == true
        }
    }

    LaunchedEffect(hasAnyRunning, timerMap, plan.steps) {
        while (hasAnyRunning) {
            nowMs = android.os.SystemClock.elapsedRealtime()
            plan.steps.forEach { step ->
                val mov = step.movement
                val key = ExerciseTimerEngine.createMovementKey(session.id, "RESET", mov.id)
                val ts = timerMap[key]
                if (ts != null && ts.isRunning) {
                    val snap = ExerciseTimerEngine.computeSnapshot(ts, nowMs)
                    if (snap.isCompleted || snap.shouldSwitchToRight) {
                        if (soundEnabled) triggerPhaseTimerFeedback(context)
                        if (mov.isBilateralPerSide && ts.autoSwitchSide && ts.currentSide == BodySide.LEFT.key) {
                            onUpsertPhaseTimer(ExerciseTimerEngine.switchLeftToRight(ts, continueRunning = true, nowMs = nowMs))
                        } else {
                            onUpsertPhaseTimer(ExerciseTimerEngine.pause(ts, nowMs))
                        }
                    }
                }
            }
            delay(250L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("reset_cooldown_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!plan.autoTriggerAllowed) {
            Surface(
                color = cs.error.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, cs.error.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_safety_suppressed_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "COOLDOWN STRETCHING PAUSED FOR SAFETY",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = cs.error
                    )
                    Text(
                        plan.suppressionReason ?: "Rest comfortably and avoid stretching painful areas.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = onOpenGuardian, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Open Guardian Safety Centre")
                    }
                }
            }
            return
        }

        BeastCard(accentBorder = cs.tertiary) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RESET POST-WORKOUT COOLDOWN",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.tertiary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { soundEnabled = !soundEnabled },
                    modifier = Modifier.testTag("reset_sound_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute cue" else "Enable cue",
                        tint = if (soundEnabled) cs.tertiary else cs.onSurfaceVariant
                    )
                }
            }
            Text(
                "${plan.estimatedMinutes} min • Matched to ${if (plan.trainedMuscles.isEmpty()) "general wind-down" else plan.trainedMuscles.joinToString(", ")}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(plan.honestGuidanceNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Stretch Hold:", style = MaterialTheme.typography.labelSmall)
                listOf(15, 20, 25, 30).forEach { sec ->
                    FilterChip(selected = holdSeconds == sec, onClick = { holdSeconds = sec }, label = { Text("${sec}s") })
                }
            }
        }

        plan.steps.forEachIndexed { idx, step ->
            val mov = step.movement
            val isDone = mov.id in completedIds
            val timerKey = ExerciseTimerEngine.createMovementKey(session.id, "RESET", mov.id)
            val persisted = timerMap[timerKey]
            val effectiveState = persisted ?: ExerciseTimerStateEntity(
                timerKey = timerKey,
                sessionId = session.id,
                setId = 0L,
                exerciseId = mov.id,
                mode = ExerciseTimerMode.COUNTDOWN.key,
                targetSec = step.holdSecondsPerSide,
                currentSide = if (mov.isBilateralPerSide) BodySide.LEFT.key else BodySide.NONE.key,
                autoSwitchSide = mov.isBilateralPerSide,
                soundEnabled = soundEnabled
            )
            val snap = ExerciseTimerEngine.computeSnapshot(effectiveState, nowMs)

            Surface(
                color = if (isDone) cs.tertiary.copy(alpha = 0.12f) else cs.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_step_${mov.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(step.subPhase, style = MaterialTheme.typography.labelSmall, color = cs.tertiary)
                            Text("${idx + 1}. ${mov.displayName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            step.bilateralNote?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { checked ->
                                completedIds = if (checked) completedIds + mov.id else completedIds - mov.id
                            }
                        )
                    }
                    Text(mov.coachingCue, style = MaterialTheme.typography.bodySmall)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onPreview3D(mov) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reset_3d_${mov.id}")
                        ) {
                            Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("3D Demo")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (effectiveState.isRunning) {
                                    onUpsertPhaseTimer(ExerciseTimerEngine.pause(effectiveState))
                                } else {
                                    onUpsertPhaseTimer(ExerciseTimerEngine.startOrResume(effectiveState))
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("reset_timer_${mov.id}")
                        ) {
                            Icon(if (effectiveState.isRunning) Icons.Default.Pause else Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            val sidePrefix = if (mov.isBilateralPerSide) "${BodySide.fromKey(effectiveState.currentSide).shortLabel} " else ""
                            Text("$sidePrefix${ExerciseTrackingTypes.formatDuration(snap.remainingSec ?: snap.elapsedSec)}")
                        }
                        OutlinedButton(
                            onClick = {
                                val nextTarget = (effectiveState.targetSec + 5).coerceIn(10, 600)
                                onUpsertPhaseTimer(effectiveState.copy(targetSec = nextTarget, updatedAt = System.currentTimeMillis()))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("+5s") }
                        if (mov.isBilateralPerSide) {
                            OutlinedButton(
                                onClick = {
                                    onUpsertPhaseTimer(
                                        ExerciseTimerEngine.switchLeftToRight(effectiveState, continueRunning = effectiveState.isRunning)
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (effectiveState.currentSide == BodySide.LEFT.key) "L → R" else "R → L")
                            }
                        }
                        if (snap.elapsedSec > 0 || effectiveState.isRunning) {
                            IconButton(
                                onClick = { onDeletePhaseTimer(timerKey) },
                                modifier = Modifier.testTag("reset_timer_reset_${mov.id}")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset timer")
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSkipCooldown,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_skip_btn")
            ) {
                Text("Skip")
            }
            Button(
                enabled = completedIds.isNotEmpty() && !hasAnyRunning,
                onClick = {
                    val checked = completedIds.intersect(plan.steps.map { it.movement.id }.toSet())
                    if (checked.isEmpty()) return@Button
                    val sec = ExerciseTimerEngine.measuredPhaseSeconds(session.id, "RESET", checked, timerMap)
                    onCompleteCooldown(sec, "RESET cooldown (${plan.trainedMuscles.joinToString(", ")})", checked.toList())
                },
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_complete_btn")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Complete RESET")
            }
        }
    }
}

private fun triggerPhaseTimerFeedback(context: Context) {
    runCatching {
        val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
        toneGen.release()
    }
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(180L)
            }
        }
    }
}

@Composable
private fun CompactRatingRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { n ->
                FilterChip(
                    selected = value == n,
                    onClick = { onChange(n) },
                    label = { Text("$n") }
                )
            }
        }
    }
}

private fun guardianDecisionColor(
    decision: GuardianDecisionState,
    cs: ColorScheme,
    gold: Color
): Color = when (decision) {
    GuardianDecisionState.EMERGENCY_GUIDANCE,
    GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT -> cs.error
    GuardianDecisionState.STOP_AFFECTED_ACTIVITY -> Color(0xFFEF4444)
    GuardianDecisionState.MODIFICATION_SUGGESTED -> gold
    GuardianDecisionState.NO_REPORTED_CONCERN -> cs.primary
}
