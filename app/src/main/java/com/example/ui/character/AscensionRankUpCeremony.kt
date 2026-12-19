package com.example.ui.character

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.AscensionEngine
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.BeastBadge
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.components.EdgeToEdgeFullscreenDialog
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.BeastThemeCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Choreography stages for [AscensionRankUpCeremony].
 * Total cinematic sequence runs ~3.0 seconds and can be skipped immediately at any instant.
 */
enum class RankUpCeremonyStage {
    AWAKENING,
    RANK_REVEAL,
    CHARACTER_EVOLUTION,
    REWARDS,
    COMPLETED
}

/**
 * Reusable Cinematic Rank-Up Ceremony replacing the plain rank-up AlertDialog.
 *
 * Honors:
 * - Immediate Skip at millisecond 0 (no mandatory waiting period).
 * - Reduced Motion: bypasses sequence animations and lands directly on COMPLETED confirmation.
 * - Performance Mode: static 2D artwork transition, zero continuous particles or ambient glow.
 * - Balanced Mode: smooth artwork crossfade + subtle lighting pulse.
 * - Ultra Mode: enhanced rank-tinted lighting + controlled lifecycle-aware floating motes.
 * - Strictly read-only: NEVER awards XP, unlocks themes/titles, or mutates persistence.
 */
@Composable
fun AscensionRankUpCeremony(
    event: RankUpTransitionEvent,
    onInspectEvolution: () -> Unit,
    onContinue: () -> Unit
) {
    val colors = AscensionTheme.colors
    val motion = AscensionTheme.motion
    val graphics = AscensionTheme.graphics
    val context = LocalContext.current

    val isStaticMode = motion.reducedMotion || graphics.quality == AscensionGraphicsQuality.PERFORMANCE
    val isUltraMode = !motion.reducedMotion && graphics.quality == AscensionGraphicsQuality.ULTRA

    val style = event.appearanceStyle
    val prevRankDisplayName = remember(event.previousRank.index, style) {
        AscensionEngine.rankDisplayName(event.previousRank.index, style)
    }
    val newRankDisplayName = remember(event.newRank.index, style) {
        AscensionEngine.rankDisplayName(event.newRank.index, style)
    }
    val prevPlan = remember(event.previousRank.index, graphics.quality, motion.reducedMotion, style) {
        CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = event.previousRank.index,
            graphicsQuality = graphics.quality,
            reducedMotion = motion.reducedMotion,
            appearanceStyle = style
        )
    }
    val newPlan = remember(event.newRank.index, graphics.quality, motion.reducedMotion, style) {
        CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = event.newRank.index,
            graphicsQuality = graphics.quality,
            reducedMotion = motion.reducedMotion,
            appearanceStyle = style
        )
    }
    val rankAccent = Color(newPlan.spec.accentHex)

    var stage by remember(event.eventId, motion.reducedMotion, graphics.quality) {
        mutableStateOf(
            if (isStaticMode) RankUpCeremonyStage.COMPLETED else RankUpCeremonyStage.AWAKENING
        )
    }

    // Lifecycle-aware pause for Ultra particles & ambient aura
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

    // Choreographed ~3.0s sequence (cancels immediately if user taps Skip)
    LaunchedEffect(event.eventId, isStaticMode) {
        if (isStaticMode) {
            stage = RankUpCeremonyStage.COMPLETED
            return@LaunchedEffect
        }
        stage = RankUpCeremonyStage.AWAKENING
        delay(550L)
        if (stage == RankUpCeremonyStage.COMPLETED) return@LaunchedEffect
        stage = RankUpCeremonyStage.RANK_REVEAL
        delay(750L)
        if (stage == RankUpCeremonyStage.COMPLETED) return@LaunchedEffect
        stage = RankUpCeremonyStage.CHARACTER_EVOLUTION
        delay(950L)
        if (stage == RankUpCeremonyStage.COMPLETED) return@LaunchedEffect
        stage = RankUpCeremonyStage.REWARDS
        delay(650L)
        if (stage != RankUpCeremonyStage.COMPLETED) {
            stage = RankUpCeremonyStage.COMPLETED
        }
    }

    val showNewArtwork = stage.ordinal >= RankUpCeremonyStage.CHARACTER_EVOLUTION.ordinal
    val showRewards = stage.ordinal >= RankUpCeremonyStage.REWARDS.ordinal
    val showRankReveal = stage.ordinal >= RankUpCeremonyStage.RANK_REVEAL.ordinal

    val emblemScale by animateFloatAsState(
        targetValue = if (showRankReveal) 1f else 0.72f,
        animationSpec = if (isStaticMode) tween(0) else tween(450),
        label = "ceremony_emblem_scale"
    )

    val ambientAlpha = if (!isStaticMode && isResumed) {
        val transition = rememberInfiniteTransition(label = "ceremony_ambient")
        val value by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = if (isUltraMode) 0.34f else 0.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ceremony_glow"
        )
        value
    } else {
        0.10f
    }

    val particlePhase = if (isUltraMode && isResumed) {
        val transition = rememberInfiniteTransition(label = "ceremony_ultra_motes")
        val drift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ceremony_motes_drift"
        )
        drift
    } else {
        0f
    }

    val unlockedThemeOptions = remember(event.newlyUnlockedThemeIds) {
        BeastThemeCatalog.filter { it.id in event.newlyUnlockedThemeIds }
    }

    EdgeToEdgeFullscreenDialog(
        onDismissRequest = onContinue,
        dismissOnBackPress = true,
        dismissOnClickOutside = false
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF06070B))
                .testTag("ascension_rankup_ceremony")
        ) {
            // Atmospheric obsidian backdrop with rank-tinted light shafts (OFF in Performance/ReducedMotion)
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (!isStaticMode) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                rankAccent.copy(alpha = ambientAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.28f),
                            radius = size.width * 0.85f
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.width * 0.85f
                    )
                }
                if (isUltraMode && isResumed) {
                    for (i in 0 until 14) {
                        val x = ((i * 0.17f + 0.06f) % 0.88f + 0.06f) * size.width
                        val progress = (particlePhase + i * 0.09f) % 1f
                        val y = size.height * (0.90f - progress * 0.78f)
                        val sway = sin(progress * 2f * PI + i).toFloat() * 12.dp.toPx()
                        val alpha = sin(progress * PI).toFloat().coerceIn(0f, 1f) * 0.55f
                        drawCircle(
                            color = rankAccent.copy(alpha = alpha),
                            radius = (1.8f + (i % 3) * 0.75f).dp.toPx(),
                            center = Offset(x + sway, y)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Bar: Preview badge (if preview) + Immediate Skip CTA (48dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (event.isPreviewOnly) {
                        BeastBadge("PREVIEW ONLY • NO XP MODIFIED", colors.systemBlue)
                    } else {
                        BeastBadge("RANK ASCENSION", rankAccent)
                    }

                    if (stage != RankUpCeremonyStage.COMPLETED) {
                        TextButton(
                            onClick = { stage = RankUpCeremonyStage.COMPLETED },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("rankup_skip_btn")
                        ) {
                            Text(
                                text = "Skip",
                                color = colors.champagneGold,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Skip rank-up animation",
                                tint = colors.champagneGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.height(48.dp))
                    }
                }

                // Sequence A & B: Emblem Reveal + Rank Transition Header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = emblemScale
                            scaleY = emblemScale
                        }
                    ) {
                        CharacterRankEmblem(
                            rankIndex = event.newRank.index,
                            accentColor = colors.lime,
                            goldColor = rankAccent,
                            size = 76.dp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LVL ${event.previousRank.level} ${prevRankDisplayName.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF94A3B8)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "evolved to",
                            tint = rankAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "LVL ${event.newRank.level} ${newRankDisplayName.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = rankAccent
                        )
                    }

                    Text(
                        text = newRankDisplayName.uppercase(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF4F4F5),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("rankup_new_rank_name")
                    )

                    Text(
                        text = buildString {
                            if (event.isPreviewOnly) {
                                append("REQUIRES ${event.totalXp} XP • PREVIEW ONLY")
                                if (event.isMultiRankJump) {
                                    append("  •  +${event.crossedRanks.size} RANKS PREVIEW")
                                }
                            } else {
                                append("${event.totalXp} LIFETIME XP")
                                if (event.isMultiRankJump) {
                                    append("  •  +${event.crossedRanks.size} RANKS ASCENDED")
                                }
                            }
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.champagneGold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("rankup_xp_summary")
                    )
                }

                // Sequence C: Character Evolution Artwork Crossfade (2D Illustration, never fake 3D rig)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(310.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0A0C12))
                        .border(1.25.dp, rankAccent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .testTag("rankup_artwork_stage")
                ) {
                    val targetDrawable = if (showNewArtwork) {
                        newPlan.displayDrawableRes
                    } else {
                        prevPlan.displayDrawableRes
                    }
                    Crossfade(
                        targetState = targetDrawable,
                        animationSpec = if (isStaticMode) tween(0) else tween(650),
                        label = "rankup_art_crossfade",
                        modifier = Modifier.fillMaxSize()
                    ) { drawableRes ->
                        val request = remember(context, drawableRes, isStaticMode) {
                            ImageRequest.Builder(context)
                                .data(drawableRes)
                                .size(672, 900)
                                .crossfade(!isStaticMode)
                                .memoryCacheKey("char_ceremony_$drawableRes")
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = if (showNewArtwork) {
                                "New rank $newRankDisplayName 2D character illustration"
                            } else {
                                "Previous rank $prevRankDisplayName 2D character illustration"
                            },
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bottom gradient caption distinguishing cosmetic artwork evolution
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.45f to Color(0xCC06070B),
                                    1.0f to Color(0xF506070B)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    !showNewArtwork -> "AWAKENING NEXT STAGE…"
                                    event.isPreviewOnly -> "CHARACTER APPEARANCE PREVIEW • 2D ILLUSTRATION"
                                    else -> "COSMETIC ARTWORK EVOLVED • 2D ILLUSTRATION"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = rankAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("rankup_artwork_caption")
                            )
                            Text(
                                text = newPlan.spec.equipmentTierLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF4F4F5),
                                maxLines = 2
                            )
                        }
                    }
                }

                // Sequence D: Actual Newly Unlocked Rewards (Titles & Themes only — clearly separated from cosmetic art)
                AnimatedVisibility(
                    visible = showRewards,
                    enter = fadeIn(animationSpec = if (isStaticMode) tween(0) else tween(380))
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardBg,
                        border = BorderStroke(1.dp, rankAccent.copy(alpha = 0.40f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rankup_rewards_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (event.isPreviewOnly) "PREVIEW REWARDS" else "UNLOCKED REWARDS",
                                style = AscensionTextStyles.sectionKicker,
                                color = colors.champagneGold,
                                modifier = Modifier.testTag("rankup_rewards_header")
                            )

                            if (event.isMultiRankJump) {
                                Text(
                                    text = if (event.isPreviewOnly) {
                                        "Previewed ranks: ${event.crossedRanks.joinToString(" → ") { AscensionEngine.rankDisplayName(it.index, style) }}"
                                    } else {
                                        "Ranks achieved: ${event.crossedRanks.joinToString(" → ") { AscensionEngine.rankDisplayName(it.index, style) }}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.systemBlue
                                )
                            }

                            if (event.newlyUnlockedTitles.isNotEmpty()) {
                                event.newlyUnlockedTitles.forEachIndexed { idx, title ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.WorkspacePremium,
                                            contentDescription = null,
                                            tint = colors.lime,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (event.isPreviewOnly) "Unlockable Title Preview" else "Equipable Title Earned",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textMuted,
                                                modifier = if (idx == 0) Modifier.testTag("rankup_title_reward_label") else Modifier
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                        }
                                        BeastBadge(if (event.isPreviewOnly) "PREVIEW" else "TITLE", colors.lime)
                                    }
                                }
                            }

                            if (unlockedThemeOptions.isNotEmpty()) {
                                unlockedThemeOptions.forEachIndexed { idx, theme ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(theme.previewAccent)
                                                .border(1.5.dp, theme.previewSecondary, CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (event.isPreviewOnly) "Unlockable Theme Preview" else "Equipable Accent Theme Unlocked",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textMuted,
                                                modifier = if (idx == 0) Modifier.testTag("rankup_theme_reward_label") else Modifier
                                            )
                                            Text(
                                                text = theme.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Palette,
                                            contentDescription = null,
                                            tint = colors.champagneGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.border)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.systemBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (event.isPreviewOnly) {
                                        "Character Appearance Preview — This appearance becomes active when the rank is earned through verified XP."
                                    } else {
                                        "Rank portrait updated on Character Command Centre & Home Hero (cosmetic visual progression, separate from Loadout titles & themes)."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    modifier = Modifier.testTag("rankup_portrait_notice")
                                )
                            }
                        }
                    }
                }

                // Sequence E: Completion Actions (always immediately accessible once completed or skipped)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AscensionPrimaryButton(
                        text = if (event.isPreviewOnly) "Finish Preview" else "Continue",
                        icon = Icons.Default.CheckCircle,
                        onClick = onContinue,
                        containerColor = colors.spartanGold,
                        contentColor = Color(0xFF08090D),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rankup_continue_btn")
                    )
                    if (!event.isPreviewOnly) {
                        AscensionSecondaryButton(
                            text = "Inspect Evolution",
                            onClick = onInspectEvolution,
                            borderColor = rankAccent.copy(alpha = 0.60f),
                            contentColor = colors.champagneGold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rankup_inspect_btn")
                        )
                    }
                }
            }
        }
    }
}
