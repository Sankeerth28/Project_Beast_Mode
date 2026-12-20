package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.BeastGuardianSafetyEngine
import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.BeastGuardianSafetyEngine.BodyRegionVisualState
import com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement
import com.example.core.ResetCooldownAndRecoveryEngine
import com.example.core.ResetCooldownAndRecoveryEngine.HeuristicRecoveryBand
import com.example.ui.BeastAppState
import com.example.ui.components.BeastCard
import com.example.ui.components.InteractiveBodyMap
import com.example.ui.theme.LocalBeastColors

/**
 * Full-width Beast Guardian Safety Centre Dialog embedding the 15-region Interactive Body Map,
 * discomfort / clinician-restriction logging, active restriction resolver, and Streak-Protected Safe Stop.
 */
@Composable
fun GuardianSafetyCentreDialog(
    state: BeastAppState,
    sessionId: Long?,
    onSaveDiscomfort: (
        bodyRegionKey: String,
        side: String,
        reportKind: String,
        severity: Int,
        onset: String,
        hasSwelling: Boolean,
        isClinicianRestriction: Boolean,
        notes: String
    ) -> Unit,
    onResolveDiscomfort: (Long) -> Unit,
    onTriggerSafetyStop: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val activeReports = remember(state.bodyDiscomfortReports) {
        state.bodyDiscomfortReports.filter { it.isActive }
    }
    val regionStates = remember(activeReports) {
        BodyMapRegion.entries.associateWith { region ->
            val matching = activeReports.filter { BodyMapRegion.fromKey(it.bodyRegion) == region }
            when {
                matching.any { it.isClinicianRestriction || it.reportKind == "CLINICIAN_RESTRICTION" } ->
                    BodyRegionVisualState.CLINICIAN_RESTRICTION
                matching.any { it.reportKind == "PAIN" } ->
                    BodyRegionVisualState.REPORTED_PAIN
                matching.any { it.reportKind == "SORENESS" } ->
                    BodyRegionVisualState.REPORTED_SORENESS
                else -> BodyRegionVisualState.UNKNOWN_UNREPORTED
            }
        }
    }

    var selectedRegion by remember { mutableStateOf<BodyMapRegion?>(null) }
    var side by remember { mutableStateOf("BILATERAL") }
    var reportKind by remember { mutableStateOf("SORENESS") }
    var severity by remember { mutableIntStateOf(2) }
    var onset by remember { mutableStateOf("GRADUAL") }
    var hasSwelling by remember { mutableStateOf(false) }
    var isClinicianRestriction by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    com.example.ui.components.EdgeToEdgeFullscreenDialog(
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(10.dp)
                .testTag("guardian_safety_centre_dialog"),
            shape = RoundedCornerShape(18.dp),
            color = cs.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = cs.primary)
                        Text("Beast Guardian & Body Map", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close Guardian Safety Centre")
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = cs.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = BeastGuardianSafetyEngine.NON_MEDICAL_DISCLAIMER +
                                " Private discomfort entries stay strictly on-device and are NEVER displayed on widgets or notifications.",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    InteractiveBodyMap(
                        regionStates = regionStates,
                        selectedRegion = selectedRegion,
                        onSelectRegion = { selectedRegion = it }
                    )

                    selectedRegion?.let { region ->
                        BeastCard(accentBorder = cs.primary) {
                            Text(
                                "LOG REGION: ${region.displayName.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("LEFT", "RIGHT", "BILATERAL").forEach { s ->
                                    FilterChip(selected = side == s, onClick = { side = s }, label = { Text(s) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = !isClinicianRestriction && reportKind == "SORENESS",
                                    onClick = { isClinicianRestriction = false; reportKind = "SORENESS" },
                                    label = { Text("Soreness") }
                                )
                                FilterChip(
                                    selected = !isClinicianRestriction && reportKind == "PAIN",
                                    onClick = { isClinicianRestriction = false; reportKind = "PAIN" },
                                    label = { Text("Pain") }
                                )
                                FilterChip(
                                    selected = isClinicianRestriction,
                                    onClick = { isClinicianRestriction = true; reportKind = "CLINICIAN_RESTRICTION" },
                                    label = { Text("Clinician Restriction") }
                                )
                            }
                            Text("Severity (1=Mild, 5=Severe):", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (1..5).forEach { sev ->
                                    FilterChip(selected = severity == sev, onClick = { severity = sev }, label = { Text("$sev") })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = onset == "GRADUAL", onClick = { onset = "GRADUAL" }, label = { Text("Gradual") })
                                FilterChip(selected = onset == "SUDDEN", onClick = { onset = "SUDDEN" }, label = { Text("Sudden") })
                                FilterChip(selected = hasSwelling, onClick = { hasSwelling = !hasSwelling }, label = { Text("Swelling / Locking") })
                            }
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Private Note (never shown on widgets)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onSaveDiscomfort(
                                        region.key, side, reportKind, severity, onset,
                                        hasSwelling, isClinicianRestriction, notes
                                    )
                                    notes = ""
                                    selectedRegion = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("guardian_save_discomfort_btn")
                            ) {
                                Text("Save Region Report")
                            }
                        }
                    }

                    if (activeReports.isNotEmpty()) {
                        BeastCard {
                            Text("ACTIVE DISCOMFORT & RESTRICTIONS (${activeReports.size})", style = MaterialTheme.typography.labelSmall, color = cs.error)
                            Spacer(Modifier.height(6.dp))
                            activeReports.forEach { report ->
                                val label = BodyMapRegion.fromKey(report.bodyRegion)?.displayName ?: report.bodyRegion
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "$label (${report.side.lowercase()}) • ${report.reportKind.replace('_', ' ')} ${report.severity}/5",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (report.notes.isNotBlank()) {
                                            Text(report.notes, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                        }
                                    }
                                    TextButton(
                                        onClick = { onResolveDiscomfort(report.id) },
                                        modifier = Modifier.testTag("resolve_discomfort_${report.id}")
                                    ) {
                                        Text("Resolve")
                                    }
                                }
                            }
                        }
                    }

                    if (sessionId != null) {
                        Button(
                            onClick = {
                                onTriggerSafetyStop("User stopped workout safely via Beast Guardian Safety Centre.")
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("guardian_stop_session_safely_btn")
                        ) {
                            Icon(Icons.Default.PanTool, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Stop Session Safely (Streak Protected)")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Active Recovery & Heuristic Muscle Recovery Section embedded in RecoveryScreen.
 * Explicitly labels all muscle indicators as Heuristic Estimates and protects Rest Days.
 */
@Composable
fun ActiveRecoveryAndMuscleHeuristicSection(
    state: BeastAppState,
    onPreview3D: (PrepRecoveryMovement) -> Unit,
    onLogRecovery: (isCompleteRest: Boolean, durationSec: Int, summary: String, movementIds: List<String>) -> Unit,
    onOpenGuardian: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val beast = LocalBeastColors.current
    var completeRestMode by remember { mutableStateOf(false) }
    var includeFoamRolling by remember { mutableStateOf(false) }

    val activeReports = remember(state.bodyDiscomfortReports) { state.bodyDiscomfortReports.filter { it.isActive } }
    val recoveryPlan = remember(completeRestMode, includeFoamRolling, activeReports) {
        ResetCooldownAndRecoveryEngine.generateActiveRecoveryPlan(
            includeOptionalFoamRolling = includeFoamRolling,
            completeRestDay = completeRestMode,
            activeDiscomfortReports = activeReports
        )
    }

    val nowMs = remember { System.currentTimeMillis() }
    val recent72hSets = remember(state.allSets, nowMs) {
        val cutoff = nowMs - 72L * 3600_000L
        state.allSets.filter { it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) && it.timestamp >= cutoff }
    }
    val heuristicSummary = remember(recent72hSets, state.sleepLogs, state.recoveryLogs, activeReports, state.personalizationProfile) {
        ResetCooldownAndRecoveryEngine.evaluateMuscleRecovery(
            recent72hSets = recent72hSets,
            latestSleep = state.sleepLogs.firstOrNull(),
            latestRecovery = state.recoveryLogs.firstOrNull(),
            activeDiscomfortReports = activeReports,
            profile = state.personalizationProfile
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_recovery_heuristic_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Recovery / Complete Rest Day Planner
        BeastCard(accentBorder = beast.recovery) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RECOVER · ACTIVE RECOVERY & REST DAY", style = MaterialTheme.typography.labelSmall, color = beast.recovery, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = onOpenGuardian, modifier = Modifier.testTag("recovery_open_guardian_btn")) {
                    Text("Body Map")
                }
            }
            Text(recoveryPlan.streakProtectedMessage, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !completeRestMode,
                    onClick = { completeRestMode = false },
                    label = { Text("Active Mobility (${recoveryPlan.estimatedMinutes}m)") },
                    modifier = Modifier.testTag("recover_mode_active")
                )
                FilterChip(
                    selected = completeRestMode,
                    onClick = { completeRestMode = true },
                    label = { Text("Complete Rest Day") },
                    modifier = Modifier.testTag("recover_mode_rest")
                )
            }

            if (!completeRestMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Optional Foam Rolling (Comfort Only)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = includeFoamRolling, onCheckedChange = { includeFoamRolling = it })
                }
                if (includeFoamRolling) {
                    Text(recoveryPlan.foamRollingSafetyNotice, style = MaterialTheme.typography.labelSmall, color = beast.gold)
                }
                Spacer(Modifier.height(6.dp))
                recoveryPlan.movements.forEach { mov ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mov.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(mov.defaultRepsLabel, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        TextButton(onClick = { onPreview3D(mov) }) {
                            Text("3D Demo")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            var actualSeconds by remember(completeRestMode, includeFoamRolling) { mutableStateOf("") }
            if (!completeRestMode) {
                OutlinedTextField(
                    value = actualSeconds,
                    onValueChange = { actualSeconds = it.filter(Char::isDigit).take(5) },
                    label = { Text("Actual active recovery seconds") }
                )
            }
            Button(
                enabled = completeRestMode || (actualSeconds.toIntOrNull() ?: 0) > 0,
                onClick = {
                    val dur = if (completeRestMode) 0 else actualSeconds.toIntOrNull() ?: return@Button
                    onLogRecovery(completeRestMode, dur, recoveryPlan.modeTitle, emptyList())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("log_recover_session_btn")
            ) {
                Text(if (completeRestMode) "Log Protected Complete Rest Day" else "Complete Active Recovery Flow")
            }
        }

        // Heuristic Muscle Recovery Estimates (Explicitly Non-Clinical)
        BeastCard {
            Text("MUSCLE RECOVERY (HEURISTIC ESTIMATES)", style = MaterialTheme.typography.labelSmall, color = cs.primary, fontWeight = FontWeight.ExtraBold)
            Text(heuristicSummary.overallGuidance, style = MaterialTheme.typography.bodySmall)
            Text(heuristicSummary.disclaimer, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            heuristicSummary.muscleEstimates.forEach { est ->
                val accent = when (est.band) {
                    HeuristicRecoveryBand.DISCOMFORT_FLAGGED -> cs.error
                    HeuristicRecoveryBand.HIGH_LOAD_ESTIMATE -> beast.gold
                    HeuristicRecoveryBand.MODERATE_LOAD_ESTIMATE -> cs.tertiary
                    HeuristicRecoveryBand.LIGHT_LOAD_ESTIMATE -> cs.primary
                    HeuristicRecoveryBand.INSUFFICIENT_DATA -> cs.onSurfaceVariant
                }
                Surface(
                    color = accent.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(est.muscleGroup, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(est.band.label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                        }
                        Text(est.rationale, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
