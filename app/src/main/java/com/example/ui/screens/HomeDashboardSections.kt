package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.PersonalRecordEntity
import com.example.data.db.RoadmapMilestoneEntity
import com.example.data.db.SleepLogEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.ui.BeastRoute
import com.example.ui.components.AscensionNutritionRing
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.AscensionTertiaryButton
import com.example.ui.components.BeastBadge
import com.example.ui.theme.AscensionGradients
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

// =============================================================================
// ASCENSION 3.0 — HOME DASHBOARD SECTIONS (3D, 3E, 3F, 3G)
// Daily Vitals Bento Grid, RPG Daily Quest Board, Compact Cult Command Centre,
// Comeback Protocol, Post-Workout Attendance Prompt, and Compact Telemetry Modules.
// =============================================================================

@Composable
fun AscensionStaggeredReveal(
    index: Int,
    shouldAnimateEntrance: Boolean,
    content: @Composable () -> Unit
) {
    val motion = AscensionTheme.motion
    val graphics = AscensionTheme.graphics
    if (!shouldAnimateEntrance || motion.reducedMotion || !graphics.allowAmbientEffects) {
        content()
        return
    }
    // Always compose immediately at visible opacity so startup recompositions or cancelled coroutines
    // can never trap Home headings or hero cards in an invisible state.
    val settleProgress = remember(index) { Animatable(0f) }
    LaunchedEffect(index) {
        delay((index * 30L).coerceAtMost(140L))
        settleProgress.animateTo(
            targetValue = 1f,
            animationSpec = motion.standardTween(motion.pageMs)
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val t = settleProgress.value
            alpha = 0.92f + (0.08f * t)
            translationY = (1f - t) * 8.dp.toPx()
        }
    ) {
        content()
    }
}

@Composable
private fun HomeSectionLabel(
    title: String,
    trailingLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.spartanGold)
            )
            Text(
                text = title.uppercase(),
                style = AscensionTextStyles.sectionKicker,
                color = colors.textMuted,
                modifier = Modifier.semantics { heading() }
            )
        }
        if (trailingLabel != null && onTrailingClick != null) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.champagneGold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onTrailingClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 3D. DAILY VITALS — ASYMMETRIC BENTO DASHBOARD
// -----------------------------------------------------------------------------

@Composable
fun DailyVitalsBentoSection(
    todayKcal: Double,
    todayProtein: Double,
    todayCarbs: Double,
    todayFat: Double,
    todayFibre: Double,
    todayFoodCount: Int,
    todayWaterMl: Int,
    todaySteps: Int?,
    goals: FitnessGoalsEntity,
    privacyHideNutrition: Boolean,
    onOpenNutrition: () -> Unit,
    onAddWater: (Int) -> Unit,
    onOpenQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_daily_vitals_bento"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeSectionLabel(
            title = "Daily Vitals",
            trailingLabel = if (todayFoodCount == 0) "Log Meal →" else "$todayFoodCount meals →",
            onTrailingClick = onOpenNutrition
        )

        // Row 1: Asymmetric Bento — Left Calorie Ring Tile | Right Protein + Steps Stack
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Hero Tile: Calories
            AscensionSurfaceCard(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                accentColor = colors.spartanGold.copy(alpha = 0.4f),
                onClick = onOpenNutrition,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "CALORIES",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.spartanGold
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (privacyHideNutrition) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(vertical = 18.dp)
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = "Nutrition hidden", tint = colors.textMuted)
                            Text("Private", style = MaterialTheme.typography.titleMedium, color = colors.textMuted)
                        }
                    } else {
                        AscensionNutritionRing(
                            progress = (todayKcal / goals.dailyCalories.coerceAtLeast(1)).toFloat(),
                            centerValue = "${todayKcal.roundToInt()}",
                            centerSubtitle = "/ ${goals.dailyCalories}",
                            ringColor = colors.spartanGold,
                            size = 112.dp,
                            strokeWidth = 10.dp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val kcalRemaining = max(0, goals.dailyCalories - todayKcal.roundToInt())
                Text(
                    text = if (privacyHideNutrition) "Tap to open Nutrition" else "$kcalRemaining kcal left",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right Stacked Tiles: Protein + Steps
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Protein Tile
                val proteinProgress by animateFloatAsState(
                    targetValue = (todayProtein / goals.proteinTargetG.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f),
                    animationSpec = motion.progressTween(),
                    label = "bento_protein_bar"
                )
                AscensionSurfaceCard(
                    modifier = Modifier.weight(1f),
                    accentColor = colors.champagneGold.copy(alpha = 0.35f),
                    onClick = onOpenNutrition,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PROTEIN", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                        Text(
                            text = "Floor ${goals.proteinMinG}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (privacyHideNutrition) "Hidden" else "${todayProtein.roundToInt()}g",
                        style = AscensionTextStyles.monoMetricMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (privacyHideNutrition) "Privacy ON" else "of ${goals.proteinTargetG}g target",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (privacyHideNutrition) 0f else proteinProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = colors.champagneGold,
                        trackColor = colors.border
                    )
                }

                // Steps Tile
                val stepsProgress by animateFloatAsState(
                    targetValue = ((todaySteps ?: 0).toFloat() / goals.stepsTarget.coerceAtLeast(1)).coerceIn(0f, 1f),
                    animationSpec = motion.progressTween(),
                    label = "bento_steps_bar"
                )
                AscensionSurfaceCard(
                    modifier = Modifier.weight(1f),
                    accentColor = colors.lime.copy(alpha = 0.35f),
                    onClick = onOpenQuickAdd,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("STEPS", style = AscensionTextStyles.sectionKicker, color = colors.lime)
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = colors.lime,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = todaySteps?.toString() ?: "—",
                        style = AscensionTextStyles.monoMetricMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (todaySteps == null) "Tap to log" else "Goal ${goals.stepsTarget}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { stepsProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = colors.lime,
                        trackColor = colors.border
                    )
                }
            }
        }

        // Row 2: Hydration Command Tile with instant +250 / +500 buttons
        HydrationCommandCard(
            todayWaterMl = todayWaterMl,
            waterTargetMl = goals.waterTargetMl,
            onAddWater = onAddWater
        )

        // Row 3: Compact Carbs / Fat / Fibre Strip (preserves full macro visibility without crowding)
        if (!privacyHideNutrition) {
            MacroBreakdownStrip(
                todayCarbs = todayCarbs,
                carbsTarget = goals.carbsG,
                todayFat = todayFat,
                fatTarget = goals.fatG,
                todayFibre = todayFibre,
                fibreTarget = goals.fibreG,
                onClick = onOpenNutrition
            )
        }
    }
}

@Composable
fun NutritionStandaloneSection(
    todayKcal: Double,
    todayProtein: Double,
    todayCarbs: Double,
    todayFat: Double,
    todayFibre: Double,
    todayFoodCount: Int,
    goals: FitnessGoalsEntity,
    privacyHideNutrition: Boolean,
    onOpenNutrition: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        accentColor = colors.spartanGold.copy(alpha = 0.4f),
        onClick = onOpenNutrition
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("NUTRITION & MACROS", style = AscensionTextStyles.sectionKicker, color = colors.spartanGold)
            Text(
                text = if (todayFoodCount == 0) "No meals yet" else "$todayFoodCount entries",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
        Spacer(Modifier.height(10.dp))
        if (privacyHideNutrition) {
            Text("Hidden (Privacy Mask ON) — tap to open Nutrition", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AscensionNutritionRing(
                    progress = (todayKcal / goals.dailyCalories.coerceAtLeast(1)).toFloat(),
                    centerValue = "${todayKcal.roundToInt()}",
                    centerSubtitle = "/ ${goals.dailyCalories}",
                    ringColor = colors.spartanGold,
                    size = 92.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactMacroLine("Protein", todayProtein, goals.proteinTargetG.toDouble(), colors.champagneGold)
                    CompactMacroLine("Carbs", todayCarbs, goals.carbsG.toDouble(), colors.systemBlue)
                    CompactMacroLine("Fat", todayFat, goals.fatG.toDouble(), colors.violet)
                    CompactMacroLine("Fibre", todayFibre, goals.fibreG.toDouble(), colors.emerald)
                }
            }
        }
    }
}

@Composable
fun HydrationStepsStandaloneSection(
    todayWaterMl: Int,
    todaySteps: Int?,
    goals: FitnessGoalsEntity,
    onAddWater: (Int) -> Unit,
    onOpenQuickAdd: () -> Unit
) {
    val colors = AscensionTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HydrationCommandCard(
            todayWaterMl = todayWaterMl,
            waterTargetMl = goals.waterTargetMl,
            onAddWater = onAddWater
        )
        AscensionSurfaceCard(
            accentColor = colors.lime.copy(alpha = 0.35f),
            onClick = onOpenQuickAdd,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("DAILY STEPS", style = AscensionTextStyles.sectionKicker, color = colors.lime)
                    Text(
                        text = todaySteps?.toString() ?: "Not logged today",
                        style = AscensionTextStyles.monoMetricMedium,
                        color = colors.textPrimary
                    )
                }
                Text("Goal ${goals.stepsTarget}", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
            }
        }
    }
}

@Composable
private fun HydrationCommandCard(
    todayWaterMl: Int,
    waterTargetMl: Int,
    onAddWater: (Int) -> Unit
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val waterProgress by animateFloatAsState(
        targetValue = (todayWaterMl.toFloat() / waterTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = motion.progressTween(),
        label = "bento_water_bar"
    )
    AscensionSurfaceCard(
        accentColor = colors.systemBlue.copy(alpha = 0.35f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = colors.systemBlue, modifier = Modifier.size(16.dp))
                    Text("HYDRATION", style = AscensionTextStyles.sectionKicker, color = colors.systemBlue)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${BeastCalculations.round2(todayWaterMl / 1000.0)} L",
                        style = AscensionTextStyles.monoMetricMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "/ ${BeastCalculations.round1(waterTargetMl / 1000.0)} L",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { onAddWater(250) },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.systemBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                        .testTag("home_water_250")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "+250",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.systemBlue
                        )
                    }
                }
                Surface(
                    onClick = { onAddWater(500) },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.systemBlue.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                        .testTag("home_water_500")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "+500",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.systemBlue
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { waterProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = colors.systemBlue,
            trackColor = colors.border
        )
    }
}

@Composable
private fun MacroBreakdownStrip(
    todayCarbs: Double,
    carbsTarget: Int,
    todayFat: Double,
    fatTarget: Int,
    todayFibre: Double,
    fibreTarget: Int,
    onClick: () -> Unit
) {
    val colors = AscensionTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_macro_breakdown_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MacroPillStat("Carbs", "${todayCarbs.roundToInt()}/${carbsTarget}g", colors.systemBlue)
            MacroPillStat("Fat", "${todayFat.roundToInt()}/${fatTarget}g", colors.violet)
            MacroPillStat("Fibre", "${todayFibre.roundToInt()}/${fibreTarget}g", colors.emerald)
        }
    }
}

@Composable
private fun MacroPillStat(label: String, value: String, dotColor: Color) {
    val colors = AscensionTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun CompactMacroLine(label: String, current: Double, target: Double, color: Color) {
    val colors = AscensionTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            Text(
                text = "${current.roundToInt()}/${target.roundToInt()}g",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textPrimary
            )
        }
        LinearProgressIndicator(
            progress = { (current / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape),
            color = color,
            trackColor = colors.border
        )
    }
}

// -----------------------------------------------------------------------------
// 3E. DAILY QUEST SYSTEM (COMPACT RPG BOARD)
// -----------------------------------------------------------------------------

@Composable
fun DailyQuestRpgSection(
    activeMissions: List<AscensionEngine.DailyMission>,
    completedCount: Int,
    streakDays: Int,
    onOpenBriefings: () -> Unit,
    onOpenMissionRoute: (BeastRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val progressTarget = if (activeMissions.isEmpty()) 0f else completedCount.toFloat() / activeMissions.size
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget.coerceIn(0f, 1f),
        animationSpec = motion.progressTween(),
        label = "daily_quest_progress"
    )
    val primaryPreview = remember(activeMissions) {
        val primaries = activeMissions.filter { it.category == "PRIMARY" }
        (primaries.ifEmpty { activeMissions }).take(3)
    }

    val earnedXp = remember(activeMissions) { activeMissions.filter { it.isCompleted }.sumOf { it.xpReward } }
    val totalXp = remember(activeMissions) { activeMissions.sumOf { it.xpReward } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_daily_quests_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeSectionLabel(
            title = "Daily Quests",
            trailingLabel = "Quest Command →",
            onTrailingClick = onOpenBriefings
        )

        AscensionSurfaceCard(
            accentColor = colors.systemBlue.copy(alpha = 0.42f),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$completedCount / ${activeMissions.size} COMPLETE",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (completedCount >= activeMissions.size && activeMissions.isNotEmpty()) colors.emerald else colors.textPrimary
                        )
                        if (streakDays > 0) {
                            BeastBadge("${streakDays}D STREAK", colors.spartanGold)
                        }
                    }
                    if (totalXp > 0) {
                        Text(
                            text = "+$earnedXp / $totalXp daily mission XP · auto-verified",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
                TextButton(
                    onClick = onOpenBriefings,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Briefing", color = colors.systemBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = if (progressTarget >= 1f) colors.emerald else colors.systemBlue,
                trackColor = colors.border
            )

            Spacer(Modifier.height(10.dp))

            if (primaryPreview.isEmpty()) {
                Text(
                    text = "Open Briefings to review today's active missions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    primaryPreview.forEach { mission ->
                        val statusColor by animateColorAsState(
                            targetValue = if (mission.isCompleted) colors.emerald else colors.spartanGold,
                            animationSpec = motion.standardTween(motion.selectionMs),
                            label = "quest_row_${mission.key}"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.cardElevated.copy(alpha = 0.88f))
                                .border(
                                    0.75.dp,
                                    statusColor.copy(alpha = if (mission.isCompleted) 0.40f else 0.25f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(role = Role.Button) {
                                    onOpenMissionRoute(HomeDashboardOrderHelper.routeFromMissionKey(mission.actionRoute))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(statusColor)
                            )
                            Icon(
                                imageVector = if (mission.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (mission.isCompleted) "Completed" else "In progress",
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = mission.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (mission.isCompleted) colors.textMuted else colors.textPrimary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (mission.progressText.isNotBlank()) {
                                    Text(
                                        text = mission.progressText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (mission.xpReward > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(statusColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "+${mission.xpReward} XP",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mission.isCompleted) colors.emerald else colors.champagneGold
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

// -----------------------------------------------------------------------------
// 3F. CULT COMMAND CENTRE — COMPACT COMPANION SECTION
// -----------------------------------------------------------------------------

@Composable
fun CultCommandCompactSection(
    preferredGymName: String?,
    metrics: CultCommandEngine.MembershipMetrics,
    analytics: CultCommandEngine.AttendanceAnalytics,
    privacyHideFinance: Boolean,
    onOpenCultApp: () -> Unit,
    onOpenCultHub: () -> Unit,
    onOpenGymPrep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val statusColor = when (metrics.status) {
        CultCommandEngine.MembershipStatus.ACTIVE -> colors.emerald
        CultCommandEngine.MembershipStatus.UPCOMING -> colors.systemBlue
        CultCommandEngine.MembershipStatus.EXPIRING_SOON -> colors.spartanGold
        CultCommandEngine.MembershipStatus.EXPIRED -> colors.crimson
        CultCommandEngine.MembershipStatus.NOT_CONFIGURED -> colors.systemBlue
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_cult_command_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeSectionLabel(
            title = "Cult Command Centre",
            trailingLabel = "Open Hub →",
            onTrailingClick = onOpenCultHub
        )

        AscensionSurfaceCard(
            accentColor = statusColor.copy(alpha = 0.4f),
            onClick = onOpenCultHub,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preferredGymName?.ifBlank { "Set up your Cult gym" } ?: "Set up your Cult gym",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Local companion log • Opens official Cult.fit app",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                BeastBadge(
                    text = if (metrics.status == CultCommandEngine.MembershipStatus.NOT_CONFIGURED) "SETUP" else metrics.status.label.uppercase(),
                    color = statusColor
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactTelemetryItem("WEEKLY", "${analytics.weeklyVisits} visits")
                CompactTelemetryItem("TOTAL", "${analytics.totalVisits} visits")
                CompactTelemetryItem(
                    label = if (metrics.isConfigured) "REMAINING" else "COST/VISIT",
                    value = when {
                        metrics.isConfigured -> "${metrics.remainingDays}d left"
                        privacyHideFinance -> "Hidden"
                        else -> "Setup"
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AscensionPrimaryButton(
                    text = "Open Cult.fit",
                    icon = Icons.AutoMirrored.Filled.Launch,
                    onClick = onOpenCultApp,
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("home_open_cult_app_btn")
                )
                AscensionSecondaryButton(
                    text = "Cult Hub",
                    onClick = onOpenCultHub,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("home_open_cult_hub_btn")
                )
                FilledTonalIconButton(
                    onClick = onOpenGymPrep,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_open_gym_prep_btn")
                ) {
                    Icon(Icons.Default.Backpack, contentDescription = "Gym Preparation", tint = colors.champagneGold)
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 3G. CONDITIONAL BANNERS & COMPACT MODULE-SPECIFIC SECTIONS
// -----------------------------------------------------------------------------

@Composable
fun ComebackProtocolBanner(
    comebackStatus: AscensionEngine.ComebackStatus,
    onOpenBriefings: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        accentColor = colors.spartanGold,
        onClick = onOpenBriefings,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BeastBadge("COMEBACK PROTOCOL", colors.spartanGold)
                Text(
                    text = comebackStatus.supportiveHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = comebackStatus.supportiveBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Open Comeback Protocol", tint = colors.spartanGold)
        }
    }
}

@Composable
fun PostWorkoutGymVisitBanner(
    suggestion: WorkoutSessionEntity,
    gymLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AscensionTheme.colors
    val durationMin = (((suggestion.finishedAtMs ?: System.currentTimeMillis()) - suggestion.startedAtMs) / 60_000L)
        .toInt()
        .coerceAtLeast(1)

    AscensionSurfaceCard(
        accentColor = colors.spartanGold,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeastBadge("LOG LOCAL GYM VISIT?", colors.spartanGold)
            Text(
                text = "$durationMin min",
                style = AscensionTextStyles.monoTag,
                color = colors.lime
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Record local visit at $gymLabel for ${suggestion.templateTitle}?",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
        Text(
            text = "Stored locally in Beast Mode only (no external Cult.fit sync).",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AscensionPrimaryButton(
                text = "Log Visit",
                icon = Icons.Default.CheckCircle,
                onClick = onConfirm,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_confirm_post_workout_visit_btn")
            )
            AscensionSecondaryButton(
                text = "Not Today",
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_dismiss_post_workout_visit_btn")
            )
        }
    }
}

@Composable
fun WeightBodyCompSection(
    currentWeight: Double?,
    rolling7dWeight: Double?,
    baselineWeight: Double?,
    latestBf: Double?,
    targetWeightKg: Double,
    privacyHideWeight: Boolean,
    onOpenProgress: () -> Unit,
    onScanInBody: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        onClick = onOpenProgress,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("WEIGHT & BODY COMP", style = AscensionTextStyles.sectionKicker, color = colors.lime)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Goal $targetWeightKg kg",
                    style = AscensionTextStyles.monoTag,
                    color = colors.champagneGold
                )
                if (onScanInBody != null) {
                    TextButton(
                        onClick = onScanInBody,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("home_weight_scan_inbody_btn")
                    ) {
                        Text("Scan InBody", style = MaterialTheme.typography.labelSmall, color = colors.lime)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (privacyHideWeight) {
            Text(
                text = "Hidden (Privacy Mask ON) — tap to open Progress",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        } else {
            val deltaStr = if (currentWeight != null && baselineWeight != null) {
                val d = BeastCalculations.round1(currentWeight - baselineWeight)
                "${if (d > 0) "+$d" else "$d"} kg"
            } else "—"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactTelemetryItem("CURRENT", currentWeight?.let { "$it kg" } ?: "—")
                CompactTelemetryItem("7D AVG", rolling7dWeight?.let { "$it kg" } ?: "—")
                CompactTelemetryItem("DELTA", deltaStr)
                CompactTelemetryItem("BF %", latestBf?.let { "$it%" } ?: "—")
            }
        }
    }
}

@Composable
fun DisciplineHabitsSection(
    discipline: BeastCalculations.DisciplineResult,
    habitsDoneCount: Int,
    habitsTotalCount: Int,
    creatineDone: Boolean,
    onToggleCreatine: () -> Unit,
    onOpenHabits: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        onClick = onOpenHabits,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DISCIPLINE & HABITS", style = AscensionTextStyles.sectionKicker, color = colors.spartanGold)
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${discipline.score}/100",
                        style = AscensionTextStyles.monoMetricMedium,
                        color = colors.textPrimary
                    )
                    BeastBadge(discipline.classification, colors.champagneGold)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$habitsDoneCount/$habitsTotalCount habits today • ${discipline.dataCompletenessPct}% week logged",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = creatineDone,
                onClick = onToggleCreatine,
                label = { Text(if (creatineDone) "Creatine ✓" else "Creatine") },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("home_creatine_chip")
            )
        }
    }
}

@Composable
fun FinanceBudgetSection(
    monthKey: String,
    monthSpent: Double,
    monthlyBudgetInr: Double,
    privacyHideFinance: Boolean,
    onOpenFinance: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        onClick = onOpenFinance,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("FITNESS FINANCE • $monthKey", style = AscensionTextStyles.sectionKicker, color = colors.spartanGold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (privacyHideFinance) "Hidden (Privacy ON)" else "₹${monthSpent.roundToInt()} spent",
                    style = AscensionTextStyles.monoMetricMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = when {
                        privacyHideFinance -> "Tap to open Fitness Finance"
                        monthlyBudgetInr > 0 -> "Cap ₹${monthlyBudgetInr.roundToInt()} • Remaining ₹${max(0.0, monthlyBudgetInr - monthSpent).roundToInt()}"
                        else -> "Household-First ₹0 target (tap to set cap)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Open Finance", tint = colors.textMuted)
        }
        if (!privacyHideFinance && monthlyBudgetInr > 0) {
            Spacer(Modifier.height(8.dp))
            val ratio = (monthSpent / monthlyBudgetInr).toFloat().coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (ratio > 0.9f) colors.crimson else colors.spartanGold,
                trackColor = colors.border
            )
        }
    }
}

@Composable
fun PrMilestonesSection(
    latestPr: PersonalRecordEntity?,
    nextMilestone: RoadmapMilestoneEntity?,
    onOpenRoadmap: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        accentColor = colors.spartanGold.copy(alpha = 0.3f),
        onClick = onOpenRoadmap,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PERSONAL RECORDS & MILESTONE", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = colors.spartanGold, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (latestPr != null) {
                "${latestPr.exerciseName} — ${latestPr.weightKg}kg × ${latestPr.reps} (Est 1RM ${latestPr.value}kg)"
            } else {
                "Complete your first workout to establish strength baselines."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        if (nextMilestone != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Next (${nextMilestone.timeframeLabel}): ${nextMilestone.title}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.spartanGold
            )
        }
    }
}

@Composable
fun SleepRecoverySection(
    latestSleep: SleepLogEntity?,
    sleepTargetHours: Double,
    onOpenRecovery: () -> Unit
) {
    val colors = AscensionTheme.colors
    val isLowSleep = latestSleep != null && latestSleep.durationHours < 7.0
    AscensionSurfaceCard(
        accentColor = (if (isLowSleep) colors.spartanGold else colors.violet).copy(alpha = 0.35f),
        onClick = onOpenRecovery,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("SLEEP & RECOVERY", style = AscensionTextStyles.sectionKicker, color = colors.violet)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = latestSleep?.let {
                        "${it.durationHours}h (${DateUtils.shortDate(it.localDate)}) • Quality ${it.qualityRating}/5"
                    } ?: "No sleep logged yet",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isLowSleep) {
                        "Below 7h target — consider Busy Mode (30m) and protect bedtime."
                    } else {
                        "Target ${sleepTargetHours}h/night for recovery and muscle retention."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.Bedtime, contentDescription = "Sleep & Recovery", tint = colors.violet)
        }
    }
}

@Composable
private fun CompactTelemetryItem(label: String, value: String) {
    val colors = AscensionTheme.colors
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
