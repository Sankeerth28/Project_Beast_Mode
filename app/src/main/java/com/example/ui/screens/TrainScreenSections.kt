package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.ExerciseTrackingTypes
import com.example.data.db.*
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.*
import com.example.ui.theme.AscensionTheme
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.ui.three_d.Exercise3DMusclePalette
import kotlin.math.roundToInt

// =============================================================================
// ASCENSION 3.0 — PHASE 3 TRAINING ENGINE MODULAR SECTIONS
// Tab 0: Program & Splits | Tab 1: Exercise Library | Tab 2: History & PRs | Tab 3: Weekly Muscle Sets
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainProgramTabSection(
    state: BeastAppState,
    viewModel: BeastViewModel,
    selectedMode: String,
    onSelectMode: (String) -> Unit,
    onOpenActiveWorkout: () -> Unit,
    onOpenGymPrep: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val activeProgramId = state.goals.activeProgramId
    val programTemplates = remember(state.templates, activeProgramId) {
        state.templates.filter { it.programId == activeProgramId }.sortedBy { it.dayOfWeek }
    }
    val todayDow = DateUtils.dayOfWeekMon1Sun7()
    val todayTemplate = remember(programTemplates, todayDow) {
        programTemplates.find { it.dayOfWeek == todayDow } ?: programTemplates.firstOrNull()
    }
    val todaySummary = remember(todayTemplate, state.exercises, state.goals.firstTwoWeeksRampUp) {
        HomeMissionPresenter.summarize(todayTemplate, state.exercises, state.goals.firstTwoWeeksRampUp)
    }

    val weekStartIso = remember { DateUtils.daysAgoIso(6) }
    val weeklyCompletedCount = remember(state.sessions, weekStartIso) {
        state.sessions.count { it.isCompleted && it.localDate >= weekStartIso }
    }
    val preferredGymProfile = remember(state.gymEquipmentProfiles) {
        state.gymEquipmentProfiles.find { it.isPreferred } ?: state.gymEquipmentProfiles.firstOrNull()
    }
    val exerciseById = remember(state.exercises) { state.exercises.associateBy { it.id } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Active Program Selector + Weekly Progress Overview
        AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE PROGRAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.programs.find { it.id == activeProgramId }?.name ?: "Personalized Training Program",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    BeastBadge(
                        text = "$weeklyCompletedCount/${state.goals.weeklyLiftingDaysTarget} THIS WEEK",
                        color = cs.primary
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.programs.forEach { prog ->
                        val active = prog.id == activeProgramId
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.saveGoals(state.goals.copy(activeProgramId = prog.id)) },
                            label = {
                                Text(
                                    text = prog.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("program_chip_${prog.id}")
                        )
                    }
                }

                // Training Mode Selector (Beast / Busy / Survival)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("BEAST", "Beast", "Full volume"),
                        Triple("BUSY", "Busy", "~30m focus"),
                        Triple("SURVIVAL", "Survival", "15m minimum")
                    ).forEach { (modeKey, label, hint) ->
                        val isSel = selectedMode == modeKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) cs.primary.copy(alpha = 0.16f) else cs.surfaceVariant)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) cs.primary else cs.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectMode(modeKey) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .testTag("train_mode_${modeKey.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) cs.primary else cs.onSurface
                                )
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Weeks 1-2 Beginner Ramp-Up Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weeks 1–2 Ramp-Up Guardrail",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Caps working sets at 2 per exercise to control early soreness.",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.goals.firstTwoWeeksRampUp,
                        onCheckedChange = { enabled ->
                            viewModel.saveGoals(state.goals.copy(firstTwoWeeksRampUp = enabled))
                        },
                        modifier = Modifier.testTag("train_ramp_up_switch")
                    )
                }
            }
        }

        // Dominant Today's Scheduled Mission Card
        if (todayTemplate != null) {
            AscensionSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("train_today_mission_card"),
                elevated = true,
                accentColor = cs.primary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TODAY'S MISSION • $selectedMode MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "~${todaySummary.durationForMode(selectedMode)} min",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.spartanGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = todayTemplate.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = todaySummary.targetMusclesLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    if (todaySummary.exerciseCount > 0) {
                        Text(
                            text = "${todaySummary.exerciseCount} exercises • ${todaySummary.totalSets} target working sets",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.tertiary
                        )
                    }
                    if (todaySummary.topExerciseNames.isNotEmpty()) {
                        Text(
                            text = todaySummary.topExerciseNames.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!todayTemplate.isRestDay) {
                            Button(
                                onClick = {
                                    viewModel.startWorkout(todayTemplate, selectedMode) {
                                        onOpenActiveWorkout()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("train_start_today_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Start Today's Workout")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenGymPrep,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Prep")
                        }
                    }
                }
            }
        }

        // Compact Split Schedule Cards
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "WEEKLY SPLIT",
                style = MaterialTheme.typography.labelSmall,
                color = colors.spartanGold,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "All Scheduled Days (${programTemplates.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        programTemplates.forEach { tpl ->
            val summary = remember(tpl, state.exercises, state.goals.firstTwoWeeksRampUp) {
                HomeMissionPresenter.summarize(tpl, state.exercises, state.goals.firstTwoWeeksRampUp)
            }
            val eqAlertCount = remember(tpl.exercisesJson, preferredGymProfile, state.exercises) {
                if (preferredGymProfile == null) 0
                else {
                    val exIdRegex = Regex(""""exerciseId"\s*:\s*"([^"]+)"""")
                    exIdRegex.findAll(tpl.exercisesJson)
                        .mapNotNull { exerciseById[it.groupValues[1]] }
                        .count { ex ->
                            CultCommandEngine.findEquipmentSubstitution(ex, preferredGymProfile, state.exercises) != null
                        }
                }
            }
            val isToday = tpl.dayOfWeek == todayDow
            val (badgeFront, badgeMuscles) = remember(tpl.title, summary.targetMusclesLabel) {
                resolveAnatomicalBadgeTarget("${tpl.title} ${summary.targetMusclesLabel}")
            }
            val splitAccent = when {
                tpl.isRestDay -> cs.tertiary
                tpl.title.contains("Push", ignoreCase = true) -> Exercise3DMusclePalette.PrimaryAmber
                tpl.title.contains("Pull", ignoreCase = true) -> Exercise3DMusclePalette.SecondaryBlue
                tpl.title.contains("Leg", ignoreCase = true) || tpl.title.contains("Lower", ignoreCase = true) -> colors.emerald
                else -> colors.spartanGold
            }

            AscensionSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (isToday) cs.primary else splitAccent.copy(alpha = 0.35f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tpl.isRestDay) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cs.tertiary.copy(alpha = 0.14f))
                                    .border(1.dp, cs.tertiary.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SelfImprovement,
                                    contentDescription = "Recovery Day",
                                    tint = cs.tertiary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        } else {
                            MiniAnatomicalRegionBadge(
                                highlightedMuscles = badgeMuscles,
                                showFront = badgeFront,
                                highlightColor = splitAccent,
                                size = 50.dp
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "DAY ${tpl.dayOfWeek}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday) cs.primary else splitAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isToday) {
                                    Text(
                                        text = "TODAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cs.primary)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                                if (summary.exerciseCount > 0) {
                                    Text(
                                        text = "${summary.exerciseCount} ex • ~${summary.durationForMode(selectedMode)}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = summary.targetMusclesLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!tpl.isRestDay) {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.startWorkout(tpl, selectedMode) {
                                        onOpenActiveWorkout()
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("start_tpl_${tpl.id}")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start")
                            }
                        } else {
                            Text(
                                text = "Recovery",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.tertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (eqAlertCount > 0) {
                        Text(
                            text = "Gym Alert: $eqAlertCount exercise(s) need equipment marked busy/unavailable in Cult Centre.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.spartanGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrainLibraryTabSection(
    exercises: List<ExerciseEntity>,
    filter: ExerciseLibraryFilter,
    onFilterChange: (ExerciseLibraryFilter) -> Unit,
    onSelectExercise: (ExerciseEntity) -> Unit,
    onRequestAddCustom: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val muscleOptions = remember(exercises) { TrainPresenters.deriveMuscleFilterOptions(exercises) }
    val equipmentOptions = remember(exercises) { TrainPresenters.deriveEquipmentFilterOptions(exercises) }
    val filtered = remember(exercises, filter) { TrainPresenters.filterExercises(exercises, filter) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { onFilterChange(filter.copy(query = it)) },
                placeholder = { Text("Search exercises, muscles, equipment...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { onFilterChange(filter.copy(query = "")) }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("train_library_search")
            )
            FilledTonalIconButton(
                onClick = onRequestAddCustom,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("train_add_custom_ex_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add custom exercise")
            }
        }

        // Category Filter (All / Compound / Isolation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExerciseCategoryFilter.entries.forEach { cat ->
                FilterChip(
                    selected = filter.category == cat,
                    onClick = { onFilterChange(filter.copy(category = cat)) },
                    label = { Text(cat.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lib_cat_${cat.name.lowercase()}")
                )
            }
            if (filter.muscleGroup != "All" || filter.equipmentGroup != "All" || filter.category != ExerciseCategoryFilter.ALL || filter.query.isNotBlank()) {
                AssistChip(
                    onClick = { onFilterChange(ExerciseLibraryFilter()) },
                    label = { Text("Reset Filters") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Muscle Group Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            muscleOptions.forEach { muscle ->
                FilterChip(
                    selected = filter.muscleGroup == muscle,
                    onClick = { onFilterChange(filter.copy(muscleGroup = muscle)) },
                    label = { Text(muscle, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Equipment Filter Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            equipmentOptions.forEach { eq ->
                FilterChip(
                    selected = filter.equipmentGroup == eq,
                    onClick = { onFilterChange(filter.copy(equipmentGroup = eq)) },
                    label = { Text(eq, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text(
            text = "${filtered.size} exercise(s) matching filters",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )

        if (filtered.isEmpty()) {
            BeastEmptyState(
                icon = Icons.Default.SearchOff,
                title = "No Exercises Match Filters",
                description = "Clear your search or filter selections, or add a custom exercise to your library."
            )
        } else {
            // Lightweight list cards ONLY — NEVER embed a 3D renderer inside list rows!
            filtered.forEach { ex ->
                val hasReal3D = Exercise3DAssetManifest.hasAsset(ex.id)
                val thumbResId = Exercise3DAssetManifest.thumbnailResIdFor(ex.id)
                AscensionSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lib_exercise_${ex.id}"),
                    accentColor = if (hasReal3D) Exercise3DMusclePalette.PrimaryAmber else null,
                    onClick = { onSelectExercise(ex) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (thumbResId != null) {
                                Image(
                                    painter = painterResource(id = thumbResId),
                                    contentDescription = "${ex.name} 3D model preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(86.dp)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            1.dp,
                                            Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.65f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .testTag("lib_thumb_${ex.id}")
                                )
                            } else {
                                val (showFrontBadge, badgeMuscles) = remember(ex.id, ex.primaryMuscle) {
                                    resolveAnatomicalBadgeTarget(ex.primaryMuscle)
                                }
                                MiniAnatomicalRegionBadge(
                                    highlightedMuscles = badgeMuscles,
                                    showFront = showFrontBadge,
                                    highlightColor = if (ex.isCompound) {
                                        Exercise3DMusclePalette.PrimaryAmber
                                    } else {
                                        Exercise3DMusclePalette.SecondaryBlue
                                    },
                                    size = 54.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (hasReal3D) {
                                        Text(
                                            text = "3D",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0B0F0D),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Exercise3DMusclePalette.PrimaryAmber)
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                                .testTag("lib_3d_badge_${ex.id}")
                                        )
                                    }
                                }
                                val exType = ExerciseTrackingTypes.resolveForExercise(ex)
                                val exDesc = ExerciseTrackingTypes.descriptorFor(exType)
                                Text(
                                    text = "${ex.primaryMuscle} • ${ex.equipment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${exDesc.shortBadge} • ${if (ex.isCompound) "Compound" else "Isolation"} • ${ex.defaultRestSec}s rest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.tertiary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Open ${ex.name} details",
                            tint = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrainHistoryAndPrsTabSection(
    state: BeastAppState,
    onEditSession: (WorkoutSessionEntity) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val completedSessions = remember(state.sessions) {
        state.sessions.filter { it.isCompleted }.sortedByDescending { it.startedAtMs }
    }
    val bestPrByExercise = remember(state.personalRecords) {
        state.personalRecords
            .filter { it.recordType != "NONE" && it.value > 0.0 }
            .groupBy { it.exerciseId }
            .mapValues { (_, list) -> list.maxByOrNull { it.value } }
            .values
            .filterNotNull()
            .sortedByDescending { it.localDate }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "PERFORMANCE MILESTONES",
                style = MaterialTheme.typography.labelSmall,
                color = colors.spartanGold,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Personal Records (Strength, Holds & Distance)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (bestPrByExercise.isEmpty()) {
            BeastEmptyState(
                icon = Icons.Default.EmojiEvents,
                title = "No Personal Records Yet",
                description = "Complete working sets, timed holds, or carries in an active workout to record your first personal milestone."
            )
        } else {
            bestPrByExercise.take(12).forEach { pr ->
                val prKindLabel = when (pr.recordType) {
                    "MAX_HOLD_SEC" -> "BEST HOLD"
                    "MAX_REPS" -> "MAX REPS"
                    "BEST_DISTANCE_M" -> "BEST DIST"
                    "BEST_CARRY_SCORE" -> "CARRY SCORE"
                    "WEIGHT" -> "TOP WEIGHT"
                    else -> "EST. 1RM"
                }
                val prValueText = when (pr.recordType) {
                    "MAX_HOLD_SEC" -> ExerciseTrackingTypes.formatDuration(pr.value.roundToInt())
                    "MAX_REPS" -> "${pr.value.roundToInt()} reps"
                    "BEST_DISTANCE_M" -> "${pr.value.roundToInt()} m"
                    "BEST_CARRY_SCORE" -> "${pr.value.roundToInt()} kg·m"
                    else -> "${pr.value.roundToInt()} kg"
                }
                val subtitleText = pr.summaryLabel.ifBlank {
                    if (pr.weightKg > 0.0 && pr.reps > 0) "${pr.weightKg} kg × ${pr.reps} reps"
                    else pr.exerciseName
                }
                AscensionSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = colors.spartanGold
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pr.exerciseName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$subtitleText • ${pr.localDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = prKindLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.spartanGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = prValueText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.spartanGold
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "WORKOUT LOGS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.spartanGold,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Completed Sessions (${completedSessions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (completedSessions.isEmpty()) {
            BeastEmptyState(
                icon = Icons.Default.History,
                title = "No Completed Workouts Yet",
                description = "Start a split from the Program tab to log your first real training session."
            )
        } else {
            completedSessions.forEach { s ->
                val durMin = if (s.finishedAtMs != null) {
                    ((s.finishedAtMs - s.startedAtMs - s.totalPausedMs).coerceAtLeast(0L) / 60_000L)
                } else 0L
                val metricsLine = buildList {
                    add("${s.totalWorkingSets} sets")
                    if (s.totalReps > 0) add("${s.totalReps} reps")
                    if (s.totalVolumeKg > 0.0) add("${s.totalVolumeKg.roundToInt()} kg tonnage")
                    add("${durMin}m")
                }.joinToString(" • ")
                AscensionSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_session_${s.id}"),
                    onClick = { onEditSession(s) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${s.localDate} • ${s.mode} MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.templateTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = metricsLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            if (s.notes.isNotBlank()) {
                                Text(
                                    text = s.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.tertiary,
                                    maxLines = 2
                                )
                            }
                        }
                        IconButton(
                            onClick = { onEditSession(s) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit or delete workout session")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrainWeeklyMuscleSetsTabSection(
    state: BeastAppState,
    onExploreMuscleInLibrary: ((String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val todayIso = remember { DateUtils.todayIso() }
    val weekStartIso = remember { DateUtils.daysAgoIso(6) }

    var showFront by remember { mutableStateOf(true) }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    val exercisesById = remember(state.exercises) { state.exercises.associateBy { it.id } }

    val directCounts = remember(state.sessions, state.allSets, weekStartIso, todayIso, exercisesById) {
        TrainPresenters.computeDirectWeeklyMuscleSets(
            sessions = state.sessions,
            allSets = state.allSets,
            weekStartIso = weekStartIso,
            weekEndIso = todayIso,
            exercisesById = exercisesById
        )
    }

    val canvasStatsByName = remember(directCounts) {
        directCounts.associate { item ->
            item.muscle to AscensionEngine.MuscleGroupStat(
                id = item.muscle.lowercase().replace(" ", "_"),
                displayName = item.muscle,
                side = "BOTH",
                isAestheticPriority = item.muscle in setOf("Upper Chest", "Lateral Delts", "Lats", "Upper Back"),
                directSets7d = item.directWorkingSets,
                secondarySets7d = 0,
                effectiveSets7d = item.directWorkingSets.toDouble(),
                plannedWeeklySets = item.targetSets.toDouble(),
                allTimeWorkingSets = item.directWorkingSets,
                exercisesWorked = emptyList(),
                topSetSummary = "${item.directWorkingSets}/${item.targetSets} direct sets"
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WEEKLY DIRECT WORKING SETS",
                            style = MaterialTheme.typography.labelSmall,
                            color = Exercise3DMusclePalette.PrimaryAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$weekStartIso to $todayIso (7 days)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Primary muscle direct sets only • Warmups & secondary overlap excluded.",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val nextFront = !showFront
                            showFront = nextFront
                            selectedMuscle = AnatomicalMuscleMapModel.resolveSelectionForSide(selectedMuscle, nextFront)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("muscle_map_flip_btn")
                    ) {
                        Text(if (showFront) "Front" else "Back")
                    }
                }

                // Unified Phase 4 Visual Language Legend (color-independent text + swatch)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MuscleMapLegendChip(Exercise3DMusclePalette.PrimaryAmber, "Target Hit / Priority")
                    MuscleMapLegendChip(Exercise3DMusclePalette.SecondaryBlue, "Building Volume")
                    MuscleMapLegendChip(Exercise3DMusclePalette.NeutralGraphite, "0 Direct Sets")
                }

                InteractiveMuscleMapCanvas(
                    showFront = showFront,
                    statsByName = canvasStatsByName,
                    selectedMuscle = selectedMuscle,
                    accentColor = Exercise3DMusclePalette.SecondaryBlue,
                    goldColor = Exercise3DMusclePalette.PrimaryAmber,
                    baseSurfaceColor = Exercise3DMusclePalette.NeutralGraphite,
                    onSelectMuscle = { selectedMuscle = it }
                )

                selectedMuscle?.let { m ->
                    val count = directCounts.find { it.muscle == m }
                    if (count != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${count.muscle}: ${count.directWorkingSets} / ${count.targetSets} direct sets",
                                style = MaterialTheme.typography.labelMedium,
                                color = Exercise3DMusclePalette.PrimaryAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (onExploreMuscleInLibrary != null) {
                                TextButton(
                                    onClick = { onExploreMuscleInLibrary(count.muscle) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("muscle_map_view_exercises_btn")
                                ) {
                                    Text("View Exercises")
                                }
                            }
                        }
                    }
                }

                // Explicit transparency notice: logged volume != physical muscle hypertrophy
                Text(
                    text = "Volume Telemetry Note: Displays logged direct working sets from completed workouts — not a direct measure of physical muscle growth (track InBody & tape measurements separately).",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.testTag("muscle_volume_disclaimer")
                )
            }
        }

        AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "VOLUME BREAKDOWN",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.spartanGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Direct Sets vs Weekly Target",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                directCounts.forEach { item ->
                    val frac = (item.directWorkingSets.toFloat() / item.targetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val highlight = selectedMuscle == item.muscle
                    val barColor = when {
                        item.directWorkingSets >= item.targetSets -> Exercise3DMusclePalette.PrimaryAmber
                        item.directWorkingSets > 0 -> Exercise3DMusclePalette.SecondaryBlue
                        else -> Exercise3DMusclePalette.NeutralGraphite
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (highlight) Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { selectedMuscle = item.muscle }
                            .padding(vertical = 5.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.muscle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = "${item.directWorkingSets} / ${item.targetSets} sets",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (item.directWorkingSets >= item.targetSets) Exercise3DMusclePalette.PrimaryAmber else cs.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = barColor,
                            trackColor = cs.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleMapLegendChip(swatch: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(swatch)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
