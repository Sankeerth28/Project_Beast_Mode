package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.core.InBodyScannerEngine
import com.example.data.db.InBodyReportEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.components.BeastLineChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import java.io.File
import kotlin.math.abs

// =============================================================================
// 1. EVOLUTION OBSERVATORY & INBODY SCANNER (Phase 6.3)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InBodyScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val undoAvailable by viewModel.quickLogUndoAvailable.collectAsStateWithLifecycle()
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val workflow = rememberInBodyScannerWorkflow(
        existingReports = state.inBodyReports,
        defaultHeightCm = state.profile.heightCm,
        aiInBodyOptedIn = state.settings.aiInBodyEnabled && state.settings.aiInBodyConsent,
        onSetAiInBodyConsent = { enabled -> viewModel.setInBodyCloudAiConsent(enabled) },
        onEnhanceWithAi = { rawOcr, draft, onResult ->
            viewModel.enhanceInBodyDraftWithAi(rawOcr, draft, onResult)
        },
        onSaveScanAtomic = { report, attachBitmap, syncToMeasurements, replaceExistingId, onDone ->
            viewModel.saveInBodyScanAtomic(
                report = report,
                attachBitmap = attachBitmap,
                syncToMeasurements = syncToMeasurements,
                replaceExistingId = replaceExistingId
            ) { res ->
                statusBanner = res.message
                onDone(res.success, res.message)
            }
        },
        onStatusMessage = { msg ->
            statusBanner = msg
            viewModel.notify(msg)
        }
    )

    // Selected Scan-to-Scan Comparison State (A = baseline older, B = target newer)
    val sortedReports = remember(state.inBodyReports) {
        state.inBodyReports.sortedWith(compareByDescending<InBodyReportEntity> { it.testDate }.thenByDescending { it.id })
    }
    var compareAId by remember(sortedReports) {
        mutableStateOf(sortedReports.getOrNull(1)?.id ?: sortedReports.firstOrNull()?.id ?: 0L)
    }
    var compareBId by remember(sortedReports) {
        mutableStateOf(sortedReports.firstOrNull()?.id ?: 0L)
    }
    var silhouetteReportId by remember(sortedReports) {
        mutableStateOf(sortedReports.firstOrNull()?.id ?: 0L)
    }
    var expandedHistoryReportId by remember { mutableStateOf<Long?>(null) }

    val compareA = remember(sortedReports, compareAId) {
        sortedReports.firstOrNull { it.id == compareAId } ?: sortedReports.getOrNull(1)
    }
    val compareB = remember(sortedReports, compareBId) {
        sortedReports.firstOrNull { it.id == compareBId } ?: sortedReports.firstOrNull()
    }
    val silhouetteReport = remember(sortedReports, silhouetteReportId) {
        sortedReports.firstOrNull { it.id == silhouetteReportId } ?: sortedReports.firstOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Evolution Observatory • InBody") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("inbody_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { workflow.openCameraScan() },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_topbar_scan_btn")
                    ) {
                        Text("+ Scan", color = beast.lime, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).testTag("inbody_observatory_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 5-Path Acquisition Strip
            item {
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.55f)) {
                    InBodyAcquisitionRow(controller = workflow)
                    if (statusBanner != null || undoAvailable) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = beast.cardElevated,
                            border = BorderStroke(1.dp, beast.gold.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    statusBanner ?: "Scan saved",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (undoAvailable) {
                                    TextButton(
                                        onClick = {
                                            viewModel.undoLatestQuickLog()
                                            statusBanner = "Undid latest InBody save."
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_undo_btn")
                                    ) {
                                        Text("UNDO", color = beast.gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. BIA Accuracy & Hydration Disclaimer (Always Visible)
            item {
                BeastCard(accentBorder = beast.recovery.copy(alpha = 0.45f)) {
                    Text("BIA ACCURACY & INTERPRETATION NOTE", style = MaterialTheme.typography.labelSmall, color = beast.recovery)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Bioelectrical Impedance (InBody) fluctuates with hydration, meals, sodium, and recent workouts. Test morning fasted in consistent conditions. Historical scans are reference points—never judge a lifting physique by BMI alone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }

            // 3. Scan-to-Scan Comparison Picker (Elapsed Days + Deltas)
            if (sortedReports.size >= 2 && compareA != null && compareB != null) {
                item {
                    val elapsedDays = abs(DateUtils.daysBetweenIso(compareA.testDate, compareB.testDate))
                    BeastCard(accentBorder = beast.gold.copy(alpha = 0.55f), modifier = Modifier.testTag("inbody_comparison_card")) {
                        Text("SCAN-TO-SCAN COMPARISON", style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Baseline (Scan A)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(sortedReports, key = { "a_${it.id}" }) { rep ->
                                FilterChip(
                                    selected = rep.id == compareA.id,
                                    onClick = { compareAId = rep.id },
                                    label = { Text("${rep.testDate} (${rep.weightKg}kg)") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_compare_a_${rep.id}")
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Target (Scan B)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(sortedReports, key = { "b_${it.id}" }) { rep ->
                                FilterChip(
                                    selected = rep.id == compareB.id,
                                    onClick = { compareBId = rep.id },
                                    label = { Text("${rep.testDate} (${rep.weightKg}kg)") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_compare_b_${rep.id}")
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${compareA.testDate} → ${compareB.testDate} ($elapsedDays day(s) elapsed)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = beast.lime
                        )
                        Spacer(Modifier.height(6.dp))
                        val wDelta = BeastCalculations.round1(compareB.weightKg - compareA.weightKg)
                        val smmDelta = if (compareB.skeletalMuscleKg != null && compareA.skeletalMuscleKg != null) BeastCalculations.round1(compareB.skeletalMuscleKg - compareA.skeletalMuscleKg) else null
                        val bfDelta = if (compareB.bodyFatPct != null && compareA.bodyFatPct != null) BeastCalculations.round1(compareB.bodyFatPct - compareA.bodyFatPct) else null
                        val fmDelta = if (compareB.fatMassKg != null && compareA.fatMassKg != null) BeastCalculations.round1(compareB.fatMassKg - compareA.fatMassKg) else null
                        val visDelta = if (compareB.visceralFatLevel != null && compareA.visceralFatLevel != null) compareB.visceralFatLevel - compareA.visceralFatLevel else null
                        val ecwDelta = if (compareB.ecwTbwRatio != null && compareA.ecwTbwRatio != null) ((compareB.ecwTbwRatio - compareA.ecwTbwRatio) * 1000).toInt() / 1000.0 else null
                        val bmrDelta = if (compareB.bmrKcal != null && compareA.bmrKcal != null) compareB.bmrKcal - compareA.bmrKcal else null
                        val scoreDelta = if (compareB.inBodyScore != null && compareA.inBodyScore != null) compareB.inBodyScore - compareA.inBodyScore else null
                        val phaseDelta = if (compareB.wholeBodyPhaseAngleDeg != null && compareA.wholeBodyPhaseAngleDeg != null) BeastCalculations.round1(compareB.wholeBodyPhaseAngleDeg - compareA.wholeBodyPhaseAngleDeg) else null

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DeltaTile("Weight Δ", formatSigned(wDelta, " kg"))
                            DeltaTile("SMM Δ", smmDelta?.let { formatSigned(it, " kg") } ?: "—")
                            DeltaTile("Body Fat Δ", bfDelta?.let { formatSigned(it, "%") } ?: "—")
                            DeltaTile("Fat Mass Δ", fmDelta?.let { formatSigned(it, " kg") } ?: "—")
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DeltaTile("Visceral Δ", visDelta?.let { if (it > 0) "+$it" else "$it" } ?: "—")
                            DeltaTile("ECW/TBW Δ", ecwDelta?.let { if (it > 0) "+$it" else "$it" } ?: "—")
                            DeltaTile("BMR Δ", bmrDelta?.let { if (it > 0) "+$it" else "$it" } ?: "—")
                            DeltaTile("Score / PA Δ", "${scoreDelta?.let { if (it > 0) "+$it" else "$it" } ?: "—"} / ${phaseDelta?.let { formatSigned(it, "°") } ?: "—"}")
                        }

                        // Segmental lean deltas
                        val lArmD = segDelta(compareB.segLeanLeftArm, compareA.segLeanLeftArm)
                        val rArmD = segDelta(compareB.segLeanRightArm, compareA.segLeanRightArm)
                        val trkD = segDelta(compareB.segLeanTrunk, compareA.segLeanTrunk)
                        val lLegD = segDelta(compareB.segLeanLeftLeg, compareA.segLeanLeftLeg)
                        val rLegD = segDelta(compareB.segLeanRightLeg, compareA.segLeanRightLeg)
                        if (listOf(lArmD, rArmD, trkD, lLegD, rLegD).any { it != null }) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Segmental Lean Δ — L Arm: ${lArmD ?: "—"} • R Arm: ${rArmD ?: "—"} • Trunk: ${trkD ?: "—"} • L Leg: ${lLegD ?: "—"} • R Leg: ${rLegD ?: "—"}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.textMuted
                            )
                        }
                    }
                }
            }

            // 4. Segmental Body Silhouette Map (Custom Compose Canvas)
            if (silhouetteReport != null && (
                silhouetteReport.segLeanTrunk != null ||
                    silhouetteReport.segLeanLeftArm != null ||
                    silhouetteReport.segFatTrunk != null
                )
            ) {
                item {
                    SegmentalSilhouetteCard(
                        report = silhouetteReport,
                        allReports = sortedReports,
                        onSelectReport = { silhouetteReportId = it.id }
                    )
                }
            }

            // 5. Multi-Metric InBody Trend Charts
            if (sortedReports.size >= 2) {
                item {
                    val chronological = sortedReports.sortedBy { it.testDate }
                    val wtPts = chronological.map { DateUtils.shortDate(it.testDate) to it.weightKg }
                    val smmPts = chronological.mapNotNull { r -> r.skeletalMuscleKg?.let { DateUtils.shortDate(r.testDate) to it } }
                    val bfPts = chronological.mapNotNull { r -> r.bodyFatPct?.let { DateUtils.shortDate(r.testDate) to it } }

                    BeastCard(modifier = Modifier.testTag("inbody_trends_card")) {
                        Text("INBODY MULTI-METRIC TRENDS", style = MaterialTheme.typography.labelSmall, color = beast.lime, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Weight (kg)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        BeastLineChart(points = wtPts, lineColor = beast.lime, unitLabel = "kg", emptyMessage = "Add 2+ scans to plot weight trend.")
                        if (smmPts.size >= 2) {
                            Spacer(Modifier.height(10.dp))
                            Text("Skeletal Muscle Mass (kg)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            BeastLineChart(points = smmPts, lineColor = beast.gold, unitLabel = "kg", emptyMessage = "")
                        }
                        if (bfPts.size >= 2) {
                            Spacer(Modifier.height(10.dp))
                            Text("Body Fat (%)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            BeastLineChart(points = bfPts, lineColor = beast.recovery, unitLabel = "%", emptyMessage = "")
                        }
                    }
                }
            }

            // 6. Scan History Cards (or Empty State)
            if (sortedReports.isEmpty()) {
                item {
                    BeastEmptyState(
                        icon = Icons.Default.Biotech,
                        title = "No Confirmed InBody Scans Yet",
                        description = "Scan an InBody 260/270/570/770/970 printout via Camera, Photo, Screenshot, PDF, or enter manually. Personal health values are never pre-populated without your confirmation.",
                        actionLabel = "Scan or Add InBody Report",
                        onAction = { workflow.openManualEntry(null) }
                    )
                }
            } else {
                items(sortedReports, key = { it.id }) { r ->
                    val historyPts = remember(r.historicalSeriesJson) {
                        InBodyScannerEngine.parseHistoricalSeriesJson(r.historicalSeriesJson)
                    }
                    val dataSourceLabel = remember(r.dataSource) {
                        InBodyScannerEngine.DataSource.fromKey(r.dataSource).label
                    }
                    val isHistoryExpanded = expandedHistoryReportId == r.id

                    BeastCard(modifier = Modifier.testTag("inbody_report_card_${r.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${r.deviceName} • ${r.testDate}" + if (r.testTime.isNotBlank()) " ${r.testTime}" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (r.isConfirmed) "Confirmed • $dataSourceLabel" else "Pending confirmation",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = beast.lime
                                    )
                                    if (r.originalUnits == "IMPERIAL") {
                                        BeastBadge("Normalized lb/in→kg/cm", beast.gold)
                                    }
                                    if (r.aiAssistedFieldsCsv.isNotBlank()) {
                                        BeastBadge("AI Assisted", beast.hydration)
                                    }
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { workflow.openManualEntry(r) },
                                    modifier = Modifier.testTag("inbody_edit_btn_${r.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Scan", tint = beast.gold)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteInBodyReport(r) },
                                    modifier = Modifier.testTag("inbody_delete_btn_${r.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Scan", tint = beast.textMuted)
                                }
                            }
                        }

                        if (!r.photoPath.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            AsyncImage(
                                model = File(r.photoPath),
                                contentDescription = "Attached InBody printout from ${r.testDate}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(10.dp))
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Weight: ${r.weightKg} kg • BF: ${r.bodyFatPct ?: "—"}% • SMM: ${r.skeletalMuscleKg ?: "—"} kg • FFM: ${r.fatFreeMassKg ?: "—"} kg",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.lime
                        )
                        Text(
                            "Fat Mass: ${r.fatMassKg ?: "—"} kg • Visceral Fat: ${r.visceralFatLevel ?: "—"} • WHR: ${r.waistHipRatio ?: "—"} • BMR: ${r.bmrKcal ?: "—"} kcal • Score: ${r.inBodyScore ?: "—"}/100",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )

                        // Research & Cellular Hydration BIA Line
                        val hasResearchBia = listOf(r.totalBodyWaterL, r.icwL, r.ecwL, r.ecwTbwRatio, r.wholeBodyPhaseAngleDeg, r.smi, r.ffmi, r.bodyCellMassKg).any { it != null }
                        if (hasResearchBia) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "BIA — TBW: ${r.totalBodyWaterL ?: "—"} L • ICW: ${r.icwL ?: "—"} L • ECW: ${r.ecwL ?: "—"} L • ECW/TBW: ${r.ecwTbwRatio ?: "—"} • Phase: ${r.wholeBodyPhaseAngleDeg ?: "—"}° • SMI: ${r.smi ?: "—"} • FFMI: ${r.ffmi ?: "—"}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.hydration
                            )
                        }

                        if (r.segLeanTrunk != null || r.segLeanLeftArm != null) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = beast.border)
                            Spacer(Modifier.height(6.dp))
                            Text("SEGMENTAL LEAN / FAT BREAKDOWN (KG)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            Text(
                                "Lean — L Arm: ${r.segLeanLeftArm ?: "—"} | R Arm: ${r.segLeanRightArm ?: "—"} | Trunk: ${r.segLeanTrunk ?: "—"} | L Leg: ${r.segLeanLeftLeg ?: "—"} | R Leg: ${r.segLeanRightLeg ?: "—"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Fat — L Arm: ${r.segFatLeftArm ?: "—"} | R Arm: ${r.segFatRightArm ?: "—"} | Trunk: ${r.segFatTrunk ?: "—"} | L Leg: ${r.segFatLeftLeg ?: "—"} | R Leg: ${r.segFatRightLeg ?: "—"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }

                        if (historyPts.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = { expandedHistoryReportId = if (isHistoryExpanded) null else r.id },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    if (isHistoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Printed History Table (${historyPts.size} columns)", style = MaterialTheme.typography.labelSmall)
                            }
                            if (isHistoryExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    historyPts.forEach { pt ->
                                        Text(
                                            "${pt.dateLabel}: Wt ${pt.weightKg ?: "—"} kg | SMM ${pt.skeletalMuscleKg ?: "—"} kg | BF ${pt.bodyFatPct ?: "—"}% | ECW/TBW ${pt.ecwTbwRatio ?: "—"}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = beast.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        val whrThreshold: Double? = when (state.personalizationProfile?.physiologicalSexForEquations) {
                            com.example.core.PersonalizationEngine.SEX_EQ_FEMALE -> 0.85
                            com.example.core.PersonalizationEngine.SEX_EQ_MALE -> 0.90
                            else -> null // WHO WHR cutoffs are sex-specific; never classify UNSPECIFIED with an unvalidated fallback
                        }
                        val elevatedWhr = whrThreshold != null && (r.waistHipRatio ?: 0.0) >= whrThreshold
                        if ((r.visceralFatLevel ?: 0) >= 13 || elevatedWhr) {
                            Spacer(Modifier.height(6.dp))
                            BeastBadge("Preventive note: discuss routine metabolic screening with a doctor", beast.recovery)
                        } else if (whrThreshold == null && r.waistHipRatio != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "WHR ${r.waistHipRatio} logged — WHO clinical WHR cutoffs are sex-specific (≥0.85 female, ≥0.90 male); no clinical classification applied.",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted,
                                modifier = Modifier.testTag("whr_unspecified_neutral_note")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentalSilhouetteCard(
    report: InBodyReportEntity,
    allReports: List<InBodyReportEntity>,
    onSelectReport: (InBodyReportEntity) -> Unit
) {
    val beast = LocalBeastColors.current
    val surfaceObsidian = beast.cardElevated
    val goldAccent = beast.gold
    val limeAccent = beast.lime
    val borderColor = beast.border

    BeastCard(
        accentBorder = goldAccent.copy(alpha = 0.55f),
        modifier = Modifier.testTag("inbody_segmental_silhouette_card")
    ) {
        Text("SEGMENTAL BODY SILHOUETTE MAP", style = MaterialTheme.typography.labelSmall, color = goldAccent, fontWeight = FontWeight.Bold)
        if (allReports.size > 1) {
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(allReports, key = { "sil_${it.id}" }) { r ->
                    FilterChip(
                        selected = r.id == report.id,
                        onClick = { onSelectReport(r) },
                        label = { Text(r.testDate) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Custom Obsidian / Gold / Electric Lime Canvas Silhouette
            Canvas(
                modifier = Modifier
                    .size(width = 128.dp, height = 180.dp)
                    .testTag("inbody_segmental_canvas")
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f

                fun segColor(kg: Double?): Color =
                    if (kg != null && kg > 0.0) limeAccent.copy(alpha = 0.28f) else surfaceObsidian

                // Head outline
                drawCircle(
                    color = surfaceObsidian,
                    radius = w * 0.11f,
                    center = Offset(cx, h * 0.10f)
                )
                drawCircle(
                    color = goldAccent.copy(alpha = 0.7f),
                    radius = w * 0.11f,
                    center = Offset(cx, h * 0.10f),
                    style = Stroke(width = 2.5f)
                )

                // Trunk
                val trunkTop = h * 0.20f
                val trunkH = h * 0.34f
                val trunkW = w * 0.30f
                drawRoundRect(
                    color = segColor(report.segLeanTrunk),
                    topLeft = Offset(cx - trunkW / 2f, trunkTop),
                    size = Size(trunkW, trunkH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = goldAccent,
                    topLeft = Offset(cx - trunkW / 2f, trunkTop),
                    size = Size(trunkW, trunkH),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 3f)
                )

                // Right Arm (Viewer's Left on standard anatomical front view)
                val armW = w * 0.13f
                val armH = h * 0.30f
                val rArmLeft = cx - trunkW / 2f - armW - w * 0.05f
                drawRoundRect(
                    color = segColor(report.segLeanRightArm),
                    topLeft = Offset(rArmLeft, trunkTop + h * 0.02f),
                    size = Size(armW, armH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = if (report.segLeanRightArm != null) limeAccent else borderColor,
                    topLeft = Offset(rArmLeft, trunkTop + h * 0.02f),
                    size = Size(armW, armH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.5f)
                )

                // Left Arm (Viewer's Right)
                val lArmLeft = cx + trunkW / 2f + w * 0.05f
                drawRoundRect(
                    color = segColor(report.segLeanLeftArm),
                    topLeft = Offset(lArmLeft, trunkTop + h * 0.02f),
                    size = Size(armW, armH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = if (report.segLeanLeftArm != null) limeAccent else borderColor,
                    topLeft = Offset(lArmLeft, trunkTop + h * 0.02f),
                    size = Size(armW, armH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.5f)
                )

                // Right Leg (Viewer's Left)
                val legW = w * 0.13f
                val legH = h * 0.38f
                val legTop = trunkTop + trunkH + h * 0.03f
                val rLegLeft = cx - legW - w * 0.03f
                drawRoundRect(
                    color = segColor(report.segLeanRightLeg),
                    topLeft = Offset(rLegLeft, legTop),
                    size = Size(legW, legH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = if (report.segLeanRightLeg != null) limeAccent else borderColor,
                    topLeft = Offset(rLegLeft, legTop),
                    size = Size(legW, legH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.5f)
                )

                // Left Leg (Viewer's Right)
                val lLegLeft = cx + w * 0.03f
                drawRoundRect(
                    color = segColor(report.segLeanLeftLeg),
                    topLeft = Offset(lLegLeft, legTop),
                    size = Size(legW, legH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = if (report.segLeanLeftLeg != null) limeAccent else borderColor,
                    topLeft = Offset(lLegLeft, legTop),
                    size = Size(legW, legH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.5f)
                )
            }

            // Segmental Readout Column
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SegmentalMetricRow("Right Arm", report.segLeanRightArm, report.segFatRightArm)
                SegmentalMetricRow("Left Arm", report.segLeanLeftArm, report.segFatLeftArm)
                SegmentalMetricRow("Trunk", report.segLeanTrunk, report.segFatTrunk)
                SegmentalMetricRow("Right Leg", report.segLeanRightLeg, report.segFatRightLeg)
                SegmentalMetricRow("Left Leg", report.segLeanLeftLeg, report.segFatLeftLeg)
            }
        }
    }
}

@Composable
private fun SegmentalMetricRow(label: String, leanKg: Double?, fatKg: Double?) {
    val beast = LocalBeastColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
        Text(
            "Lean ${leanKg?.let { "${it}kg" } ?: "—"} • Fat ${fatKg?.let { "${it}kg" } ?: "—"}",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = beast.lime
        )
    }
}

@Composable
private fun DeltaTile(label: String, value: String) {
    val beast = LocalBeastColors.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
        Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

private fun formatSigned(value: Double, suffix: String): String =
    if (value > 0) "+$value$suffix" else "$value$suffix"

private fun segDelta(b: Double?, a: Double?): String? =
    if (b != null && a != null) formatSigned(BeastCalculations.round2(b - a), "kg") else null

// =============================================================================
// 2. PRIVATE PROGRESS PHOTO GALLERY (Section 19 — Zero-Permission Photo Picker)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressPhotosScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    var selectedPose by remember { mutableStateOf("Front") }
    var filterPose by remember { mutableStateOf("All") }
    var viewMode by remember { mutableStateOf("LIST") } // LIST, COMPARE, SLIDER, TIMELAPSE
    var showPoseGuide by remember { mutableStateOf(false) }
    var revealPrivacyForSession by remember { mutableStateOf(false) }

    var sliderSplit by remember { mutableFloatStateOf(0.5f) }
    var timelapseIndex by remember { mutableIntStateOf(0) }
    var timelapsePlaying by remember { mutableStateOf(false) }
    var timelapseDelayMs by remember { mutableLongStateOf(900L) }

    val latestWeight = state.measurements.firstOrNull { it.weightKg != null }?.weightKg
    val latestWaist = state.measurements.firstOrNull { it.waistCm != null }?.waistCm

    // Google Play Policy Compliant Zero-Permission Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addProgressPhoto(uri, selectedPose, latestWeight, latestWaist, "Consistent lighting check-in")
        }
    }

    val filtered = state.progressPhotos.filter { filterPose == "All" || it.pose == filterPose }
    val chronological = remember(filtered) { filtered.sortedBy { it.localDate } }
    val isMasked = state.settings.privacyHidePhotos && !revealPrivacyForSession

    LaunchedEffect(timelapsePlaying, chronological.size, timelapseDelayMs, viewMode) {
        if (viewMode == "TIMELAPSE" && timelapsePlaying && chronological.size >= 2) {
            while (timelapsePlaying) {
                kotlinx.coroutines.delay(timelapseDelayMs)
                timelapseIndex = (timelapseIndex + 1) % chronological.size
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Private Progress Photos") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.settings.privacyHidePhotos) {
                        TextButton(onClick = { revealPrivacyForSession = !revealPrivacyForSession }) {
                            Text(if (isMasked) "Reveal" else "Mask", color = beast.gold)
                        }
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.hydration.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("100% LOCAL PRIVATE STORAGE", style = MaterialTheme.typography.labelSmall, color = beast.hydration)
                        TextButton(onClick = { showPoseGuide = !showPoseGuide }) {
                            Text(if (showPoseGuide) "Hide Guide" else "Pose Guide", color = beast.lime)
                        }
                    }
                    Text(
                        "Photos stay compressed in private app-only storage. Never uploaded to cloud, zero facial recognition, zero attractiveness ratings, and zero photo-based body fat estimates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    if (showPoseGuide) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = beast.cardElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("CONSISTENT POSE ALIGNMENT CHECKLIST", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                                Text("• Time: Morning fasted, right after waking up (once every 2–4 weeks).", style = MaterialTheme.typography.bodySmall)
                                Text("• Camera: Chest-height, ~2 meters away, same wall & overhead lighting.", style = MaterialTheme.typography.bodySmall)
                                Text("• Front / Side / Back: Stand naturally upright, shoulders relaxed, feet shoulder-width.", style = MaterialTheme.typography.bodySmall)
                                Text("• Flexed (Optional): Front double biceps or lat spread under identical lighting.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Select Pose Before Picking Photo:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Front", "Side", "Back", "Flexed")) { pose ->
                            FilterChip(selected = selectedPose == pose, onClick = { selectedPose = pose }, label = { Text(pose) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Private Photo ($selectedPose)")
                    }
                }
            }

            // Pose Filter + View Mode Switcher (List / Side-by-Side / Reveal Slider / Timelapse)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("All", "Front", "Side", "Back", "Flexed")) { p ->
                            FilterChip(
                                selected = filterPose == p,
                                onClick = {
                                    filterPose = p
                                    timelapseIndex = 0
                                },
                                label = { Text(p) }
                            )
                        }
                    }
                    if (filtered.size >= 2) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "LIST" to "Gallery",
                                    "COMPARE" to "Side-by-Side",
                                    "SLIDER" to "Before / After Slider",
                                    "TIMELAPSE" to "Timelapse"
                                )
                            ) { (mode, label) ->
                                FilterChip(
                                    selected = viewMode == mode,
                                    onClick = {
                                        viewMode = mode
                                        if (mode != "TIMELAPSE") timelapsePlaying = false
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            if (isMasked) {
                item {
                    BeastCard(accentBorder = beast.gold) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = beast.gold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Privacy Mask Active", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${filtered.size} private photo(s) stored locally. Tap 'Reveal' in the top bar to view for this session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = beast.textMuted
                                )
                            }
                        }
                    }
                }
            } else if (viewMode == "COMPARE" && chronological.size >= 2) {
                val oldest = chronological.first()
                val newest = chronological.last()
                item {
                    BeastCard(accentBorder = beast.gold) {
                        Text("SIDE-BY-SIDE COMPARISON (${filterPose.uppercase()})", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                AsyncImage(
                                    model = File(oldest.filePath),
                                    contentDescription = "Earlier photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("Before: ${oldest.localDate}", style = MaterialTheme.typography.labelSmall)
                                Text("${oldest.weightKg ?: "—"} kg • Waist ${oldest.waistCm ?: "—"} cm", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AsyncImage(
                                    model = File(newest.filePath),
                                    contentDescription = "Latest photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("After: ${newest.localDate}", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                                Text("${newest.weightKg ?: "—"} kg • Waist ${newest.waistCm ?: "—"} cm", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            }
                        }
                    }
                }
            } else if (viewMode == "SLIDER" && chronological.size >= 2) {
                val oldest = chronological.first()
                val newest = chronological.last()
                item {
                    BeastCard(accentBorder = beast.lime) {
                        Text("INTERACTIVE BEFORE / AFTER REVEAL", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        Spacer(Modifier.height(6.dp))
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            val totalW = maxWidth
                            // Full-width "After" photo underneath
                            AsyncImage(
                                model = File(newest.filePath),
                                contentDescription = "Latest comparison photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Clipped "Before" photo on left based on sliderSplit
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(totalW * sliderSplit.coerceIn(0.05f, 0.95f))
                            ) {
                                AsyncImage(
                                    model = File(oldest.filePath),
                                    contentDescription = "Earlier comparison photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(totalW).fillMaxHeight()
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = sliderSplit,
                            onValueChange = { sliderSplit = it },
                            valueRange = 0.05f..0.95f
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Before: ${oldest.localDate} (${oldest.weightKg ?: "—"} kg)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            Text("After: ${newest.localDate} (${newest.weightKg ?: "—"} kg)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        }
                    }
                }
            } else if (viewMode == "TIMELAPSE" && chronological.size >= 2) {
                val safeIdx = timelapseIndex.coerceIn(0, chronological.lastIndex)
                val frame = chronological[safeIdx]
                item {
                    BeastCard(accentBorder = beast.gold) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TRANSFORMATION TIMELAPSE", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            BeastBadge("FRAME ${safeIdx + 1}/${chronological.size}", beast.lime)
                        }
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(
                            model = File(frame.filePath),
                            contentDescription = "Timelapse frame ${safeIdx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${frame.pose} • ${DateUtils.friendlyDate(frame.localDate)} • ${frame.weightKg ?: "—"} kg",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = beast.lime
                        )
                        if (chronological.size > 1) {
                            Slider(
                                value = safeIdx.toFloat(),
                                onValueChange = {
                                    timelapsePlaying = false
                                    timelapseIndex = it.toInt().coerceIn(0, chronological.lastIndex)
                                },
                                valueRange = 0f..chronological.lastIndex.toFloat(),
                                steps = (chronological.size - 2).coerceAtLeast(0)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { timelapsePlaying = !timelapsePlaying },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(if (timelapsePlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (timelapsePlaying) "Pause" else "Play Timelapse")
                            }
                            FilterChip(
                                selected = timelapseDelayMs == 500L,
                                onClick = { timelapseDelayMs = 500L },
                                label = { Text("2×") }
                            )
                            FilterChip(
                                selected = timelapseDelayMs == 900L,
                                onClick = { timelapseDelayMs = 900L },
                                label = { Text("1×") }
                            )
                            FilterChip(
                                selected = timelapseDelayMs == 1500L,
                                onClick = { timelapseDelayMs = 1500L },
                                label = { Text("0.5×") }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    BeastEmptyState(
                        icon = Icons.Default.PhotoLibrary,
                        title = "No Progress Photos Yet",
                        description = "Take monthly Front, Side, and Back photos in identical morning lighting to see changes the scale hides."
                    )
                }
            } else if (!isMasked) {
                items(filtered, key = { it.id }) { photo ->
                    BeastCard {
                        AsyncImage(
                            model = File(photo.filePath),
                            contentDescription = "${photo.pose} photo on ${photo.localDate}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("${photo.pose} • ${DateUtils.friendlyDate(photo.localDate)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Weight: ${photo.weightKg ?: "—"} kg • Waist: ${photo.waistCm ?: "—"} cm", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                            IconButton(onClick = { viewModel.deleteProgressPhoto(photo) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Photo", tint = beast.warning)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 3. 12–24 MONTH TRANSFORMATION ROADMAP (Section 20)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoadmapScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    var selectedScenario by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("12–24M Transformation Roadmap") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BeastCard(accentBorder = beast.gold.copy(alpha = 0.5f)) {
                    Text("THREE ILLUSTRATIVE NATURAL SCENARIOS", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Text("Estimates only — never promised appearance or guaranteed muscle/fat outcomes.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val labels = listOf("High Consistency", "Limited Budget", "Inconsistent")
                        items(labels.indices.toList()) { idx ->
                            FilterChip(selected = selectedScenario == idx, onClick = { selectedScenario = idx }, label = { Text(labels[idx]) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val scenarioText = when (selectedScenario) {
                        0 -> "Highly Consistent (5x/wk training, 145–165g protein, 7–8h sleep, 0.4–0.6 kg/wk avg): Steady waist reduction over months 1–9, visible shoulder/lat V-taper & athletic frame around months 12–18, refinement through month 24."
                        1 -> "Consistent with Limited Budget/Protein (4–5x/wk training, 110–135g household protein, ₹0–1k extra): Slightly slower recomposition pace, still achieves dramatic natural fat loss, strength gains, and posture upgrade over 15–24 months."
                        else -> "Inconsistent (frequent 2-week quits, <6h sleep, unlogged weekends): Weight oscillates around baseline. Solution: drop perfectionism, use Busy (30m) & Survival (15m) modes, and never miss twice."
                    }
                    Text(scenarioText, style = MaterialTheme.typography.bodySmall)
                }
            }

            items(state.roadmapMilestones, key = { it.key }) { m ->
                BeastCard(
                    accentBorder = if (m.isCompleted) beast.lime else null,
                    onClick = { viewModel.toggleRoadmapMilestone(m) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                if (m.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (m.isCompleted) beast.lime else beast.textMuted
                            )
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BeastBadge(m.timeframeLabel, beast.gold)
                                    Text(m.phaseName, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(m.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(m.focusSummary, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                m.targetWeightKg?.let {
                                    Text("Provisional Weight Checkpoint: $it kg", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
