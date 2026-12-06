package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AscensionGradients
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

// =============================================================================
// ASCENSION 3.0 — FITNESS & 3D PRESENTATION COMPONENTS
// Exercise Cards, 3D Viewer Shell (with explicit static fallback & playback controls),
// Workout Set Input Rows, Rest Timer Bar, Animated Nutrition Ring, Chart Legends,
// Digital Membership Card, and Achievement Tiles.
// =============================================================================

@Composable
fun AscensionExerciseCard(
    name: String,
    primaryMuscle: String,
    equipment: String,
    loadBadge: String,
    modifier: Modifier = Modifier,
    restSeconds: Int? = null,
    warningHint: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        modifier = modifier,
        accentColor = if (warningHint != null) colors.spartanGold.copy(alpha = 0.45f) else null,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("$primaryMuscle • $equipment")
                        if (restSeconds != null) append(" • Rest ${restSeconds}s")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            BeastBadge(loadBadge, colors.champagneGold)
        }
        if (!warningHint.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = warningHint,
                style = MaterialTheme.typography.labelSmall,
                color = colors.spartanGold
            )
        }
    }
}

/**
 * Reusable 3D Viewport container shell ready for Phase 3–4 Filament glTF rendering.
 * Enforces explicit fallback labeling when a rigged `.glb` asset is missing or when
 * Performance graphics mode is active — never pretends static art is a rigged 3D model.
 */
@Composable
fun Ascension3DViewerShell(
    title: String,
    subtitle: String,
    hasRiggedModel: Boolean,
    isPlaying: Boolean,
    playbackSpeed: Float,
    cameraAngleLabel: String,
    onTogglePlay: () -> Unit,
    onReplay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleAngle: () -> Unit,
    modifier: Modifier = Modifier,
    viewportContent: @Composable BoxScope.() -> Unit
) {
    val colors = AscensionTheme.colors
    val graphics = AscensionTheme.graphics
    val showRealtimeHint = hasRiggedModel && graphics.allowRealtime3D

    AscensionSurfaceCard(
        modifier = modifier,
        elevated = true,
        accentColor = colors.spartanGold.copy(alpha = 0.45f),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BeastBadge(
                text = when {
                    showRealtimeHint -> "3D LIVE • ${graphics.quality.label.uppercase()}"
                    !graphics.allowRealtime3D -> "STATIC • PERFORMANCE"
                    else -> "STATIC FALLBACK"
                },
                color = if (showRealtimeHint) colors.systemBlue else colors.spartanGold
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(AscensionTheme.spacing.goldenRatio)
                .clip(MaterialTheme.shapes.medium)
                .background(AscensionGradients.heroSurface(colors))
                .border(1.dp, colors.border, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
            content = viewportContent
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = onTogglePlay,
                    enabled = showRealtimeHint,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause demonstration" else "Play demonstration"
                    )
                }
                FilledTonalIconButton(
                    onClick = onReplay,
                    enabled = showRealtimeHint,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Replay, contentDescription = "Replay demonstration")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = onCycleSpeed,
                    enabled = showRealtimeHint,
                    label = { Text("${playbackSpeed}x", fontFamily = JetBrainsMonoFontFamily) },
                    leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onCycleAngle,
                    label = { Text(cameraAngleLabel) },
                    leadingIcon = { Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
fun AscensionWorkoutSetRow(
    setLabel: String,
    isWarmup: Boolean,
    weightText: String,
    repsText: String,
    rirText: String,
    isCompleted: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onRirChange: (String) -> Unit,
    onToggleComplete: () -> Unit,
    modifier: Modifier = Modifier,
    previousHint: String? = null
) {
    val colors = AscensionTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (!previousHint.isNullOrBlank()) {
            Text(
                text = previousHint,
                style = AscensionTextStyles.monoTag,
                color = colors.champagneGold,
                modifier = Modifier.padding(start = 42.dp, bottom = 2.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeastBadge(
                text = setLabel,
                color = if (isWarmup) colors.recovery else colors.spartanGold,
                modifier = Modifier.width(36.dp)
            )
            OutlinedTextField(
                value = weightText,
                onValueChange = onWeightChange,
                singleLine = true,
                placeholder = { Text("kg") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = repsText,
                onValueChange = onRepsChange,
                singleLine = true,
                placeholder = { Text("reps") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.75f)
            )
            OutlinedTextField(
                value = rirText,
                onValueChange = onRirChange,
                singleLine = true,
                placeholder = { Text("RIR") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.6f)
            )
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isCompleted) "Set completed" else "Mark set complete",
                    tint = if (isCompleted) colors.lime else colors.textMuted
                )
            }
        }
    }
}

@Composable
fun AscensionRestTimerBar(
    formattedRemaining: String,
    isActive: Boolean,
    presetsSeconds: List<Int> = listOf(60, 90, 120, 180),
    onSelectPreset: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        modifier = modifier,
        elevated = isActive,
        accentColor = if (isActive) colors.systemBlue else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "REST TIMER",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.systemBlue
                )
                Text(
                    text = if (isActive) formattedRemaining else "Ready for next set",
                    style = if (isActive) AscensionTextStyles.monoHeroTimer else MaterialTheme.typography.titleLarge,
                    color = if (isActive) colors.systemBlue else colors.lime
                )
            }
            if (isActive) {
                AscensionSecondaryButton(
                    text = "Skip",
                    onClick = onSkip,
                    borderColor = colors.systemBlue
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presetsSeconds.forEach { sec ->
                FilledTonalButton(
                    onClick = { onSelectPreset(sec) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("${sec}s", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun AscensionNutritionRing(
    progress: Float,
    centerValue: String,
    centerSubtitle: String,
    ringColor: Color,
    size: Dp = 92.dp,
    strokeWidth: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val animatedSweep by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = motion.progressTween(),
        label = "nutrition_ring_sweep"
    )
    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription = "$centerSubtitle: $centerValue"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = colors.border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                style = AscensionTextStyles.monoMetricMedium,
                color = colors.textPrimary,
                maxLines = 1
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AscensionChartLegend(
    entries: List<Pair<String, Color>>,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        entries.forEach { (label, swatch) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AscensionMembershipCard(
    membershipTitle: String,
    preferredGym: String,
    statusLabel: String,
    statusColor: Color,
    remainingDaysLine: String,
    expiryLine: String,
    sourceBadge: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = AscensionTheme.colors
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AscensionGradients.membershipCardSurface(colors))
            .border(BorderStroke(1.dp, AscensionGradients.metallicCardBorder(colors, colors.spartanGold)), shape)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sourceBadge.uppercase(),
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold
                    )
                    Text(
                        text = membershipTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BeastBadge(statusLabel.uppercase(), statusColor)
            }
            Text(
                text = preferredGym,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = remainingDaysLine,
                    style = AscensionTextStyles.monoMetricMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = expiryLine,
                    style = AscensionTextStyles.monoTag,
                    color = colors.textMuted
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
    }
}

@Composable
fun AscensionAchievementTile(
    title: String,
    description: String,
    rarity: String,
    isUnlocked: Boolean,
    xpReward: Int,
    modifier: Modifier = Modifier,
    progressText: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = AscensionTheme.colors
    val rarityColor = when (rarity) {
        "Legendary" -> colors.champagneGold
        "Epic" -> colors.violet
        "Rare" -> colors.systemBlue
        else -> colors.lime
    }
    AscensionSurfaceCard(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "$title, $rarity achievement, ${if (isUnlocked) "unlocked" else "locked"}, $description"
        },
        accentColor = if (isUnlocked) rarityColor.copy(alpha = 0.55f) else null,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AchievementMedallionCanvas(
                rarity = rarity,
                isUnlocked = isUnlocked,
                accentColor = colors.lime,
                goldColor = colors.spartanGold,
                size = 50.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeastBadge(rarity.uppercase(), if (isUnlocked) rarityColor else colors.textMuted)
                    if (xpReward > 0) {
                        BeastBadge("+$xpReward XP", if (isUnlocked) colors.spartanGold else colors.textMuted)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isUnlocked) colors.textPrimary else colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!progressText.isNullOrBlank() && !isUnlocked) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = progressText,
                        style = AscensionTextStyles.monoTag,
                        color = colors.systemBlue
                    )
                }
            }
        }
    }
}
