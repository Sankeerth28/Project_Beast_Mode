package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import com.example.core.BeastCalculations
import com.example.core.ExerciseTrackingTypes
import com.example.core.PrMetricKind
import com.example.data.db.ExerciseEntity
import com.example.data.db.TrainerFeedbackEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.components.AscensionStatCard
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTheme
import com.example.ui.three_d.Ascension3DSessionCoordinator
import com.example.ui.three_d.AscensionExercise3DCard
import com.example.ui.three_d.Exercise3DMusclePalette
import kotlin.math.roundToInt

/**
 * Expandable Exercise Detail Bottom Sheet (Ascension 3.0 Phase 3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainExerciseDetailSheet(
    exercise: ExerciseEntity,
    allSets: List<WorkoutSetEntity>,
    completedSessions: List<WorkoutSessionEntity>,
    trainerFeedback: List<TrainerFeedbackEntity>,
    onGraphicsQualityChange: ((AscensionGraphicsQuality) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sessionDateMap = remember(completedSessions) {
        completedSessions.associate { it.id to it.localDate }
    }
    val trackingType = remember(exercise.id, exercise.trackingType) {
        ExerciseTrackingTypes.resolveForExercise(exercise)
    }
    val trackingDesc = remember(trackingType) { ExerciseTrackingTypes.descriptorFor(trackingType) }
    val exerciseHistory = remember(exercise.id, allSets, sessionDateMap) {
        allSets.filter {
            it.exerciseId == exercise.id && it.isCompleted && !it.isWarmup &&
                ExerciseTrackingTypes.hasLoggedEffort(it, exercise)
        }.sortedByDescending { it.timestamp }
    }
    val bestMilestone = remember(exerciseHistory, trackingType) {
        val candidates = exerciseHistory.mapNotNull { set ->
            ExerciseTrackingTypes.computePrCandidate(set, exercise)
        }
        candidates.maxByOrNull { it.second }
    }
    val latestFeedback = remember(exercise.id, trainerFeedback) {
        trainerFeedback.firstOrNull {
            it.exerciseId == exercise.id || it.exerciseName.equals(exercise.name, ignoreCase = true)
        }
    }

    val safeDismiss: () -> Unit = {
        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("exercise_detail_sheet_dismiss_${exercise.id}")
        onDismiss()
    }
    DisposableEffect(exercise.id) {
        onDispose {
            Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("exercise_detail_sheet_dispose_${exercise.id}")
        }
    }

    ModalBottomSheet(
        onDismissRequest = safeDismiss,
        sheetState = sheetState,
        containerColor = cs.surface,
        modifier = Modifier.testTag("exercise_detail_sheet_${exercise.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val exMeta = remember(exercise.id) { com.example.data.db.UniversalExerciseCatalog.metadataFor(exercise) }
            val vizLabel = remember(exercise.id) { com.example.data.db.UniversalExerciseCatalog.visualizationModeLabel(exercise.id) }
            val has3D = remember(exercise.id) { com.example.data.db.UniversalExerciseCatalog.hasAnimated3DModel(exercise.id) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${if (exercise.isCompound) "COMPOUND" else "ISOLATION"} • ${exMeta.difficultyLevel} • ${exMeta.movementPattern.replace('_', ' ')}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = "${exercise.primaryMuscle} • ${exercise.equipment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = vizLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (has3D) colors.spartanGold else cs.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("exercise_detail_viz_mode_badge")
                    )
                }
                IconButton(
                    onClick = safeDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_exercise_detail_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close exercise detail")
                }
            }

            val latestCueText = latestFeedback?.let {
                it.formCorrections.ifBlank { it.techniqueReminders.ifBlank { it.feedbackSummary } }
            }
            AscensionExercise3DCard(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                primaryMuscle = exercise.primaryMuscle,
                secondaryMuscles = exercise.secondaryMuscles,
                equipment = exercise.equipment,
                techniqueCues = exercise.techniqueCues,
                commonMistakes = exercise.commonMistakes,
                safetyNotes = exercise.safetyNotes,
                trainerCue = latestCueText,
                onGraphicsQualityChange = onGraphicsQualityChange,
                viewportHeight = 230.dp
            )

            // Full-width Target Muscles panel (never truncates multi-word muscles like "Lateral Delts")
            AscensionSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exercise_detail_muscles_card"),
                accentColor = Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.45f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRIMARY MUSCLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Exercise3DMusclePalette.PrimaryAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = exercise.primaryMuscle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            modifier = Modifier.testTag("exercise_detail_primary_muscle_value")
                        )
                    }
                    if (exercise.secondaryMuscles.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "SECONDARY",
                                style = MaterialTheme.typography.labelSmall,
                                color = Exercise3DMusclePalette.SecondaryBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 12.dp, top = 2.dp)
                            )
                            Text(
                                text = exercise.secondaryMuscles,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AscensionStatCard(
                    label = if (trackingDesc.supportsTimer) "TRACKING MODE" else "REST TARGET",
                    value = if (trackingDesc.supportsTimer) trackingDesc.shortBadge else "${exercise.defaultRestSec}s",
                    accentColor = cs.tertiary,
                    modifier = Modifier.weight(1f)
                )
                val (prLabel, prValue) = when (bestMilestone?.first) {
                    PrMetricKind.MAX_HOLD_SEC -> "BEST HOLD" to ExerciseTrackingTypes.formatDuration(bestMilestone.second.roundToInt())
                    PrMetricKind.MAX_REPS -> "MAX REPS" to "${bestMilestone.second.roundToInt()}"
                    PrMetricKind.BEST_DISTANCE_M -> "BEST DIST" to "${bestMilestone.second.roundToInt()} m"
                    PrMetricKind.BEST_CARRY_SCORE -> "BEST CARRY" to "${bestMilestone.second.roundToInt()} kg·m"
                    PrMetricKind.WEIGHT -> "TOP WEIGHT" to "${BeastCalculations.round1(bestMilestone.second)} kg"
                    PrMetricKind.ESTIMATED_1RM -> "EST. 1RM" to "${bestMilestone.second.roundToInt()} kg"
                    else -> trackingDesc.primaryPrKind.displayLabel.uppercase() to "—"
                }
                AscensionStatCard(
                    label = prLabel,
                    value = prValue,
                    accentColor = colors.spartanGold,
                    modifier = Modifier.weight(1f)
                )
            }

            AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "EXECUTION PROTOCOL",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.spartanGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Technique, Mistakes & Safety",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (exercise.techniqueCues.isNotBlank()) {
                        DetailBulletRow(
                            icon = Icons.Default.CheckCircle,
                            tint = cs.primary,
                            label = "Technique Cues",
                            body = exercise.techniqueCues
                        )
                    }
                    if (exercise.commonMistakes.isNotBlank()) {
                        DetailBulletRow(
                            icon = Icons.Default.WarningAmber,
                            tint = colors.spartanGold,
                            label = "Common Mistakes",
                            body = exercise.commonMistakes
                        )
                    }
                    if (exercise.safetyNotes.isNotBlank()) {
                        DetailBulletRow(
                            icon = Icons.Default.HealthAndSafety,
                            tint = cs.error,
                            label = "Safety Notes",
                            body = exercise.safetyNotes
                        )
                    }
                    if (exercise.alternatives.isNotBlank()) {
                        DetailBulletRow(
                            icon = Icons.Default.SwapHoriz,
                            tint = cs.tertiary,
                            label = "Alternatives",
                            body = exercise.alternatives
                        )
                    }
                }
            }

            if (latestFeedback != null) {
                val cueText = latestFeedback.formCorrections.ifBlank {
                    latestFeedback.techniqueReminders.ifBlank { latestFeedback.feedbackSummary }
                }
                AscensionSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = cs.tertiary
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Latest Trainer Cue (${latestFeedback.localDate})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.tertiary
                            )
                        }
                        Text(
                            text = cueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )
                    }
                }
            }

            AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PERFORMANCE LOG",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.spartanGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Recent Working Sets (${exerciseHistory.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (exerciseHistory.isEmpty()) {
                        Text(
                            text = "No completed working sets logged for ${exercise.name} yet. Log your first set during a session to unlock ${trackingDesc.progressionRuleLabel.lowercase()} history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    } else {
                        exerciseHistory.take(8).forEach { set ->
                            val dateLabel = sessionDateMap[set.sessionId] ?: "Session #${set.sessionId}"
                            val formattedSummary = ExerciseTrackingTypes.formatLoggedSet(set, "KG", exercise)
                            val prCandidate = ExerciseTrackingTypes.computePrCandidate(set, exercise)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formattedSummary + if (set.rir != null && trackingDesc.usesRir) " • RIR ${set.rir}" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = "$dateLabel${if (set.isPr) " • PR" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (set.isPr) colors.spartanGold else cs.onSurfaceVariant
                                    )
                                }
                                if (prCandidate != null && prCandidate.first == PrMetricKind.ESTIMATED_1RM) {
                                    Text(
                                        text = "Est. 1RM ${prCandidate.second.roundToInt()} kg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (set.isPr) {
                                    Text(
                                        text = "PR",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.spartanGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBulletRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    label: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
