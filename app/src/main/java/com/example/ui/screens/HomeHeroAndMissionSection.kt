package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutTemplateEntity
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSegmentedControl
import com.example.ui.components.AscensionXpProgressBar
import com.example.ui.components.BeastBadge
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.components.MiniAnatomicalRegionBadge
import com.example.ui.components.resolveAnatomicalBadgeTarget
import com.example.ui.theme.AscensionGradients
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.three_d.Exercise3DMusclePalette

// =============================================================================
// ASCENSION 3.0 — HOME DASHBOARD TOP HALF
// A. Compact App Header (no unnecessary outer card)
// B. Active Workout Priority Resume Banner (rendered above Hero when active)
// C. Cinematic Character Hero (16:9 / golden-ratio stage, 3D-ready static fallback)
// D. Today's Workout — Primary Mission (mode selector + single dominant CTA)
// =============================================================================

@Composable
fun HomeCompactAppHeader(
    userName: String,
    todayIso: String,
    transformationDay: Int?,
    onOpenCustomize: () -> Unit,
    onOpenAllModules: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_compact_header"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "PROJECT BEAST MODE",
                    style = AscensionTextStyles.sectionKicker,
                    color = colors.spartanGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.border
                )
                Text(
                    text = DateUtils.friendlyDate(todayIso).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (transformationDay != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.spartanGold.copy(alpha = 0.14f))
                        .border(0.75.dp, colors.spartanGold.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "DAY $transformationDay",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.champagneGold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${DateUtils.greetingForHour()}, ${userName.ifBlank { "Athlete" }}",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenCustomize,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("customize_dashboard_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Customize Dashboard",
                        tint = colors.textMuted
                    )
                }
                IconButton(
                    onClick = onOpenAllModules,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("open_more_menu_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.GridView,
                        contentDescription = "All Modules",
                        tint = colors.champagneGold
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveWorkoutPriorityBanner(
    activeDraft: WorkoutSessionEntity,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMs by remember(activeDraft.id, activeDraft.startedAtMs, activeDraft.pausedAtMs, activeDraft.totalPausedMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(lifecycleOwner, activeDraft.id, activeDraft.pausedAtMs) {
        if (activeDraft.pausedAtMs != null) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                nowMs = System.currentTimeMillis()
                kotlinx.coroutines.delay(15_000L)
            }
        }
    }
    val isPaused = activeDraft.pausedAtMs != null
    val elapsedMinutes = remember(activeDraft, nowMs) {
        (TrainPresenters.computeLiveElapsedSeconds(activeDraft, nowMs) / 60L).toInt()
    }
    val accent = if (isPaused) colors.spartanGold else colors.lime
    val shape = MaterialTheme.shapes.large
    Surface(
        onClick = onResume,
        shape = shape,
        color = colors.cardElevated,
        border = BorderStroke(1.5.dp, accent),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_active_workout_priority_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BeastBadge(
                    text = if (isPaused) "SESSION PAUSED • ${activeDraft.mode}" else "SESSION LIVE • ${activeDraft.mode}",
                    color = accent
                )
                Text(
                    text = if (isPaused) "${elapsedMinutes}m • paused" else "${elapsedMinutes}m elapsed • autosaved",
                    style = AscensionTextStyles.monoTag,
                    color = colors.textMuted,
                    modifier = Modifier.testTag("home_active_workout_elapsed")
                )
            }
            Text(
                text = activeDraft.templateTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            AscensionPrimaryButton(
                text = if (isPaused) "Resume Paused Workout" else "Resume Workout",
                icon = Icons.Default.PlayCircleFilled,
                onClick = onResume,
                containerColor = accent,
                contentColor = Color(0xFF08090D),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_resume_workout_btn")
            )
        }
    }
}

/**
 * Cinematic Character Hero centerpiece synchronized with the user's real active rank via
 * [CharacterEvolutionAssetManifest].
 *
 * - Displays the exact same recognizable warrior identity as the Character Command Centre.
 * - Updates automatically when actual rank changes; locked previews in Command Centre never affect Home.
 * - Keeps the character's head, face, and upper armor cleanly framed and unobstructed on the right
 *   by anchoring HUD text and the Evolve action inside the left column.
 */
@Composable
fun CinematicCharacterHero(
    rankState: AscensionEngine.CharacterRankState,
    equippedTitle: String,
    phaseLabel: String,
    transformationDay: Int?,
    motivationLine: String?,
    gamificationEnabled: Boolean,
    onOpenEvolution: () -> Unit,
    modifier: Modifier = Modifier,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val graphics = AscensionTheme.graphics
    val shape = RoundedCornerShape(20.dp)

    val currentRankName = remember(rankState.currentRank.index, appearanceStyle) {
        AscensionEngine.rankDisplayName(rankState.currentRank.index, appearanceStyle)
    }
    val nextRankName = remember(rankState.nextRank?.index, appearanceStyle) {
        rankState.nextRank?.let { AscensionEngine.rankDisplayName(it.index, appearanceStyle) }
    }
    val renderPlan = remember(rankState.currentRank.index, graphics.quality, motion.reducedMotion, appearanceStyle) {
        CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = rankState.currentRank.index,
            graphicsQuality = graphics.quality,
            reducedMotion = motion.reducedMotion,
            appearanceStyle = appearanceStyle
        )
    }
    val stageAccent = Color(renderPlan.spec.accentHex)

    // Lifecycle-aware ambient lighting (pauses when backgrounded; OFF in reduced motion or Performance tier)
    val lifecycleOwner = LocalLifecycleOwner.current
    var isScreenResumed by remember { mutableStateOf(true) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            isScreenResumed = true
            try {
                kotlinx.coroutines.awaitCancellation()
            } finally {
                isScreenResumed = false
            }
        }
    }

    val animateAmbient = renderPlan.enableAmbientLighting && !motion.reducedMotion && isScreenResumed
    val ambientAlpha = if (animateAmbient) {
        val transition = rememberInfiniteTransition(label = "hero_ambient_aura")
        val pulse by transition.animateFloat(
            initialValue = 0.08f,
            targetValue = if (renderPlan.enableEnhancedAtmosphere) 0.24f else 0.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hero_gold_rim_alpha"
        )
        pulse
    } else {
        0.10f
    }

    val heroBackdrop = Color(0xFF08090D)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 204.dp)
            .clip(shape)
            .background(heroBackdrop)
            .border(
                BorderStroke(1.dp, AscensionGradients.metallicCardBorder(colors, stageAccent)),
                shape
            )
            .clickable(role = Role.Button, onClick = onOpenEvolution)
            .semantics {
                contentDescription = "Character Hero: Level ${rankState.currentRank.level} $currentRankName, $equippedTitle, ${rankState.totalXp} XP. Double tap to open Character Evolution."
            }
            .testTag("home_character_hero")
    ) {
        // 1. Active-Rank Character Portrait Stage (top-aligned on right so head & face are crystal clear)
        HeroCharacterVisualStage(
            drawableRes = renderPlan.displayDrawableRes,
            rankName = currentRankName,
            rankLevel = rankState.currentRank.level,
            stageAccent = stageAccent,
            ambientAlpha = ambientAlpha,
            crossfadeEnabled = renderPlan.enableAmbientLighting && !motion.reducedMotion,
            modifier = Modifier.matchParentSize()
        )

        // 2. Precision Left & Bottom Scrim — keeps right-side warrior face & armor unobstructed
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to heroBackdrop.copy(alpha = 0.96f),
                        0.46f to heroBackdrop.copy(alpha = 0.84f),
                        0.64f to heroBackdrop.copy(alpha = 0.24f),
                        0.76f to Color.Transparent,
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.66f to heroBackdrop.copy(alpha = 0.30f),
                        1.0f to heroBackdrop.copy(alpha = 0.94f)
                    )
                )
        )

        // 3. Integrated RPG Character HUD (anchored left; Evolve button positioned cleanly away from face!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(0.60f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (gamificationEnabled) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(onClick = onOpenEvolution)
                                .testTag("home_rank_emblem_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            CharacterRankEmblem(
                                rankIndex = rankState.currentRank.index,
                                accentColor = colors.lime,
                                goldColor = stageAccent,
                                size = 44.dp
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (gamificationEnabled) {
                                "LVL ${rankState.currentRank.level} • ${currentRankName.uppercase()}"
                            } else {
                                phaseLabel.uppercase()
                            },
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold,
                            maxLines = 2,
                            modifier = Modifier.testTag("home_hero_rank_label")
                        )
                        Text(
                            text = equippedTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF4F4F5),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.systemBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (transformationDay != null) {
                            Text(
                                text = "• Day $transformationDay",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE4E4E7)
                            )
                        }
                    }
                    if (!motivationLine.isNullOrBlank()) {
                        Text(
                            text = motivationLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE4E4E7),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Evolve CTA positioned cleanly in the left HUD column — never covers the warrior's face!
                Surface(
                    onClick = onOpenEvolution,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC0D1017),
                    border = BorderStroke(1.dp, stageAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("home_hero_evolve_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "EVOLVE CHARACTER",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = colors.champagneGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Bottom XP Progression Bar
            if (gamificationEnabled) {
                AscensionXpProgressBar(
                    currentXp = rankState.totalXp,
                    nextThresholdXp = rankState.nextThresholdXp,
                    progressFraction = rankState.progressFraction,
                    currentRankName = currentRankName,
                    nextRankName = nextRankName
                )
            }
        }
    }
}

/**
 * Active-rank character stage rendered on Home Dashboard via Coil asynchronous downsampling.
 * Uses the exact same active rank 3:4 portrait from [CharacterEvolutionAssetManifest], top-anchored
 * inside the right 46% lane so the warrior's face and armor remain clear and undistorted.
 */
@Composable
private fun HeroCharacterVisualStage(
    drawableRes: Int,
    rankName: String,
    rankLevel: Int,
    stageAccent: Color,
    ambientAlpha: Float,
    crossfadeEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val context = LocalContext.current
    val request = remember(context, drawableRes, crossfadeEnabled) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .crossfade(crossfadeEnabled)
            .size(540, 720)
            .memoryCacheKey("home_hero_rank_$drawableRes")
            .build()
    }

    Box(modifier = modifier.testTag("home_hero_artwork_res_$drawableRes")) {
        // Right-aligned portrait container preserving natural 3:4 proportions without stretching
        AsyncImage(
            model = request,
            contentDescription = "Active rank Level $rankLevel $rankName warrior 2D illustration",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.50f)
                .align(Alignment.TopEnd)
        )
        // Subtle rank-tinted studio rim aura behind the right portrait
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            stageAccent.copy(alpha = ambientAlpha * 0.85f),
                            colors.systemBlue.copy(alpha = ambientAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(760f, 120f),
                        radius = 440f
                    )
                )
        )
    }
}

@Composable
fun PrimaryMissionHeroCard(
    template: WorkoutTemplateEntity?,
    missionSummary: HomeMissionSummary,
    hasActiveDraft: Boolean,
    showRampUpBadge: Boolean,
    onStartWorkout: (WorkoutTemplateEntity, String) -> Unit,
    onResumeActiveWorkout: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenAllWorkouts: () -> Unit,
    modifier: Modifier = Modifier,
    topResumeBannerVisible: Boolean = false
) {
    val colors = AscensionTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val isTrainingDay = template != null && !template.isRestDay && !template.isOptionalCardio

    val modeKeys = listOf("BEAST", "BUSY", "SURVIVAL")
    var selectedModeIndex by remember { mutableIntStateOf(0) }
    val selectedMode = modeKeys[selectedModeIndex]
    val modeOptions = listOf(
        "Beast ${missionSummary.beastDurationMin}m",
        "Busy ${missionSummary.busyDurationMin}m",
        "15m"
    )

    val bgRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_mission_arena_bg_1796541586231)
            .crossfade(true)
            .size(960, 540)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardBg)
            .border(
                BorderStroke(
                    width = 1.dp,
                    brush = AscensionGradients.metallicCardBorder(
                        colors,
                        if (isTrainingDay) colors.spartanGold else colors.violet
                    )
                ),
                shape
            )
            .testTag("home_primary_mission_card")
    ) {
        // Subtle moody gym backdrop blended deep into obsidian
        AsyncImage(
            model = bgRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            alpha = 0.34f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to colors.cardBg.copy(alpha = 0.97f),
                        0.58f to colors.cardBg.copy(alpha = 0.88f),
                        1.0f to colors.cardBg.copy(alpha = 0.52f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mission kicker + Ramp-up / Duration telemetry
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isTrainingDay) "PRIMARY MISSION" else "RECOVERY DAY",
                        style = AscensionTextStyles.sectionKicker,
                        color = if (isTrainingDay) colors.spartanGold else colors.violet
                    )
                    if (showRampUpBadge && isTrainingDay) {
                        BeastBadge("W1–2 RAMP-UP", colors.systemBlue)
                    }
                }
                Text(
                    text = if (isTrainingDay && missionSummary.exerciseCount > 0) {
                        "${missionSummary.exerciseCount} ex • ~${missionSummary.durationForMode(selectedMode)}m"
                    } else {
                        "~${missionSummary.durationForMode(selectedMode)}m"
                    },
                    style = AscensionTextStyles.monoTag,
                    color = colors.champagneGold
                )
            }

            // Title & target muscle groups paired with an instant anatomical split badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTrainingDay) {
                    val activeTpl = template
                    val (badgeFront, badgeMuscles) = remember(activeTpl.title, missionSummary.targetMusclesLabel) {
                        resolveAnatomicalBadgeTarget("${activeTpl.title} ${missionSummary.targetMusclesLabel}")
                    }
                    MiniAnatomicalRegionBadge(
                        highlightedMuscles = badgeMuscles,
                        showFront = badgeFront,
                        highlightColor = Exercise3DMusclePalette.PrimaryAmber,
                        size = 58.dp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = template?.title ?: "Custom Training / Recovery",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = missionSummary.targetMusclesLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (missionSummary.topExerciseNames.isNotEmpty() && isTrainingDay) {
                        Text(
                            text = missionSummary.topExerciseNames.joinToString("  •  "),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.champagneGold.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isTrainingDay) {
                if (hasActiveDraft && topResumeBannerVisible) {
                    // Top Priority Banner already owns the dominant Resume Workout CTA; avoid duplicate CTA
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, colors.lime.copy(alpha = 0.40f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_mission_active_session_note")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE SESSION IN PROGRESS",
                                    style = AscensionTextStyles.sectionKicker,
                                    color = colors.lime
                                )
                                Text(
                                    text = "Use the top banner or open the live workout log.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            AscensionSecondaryButton(
                                text = "Open Log",
                                onClick = onResumeActiveWorkout,
                                borderColor = colors.lime.copy(alpha = 0.55f),
                                contentColor = colors.lime,
                                modifier = Modifier.testTag("start_today_workout_btn")
                            )
                        }
                    }
                } else {
                    // Clean segmented mode selector
                    AscensionSegmentedControl(
                        options = modeOptions,
                        selectedIndex = selectedModeIndex,
                        onSelect = { selectedModeIndex = it },
                        modifier = Modifier.testTag("home_mission_mode_selector")
                    )

                    // ONE dominant primary action
                    if (hasActiveDraft) {
                        AscensionPrimaryButton(
                            text = "Resume Active Workout",
                            icon = Icons.Default.PlayArrow,
                            onClick = onResumeActiveWorkout,
                            containerColor = colors.lime,
                            contentColor = Color(0xFF08090D),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_today_workout_btn")
                        )
                    } else {
                        val ctaLabel = when (selectedMode) {
                            "BUSY" -> "Start Busy Session (30m)"
                            "SURVIVAL" -> "Start Survival Session (15m)"
                            else -> "Start Beast Mission"
                        }
                        AscensionPrimaryButton(
                            text = ctaLabel,
                            icon = Icons.Default.FitnessCenter,
                            onClick = { onStartWorkout(template, selectedMode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_today_workout_btn")
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AscensionPrimaryButton(
                        text = if (template?.isOptionalCardio == true) "Log Cardio / Mobility" else "Log Rest & Recovery",
                        icon = Icons.Default.SelfImprovement,
                        onClick = onOpenRecovery,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("start_today_workout_btn")
                    )
                    AscensionSecondaryButton(
                        text = "Programs",
                        onClick = onOpenAllWorkouts,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }
    }
}
