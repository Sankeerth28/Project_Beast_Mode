package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.ui.BeastAppState
import com.example.ui.components.AnatomicalMuscleMapModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.components.InteractiveMuscleMapCanvas
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import com.example.ui.three_d.Exercise3DMusclePalette

@Composable
fun MuscleMapScreen(
    state: BeastAppState
) {
    val beast = LocalBeastColors.current
    val stats = remember(state.exercises, state.templates, state.goals.activeProgramId, state.sessions, state.allSets) {
        AscensionEngine.computeMuscleMapStats(
            exercises = state.exercises,
            templates = state.templates,
            activeProgramId = state.goals.activeProgramId,
            sessions = state.sessions,
            allSets = state.allSets
        )
    }
    val statsByName = remember(stats) { stats.associateBy { it.displayName } }

    var showFront by remember { mutableStateOf(true) }
    var selectedMuscle by remember { mutableStateOf("Upper Chest") }
    val selectedStat = statsByName[selectedMuscle] ?: stats.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("muscle_map_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BeastSectionHeader(
                title = "Muscle Development Map",
                subtitle = "Real 7-day completed working sets (direct 1.0× + secondary 0.5×) vs planned weekly split"
            )
        }

        item {
            BeastCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = showFront,
                        onClick = {
                            showFront = true
                            selectedMuscle = AnatomicalMuscleMapModel.resolveSelectionForSide(selectedMuscle, true) ?: "Upper Chest"
                        },
                        label = { Text("Front Anatomy") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("muscle_map_front_tab")
                    )
                    FilterChip(
                        selected = !showFront,
                        onClick = {
                            showFront = false
                            selectedMuscle = AnatomicalMuscleMapModel.resolveSelectionForSide(selectedMuscle, false) ?: "Lats"
                        },
                        label = { Text("Back Anatomy") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("muscle_map_back_tab")
                    )
                }
                Spacer(Modifier.height(8.dp))
                InteractiveMuscleMapCanvas(
                    showFront = showFront,
                    statsByName = statsByName,
                    selectedMuscle = selectedMuscle,
                    accentColor = Exercise3DMusclePalette.SecondaryBlue,
                    goldColor = Exercise3DMusclePalette.PrimaryAmber,
                    baseSurfaceColor = Exercise3DMusclePalette.NeutralGraphite,
                    onSelectMuscle = { selectedMuscle = it }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Amber = V-Taper priority · Blue = Active volume · Graphite = Untrained",
                        style = MaterialTheme.typography.labelSmall,
                        color = Exercise3DMusclePalette.PrimaryAmber
                    )
                }
            }
        }

        // Selected Muscle Detail Inspector
        if (selectedStat != null) {
            item {
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                selectedStat.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .semantics { heading() }
                                    .testTag("muscle_map_selected_title")
                            )
                            Text(
                                "Direct: ${selectedStat.directSets7d} · Secondary: ${selectedStat.secondarySets7d} · Effective: ${"%.1f".format(selectedStat.effectiveSets7d)} / ${"%.1f".format(selectedStat.plannedWeeklySets)} planned",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }
                        if (selectedStat.isAestheticPriority) {
                            BeastBadge("V-TAPER PRIORITY", beast.gold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Top Logged Set: ${selectedStat.topSetSummary}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("All-Time Completed Working Sets: ${selectedStat.allTimeWorkingSets}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    if (selectedStat.exercisesWorked.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Exercises: ${selectedStat.exercisesWorked.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.lime
                        )
                    }
                }
            }
        }

        item {
            BeastCard {
                Text(
                    "Transparency Note: This map tracks real logged training volume (direct working sets counted 1.0×, secondary muscle involvement 0.5×). Volume reflects training stimulus only and does not diagnose or guarantee actual muscle hypertrophy.",
                    style = MaterialTheme.typography.labelSmall,
                    color = beast.textMuted
                )
            }
        }

        // Full 16-muscle breakdown list
        item {
            BeastSectionHeader(title = "All 16 Muscle Groups", subtitle = "Balanced upper-frame V-taper + lower-body foundation")
        }
        items(stats, key = { it.id }) { stat ->
            val prog = if (stat.plannedWeeklySets > 0.0) {
                (stat.effectiveSets7d / stat.plannedWeeklySets).toFloat().coerceIn(0f, 1f)
            } else if (stat.effectiveSets7d > 0.0) 1f else 0f
            BeastCard(
                accentBorder = if (stat.displayName == selectedMuscle) beast.lime else null,
                onClick = {
                    selectedMuscle = stat.displayName
                    if (stat.side == "FRONT") showFront = true else if (stat.side == "BACK") showFront = false
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stat.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (stat.isAestheticPriority) BeastBadge("PRIORITY", beast.gold)
                    }
                    Text(
                        "${"%.1f".format(stat.effectiveSets7d)} / ${"%.1f".format(stat.plannedWeeklySets)} sets",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = beast.lime
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { prog },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (stat.isAestheticPriority) Exercise3DMusclePalette.PrimaryAmber else Exercise3DMusclePalette.SecondaryBlue,
                    trackColor = beast.border
                )
            }
        }
    }
}
