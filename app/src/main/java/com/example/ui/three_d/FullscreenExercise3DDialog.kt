package com.example.ui.three_d

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.LocalAscensionGraphicsConfig

/**
 * Full-Screen Interactive 3D Exercise Viewer Dialog (Ascension 3.0 Phase 4.1).
 *
 * - Synchronously releases its Filament session before dismissing via [Ascension3DSessionCoordinator].
 * - Performance Mode completely bypasses native Filament JNI initialization.
 * - Uses neutral obsidian studio framing, accessible controls, and clean non-technical chrome.
 */
@Composable
fun FullscreenExercise3DDialog(
    exerciseId: String,
    exerciseName: String,
    primaryMuscle: String,
    secondaryMuscles: String,
    equipment: String,
    techniqueCues: String,
    commonMistakes: String = "",
    safetyNotes: String = "",
    trainerCue: String? = null,
    onGraphicsQualityChange: ((AscensionGraphicsQuality) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val graphicsConfig = LocalAscensionGraphicsConfig.current
    val cs = MaterialTheme.colorScheme
    val colors = AscensionTheme.colors
    LaunchedEffect(context) { AscensionGraphicsPreferences.ensureLoaded(context) }
    val anatomicalProfile by AscensionGraphicsPreferences.anatomicalProfile.collectAsStateWithLifecycle()

    val original = remember(exerciseId) { Exercise3DAssetManifest.specFor(exerciseId) }
    val build = com.example.BuildConfig.BUILD_TYPE
    val eligible = build == "dev" && exerciseId in ExercisePilots.byId
    var requested by remember(exerciseId) { mutableStateOf(false) }
    var failed by remember(exerciseId) { mutableStateOf(false) }
    val pilot = if (eligible) ExercisePilots.select(build, exerciseId, requested, failed) else null
    val spec = remember(original, pilot) {
        if (original != null && pilot != null) pilot.model(original) else original
    }
    var details by remember(exerciseId, pilot) { mutableStateOf(false) }
    val clock = remember(pilot) { pilot?.let { PreviewClock() } }
    val thumbResId = remember(exerciseId) { Exercise3DAssetManifest.thumbnailResIdFor(exerciseId) }

    val capability = remember(context, graphicsConfig.quality, spec) {
        if (spec == null || graphicsConfig.quality == AscensionGraphicsQuality.PERFORMANCE) {
            FilamentCapabilityResult(isSupported = false, reason = "Performance Mode bypasses native 3D renderer")
        } else {
            FilamentCapabilityChecker.checkSupport(context)
        }
    }

    var retryNonce by remember(exerciseId) { mutableIntStateOf(0) }
    var renderState by remember(exerciseId, graphicsConfig.quality, capability.isSupported, retryNonce, pilot) {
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
    var cameraState by remember(exerciseId, pilot) {
        mutableStateOf(
            OrbitCameraState().withPreset(spec?.defaultCameraPreset ?: CameraPreset.THREE_QUARTER)
        )
    }
    var replayNonce by remember(exerciseId) { mutableIntStateOf(0) }
    var showFormProtocol by remember(exerciseId) { mutableStateOf(false) }

    val canHostLiveViewport = spec != null &&
        graphicsConfig.quality != AscensionGraphicsQuality.PERFORMANCE &&
        capability.isSupported &&
        renderState !is ViewerRenderState.UnsupportedDevice &&
        renderState !is ViewerRenderState.Error

    fun safeDismiss() {
        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("fullscreen_dialog_dismiss_$exerciseId")
        onDismiss()
    }

    com.example.ui.components.EdgeToEdgeFullscreenDialog(
        onDismissRequest = { safeDismiss() }
    ) {
        Surface(
            color = cs.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_3d_dialog_$exerciseId")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = if (eligible) 4.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (eligible) 4.dp else 12.dp)
            ) {
                // Top Header Bar (clean exercise metadata, zero technical joint/triangle counters)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { safeDismiss() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fullscreen_3d_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close full-screen 3D exercise viewer"
                        )
                    }

                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = exerciseName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = if (pilot?.id == "bulgarian_split_squat") "Unloaded bodyweight variation + bench"
                            else "${spec?.majorGroup ?: primaryMuscle} • $equipment",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    if (spec != null && !eligible) {
                        Surface(
                            color = Exercise3DMusclePalette.PrimaryAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "3D VIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = Exercise3DMusclePalette.PrimaryAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (eligible && canHostLiveViewport) {
                    val tracking = com.example.core.ExerciseTrackingTypes.manifestById[exerciseId]
                    Text("Tracking: ${tracking?.trackingType?.displayName}", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("DEV • Technique unverified", color = cs.error,
                            style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            requested = pilot == null
                            failed = false
                        }) {
                            Text(if (pilot == null) "Inspect human preview" else "Use original")
                        }
                    }
                    if (pilot != null) {
                        if (pilot.id in setOf("conventional_deadlift", "barbell_back_squat")) {
                            Text(pilot.inspection, style = MaterialTheme.typography.labelMedium)
                        }
                        if (details) {
                            Text("${pilot.inspection} Project cues only. Contact and joint positions lack professional review. Playback never logs a set.",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (failed) Text("Preview unavailable. Using original model.")
                }

                // Large Responsive Neutral Obsidian 3D Stage
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stageHeight = if (pilot != null) {
                        val screen = androidx.compose.ui.platform.LocalConfiguration.current
                        val horizontal = pilotFrames.getValue(pilot.id).preset == CameraPreset.SIDE
                        val ideal = maxWidth * if (horizontal) .68f else 1.08f
                        ideal.coerceIn(180.dp, (screen.screenHeightDp.dp * .52f).coerceAtLeast(180.dp))
                    } else (maxWidth * 0.86f).coerceIn(280.dp, 440.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(stageHeight)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF0E1015),
                                        Color(0xFF161A22),
                                        Color(0xFF0C0E13)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = cs.outlineVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(18.dp)
                            )
                    ) {
                        if (canHostLiveViewport) {
                            key(exerciseId, retryNonce, pilot, if (pilot != null) graphicsConfig.quality else null) {
                                FilamentExerciseViewport(
                                    spec = spec,
                                    graphicsQuality = graphicsConfig.quality,
                                    cameraState = cameraState,
                                    onCameraStateChange = { cameraState = it },
                                    isPlaying = isPlaying,
                                    playbackSpeed = playbackSpeed,
                                    highlightMode = if (pilot == null) highlightMode else MuscleHighlightMode.OFF,
                                    previewClock = clock,
                                    replayNonce = replayNonce,
                                    onRenderStateChange = {
                                        if (pilot != null && (it is ViewerRenderState.Error ||
                                                it is ViewerRenderState.UnsupportedDevice)) {
                                            failed = true
                                        } else renderState = it
                                    },
                                    sessionScopeTag = "fullscreen",
                                    anatomicalProfile = if (pilot == null) anatomicalProfile else AnatomicalModelProfile.NEUTRAL,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("fullscreen_filament_viewport_$exerciseId")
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
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Text(
                                            text = "Preparing 3D Preview...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurface
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                                    .testTag("fullscreen_3d_static_fallback_$exerciseId"),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (thumbResId != null) {
                                    Image(
                                        painter = painterResource(id = thumbResId),
                                        contentDescription = "$exerciseName model-derived static preview",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.height(8.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccessibilityNew,
                                        contentDescription = null,
                                        tint = Exercise3DMusclePalette.PrimaryAmber,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                Text(
                                    text = when (renderState) {
                                        is ViewerRenderState.PerformanceStaticMode ->
                                            "Performance Mode active — showing lightweight static model preview."
                                        is ViewerRenderState.UnsupportedDevice ->
                                            "Static Preview — ${(renderState as ViewerRenderState.UnsupportedDevice).reason}"
                                        is ViewerRenderState.Error ->
                                            "Static Preview — ${(renderState as ViewerRenderState.Error).message}"
                                        else -> "No 3D preview bundled for this movement yet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                if (renderState is ViewerRenderState.Error && spec != null) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { retryNonce++ },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("fs_retry_btn")
                                    ) {
                                        Text("Retry 3D")
                                    }
                                }
                            }
                        }

                        // Color-Independent Anatomical Muscle Legend Overlay
                        if (pilot == null) Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xDC0E1015))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .semantics {
                                    contentDescription = "Primary muscle: $primaryMuscle. Secondary muscles: ${secondaryMuscles.ifBlank { "None" }}."
                                },
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            FullscreenLegendItem(
                                swatch = Exercise3DMusclePalette.PrimaryAmber,
                                role = "Primary",
                                muscles = primaryMuscle
                            )
                            if (secondaryMuscles.isNotBlank() && highlightMode == MuscleHighlightMode.PRIMARY_AND_SECONDARY) {
                                FullscreenLegendItem(
                                    swatch = Exercise3DMusclePalette.SecondaryBlue,
                                    role = "Secondary",
                                    muscles = secondaryMuscles
                                )
                            }
                            FullscreenLegendItem(
                                swatch = Exercise3DMusclePalette.NeutralGraphite,
                                role = "Body",
                                muscles = "Unselected anatomy"
                            )
                        }
                    }
                }

                if (clock != null && canHostLiveViewport) {
                    SideEffect { clock.onEnd = { isPlaying = false } }
                    var progress by remember(clock) { mutableFloatStateOf(0f) }
                    LaunchedEffect(clock) {
                        while (true) {
                            progress = clock.position
                            kotlinx.coroutines.delay(100)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val seconds = requireNotNull(pilot).seconds
                        Text(java.lang.String.format(java.util.Locale.ROOT, "%.2f / %.2f s", progress * seconds, seconds),
                            style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        FilterChip(selected = clock.loop, onClick = { clock.loop = !clock.loop },
                            label = { Text("Loop") }, modifier = Modifier.heightIn(min = 48.dp))
                        TextButton(onClick = { details = !details }) {
                            Text(if (details) "Hide notes" else "Limits")
                        }
                    }
                    Slider(value = progress, onValueChange = {
                        isPlaying = false
                        progress = it
                        clock.seek(it)
                    }, modifier = Modifier.semantics { contentDescription = "Preview timeline" })
                }

                // Playback & Muscle Mode Controls
                if (canHostLiveViewport) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (!isPlaying && clock?.position == 1f) clock.seek(0f)
                                isPlaying = !isPlaying
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fs_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause demonstration" else "Play demonstration",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            if (pilot == null) Text(if (isPlaying) "Pause" else "Play")
                        }

                        OutlinedButton(
                            onClick = {
                                clock?.seek(0f)
                                replayNonce++
                                isPlaying = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fs_replay_btn")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = "Replay animation", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            if (pilot == null) Text("Replay")
                        }

                        OutlinedButton(
                            onClick = { playbackSpeed = playbackSpeed.next() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fs_speed_btn")
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = "Playback speed ${playbackSpeed.label}", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(playbackSpeed.label)
                        }

                        if (pilot == null) OutlinedButton(
                            onClick = { highlightMode = highlightMode.next() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fs_highlight_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "Highlight mode ${highlightMode.label}", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(highlightMode.label)
                        }
                    }

                    // Camera Presets + Accessible Rotate & Zoom Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CameraPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = cameraState.activePreset == preset,
                                onClick = { cameraState = cameraState.previewPreset(pilot?.id, preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_cam_${preset.name.lowercase()}")
                            )
                        }
                        IconButton(
                            onClick = { cameraState = cameraState.withDelta(deltaYawDeg = -25f, deltaPitchDeg = 0f) },
                            modifier = Modifier.size(48.dp).testTag("fs_rotate_left")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate model left")
                        }
                        IconButton(
                            onClick = { cameraState = cameraState.withDelta(deltaYawDeg = 25f, deltaPitchDeg = 0f) },
                            modifier = Modifier.size(48.dp).testTag("fs_rotate_right")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate model right")
                        }
                        IconButton(
                            onClick = { cameraState = cameraState.withDelta(0f, 0f, zoomFactor = 1.18f) },
                            modifier = Modifier.size(48.dp).testTag("fs_zoom_in")
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in 3D view")
                        }
                        IconButton(
                            onClick = { cameraState = cameraState.withDelta(0f, 0f, zoomFactor = 0.84f) },
                            modifier = Modifier.size(48.dp).testTag("fs_zoom_out")
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out 3D view")
                        }
                        IconButton(
                            onClick = {
                                cameraState = OrbitCameraState().withPreset(spec.defaultCameraPreset)
                            },
                            modifier = Modifier.size(48.dp).testTag("fs_cam_reset")
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset 3D camera")
                        }
                    }
                }

                // Independent Anatomical Model Frame Selector (shared 21-joint rig, zero GLB duplication)
                if (spec != null && pilot == null) {
                    AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "ANATOMICAL MODEL FRAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.spartanGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Independent from profile gender • Shared 21-joint animations",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnatomicalModelProfile.entries.forEach { profile ->
                                    FilterChip(
                                        selected = anatomicalProfile == profile,
                                        onClick = {
                                            AscensionGraphicsPreferences.setAnatomicalProfile(context, profile)
                                        },
                                        label = {
                                            Text(
                                                text = profile.label,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("fs_anatomy_${profile.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline Graphics Quality Switcher
                if (onGraphicsQualityChange != null) {
                    AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "RENDERING QUALITY TIER",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.spartanGold,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AscensionGraphicsQuality.entries.forEach { tier ->
                                    FilterChip(
                                        selected = graphicsConfig.quality == tier,
                                        onClick = {
                                            if (tier == AscensionGraphicsQuality.PERFORMANCE) {
                                                Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("fs_switch_perf")
                                            }
                                            onGraphicsQualityChange(tier)
                                        },
                                        label = {
                                            Text(
                                                text = when (tier) {
                                                    AscensionGraphicsQuality.PERFORMANCE -> "Performance"
                                                    AscensionGraphicsQuality.BALANCED -> "Balanced"
                                                    AscensionGraphicsQuality.ULTRA -> "Ultra"
                                                },
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("fs_quality_${tier.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible Technique, Mistakes, Safety & Trainer Feedback Drawer
                AscensionSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TECHNIQUE & SAFETY NOTES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Cues, Common Mistakes & Form Reminders",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { showFormProtocol = !showFormProtocol },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fs_toggle_technique_btn")
                            ) {
                                Text(if (showFormProtocol) "Hide" else "Expand")
                            }
                        }

                        AnimatedVisibility(visible = showFormProtocol) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (techniqueCues.isNotBlank()) {
                                    Text(
                                        text = "Technique: $techniqueCues",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurface
                                    )
                                }
                                if (commonMistakes.isNotBlank()) {
                                    Text(
                                        text = "Common Mistakes: $commonMistakes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.spartanGold
                                    )
                                }
                                if (safetyNotes.isNotBlank()) {
                                    Text(
                                        text = "Safety: $safetyNotes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.error
                                    )
                                }
                                if (!trainerCue.isNullOrBlank()) {
                                    Text(
                                        text = "Latest Trainer Note: $trainerCue",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Exercise3DMusclePalette.SecondaryBlue
                                    )
                                }
                            }
                        }
                    }
                }

                // Honest Asset Provenance & Validation Status Notice
                if (pilot == null && spec != null && (!spec.techniqueValidated || !spec.deviceRenderedVerified)) {
                    Text(
                        text = "Procedural 3D guide • Intended muscle involvement (not EMG-validated) • On-device visual & technique review pending.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.testTag("fs_honesty_notice")
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenLegendItem(swatch: Color, role: String, muscles: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(swatch)
                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
        )
        Text(
            text = "$role: $muscles",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFF1F5F9)
        )
    }
}
