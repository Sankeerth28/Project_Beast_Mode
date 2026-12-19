package com.example.ui.character

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.AscensionEngine
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionXpProgressBar
import com.example.ui.components.BeastBadge
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// =============================================================================
// PHASE 5 STAGE B — CHARACTER COMMAND CENTRE PRESENTATION COMPONENTS
// =============================================================================
// - CharacterHeroStage: Edge-to-edge obsidian portrait stage using Coil async
//   downsampling, crossfades across all 10 ranks, graphics-tier lighting & Ultra
//   particles, prominent Return to Active Rank action, and zero text clipping.
// - CharacterAttributeRadarCanvas: Larger, high-contrast 6-axis hexagonal radar
//   driven strictly by real Room-logged AscensionEngine attribute calculations.
// - CharacterInspectionDialog: Full-viewport artwork inspection with pinch-to-zoom,
//   pan, accessible +/-/Reset zoom controls (never fake 360° rotation), and a
//   compact expandable Artwork & Details disclosure panel.
// =============================================================================

@Composable
fun CharacterHeroStage(
    playerName: String,
    transformationDay: Int?,
    phaseLabel: String,
    rankState: AscensionEngine.CharacterRankState,
    previewRankIndex: Int?,
    equippedTitle: String,
    renderPlan: CharacterStageRenderPlan,
    onInspectCharacter: () -> Unit,
    onEditThresholds: () -> Unit,
    onClearPreview: () -> Unit,
    modifier: Modifier = Modifier,
    stageHeight: Dp = 456.dp,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val context = LocalContext.current
    val displayedRankIndex = previewRankIndex ?: rankState.currentRank.index
    val displayedRankSpec = AscensionEngine.defaultRankSpecs.getOrElse(displayedRankIndex) { rankState.currentRank }
    val displayedRankName = AscensionEngine.rankDisplayName(displayedRankSpec.index, appearanceStyle)
    val displayedRankTitle = AscensionEngine.rankDisplayTitle(displayedRankSpec.index, appearanceStyle)
    val currentRankName = AscensionEngine.rankDisplayName(rankState.currentRank.index, appearanceStyle)
    val nextRankName = rankState.nextRank?.let { AscensionEngine.rankDisplayName(it.index, appearanceStyle) }
    val isPreviewingOther = previewRankIndex != null && previewRankIndex != rankState.currentRank.index
    val isPreviewingLocked = isPreviewingOther && displayedRankIndex > rankState.currentRank.index
    val stageAccent = Color(renderPlan.spec.accentHex)

    // Lifecycle-aware ambient lighting (pauses when backgrounded; OFF in Performance or Reduced Motion)
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            isResumed = true
            try {
                kotlinx.coroutines.awaitCancellation()
            } finally {
                isResumed = false
            }
        }
    }

    val animateAmbient = renderPlan.enableAmbientLighting && !motion.reducedMotion && isResumed
    val animateUltraParticles = renderPlan.enableEnhancedAtmosphere && !motion.reducedMotion && isResumed

    val ambientPhase = if (animateAmbient) {
        val transition = rememberInfiniteTransition(label = "character_stage_ambient")
        val pulse by transition.animateFloat(
            initialValue = 0.08f,
            targetValue = if (animateUltraParticles) 0.28f else 0.20f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "stage_rim_pulse"
        )
        pulse
    } else {
        0.10f
    }

    val particlePhase = if (animateUltraParticles) {
        val transition = rememberInfiniteTransition(label = "character_stage_ultra_motes")
        val drift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ultra_motes_drift"
        )
        drift
    } else {
        0f
    }

    // Subtle bounded touch-drag depth shift (±16px) — OFF in Performance Mode / Reduced Motion
    var targetShiftX by remember { mutableFloatStateOf(0f) }
    val animatedShiftX by animateFloatAsState(
        targetValue = if (renderPlan.enableInteractiveShift && !motion.reducedMotion) targetShiftX else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "character_shift_x"
    )

    val stageBackdrop = Color(0xFF08090D)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .background(stageBackdrop)
            .then(
                if (renderPlan.enableInteractiveShift && !motion.reducedMotion) {
                    Modifier.pointerInput(renderPlan.spec.stageCode) {
                        detectDragGestures(
                            onDragEnd = { targetShiftX = 0f },
                            onDragCancel = { targetShiftX = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            targetShiftX = (targetShiftX + dragAmount.x * 0.12f).coerceIn(-16f, 16f)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag("character_command_hero_stage")
    ) {
        // Layer 1: Asynchronously downsampled character artwork with crossfade across all 10 ranks
        Crossfade(
            targetState = renderPlan.displayDrawableRes,
            animationSpec = if (renderPlan.enableAmbientLighting && !motion.reducedMotion) {
                tween(durationMillis = 340)
            } else {
                tween(durationMillis = 0)
            },
            label = "character_rank_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { drawableRes ->
            val imageRequest = remember(context, drawableRes, renderPlan.enableAmbientLighting, motion.reducedMotion) {
                ImageRequest.Builder(context)
                    .data(drawableRes)
                    .size(672, 900)
                    .crossfade(renderPlan.enableAmbientLighting && !motion.reducedMotion)
                    .memoryCacheKey("char_hero_$drawableRes")
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = "Level ${displayedRankSpec.level} $displayedRankName character illustration",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = animatedShiftX
                        scaleX = if (renderPlan.enableInteractiveShift && !motion.reducedMotion) 1.03f else 1.0f
                        scaleY = if (renderPlan.enableInteractiveShift && !motion.reducedMotion) 1.03f else 1.0f
                    }
            )
        }

        // Layer 2: Rank-tinted studio rim lighting & optional Ultra-tier floating atmosphere motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stageAccent.copy(alpha = ambientPhase),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.84f, size.height * 0.14f),
                    radius = size.width * 0.72f
                ),
                center = Offset(size.width * 0.84f, size.height * 0.14f),
                radius = size.width * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.systemBlue.copy(alpha = ambientPhase * 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.36f),
                    radius = size.width * 0.54f
                ),
                center = Offset(size.width * 0.14f, size.height * 0.36f),
                radius = size.width * 0.54f
            )

            if (animateUltraParticles) {
                // Restrained, deterministic floating celestial motes in Ultra mode only
                for (i in 0 until 10) {
                    val baseX = ((i * 0.19f + 0.08f) % 0.86f + 0.07f) * size.width
                    val progress = (particlePhase + i * 0.11f) % 1f
                    val y = size.height * (0.82f - progress * 0.58f)
                    val sway = sin(progress * 2f * PI + i).toFloat() * 10.dp.toPx()
                    val alpha = sin(progress * PI).toFloat().coerceIn(0f, 1f) * 0.48f
                    drawCircle(
                        color = stageAccent.copy(alpha = alpha),
                        radius = (1.6f + (i % 3) * 0.7f).dp.toPx(),
                        center = Offset(baseX + sway, y)
                    )
                }
            }
        }

        // Layer 3: Edge-to-edge obsidian vignette framing (clear face & armor, WCAG AA HUD scrim)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to stageBackdrop.copy(alpha = 0.80f),
                        0.6f to stageBackdrop.copy(alpha = 0.28f),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.56f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.34f to stageBackdrop.copy(alpha = 0.56f),
                        0.70f to stageBackdrop.copy(alpha = 0.90f),
                        1.0f to stageBackdrop.copy(alpha = 0.99f)
                    )
                )
        )

        // Layer 4: Top Optical Command Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = playerName.ifBlank { "ATHLETE" }.uppercase(),
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (transformationDay != null) {
                            Text(
                                text = "• DAY $transformationDay",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.systemBlue
                            )
                        }
                    }
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD4D8E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onInspectCharacter,
                        shape = CircleShape,
                        color = Color(0xB808090D),
                        border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.48f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("character_inspect_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = "Inspect character artwork and details",
                                tint = colors.champagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onEditThresholds,
                        shape = CircleShape,
                        color = Color(0xB808090D),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("edit_rank_thresholds_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Edit 10 rank XP thresholds",
                                tint = Color(0xFFE4E4E7),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Concise, non-intrusive 2D art indicator (top-left only — keeps face & head completely unobstructed)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xB808090D),
                border = BorderStroke(
                    0.75.dp,
                    if (renderPlan.isFallbackPilotArtwork) colors.systemBlue.copy(alpha = 0.55f)
                    else stageAccent.copy(alpha = 0.42f)
                ),
                modifier = Modifier
                    .semantics(mergeDescendants = true) {}
                    .testTag("character_asset_disclosure_badge")
            ) {
                Text(
                    text = renderPlan.disclosureBadgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (renderPlan.isFallbackPilotArtwork) colors.systemBlue else colors.champagneGold,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Layer 5: Lower Optical Identity & XP Progression Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isPreviewingOther) {
                val requiredXp = rankState.thresholds.getOrElse(displayedRankIndex) { displayedRankSpec.defaultXp }
                val xpGap = (requiredXp - rankState.totalXp).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isPreviewingLocked) Color(0xE00C1829) else Color(0xE018150D),
                    border = BorderStroke(
                        1.dp,
                        if (isPreviewingLocked) colors.systemBlue.copy(alpha = 0.65f) else colors.spartanGold.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locked_rank_preview_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = if (isPreviewingLocked) colors.systemBlue else colors.champagneGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPreviewingLocked) {
                                "LOCKED PREVIEW · Requires $requiredXp XP ($xpGap XP away)"
                            } else {
                                "PREVIEWING EARNED RANK · Level ${displayedRankSpec.level} $displayedRankName"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF4F4F5),
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Surface(
                            onClick = onClearPreview,
                            shape = RoundedCornerShape(8.dp),
                            color = colors.spartanGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("clear_rank_preview_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = colors.champagneGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Return to Active Rank",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.champagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CharacterRankEmblem(
                    rankIndex = displayedRankSpec.index,
                    accentColor = if (isPreviewingLocked) colors.systemBlue else colors.lime,
                    goldColor = if (isPreviewingLocked) Color(0xFF94A3B8) else colors.spartanGold,
                    size = 56.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPreviewingLocked) {
                                "PREVIEW · LEVEL ${displayedRankSpec.level}"
                            } else {
                                "LEVEL ${displayedRankSpec.level}"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPreviewingLocked) colors.systemBlue else colors.champagneGold
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.border
                        )
                        Text(
                            text = if (isPreviewingOther) displayedRankTitle else equippedTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPreviewingLocked) Color(0xFFD4D8E1) else colors.lime,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = displayedRankName.uppercase(),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color(0xFFF4F4F5),
                        maxLines = 2,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("character_stage_rank_name")
                    )
                    Text(
                        text = "Cosmetic Tier: ${renderPlan.spec.equipmentTierLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD4D8E1),
                        maxLines = 2,
                        modifier = Modifier.testTag("character_stage_equipment_tier")
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (isPreviewingOther) {
                        val reqXp = rankState.thresholds.getOrElse(displayedRankIndex) { displayedRankSpec.defaultXp }
                        Text(
                            text = "$reqXp",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isPreviewingLocked) colors.systemBlue else colors.champagneGold,
                            modifier = Modifier.testTag("character_preview_threshold_xp")
                        )
                        Text(
                            text = "REQUIRED XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA)
                        )
                    } else {
                        Text(
                            text = "${rankState.totalXp}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.champagneGold,
                            modifier = Modifier.testTag("character_total_xp_value")
                        )
                        Text(
                            text = "LIFETIME XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA)
                        )
                    }
                }
            }

            if (isPreviewingOther) {
                // Strictly separated Active Player Status strip so previewed rank is NEVER confused with earned progress
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC0D1017),
                    border = BorderStroke(0.75.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_active_progress_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOUR ACTIVE RANK",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Lvl ${rankState.currentRank.level} $currentRankName · ",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.champagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${rankState.totalXp}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.champagneGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("character_total_xp_value")
                                )
                                Text(
                                    text = " XP",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.champagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (rankState.nextRank != null && nextRankName != null) {
                            Text(
                                text = "${rankState.xpNeededForNext} XP to $nextRankName",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.lime,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                AscensionXpProgressBar(
                    currentXp = rankState.totalXp,
                    nextThresholdXp = rankState.nextThresholdXp,
                    progressFraction = rankState.progressFraction,
                    currentRankName = currentRankName,
                    nextRankName = nextRankName,
                    modifier = Modifier.testTag("character_xp_progress_bar")
                )

                Text(
                    text = if (rankState.nextRank != null && nextRankName != null) {
                        "${rankState.xpNeededForNext} XP to $nextRankName (Lvl ${rankState.nextRank.level})"
                    } else {
                        "Maximum Rank Reached — $currentRankName"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 2
                )
            }
        }
    }
}

/**
 * Pure-Compose 6-axis hexagonal radar chart visualizing real [AscensionEngine.CharacterAttribute] values.
 * Refined in Stage B for larger footprint and stronger WCAG AA grid/spoke/label contrast.
 */
@Composable
fun CharacterAttributeRadarCanvas(
    attributes: List<AscensionEngine.CharacterAttribute>,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val ordered = remember(attributes) { attributes.take(6) }
    val animatedFractions = ordered.map { attr ->
        animateFloatAsState(
            targetValue = (attr.score / 100f).coerceIn(0.08f, 1f),
            animationSpec = motion.progressTween(),
            label = "radar_${attr.key}"
        ).value
    }

    val summaryDesc = remember(ordered) {
        ordered.joinToString(", ") { "${it.label} ${it.score} out of 100" }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(276.dp)
            .semantics { contentDescription = "Character attribute radar: $summaryDesc" }
            .testTag("character_attribute_radar"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(204.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = minOf(size.width, size.height) * 0.46f
            val axes = 6

            // Subtle dark slate interior backing so guide rings stand out crisply
            val outerHex = Path().apply {
                for (i in 0 until axes) {
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    val x = cx + (cos(angle) * maxR).toFloat()
                    val y = cy + (sin(angle) * maxR).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(
                path = outerHex,
                color = Color(0xFF0B101B).copy(alpha = 0.72f)
            )

            // High-contrast concentric hexagonal guide rings (25%, 50%, 75%, 100%)
            for (step in 1..4) {
                val ringR = maxR * (step / 4f)
                val ringPath = Path().apply {
                    for (i in 0 until axes) {
                        val angle = (-90.0 + i * 60.0) * PI / 180.0
                        val x = cx + (cos(angle) * ringR).toFloat()
                        val y = cy + (sin(angle) * ringR).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(
                    path = ringPath,
                    color = if (step == 4) {
                        colors.spartanGold.copy(alpha = 0.70f)
                    } else {
                        Color(0xFF64748B).copy(alpha = 0.62f)
                    },
                    style = Stroke(width = if (step == 4) 1.8.dp.toPx() else 1.15.dp.toPx())
                )
            }

            // Crisp axis spokes
            for (i in 0 until axes) {
                val angle = (-90.0 + i * 60.0) * PI / 180.0
                drawLine(
                    color = Color(0xFF64748B).copy(alpha = 0.58f),
                    start = Offset(cx, cy),
                    end = Offset(
                        cx + (cos(angle) * maxR).toFloat(),
                        cy + (sin(angle) * maxR).toFloat()
                    ),
                    strokeWidth = 1.05.dp.toPx()
                )
            }

            // Filled real-attribute polygon
            if (animatedFractions.size == axes) {
                val dataPath = Path().apply {
                    for (i in 0 until axes) {
                        val angle = (-90.0 + i * 60.0) * PI / 180.0
                        val r = maxR * animatedFractions[i]
                        val x = cx + (cos(angle) * r).toFloat()
                        val y = cy + (sin(angle) * r).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(
                    path = dataPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.systemBlue.copy(alpha = 0.44f),
                            colors.spartanGold.copy(alpha = 0.28f)
                        ),
                        center = Offset(cx, cy),
                        radius = maxR
                    )
                )
                drawPath(
                    path = dataPath,
                    color = colors.champagneGold,
                    style = Stroke(width = 2.4.dp.toPx())
                )

                // Luminous vertex markers
                for (i in 0 until axes) {
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    val r = maxR * animatedFractions[i]
                    val pt = Offset(cx + (cos(angle) * r).toFloat(), cy + (sin(angle) * r).toFloat())
                    drawCircle(color = colors.background, radius = 4.8.dp.toPx(), center = pt)
                    drawCircle(color = colors.champagneGold, radius = 3.2.dp.toPx(), center = pt)
                }
            }
        }

        // High-contrast axis badges cleanly framing the larger hexagon
        if (ordered.size == 6) {
            RadarAxisBadge(ordered[0].label, ordered[0].score, Modifier.align(Alignment.TopCenter))
            RadarAxisBadge(ordered[1].label, ordered[1].score, Modifier.align(Alignment.TopEnd).padding(top = 46.dp))
            RadarAxisBadge(ordered[2].label, ordered[2].score, Modifier.align(Alignment.BottomEnd).padding(bottom = 46.dp))
            RadarAxisBadge(ordered[3].label, ordered[3].score, Modifier.align(Alignment.BottomCenter))
            RadarAxisBadge(ordered[4].label, ordered[4].score, Modifier.align(Alignment.BottomStart).padding(bottom = 46.dp))
            RadarAxisBadge("Finance", ordered[5].score, Modifier.align(Alignment.TopStart).padding(top = 46.dp))
        }
    }
}

@Composable
private fun RadarAxisBadge(
    label: String,
    score: Int,
    modifier: Modifier = Modifier
) {
    val colors = AscensionTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary.copy(alpha = 0.86f),
            maxLines = 1
        )
        Text(
            text = if (score > 0) "$score" else "—",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (score > 0) colors.champagneGold else colors.textMuted
        )
    }
}

/**
 * Full-screen character artwork inspection modal:
 * - Full-body 3:4 artwork dominates the viewport cleanly.
 * - Pinch-to-zoom + pan PLUS accessible +/-/Reset zoom buttons (never fake 360° rotation).
 * - Compact expandable "Artwork & Details" disclosure panel keeping honest 2D metadata
 *   and cosmetic disclaimers accessible without cluttering the visual showcase.
 */
@Composable
fun CharacterInspectionDialog(
    rankSpec: AscensionEngine.CharacterRankSpec,
    renderPlan: CharacterStageRenderPlan,
    onDismiss: () -> Unit,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
) {
    val colors = AscensionTheme.colors
    val graphics = AscensionTheme.graphics
    val context = LocalContext.current
    val localizedRankName = remember(rankSpec.index, appearanceStyle) {
        AscensionEngine.rankDisplayName(rankSpec.index, appearanceStyle)
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var detailsExpanded by remember { mutableStateOf(false) }

    val imageRequest = remember(context, renderPlan.displayDrawableRes) {
        ImageRequest.Builder(context)
            .data(renderPlan.displayDrawableRes)
            .size(896, 1200)
            .memoryCacheKey("char_inspect_${renderPlan.displayDrawableRes}")
            .build()
    }

    fun applyZoom(next: Float) {
        val clamped = next.coerceIn(1f, 2.5f)
        scale = clamped
        if (clamped <= 1.02f) {
            offsetX = 0f
            offsetY = 0f
        } else {
            val maxOffset = (clamped - 1f) * 280f
            offsetX = offsetX.coerceIn(-maxOffset, maxOffset)
            offsetY = offsetY.coerceIn(-maxOffset, maxOffset)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF08090D),
            modifier = Modifier
                .fillMaxSize()
                .testTag("character_inspection_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Minimal Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("character_inspect_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close character inspection",
                            tint = Color(0xFFF4F4F5)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "LVL ${rankSpec.level} • ${localizedRankName.uppercase()}",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                        Text(
                            text = renderPlan.spec.equipmentTierLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD4D8E1),
                            maxLines = 2
                        )
                    }
                    IconButton(
                        onClick = { applyZoom(1f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("character_inspect_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset zoom and pan",
                            tint = colors.champagneGold
                        )
                    }
                }

                // Dominant 3:4 Full-Figure Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0B0D13))
                        .border(
                            1.dp,
                            Color(renderPlan.spec.accentHex).copy(alpha = 0.50f),
                            RoundedCornerShape(20.dp)
                        )
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 2.5f)
                                scale = nextScale
                                if (nextScale <= 1.02f) {
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    val maxOffset = (nextScale - 1f) * 280f
                                    offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                    offsetY = (offsetY + pan.y).coerceIn(-maxOffset, maxOffset)
                                }
                            }
                        }
                ) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = "Full-figure Level ${rankSpec.level} $localizedRankName 2D character illustration",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )

                    // Concise honest 2D art badge top-left
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xBD08090D),
                        border = BorderStroke(0.75.dp, colors.spartanGold.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "2D ILLUSTRATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.champagneGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Accessible Zoom Controls Bar (48dp touch targets; zero fake 360° rotation!)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardBg,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { applyZoom(scale - 0.35f) },
                                enabled = scale > 1.01f,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("character_inspect_zoom_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Zoom out character illustration",
                                    tint = if (scale > 1.01f) colors.champagneGold else colors.textMuted
                                )
                            }
                            Text(
                                text = "${((scale * 10f).roundToInt() / 10f)}x",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.testTag("character_inspect_zoom_value")
                            )
                            IconButton(
                                onClick = { applyZoom(scale + 0.35f) },
                                enabled = scale < 2.49f,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("character_inspect_zoom_in_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Zoom in character illustration",
                                    tint = if (scale < 2.49f) colors.champagneGold else colors.textMuted
                                )
                            }
                        }

                        TextButton(
                            onClick = { applyZoom(1f) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Reset View", color = colors.systemBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Compact Expandable Artwork & Technical Info Panel (replaces cluttered static block)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardBg,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("character_inspect_info_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = colors.systemBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Artwork & Asset Details",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "${renderPlan.resolvedPresentationType.shortBadge} • ${renderPlan.spec.imageWidthPx}×${renderPlan.spec.imageHeightPx}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (detailsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (detailsExpanded) "Collapse artwork details" else "Expand artwork details",
                                tint = colors.textMuted
                            )
                        }

                        AnimatedVisibility(visible = detailsExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                                    .testTag("character_inspect_info_body"),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = colors.border)
                                Text(
                                    text = renderPlan.resolvedPresentationType.fullClassification,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = renderPlan.spec.visualProgressionNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                                val sizeKb = (renderPlan.spec.fileSizeBytes / 1024L).coerceAtLeast(1L)
                                Text(
                                    text = "File: ${renderPlan.spec.assetFileName ?: "Fallback"} (${sizeKb} KB) • Graphics: ${graphics.quality.label} • Native 3D Renderer: Inactive",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = "Source: ${renderPlan.spec.assetSource}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = "License: ${renderPlan.spec.assetLicense}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                HorizontalDivider(color = colors.border)
                                Text(
                                    text = "Cosmetic progression is motivational RPG artwork only and does not predict real physical appearance or body composition.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }

                AscensionSecondaryButton(
                    text = "Return to Command Centre",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
