package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BeastCalculations
import com.example.core.CultCommandEngine
import com.example.core.ExerciseTrackingTypes
import com.example.data.db.ExerciseEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import androidx.compose.ui.platform.LocalContext
import com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement
import com.example.ui.components.BeastEmptyState
import com.example.ui.three_d.Ascension3DSessionCoordinator
import com.example.ui.three_d.AscensionGraphicsPreferences
import com.example.ui.three_d.FullscreenExercise3DDialog
import com.example.ui.three_d.nextSingleActive3DExerciseId
import kotlinx.coroutines.launch

@Composable
fun ActiveWorkoutScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onExit: () -> Unit
) {
    val onBack = onExit
    val onFinished = onExit
    BackHandler { onBack() }

    val cs = MaterialTheme.colorScheme
    val session = state.activeDraftSession
    if (session == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BeastEmptyState(
                icon = Icons.Default.FitnessCenter,
                title = "No Active Workout Session",
                description = "Start a scheduled split from the Train tab to launch the live workout tracker."
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Back to Train")
            }
        }
        return
    }

    val sessionSets = remember(state.allSets, session.id) {
        state.allSets.filter { it.sessionId == session.id }
    }
    val exercisesById = remember(state.exercises) { state.exercises.associateBy { it.id } }
    val preferredGymProfile = remember(state.gymEquipmentProfiles) {
        state.gymEquipmentProfiles.find { it.isPreferred } ?: state.gymEquipmentProfiles.firstOrNull()
    }

    val groupedExercises = remember(sessionSets) {
        sessionSets
            .groupBy { it.exerciseId }
            .entries
            .sortedBy { entry -> entry.value.minOfOrNull { it.exerciseOrder } ?: Int.MAX_VALUE }
            .map { (exId, sets) ->
                Triple(
                    exId,
                    sets.firstOrNull()?.exerciseName ?: exId,
                    sets.sortedBy { it.setNumber }
                )
            }
    }

    val previousSetsByExercise = remember(state.allSets, session.id, exercisesById) {
        val historical = state.allSets.filter {
            it.sessionId != session.id && it.isCompleted && !it.isWarmup &&
                ExerciseTrackingTypes.hasLoggedEffort(it, exercisesById[it.exerciseId])
        }
        historical.groupBy { it.exerciseId }.mapValues { (_, list) ->
            val latestSessionId = list.maxByOrNull { it.timestamp }?.sessionId
            list.filter { it.sessionId == latestSessionId }
                .associateBy { it.setNumber }
        }
    }

    val timerStatesByKey = remember(state.exerciseTimerStates) {
        state.exerciseTimerStates.associateBy { it.timerKey }
    }

    val timerCallbacks = remember(session.id) {
        ExerciseTimerCallbacks(
            onStartOrResume = { set, ex, modeOverride, targetOverride ->
                viewModel.startOrResumeExerciseTimer(set, ex, modeOverride, targetOverride)
            },
            onPause = { key -> viewModel.pauseExerciseTimer(key) },
            onReset = { key -> viewModel.resetExerciseTimer(key) },
            onSetMode = { set, ex, mode -> viewModel.setExerciseTimerMode(set, ex, mode) },
            onAdjustTarget = { set, ex, delta -> viewModel.adjustExerciseTimerTarget(set, ex, delta) },
            onSwitchSide = { key -> viewModel.switchExerciseTimerSide(key, continueRunning = true) },
            onToggleAutoSwitch = { set, ex -> viewModel.toggleExerciseTimerAutoSwitch(set, ex) },
            onToggleSound = { set, ex -> viewModel.toggleExerciseTimerSound(set, ex) },
            onCommitToSet = { set, key, actualSec, leftSec, rightSec, restSec ->
                viewModel.commitExerciseTimerToSet(set, session, key, actualSec, leftSec, rightSec, restSec)
            }
        )
    }

    val workingSets = remember(sessionSets) { sessionSets.filter { !it.isWarmup } }
    val completedWorkingSets = remember(workingSets) { workingSets.count { it.isCompleted && ExerciseTrackingTypes.hasLoggedEffort(it) } }

    var sessionNotes by remember(session.id) { mutableStateOf(session.notes) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var replacingExerciseId by remember { mutableStateOf<String?>(null) }
    var activeJumpIndex by remember { mutableIntStateOf(0) }
    // Enforces at most ONE active Filament 3D renderer across the entire Active Workout list
    var expanded3DExerciseId by remember(session.id) { mutableStateOf<String?>(null) }
    var showGuardianDialog by remember { mutableStateOf(false) }
    var previewPrepMovement by remember { mutableStateOf<PrepRecoveryMovement?>(null) }
    val context = LocalContext.current
    val plannedExerciseEntities = remember(groupedExercises, exercisesById) {
        groupedExercises.mapNotNull { exercisesById[it.first] }
    }
    val activeDiscomfortCount = remember(state.bodyDiscomfortReports) {
        state.bodyDiscomfortReports.count { it.isActive }
    }
    val normalizedPhase = remember(state.activeLifecyclePhase) {
        when (state.activeLifecyclePhase.uppercase()) {
            "READINESS" -> "READINESS"
            "PRIME" -> "PRIME"
            "RESET", "RECOVER" -> "RESET"
            else -> "MAIN"
        }
    }

    DisposableEffect(session.id) {
        onDispose {
            Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("active_workout_screen_exit")
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    fun scrollToExercise(index: Int) {
        if (groupedExercises.isEmpty()) return
        val clamped = index.coerceIn(0, groupedExercises.lastIndex)
        activeJumpIndex = clamped
        coroutineScope.launch {
            listState.animateScrollToItem(clamped)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("active_workout_screen")
    ) {
        ActiveSessionClockHeader(
            session = session,
            completedWorkingSets = completedWorkingSets,
            totalWorkingSets = workingSets.size,
            onBack = {
                viewModel.saveSessionNotes(session, sessionNotes)
                onBack()
            },
            onTogglePause = { viewModel.togglePauseWorkout(session) },
            onDiscardRequest = { showDiscardDialog = true },
            onFinishRequest = {
                viewModel.saveSessionNotes(session, sessionNotes)
                showFinishDialog = true
            }
        )

        WorkoutLifecyclePhaseBar(
            activePhase = normalizedPhase,
            stoppedForSafety = state.activeSessionStoppedForSafety,
            activeDiscomfortCount = activeDiscomfortCount,
            onSelectPhase = { viewModel.setActiveLifecyclePhase(it) },
            onOpenGuardian = { showGuardianDialog = true }
        )

        if (normalizedPhase == "READINESS") {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                ReadinessCheckinPanel(
                    state = state,
                    session = session,
                    plannedExercises = plannedExerciseEntities,
                    onSubmitCheckin = { energy, soreness, fatigue, sleepOverride, availMin, redFlags ->
                        viewModel.submitReadinessCheckin(
                            sessionId = session.id,
                            energy = energy,
                            soreness = soreness,
                            fatigue = fatigue,
                            sleepHoursSelfReported = sleepOverride,
                            availableMinutes = availMin,
                            redFlags = redFlags,
                            plannedExercises = plannedExerciseEntities
                        )
                    },
                    onProceedToPrime = { viewModel.setActiveLifecyclePhase("PRIME") },
                    onOpenGuardian = { showGuardianDialog = true },
                    onStopSafely = { reason -> viewModel.triggerGuardianSafetyStop(session.id, reason) }
                )
            }
        } else if (normalizedPhase == "PRIME") {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                PrimeWarmupPanel(
                    state = state,
                    session = session,
                    plannedExercises = plannedExerciseEntities,
                    onPreview3D = { mov ->
                        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("prime_3d_preview")
                        expanded3DExerciseId = null
                        previewPrepMovement = mov
                    },
                    onCompleteWarmup = { durSec, summary, doneIds ->
                        viewModel.completePrimeWarmup(session.id, durSec, summary, doneIds, skipped = false)
                    },
                    onSkipWarmup = {
                        viewModel.completePrimeWarmup(session.id, 0, "Skipped PRIME", emptyList(), skipped = true)
                    },
                    onOpenGuardian = { showGuardianDialog = true },
                    onUpsertPhaseTimer = { viewModel.upsertPhaseTimerState(it) },
                    onDeletePhaseTimer = { viewModel.deleteExerciseTimerState(it) }
                )
            }
        } else if (normalizedPhase == "RESET") {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                ResetCooldownPanel(
                    state = state,
                    session = session,
                    sessionSets = sessionSets,
                    stoppedForSafety = state.activeSessionStoppedForSafety,
                    onPreview3D = { mov ->
                        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("reset_3d_preview")
                        expanded3DExerciseId = null
                        previewPrepMovement = mov
                    },
                    onCompleteCooldown = { durSec, summary, doneIds ->
                        viewModel.completeResetCooldown(session.id, durSec, summary, doneIds, skipped = false)
                    },
                    onSkipCooldown = {
                        viewModel.completeResetCooldown(session.id, 0, "Skipped RESET", emptyList(), skipped = true)
                    },
                    onOpenGuardian = { showGuardianDialog = true },
                    onUpsertPhaseTimer = { viewModel.upsertPhaseTimerState(it) },
                    onDeletePhaseTimer = { viewModel.deleteExerciseTimerState(it) }
                )
            }
        } else {
            ActiveRestTimerBanner(
                session = session,
                onSetRestSeconds = { sec -> viewModel.setRestTimer(session, sec) }
            )

            if (groupedExercises.isNotEmpty()) {
            Surface(
                color = cs.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { scrollToExercise(activeJumpIndex - 1) },
                        enabled = activeJumpIndex > 0,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("active_prev_ex_btn")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous exercise")
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        groupedExercises.forEachIndexed { idx, (_, name, sets) ->
                            val done = sets.any { !it.isWarmup } && sets.filter { !it.isWarmup }.all { it.isCompleted }
                            FilterChip(
                                selected = idx == activeJumpIndex,
                                onClick = { scrollToExercise(idx) },
                                label = {
                                    Text(
                                        text = "${idx + 1}. ${name.take(16)}${if (done) " ✓" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("active_jump_ex_$idx")
                            )
                        }
                    }

                    IconButton(
                        onClick = { scrollToExercise(activeJumpIndex + 1) },
                        enabled = activeJumpIndex < groupedExercises.lastIndex,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("active_next_ex_btn")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next exercise")
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = groupedExercises,
                key = { _, triple -> triple.first }
            ) { idx, (exerciseId, exerciseName, exSets) ->
                val ex = exercisesById[exerciseId]
                val prevSetsMap = previousSetsByExercise[exerciseId].orEmpty()

                val overloadHint = remember(exerciseId, state.allSets, state.sleepLogs, ex) {
                    val type = ex?.let { ExerciseTrackingTypes.resolveForExercise(it) }
                        ?: exSets.firstOrNull()?.let { ExerciseTrackingTypes.resolveForSet(it, ex) }
                    val desc = type?.let { ExerciseTrackingTypes.descriptorFor(it) }
                    val pastCompleted = state.allSets
                        .filter {
                            it.sessionId != session.id && it.exerciseId == exerciseId &&
                                it.isCompleted && !it.isWarmup &&
                                ExerciseTrackingTypes.hasLoggedEffort(it, ex)
                        }
                        .sortedByDescending { it.timestamp }
                    if (pastCompleted.isNotEmpty() && desc != null) {
                        val sessionIdsOrdered = pastCompleted.map { it.sessionId }.distinct()
                        val lastSessionSets = pastCompleted.filter { it.sessionId == sessionIdsOrdered.first() }
                        val priorSessionSets = sessionIdsOrdered.getOrNull(1)?.let { sid ->
                            pastCompleted.filter { it.sessionId == sid }
                        }
                        if (desc.primaryPrKind == com.example.core.PrMetricKind.ESTIMATED_1RM &&
                            lastSessionSets.all { it.weightKg > 0 } && priorSessionSets?.any { it.weightKg <= 0 } != true) {
                            val avgSleep = state.sleepLogs.take(5).map { it.durationHours }.takeIf { it.isNotEmpty() }?.average()
                            BeastCalculations.evaluateOverload(
                                recentWorkingSets = lastSessionSets.map {
                                    BeastCalculations.SetPerformance(it.weightKg, it.reps, it.rir, it.isWarmup)
                                },
                                previousSessionTopWeight = priorSessionSets?.maxOfOrNull { it.weightKg },
                                previousSessionTotalReps = priorSessionSets?.sumOf { it.reps },
                                targetRepMin = exSets.firstOrNull()?.targetRepMin ?: 8,
                                targetRepMax = exSets.firstOrNull()?.targetRepMax ?: 12,
                                loadType = ex?.loadType ?: "DUMBBELL_PER_HAND",
                                recentAvgSleepHours = avgSleep
                            ).rationale
                        } else {
                            val lastSummary = ExerciseTrackingTypes.formatLoggedSet(lastSessionSets.first(), "KG", ex)
                            "Last logged: $lastSummary (${desc.progressionRuleLabel})"
                        }
                    } else null
                }

                val eqSubstitution = remember(ex, preferredGymProfile, state.exercises) {
                    if (ex != null && preferredGymProfile != null) {
                        CultCommandEngine.findEquipmentSubstitution(ex, preferredGymProfile, state.exercises)
                    } else null
                }

                val trainerCue = remember(exerciseId, state.trainerFeedback) {
                    state.trainerFeedback.firstOrNull {
                        it.exerciseId == exerciseId || it.exerciseName.equals(exerciseName, ignoreCase = true)
                    }
                }

                ActiveExerciseSectionCard(
                    index = idx,
                    totalExercises = groupedExercises.size,
                    exerciseId = exerciseId,
                    exerciseName = exerciseName,
                    exercise = ex,
                    setsForExercise = exSets,
                    previousBestBySetNum = prevSetsMap,
                    overloadSuggestion = overloadHint,
                    equipmentSubstitution = eqSubstitution,
                    latestTrainerFeedback = trainerCue,
                    is3DExpanded = expanded3DExerciseId == exerciseId,
                    onToggle3DExpanded = {
                        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("active_workout_toggle_$exerciseId")
                        expanded3DExerciseId = nextSingleActive3DExerciseId(expanded3DExerciseId, exerciseId)
                    },
                    onGraphicsQualityChange = { tier ->
                        AscensionGraphicsPreferences.setQuality(context, tier)
                    },
                    onMoveUp = { viewModel.reorderExerciseInSession(session.id, exerciseId, moveUp = true) },
                    onMoveDown = { viewModel.reorderExerciseInSession(session.id, exerciseId, moveUp = false) },
                    onReplace = { replacingExerciseId = exerciseId },
                    onQuickSwapEquipment = {
                        val suggested = eqSubstitution?.suggestedAlternatives?.firstOrNull()
                        val fallbackEx = suggested ?: state.exercises.firstOrNull {
                            it.id != exerciseId && it.primaryMuscle == ex?.primaryMuscle
                        }
                        if (fallbackEx != null) {
                            viewModel.replaceExerciseInSession(session.id, exerciseId, fallbackEx)
                        } else {
                            replacingExerciseId = exerciseId
                        }
                    },
                    onUpdateSet = { updated -> viewModel.updateWorkoutSet(updated) },
                    onToggleComplete = { syncedSet, restSec ->
                        viewModel.completeSetAndStartRest(syncedSet, session, restSec)
                    },
                    onDuplicateSet = { s -> viewModel.duplicateWorkoutSet(s) },
                    onDeleteSet = { s -> viewModel.deleteWorkoutSet(s) },
                    onAddWorkingSet = { tpl -> viewModel.addSetToExercise(session.id, tpl, isWarmup = false) },
                    onAddWarmupSet = { tpl -> viewModel.addSetToExercise(session.id, tpl, isWarmup = true) },
                    onGenerateRampUpSets = if (ex != null && ExerciseTrackingTypes.descriptorFor(ExerciseTrackingTypes.resolveForExercise(ex)).supportsTonnage) {
                        {
                            val targetKg = exSets.firstOrNull { !it.isWarmup && it.weightKg > 0.0 }?.weightKg
                                ?: prevSetsMap.values.maxOfOrNull { it.weightKg }?.takeIf { it > 0.0 }
                            viewModel.generateAndAddRampUpSets(session.id, ex, targetKg)
                        }
                    } else null,
                    timerStatesByKey = timerStatesByKey,
                    timerCallbacks = timerCallbacks
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showAddExerciseDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("active_add_exercise_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Exercise to Session")
                    }

                    OutlinedTextField(
                        value = sessionNotes,
                        onValueChange = {
                            sessionNotes = it
                            viewModel.saveSessionNotes(session, it)
                        },
                        label = { Text("Workout Notes (autosaved)") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_session_notes_input")
                    )
                }
            }
        }
        }
    }

    if (showGuardianDialog) {
        GuardianSafetyCentreDialog(
            state = state,
            sessionId = session.id,
            onSaveDiscomfort = { regionKey, side, kind, sev, onset, swelling, clinician, notes ->
                viewModel.saveBodyDiscomfortReport(regionKey, side, kind, sev, onset, swelling, clinician, notes)
            },
            onResolveDiscomfort = { id -> viewModel.resolveBodyDiscomfortReport(id) },
            onTriggerSafetyStop = { reason -> viewModel.triggerGuardianSafetyStop(session.id, reason) },
            onDismiss = { showGuardianDialog = false }
        )
    }

    previewPrepMovement?.let { mov ->
        FullscreenExercise3DDialog(
            exerciseId = mov.id,
            exerciseName = mov.displayName,
            primaryMuscle = mov.targetMuscles.firstOrNull() ?: "Mobility",
            secondaryMuscles = mov.targetMuscles.drop(1).joinToString(", "),
            equipment = mov.requiredEquipment,
            techniqueCues = mov.coachingCue,
            safetyNotes = mov.safetyPrecaution,
            onGraphicsQualityChange = { tier -> AscensionGraphicsPreferences.setQuality(context, tier) },
            onDismiss = { previewPrepMovement = null }
        )
    }

    if (showFinishDialog) {
        val preview = remember(session, sessionSets, state.personalRecords, state.xpTransactions, exercisesById) {
            TrainPresenters.buildSessionCompletionPreview(
                session = session,
                sessionSets = sessionSets,
                existingPrs = state.personalRecords,
                existingXpTransactions = state.xpTransactions,
                nowMs = System.currentTimeMillis(),
                exercisesById = exercisesById
            )
        }
        WorkoutCompletionSummaryDialog(
            sessionTitle = session.templateTitle,
            preview = preview,
            notes = sessionNotes,
            onNotesChange = { sessionNotes = it },
            onDismiss = { showFinishDialog = false },
            onConfirmFinish = {
                showFinishDialog = false
                viewModel.finishActiveWorkout(session.id, sessionNotes) {
                    onFinished()
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Active Workout?") },
            text = { Text("All unsaved draft sets for this session will be deleted permanently.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                    onClick = {
                        showDiscardDialog = false
                        viewModel.discardActiveDraft(session.id)
                        onBack()
                    }
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddExerciseDialog) {
        ExercisePickerDialog(
            title = "Add Exercise to Workout",
            exercises = state.exercises,
            onDismiss = { showAddExerciseDialog = false },
            onSelect = { ex ->
                viewModel.addExerciseToActiveSession(session.id, ex)
                showAddExerciseDialog = false
            }
        )
    }

    replacingExerciseId?.let { oldId ->
        ExercisePickerDialog(
            title = "Replace Exercise",
            exercises = state.exercises.filter { it.id != oldId },
            onDismiss = { replacingExerciseId = null },
            onSelect = { newEx ->
                viewModel.replaceExerciseInSession(session.id, oldId, newEx)
                replacingExerciseId = null
            }
        )
    }
}

@Composable
private fun ExercisePickerDialog(
    title: String,
    exercises: List<ExerciseEntity>,
    onDismiss: () -> Unit,
    onSelect: (ExerciseEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(exercises, query) {
        if (query.isBlank()) exercises
        else exercises.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.primaryMuscle.contains(query, ignoreCase = true) ||
                it.equipment.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search exercise...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(filtered) { _, ex ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(ex) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(ex.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${ex.primaryMuscle} • ${ex.equipment}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
