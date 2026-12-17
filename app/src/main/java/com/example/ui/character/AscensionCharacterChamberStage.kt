package com.example.ui.character

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.ui.components.AscensionXpProgressBar
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.components.EdgeToEdgeFullscreenDialog
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.three_d.FilamentCapabilityChecker
import com.example.ui.three_d.OrbitCameraState

/**
 * Phase 7A — Interactive Living 3D Ascension Character Chamber.
 *
 * Replaces the static 2D portrait hero with a real-time rigged & animated 3D Filament character
 * (3 paths: God Ascension, Goddess Ascension, Neutral Warrior; 21-joint rig; 11 modular
 * equipment nodes across all 10 ranks; 9 skeletal animation clips; 360° orbit + zoom + reset).
 *
 * Strictly preserves:
 * - Instant 1-tap toggle to all 30 bundled 2D Studio Portrait illustrations (`CharacterHeroStage`).
 * - Automatic zero-crash fallback to 2D portrait in Performance Mode, Reduced Motion, or if
 *   OpenGL ES 3.0 / Filament surface initialization is unsupported (e.g. JVM Robolectric).
 * - All existing HUD testTags for backward compatibility.
 */
@Composable
fun AscensionCharacterChamberStage(
    playerName: String,
    transformationDay: Int?,
    phaseLabel: String,
    rankState: AscensionEngine.CharacterRankState,
    previewRankIndex: Int?,
    equippedTitle: String,
    renderPlan: CharacterStageRenderPlan,
    cosmeticLoadout: CharacterCosmeticLoadout,
    activeReactionClip: Character3DAnimationClip?,
    onClearReactionClip: () -> Unit,
    onRenderModeChange: (CharacterChamberRenderMode) -> Unit,
    onInspectCharacter: () -> Unit,
    onEditThresholds: () -> Unit,
    onClearPreview: () -> Unit,
    modifier: Modifier = Modifier,
    stageHeight: Dp = 472.dp,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION,
    onToggleHelmet: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = AscensionTheme.colors
    val graphics = AscensionTheme.graphics
    val motion = AscensionTheme.motion

    val displayedRankIndex = previewRankIndex ?: rankState.currentRank.index
    val preferredMode = remember(cosmeticLoadout.renderModeKey) {
        CharacterChamberRenderMode.fromKey(cosmeticLoadout.renderModeKey)
    }
    val deviceSupportsFilament = remember(context) {
        runCatching { FilamentCapabilityChecker.checkSupport(context).isSupported }.getOrDefault(false)
    }
    val hasApproved3D = remember(appearanceStyle, displayedRankIndex) {
        Character3DAssetManifest.hasApprovedProfessional3DAsset(appearanceStyle, displayedRankIndex)
    }
    var explicitLegacy3DOptIn by remember(appearanceStyle, displayedRankIndex) { mutableStateOf(false) }
    var gpuFallbackTriggered by remember(appearanceStyle, displayedRankIndex, preferredMode) {
        mutableStateOf(!deviceSupportsFilament)
    }

    val useLive3D = Character3DAssetManifest.shouldRenderLive3D(
        preferredMode = preferredMode,
        graphicsQuality = graphics.quality,
        reducedMotion = motion.reducedMotion,
        gpuFallbackTriggered = gpuFallbackTriggered,
        appearanceStyle = appearanceStyle,
        explicitLegacy3DOptIn = explicitLegacy3DOptIn,
        rankIndex = displayedRankIndex
    )

    if (!useLive3D) {
        // Preserved 30-artwork 2D Portrait Studio Stage + non-intrusive 3D toggle pill
        Box(modifier = modifier.fillMaxWidth()) {
            CharacterHeroStage(
                playerName = playerName,
                transformationDay = transformationDay,
                phaseLabel = phaseLabel,
                rankState = rankState,
                previewRankIndex = previewRankIndex,
                equippedTitle = equippedTitle,
                renderPlan = renderPlan,
                onInspectCharacter = onInspectCharacter,
                onEditThresholds = onEditThresholds,
                onClearPreview = onClearPreview,
                stageHeight = stageHeight,
                appearanceStyle = appearanceStyle
            )
            if (deviceSupportsFilament && !motion.reducedMotion && hasApproved3D) {
                Surface(
                    onClick = {
                        gpuFallbackTriggered = false
                        onRenderModeChange(CharacterChamberRenderMode.LIVE_3D_CHAMBER)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xD90B111C),
                    border = BorderStroke(1.dp, colors.lime.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 66.dp, end = 16.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("switch_to_3d_chamber_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ViewInAr,
                            contentDescription = "Switch to interactive 3D Character Chamber",
                            tint = colors.lime,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "3D Chamber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.lime
                        )
                    }
                }
            }
        }
        return
    }

    val displayedRankSpec = AscensionEngine.defaultRankSpecs.getOrElse(displayedRankIndex) { rankState.currentRank }
    val displayedRankName = AscensionEngine.rankDisplayName(displayedRankSpec.index, appearanceStyle)
    val displayedRankTitle = AscensionEngine.rankDisplayTitle(displayedRankSpec.index, appearanceStyle)
    val currentRankName = AscensionEngine.rankDisplayName(rankState.currentRank.index, appearanceStyle)
    val nextRankName = rankState.nextRank?.let { AscensionEngine.rankDisplayName(it.index, appearanceStyle) }
    val isPreviewingOther = previewRankIndex != null && previewRankIndex != rankState.currentRank.index
    val isPreviewingLocked = isPreviewingOther && displayedRankIndex > rankState.currentRank.index

    val pathSpec = remember(appearanceStyle, displayedRankIndex) {
        Character3DAssetManifest.specForCharacter(appearanceStyle, displayedRankIndex)
    }
    val visualAppearance = remember(displayedRankIndex, appearanceStyle, cosmeticLoadout) {
        Character3DAssetManifest.resolveVisualAppearance(
            rankIndex = displayedRankIndex,
            appearanceStyle = appearanceStyle,
            loadout = cosmeticLoadout
        )
    }

    val idleClip = remember(cosmeticLoadout.idleClipName) {
        val parsed = Character3DAnimationClip.fromClipName(cosmeticLoadout.idleClipName)
        if (parsed.isLooping) parsed else Character3DAnimationClip.IDLE_BREATHING
    }
    var selectedClip by remember(idleClip) { mutableStateOf(idleClip) }
    var clipReplayNonce by remember { mutableIntStateOf(0) }
    var activeFocusPreset by remember { mutableStateOf(CharacterCameraFocusPreset.FULL_BODY) }
    var cameraState by remember { mutableStateOf(AscensionCharacterFilamentSession.DEFAULT_CHARACTER_CAMERA) }
    var renderState by remember(pathSpec.assetPath) { mutableStateOf<Character3DRenderState>(Character3DRenderState.Loading) }

    fun applyFocusPreset(preset: CharacterCameraFocusPreset) {
        activeFocusPreset = preset
        cameraState = OrbitCameraState(
            yawDeg = preset.yawDeg,
            pitchDeg = preset.pitchDeg,
            distance = preset.distance,
            activePreset = null
        )
    }

    LaunchedEffect(activeReactionClip) {
        if (activeReactionClip != null) {
            selectedClip = activeReactionClip
            clipReplayNonce++
        }
    }

    val stageBackdrop = Color(0xFF06070B)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .background(stageBackdrop)
            .testTag("character_command_hero_stage")
    ) {
        // Layer 1: Real-time Filament 3D Character Viewport (drag 360° orbit + pinch zoom)
        FilamentCharacterViewport(
            spec = pathSpec,
            visualAppearance = visualAppearance,
            activeClip = selectedClip,
            idleReturnClip = idleClip,
            clipReplayNonce = clipReplayNonce,
            graphicsQuality = graphics.quality,
            cameraState = cameraState,
            cameraTargetY = activeFocusPreset.targetY,
            onCameraStateChange = { cameraState = it },
            onOneShotClipCompleted = {
                selectedClip = idleClip
                onClearReactionClip()
            },
            onRenderStateChange = { nextState ->
                renderState = nextState
                if (nextState is Character3DRenderState.Fallback2D) {
                    gpuFallbackTriggered = true
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("character_3d_viewport")
        )

        if (renderState is Character3DRenderState.Loading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = colors.spartanGold,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Layer 2: Obsidian Sanctuary architectural depth & warm-gold floor haze scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to stageBackdrop.copy(alpha = 0.86f),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.46f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to Color(0x28291E10),
                        0.62f to stageBackdrop.copy(alpha = 0.78f),
                        1.0f to stageBackdrop.copy(alpha = 0.98f)
                    )
                )
        )

        // Layer 3: Top Chamber Command Bar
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
                        onClick = { applyFocusPreset(CharacterCameraFocusPreset.FULL_BODY) },
                        shape = CircleShape,
                        color = Color(0xB808090D),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("character_3d_reset_camera_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset 3D camera orbit",
                                tint = Color(0xFFE4E4E7),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onInspectCharacter,
                        shape = CircleShape,
                        color = Color(0xB808090D),
                        border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("character_inspect_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = "Open fullscreen 3D Character Chamber",
                                tint = colors.champagneGold,
                                modifier = Modifier.size(18.dp)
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
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Game-First Chamber Badge + Helmet ON/OFF + 2D Art Toggle (Zero Developer Debug Clutter!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xC808090D),
                    border = BorderStroke(0.75.dp, colors.spartanGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("character_asset_disclosure_badge")
                ) {
                    Text(
                        text = "ASCENSION CHAMBER • ${displayedRankName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.champagneGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(0.001f))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pathSpec.helmetToggleSupported) {
                        val helmetOn = cosmeticLoadout.helmetEnabled
                        Surface(
                            onClick = { onToggleHelmet(!helmetOn) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (helmetOn) colors.spartanGold.copy(alpha = 0.24f) else Color(0xC808090D),
                            border = BorderStroke(
                                0.75.dp,
                                if (helmetOn) colors.spartanGold else colors.border.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("character_helmet_toggle_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Toggle Corinthian helmet visibility",
                                    tint = if (helmetOn) colors.champagneGold else Color(0xFFD4D8E1),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (helmetOn) "Helmet On" else "Helmet Off",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (helmetOn) colors.champagneGold else Color(0xFFD4D8E1),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onRenderModeChange(CharacterChamberRenderMode.PORTRAIT_2D) },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xC808090D),
                        border = BorderStroke(0.75.dp, colors.spartanGold.copy(alpha = 0.50f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("switch_to_2d_portrait_btn")
                    ) {
                        Text(
                            text = "2D Portrait",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.champagneGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Quick Camera Inspection Presets (Full / Face / Armour / Back)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CharacterCameraFocusPreset.entries.forEach { preset ->
                    val isCurrent = activeFocusPreset == preset
                    Surface(
                        onClick = { applyFocusPreset(preset) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCurrent) colors.spartanGold.copy(alpha = 0.24f) else Color(0xA60B0F17),
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) colors.spartanGold else colors.border.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("character_cam_preset_${preset.id}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCurrent) colors.champagneGold else Color(0xFFD4D8E1),
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Layer 4: Lower Interactive Pose Strip + Identity & XP Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Interactive Skeletal Animation & Reaction Strip (All 9 clips exposed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("character_3d_pose_strip"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Character3DAnimationClip.entries.forEach { clip ->
                    val isSelected = selectedClip == clip
                    Surface(
                        onClick = {
                            selectedClip = clip
                            clipReplayNonce++
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) colors.spartanGold.copy(alpha = 0.24f) else Color(0xB80B0F17),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.spartanGold else colors.border.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("character_pose_${clip.clipName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = colors.champagneGold,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = clip.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) colors.champagneGold else Color(0xFFD4D8E1),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isPreviewingOther) {
                val requiredXp = rankState.thresholds.getOrElse(displayedRankIndex) { displayedRankSpec.defaultXp }
                val xpGap = (requiredXp - rankState.totalXp).coerceAtLeast(0)
                Surface(
                    shape = RoundedCornerShape(10.dp),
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
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                "LOCKED PREVIEW · $requiredXp XP ($xpGap XP away)"
                            } else {
                                "PREVIEWING LVL ${displayedRankSpec.level} $displayedRankName"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF4F4F5),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            onClick = onClearPreview,
                            shape = RoundedCornerShape(8.dp),
                            color = colors.spartanGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.78f)),
                            modifier = Modifier.testTag("clear_rank_preview_btn")
                        ) {
                            Text(
                                text = "Return",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.champagneGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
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
                    size = 50.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LEVEL ${displayedRankSpec.level}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPreviewingLocked) colors.systemBlue else colors.champagneGold
                        )
                        Text("•", style = MaterialTheme.typography.labelSmall, color = colors.border)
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
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFF4F4F5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("character_stage_rank_name")
                    )
                    Text(
                        text = "${visualAppearance.armourTierLabel} · ${selectedClip.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD4D8E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("character_stage_equipment_tier")
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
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

            if (!isPreviewingOther) {
                AscensionXpProgressBar(
                    currentXp = rankState.totalXp,
                    nextThresholdXp = rankState.nextThresholdXp,
                    progressFraction = rankState.progressFraction,
                    currentRankName = currentRankName,
                    nextRankName = nextRankName,
                    modifier = Modifier.testTag("character_xp_progress_bar")
                )
            }
        }
    }
}

/**
 * Fullscreen Interactive 3D Character Chamber Inspection Dialog with live equipment breakdown,
 * 360° orbit camera, and animation clip replay (gracefully falls back to 2D Inspection Dialog if 3D is off).
 */
@Composable
fun FullscreenCharacter3DChamberDialog(
    rankSpec: AscensionEngine.CharacterRankSpec,
    renderPlan: CharacterStageRenderPlan,
    cosmeticLoadout: CharacterCosmeticLoadout,
    appearanceStyle: AscensionEngine.CharacterAppearanceStyle,
    onDismiss: () -> Unit,
    onToggleHelmet: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = AscensionTheme.colors
    val graphics = AscensionTheme.graphics
    val motion = AscensionTheme.motion
    val supports3D = remember(context) {
        runCatching { FilamentCapabilityChecker.checkSupport(context).isSupported }.getOrDefault(false)
    }
    val hasApproved3D = remember(appearanceStyle, rankSpec.index) {
        Character3DAssetManifest.hasApprovedProfessional3DAsset(appearanceStyle, rankSpec.index)
    }
    var fallback2D by remember(appearanceStyle, rankSpec.index, supports3D, motion.reducedMotion) {
        mutableStateOf(!supports3D || motion.reducedMotion || !hasApproved3D)
    }

    if (fallback2D) {
        CharacterInspectionDialog(
            rankSpec = rankSpec,
            renderPlan = renderPlan,
            onDismiss = onDismiss,
            appearanceStyle = appearanceStyle
        )
        return
    }

    val pathSpec = remember(appearanceStyle, rankSpec.index) {
        Character3DAssetManifest.specForCharacter(appearanceStyle, rankSpec.index)
    }
    val visualAppearance = remember(rankSpec.index, appearanceStyle, cosmeticLoadout) {
        Character3DAssetManifest.resolveVisualAppearance(rankSpec.index, appearanceStyle, cosmeticLoadout)
    }
    val localizedRankName = remember(rankSpec.index, appearanceStyle) {
        AscensionEngine.rankDisplayName(rankSpec.index, appearanceStyle)
    }
    var activeClip by remember { mutableStateOf(Character3DAnimationClip.IDLE_HEROIC_SHIFT) }
    var replayNonce by remember { mutableIntStateOf(0) }
    var activeFocusPreset by remember { mutableStateOf(CharacterCameraFocusPreset.FULL_BODY) }
    var cameraState by remember { mutableStateOf(AscensionCharacterFilamentSession.DEFAULT_CHARACTER_CAMERA) }
    var showDevDiagnostics by remember { mutableStateOf(false) }

    fun applyFocusPreset(preset: CharacterCameraFocusPreset) {
        activeFocusPreset = preset
        cameraState = OrbitCameraState(
            yawDeg = preset.yawDeg,
            pitchDeg = preset.pitchDeg,
            distance = preset.distance,
            activePreset = null
        )
    }

    EdgeToEdgeFullscreenDialog(
        onDismissRequest = onDismiss,
        dismissOnBackPress = true,
        dismissOnClickOutside = false
    ) {
        Surface(
            color = Color(0xFF08090D),
            modifier = Modifier
                .fillMaxSize()
                .testTag("character_3d_fullscreen_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                            contentDescription = "Close fullscreen 3D Chamber",
                            tint = Color(0xFFF4F4F5)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ASCENSION CHAMBER • LVL ${rankSpec.level} ${localizedRankName.uppercase()}",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                        Text(
                            text = "Drag to Orbit · Pinch to Zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD4D8E1)
                        )
                    }
                    IconButton(
                        onClick = { applyFocusPreset(CharacterCameraFocusPreset.FULL_BODY) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset 3D camera",
                            tint = colors.champagneGold
                        )
                    }
                }

                // Camera inspection focus presets + Helmet ON/OFF customization
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pathSpec.helmetToggleSupported) {
                        val helmetOn = cosmeticLoadout.helmetEnabled
                        FilterChip(
                            selected = helmetOn,
                            onClick = { onToggleHelmet(!helmetOn) },
                            label = { Text(if (helmetOn) "Helmet On" else "Helmet Off") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Toggle Corinthian helmet visibility",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("fullscreen_helmet_toggle_btn")
                        )
                    }
                    CharacterCameraFocusPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = activeFocusPreset == preset,
                            onClick = { applyFocusPreset(preset) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("fullscreen_cam_preset_${preset.id}")
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0B0D13))
                        .border(1.dp, colors.spartanGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                ) {
                    FilamentCharacterViewport(
                        spec = pathSpec,
                        visualAppearance = visualAppearance,
                        activeClip = activeClip,
                        idleReturnClip = Character3DAnimationClip.IDLE_HEROIC_SHIFT,
                        clipReplayNonce = replayNonce,
                        graphicsQuality = graphics.quality,
                        cameraState = cameraState,
                        cameraTargetY = activeFocusPreset.targetY,
                        onCameraStateChange = { cameraState = it },
                        onOneShotClipCompleted = { activeClip = Character3DAnimationClip.IDLE_HEROIC_SHIFT },
                        onRenderStateChange = { state ->
                            if (state is Character3DRenderState.Fallback2D) fallback2D = true
                        },
                        sessionScopeTag = "character_chamber_fullscreen",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Interactive Warrior Stances & Celebrations
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Character3DAnimationClip.entries.forEach { clip ->
                        FilterChip(
                            selected = activeClip == clip,
                            onClick = {
                                activeClip = clip
                                replayNonce++
                            },
                            label = { Text(clip.shortLabel) }
                        )
                    }
                }

                // Game-First Equipped Armour Showcase
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF10131C),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = colors.champagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = visualAppearance.armourTierLabel.uppercase(),
                                style = AscensionTextStyles.sectionKicker,
                                color = colors.champagneGold
                            )
                        }
                        visualAppearance.equipmentSummary.forEach { item ->
                            Text(
                                text = "• $item",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE4E4E7)
                            )
                        }
                    }
                }

                // Optional Collapsed Developer 3D Diagnostics Panel (Hidden by Default!)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0C0E14),
                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDevDiagnostics = !showDevDiagnostics }
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("character_dev_diagnostics_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Developer 3D Diagnostics",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted
                                )
                            }
                            Icon(
                                imageVector = if (showDevDiagnostics) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showDevDiagnostics) "Collapse diagnostics" else "Expand diagnostics",
                                tint = colors.textMuted
                            )
                        }

                        if (showDevDiagnostics) {
                            HorizontalDivider(color = colors.border.copy(alpha = 0.45f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                                    .testTag("character_dev_diagnostics_panel"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Asset: ${pathSpec.assetPath}" +
                                        (pathSpec.sanctuaryAssetPath?.let { " + $it" } ?: ""),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD4D8E1)
                                )
                                Text(
                                    text = "Mesh: ${pathSpec.triangleCount} triangles · ${pathSpec.jointCount} joints · ${pathSpec.clipCount} clips · Helmet ${if (visualAppearance.helmetEnabled) "ON" else "OFF"}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = "PBR Maps: ${pathSpec.embeddedTextureCount} embedded PNGs · ${(pathSpec.fileSizeBytes / 1024)} KiB · Google Filament 1.56.0 (PCF Shadows)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = if (pathSpec.isMastercraftC4) {
                                        "Status: Stage C4 Single-Character Experimental Integration (Level 3 Warrior · Remaining 29 configurations kept on preserved 2D portraits)"
                                    } else {
                                        "Status: Unupgraded path (2D studio portrait presented by default)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.systemBlue
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
