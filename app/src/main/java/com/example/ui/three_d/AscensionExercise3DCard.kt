package com.example.ui.three_d

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.LocalAscensionGraphicsConfig

/**
 * Reusable Ascension 3D Exercise Demonstration Card (Phase 4.1).
 *
 * - Performance Mode bypasses native Filament JNI initialization completely.
 * - Full-screen transitions synchronously release the inline native session via
 *   [Ascension3DSessionCoordinator] before launching [FullscreenExercise3DDialog].
 * - Removes technical joint/triangle telemetry from normal user UI (kept in Ascension3D logs).
 * - Uses neutral obsidian studio background and non-truncating responsive muscle labels.
 */
@Composable
fun AscensionExercise3DCard(
    exerciseId: String,
    exerciseName: String,
    primaryMuscle: String,
    secondaryMuscles: String,
    equipment: String,
    techniqueCues: String,
    modifier: Modifier = Modifier,
    viewportHeight: Dp = 248.dp,
    compactControls: Boolean = false,
    commonMistakes: String = "",
    safetyNotes: String = "",
    trainerCue: String? = null,
    onGraphicsQualityChange: ((AscensionGraphicsQuality) -> Unit)? = null,
    showFullscreenButton: Boolean = true
) {
    val context = LocalContext.current
    val graphicsConfig = LocalAscensionGraphicsConfig.current
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    val abnormalExitDetected by Ascension3DCrashGuard.abnormalExitDetected.collectAsStateWithLifecycle()
    LaunchedEffect(context) { AscensionGraphicsPreferences.ensureLoaded(context) }
    val anatomicalProfile by AscensionGraphicsPreferences.anatomicalProfile.collectAsStateWithLifecycle()

    val spec = remember(exerciseId) { Exercise3DAssetManifest.specFor(exerciseId) }
    val thumbResId = remember(exerciseId) { Exercise3DAssetManifest.thumbnailResIdFor(exerciseId) }

    // Performance Mode MUST bypass native Filament JNI capability initialization entirely
    val capability = remember(context, graphicsConfig.quality, spec) {
        if (spec == null || graphicsConfig.quality == AscensionGraphicsQuality.PERFORMANCE) {
            FilamentCapabilityResult(isSupported = false, reason = "Performance Mode bypasses native 3D renderer")
        } else {
            FilamentCapabilityChecker.checkSupport(context)
        }
    }

    var retryNonce by remember(exerciseId) { mutableIntStateOf(0) }
    var renderState by remember(exerciseId, graphicsConfig.quality, capability.isSupported, retryNonce) {
        mutableStateOf(
            resolveInitialViewerState(
                exerciseId = exerciseId,
                graphicsQuality = graphicsConfig.quality,
                deviceSupported = capability.isSupported,
                unsupportedReason = capability.reason
            )
        )
    }

    var isPlaying by remember(exerciseId, graphicsConfig.reducedMotion) {
        mutableStateOf(!graphicsConfig.reducedMotion)
    }
    var playbackSpeed by remember(exerciseId) { mutableStateOf(PlaybackSpeed.NORMAL) }
    var highlightMode by remember(exerciseId) { mutableStateOf(MuscleHighlightMode.PRIMARY_AND_SECONDARY) }
    var cameraState by remember(exerciseId) {
        mutableStateOf(
            OrbitCameraState().withPreset(spec?.defaultCameraPreset ?: CameraPreset.THREE_QUARTER)
        )
    }
    var replayNonce by remember(exerciseId) { mutableIntStateOf(0) }
    var showFullscreen by remember(exerciseId) { mutableStateOf(false) }

    val canHostLiveViewport = spec != null &&
        graphicsConfig.quality != AscensionGraphicsQuality.PERFORMANCE &&
        capability.isSupported &&
        renderState !is ViewerRenderState.UnsupportedDevice &&
        renderState !is ViewerRenderState.Error

    val statusBadgeText = when (renderState) {
        is ViewerRenderState.Ready -> "INTERACTIVE 3D PREVIEW"
        is ViewerRenderState.Loading -> "LOADING 3D PREVIEW"
        is ViewerRenderState.PerformanceStaticMode -> "PERFORMANCE MODE • STATIC"
        is ViewerRenderState.MissingAsset -> "NO 3D MODEL • STATIC GUIDE"
        is ViewerRenderState.UnsupportedDevice -> "STATIC PREVIEW • DEVICE"
        is ViewerRenderState.Error -> "STATIC PREVIEW • FALLBACK"
    }
    val statusBadgeColor = when (renderState) {
        is ViewerRenderState.Ready -> Exercise3DMusclePalette.PrimaryAmber
        is ViewerRenderState.Loading -> Exercise3DMusclePalette.SecondaryBlue
        is ViewerRenderState.PerformanceStaticMode -> colors.spartanGold
        else -> cs.onSurfaceVariant
    }

    AscensionSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("exercise_3d_card_$exerciseId"),
        accentColor = if (renderState is ViewerRenderState.Ready) Exercise3DMusclePalette.PrimaryAmber else null
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Optional recovery banner if previous process terminated abnormally during 3D rendering
            if (abnormalExitDetected && spec != null) {
                Surface(
                    color = colors.spartanGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("3d_abnormal_exit_notice")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "A previous 3D session ended unexpectedly. Your workout data is safe.",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (onGraphicsQualityChange != null && graphicsConfig.quality != AscensionGraphicsQuality.PERFORMANCE) {
                                TextButton(
                                    onClick = {
                                        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("switch_perf_recovery")
                                        onGraphicsQualityChange(AscensionGraphicsQuality.PERFORMANCE)
                                        Ascension3DCrashGuard.dismissAbnormalExitNotice()
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Switch to Performance Mode")
                                }
                            }
                            TextButton(
                                onClick = { Ascension3DCrashGuard.dismissAbnormalExitNotice() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            // Clean Header Strip (no technical joint/triangle counts in user UI)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (spec != null) Icons.Default.ViewInAr else Icons.Default.FitnessCenter,
                        contentDescription = null,
                        tint = statusBadgeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusBadgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("exercise_3d_status_$exerciseId")
                    )
                }

                if (showFullscreenButton && spec != null) {
                    IconButton(
                        onClick = {
                            // Synchronously release inline Filament session BEFORE launching Full-Screen
                            Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("enter_fullscreen_$exerciseId")
                            showFullscreen = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("3d_fullscreen_btn_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Open $exerciseName full-screen 3D viewer",
                            tint = Exercise3DMusclePalette.PrimaryAmber
                        )
                    }
                }
            }

            // Neutral Obsidian Studio Viewport Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0E1015),
                                Color(0xFF161A22),
                                Color(0xFF0C0E13)
                            )
                        )
                    )
                    .border(1.dp, cs.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            ) {
                if (canHostLiveViewport && !showFullscreen) {
                    key(exerciseId, retryNonce) {
                        FilamentExerciseViewport(
                            spec = spec,
                            graphicsQuality = graphicsConfig.quality,
                            cameraState = cameraState,
                            onCameraStateChange = { cameraState = it },
                            isPlaying = isPlaying,
                            playbackSpeed = playbackSpeed,
                            highlightMode = highlightMode,
                            replayNonce = replayNonce,
                            onRenderStateChange = { renderState = it },
                            sessionScopeTag = "inline",
                            anatomicalProfile = anatomicalProfile,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("filament_viewport_$exerciseId")
                        )
                    }

                    if (renderState is ViewerRenderState.Loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xB80E1015)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Exercise3DMusclePalette.PrimaryAmber,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Preparing 3D Preview...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xDC0E1015))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = Exercise3DMusclePalette.PrimaryAmber, label = "Primary: $primaryMuscle")
                        if (secondaryMuscles.isNotBlank() && highlightMode == MuscleHighlightMode.PRIMARY_AND_SECONDARY) {
                            LegendDot(
                                color = Exercise3DMusclePalette.SecondaryBlue,
                                label = "Secondary: ${secondaryMuscles.substringBefore(",")}"
                            )
                        }
                    }

                    Text(
                        text = "Drag to orbit • Pinch to zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD4D8E1),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xB80E1015))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                } else if (showFullscreen && spec != null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Viewing in Full Screen...",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                } else {
                    ExerciseStaticFallbackContent(
                        exerciseName = exerciseName,
                        primaryMuscle = primaryMuscle,
                        secondaryMuscles = secondaryMuscles,
                        equipment = equipment,
                        techniqueCues = techniqueCues,
                        renderState = renderState,
                        thumbnailResId = thumbResId,
                        onRetry = if (renderState is ViewerRenderState.Error && spec != null) {
                            { retryNonce++ }
                        } else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("exercise_3d_fallback_$exerciseId")
                    )
                }
            }

            // Interactive 3D Controls
            if (canHostLiveViewport) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { isPlaying = !isPlaying },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("3d_play_pause_btn_$exerciseId")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause 3D demonstration" else "Play 3D demonstration",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlaying) "Pause" else "Play", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            replayNonce++
                            isPlaying = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("3d_replay_btn_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Replay 3D demonstration",
                            modifier = Modifier.size(16.dp)
                        )
                        if (!compactControls) {
                            Spacer(Modifier.width(4.dp))
                            Text("Replay", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = { playbackSpeed = playbackSpeed.next() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("3d_speed_btn_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "Playback speed ${playbackSpeed.label}",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(playbackSpeed.label, style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = { highlightMode = highlightMode.next() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("3d_highlight_btn_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Muscle highlight mode ${highlightMode.label}",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(highlightMode.label, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraPreset.entries.forEach { preset ->
                        val selected = cameraState.activePreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = { cameraState = cameraState.withPreset(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("3d_cam_${preset.name.lowercase()}_$exerciseId")
                        )
                    }
                    IconButton(
                        onClick = { cameraState = cameraState.withDelta(deltaYawDeg = -25f, deltaPitchDeg = 0f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("3d_rotate_left_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                            contentDescription = "Rotate 3D model left",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { cameraState = cameraState.withDelta(deltaYawDeg = 25f, deltaPitchDeg = 0f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("3d_rotate_right_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = "Rotate 3D model right",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            cameraState = OrbitCameraState().withPreset(spec.defaultCameraPreset)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("3d_cam_reset_$exerciseId")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Reset 3D camera",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (!spec.techniqueValidated || !spec.deviceRenderedVerified) {
                    Text(
                        text = "Procedural 3D guide • Intended muscle involvement • Visual & device review pending",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showFullscreen && spec != null) {
        FullscreenExercise3DDialog(
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            primaryMuscle = primaryMuscle,
            secondaryMuscles = secondaryMuscles,
            equipment = equipment,
            techniqueCues = techniqueCues,
            commonMistakes = commonMistakes,
            safetyNotes = safetyNotes,
            trainerCue = trainerCue,
            onGraphicsQualityChange = onGraphicsQualityChange,
            onDismiss = {
                Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("exit_fullscreen_$exerciseId")
                showFullscreen = false
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFF1F5F9)
        )
    }
}

@Composable
private fun ExerciseStaticFallbackContent(
    exerciseName: String,
    primaryMuscle: String,
    secondaryMuscles: String,
    equipment: String,
    techniqueCues: String,
    renderState: ViewerRenderState,
    thumbnailResId: Int?,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val fallbackHeadline = when (renderState) {
        is ViewerRenderState.PerformanceStaticMode ->
            "Performance Mode — static preview for maximum battery & logging speed."
        is ViewerRenderState.MissingAsset ->
            "Static Exercise Guide — interactive 3D preview not yet bundled."
        is ViewerRenderState.UnsupportedDevice ->
            "Static Exercise Guide — ${renderState.reason}."
        is ViewerRenderState.Error ->
            "3D preview paused (${renderState.message}). Workout logging remains unaffected."
        else -> "Static Exercise Guide"
    }

    Column(
        modifier = modifier
            .padding(12.dp)
            .semantics { contentDescription = "$exerciseName static demonstration fallback" },
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (thumbnailResId != null) {
                Image(
                    painter = painterResource(id = thumbnailResId),
                    contentDescription = "$exerciseName static 3D model preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(104.dp)
                        .height(66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.14f))
                        .border(1.dp, Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessibilityNew,
                        contentDescription = null,
                        tint = Exercise3DMusclePalette.PrimaryAmber,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = exerciseName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Text(
                    text = fallbackHeadline,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }

        // Responsive full-width muscle & equipment labels (never truncates "Lateral Delts")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Exercise3DMusclePalette.PrimaryAmber)
                )
                Text(
                    text = "Primary: $primaryMuscle",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Exercise3DMusclePalette.PrimaryAmber
                )
            }
            if (secondaryMuscles.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Exercise3DMusclePalette.SecondaryBlue)
                    )
                    Text(
                        text = "Secondary: $secondaryMuscles",
                        style = MaterialTheme.typography.labelSmall,
                        color = Exercise3DMusclePalette.SecondaryBlue
                    )
                }
            }
            Text(
                text = "Equipment: $equipment",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (techniqueCues.isNotBlank()) {
                Text(
                    text = techniqueCues,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("3d_retry_btn")
                ) {
                    Text("Retry 3D")
                }
            }
        }
    }
}
