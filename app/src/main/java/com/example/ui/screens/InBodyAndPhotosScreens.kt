package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.data.db.InBodyReportEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import java.io.File

// =============================================================================
// 1. INBODY REPORT HISTORY & SEGMENTAL BREAKDOWN (Section 4)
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
    var showReportDialog by remember { mutableStateOf(false) }
    var editingReport by remember { mutableStateOf<InBodyReportEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("InBody & Body Composition") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        editingReport = null
                        showReportDialog = true
                    }) {
                        Text("+ Add Scan", color = beast.lime, fontWeight = FontWeight.Bold)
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

            if (state.inBodyReports.size >= 2) {
                val newest = state.inBodyReports[0]
                val older = state.inBodyReports[1]
                item {
                    BeastCard(accentBorder = beast.lime.copy(alpha = 0.5f)) {
                        Text("COMPARISON: ${older.testDate} → ${newest.testDate}", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        Spacer(Modifier.height(6.dp))
                        val wDelta = BeastCalculations.round1(newest.weightKg - older.weightKg)
                        val bfDelta = if (newest.bodyFatPct != null && older.bodyFatPct != null) BeastCalculations.round1(newest.bodyFatPct - older.bodyFatPct) else null
                        val smmDelta = if (newest.skeletalMuscleKg != null && older.skeletalMuscleKg != null) BeastCalculations.round1(newest.skeletalMuscleKg - older.skeletalMuscleKg) else null
                        Text(
                            "Weight: ${if (wDelta > 0) "+$wDelta" else "$wDelta"} kg" +
                                (bfDelta?.let { " • Body Fat: ${if (it > 0) "+$it" else "$it"}%" } ?: "") +
                                (smmDelta?.let { " • Muscle: ${if (it > 0) "+$it" else "$it"} kg" } ?: ""),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.inBodyReports.isEmpty()) {
                item {
                    BeastEmptyState(
                        icon = Icons.Default.Biotech,
                        title = "No Confirmed InBody Scans Yet",
                        description = "Add your verified InBody report printout manually. Personal health values are never pre-populated without your confirmation.",
                        actionLabel = "Add Confirmed InBody Scan",
                        onAction = {
                            editingReport = null
                            showReportDialog = true
                        }
                    )
                }
            } else {
                items(state.inBodyReports, key = { it.id }) { r ->
                    BeastCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${r.deviceName} • ${r.testDate}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(if (r.isConfirmed) "Confirmed by user" else "Pending confirmation", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            }
                            Row {
                                IconButton(onClick = {
                                    editingReport = r
                                    showReportDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Scan", tint = beast.gold)
                                }
                                IconButton(onClick = { viewModel.deleteInBodyReport(r) }) {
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

    if (showReportDialog) {
        val initial = editingReport
        var date by remember(initial) { mutableStateOf(initial?.testDate ?: DateUtils.todayIso()) }
        var device by remember(initial) { mutableStateOf(initial?.deviceName ?: "InBody 260") }
        var weight by remember(initial) { mutableStateOf(initial?.weightKg?.toString() ?: "") }
        var bf by remember(initial) { mutableStateOf(initial?.bodyFatPct?.toString() ?: "") }
        var smm by remember(initial) { mutableStateOf(initial?.skeletalMuscleKg?.toString() ?: "") }
        var fatMass by remember(initial) { mutableStateOf(initial?.fatMassKg?.toString() ?: "") }
        var ffm by remember(initial) { mutableStateOf(initial?.fatFreeMassKg?.toString() ?: "") }
        var bmr by remember(initial) { mutableStateOf(initial?.bmrKcal?.toString() ?: "") }
        var visceral by remember(initial) { mutableStateOf(initial?.visceralFatLevel?.toString() ?: "") }
        var whr by remember(initial) { mutableStateOf(initial?.waistHipRatio?.toString() ?: "") }
        var score by remember(initial) { mutableStateOf(initial?.inBodyScore?.toString() ?: "") }
        var lArmL by remember(initial) { mutableStateOf(initial?.segLeanLeftArm?.toString() ?: "") }
        var rArmL by remember(initial) { mutableStateOf(initial?.segLeanRightArm?.toString() ?: "") }
        var trunkL by remember(initial) { mutableStateOf(initial?.segLeanTrunk?.toString() ?: "") }
        var lLegL by remember(initial) { mutableStateOf(initial?.segLeanLeftLeg?.toString() ?: "") }
        var rLegL by remember(initial) { mutableStateOf(initial?.segLeanRightLeg?.toString() ?: "") }
        var photoPath by remember(initial) { mutableStateOf(initial?.photoPath) }
        var confirmed by remember(initial) { mutableStateOf(initial?.isConfirmed ?: true) }

        val scanPhotoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModel.attachInBodyPhoto(uri) { savedPath ->
                    photoPath = savedPath
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(if (initial == null) "Add Confirmed InBody Report" else "Edit InBody Report") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Test Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(value = device, onValueChange = { device = it }, label = { Text("Device (e.g. InBody 260)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight kg*") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bf, onValueChange = { bf = it }, label = { Text("Body Fat %") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = smm, onValueChange = { smm = it }, label = { Text("Muscle kg") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = fatMass, onValueChange = { fatMass = it }, label = { Text("Fat Mass kg") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = ffm, onValueChange = { ffm = it }, label = { Text("FFM kg") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bmr, onValueChange = { bmr = it }, label = { Text("BMR kcal") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = visceral, onValueChange = { visceral = it }, label = { Text("Visceral Lvl") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = whr, onValueChange = { whr = it }, label = { Text("WHR") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = score, onValueChange = { score = it }, label = { Text("Score") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Text("Optional Segmental Lean Mass (kg)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = lArmL, onValueChange = { lArmL = it }, label = { Text("L Arm") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = rArmL, onValueChange = { rArmL = it }, label = { Text("R Arm") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = trunkL, onValueChange = { trunkL = it }, label = { Text("Trunk") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = lLegL, onValueChange = { lLegL = it }, label = { Text("L Leg") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = rLegL, onValueChange = { rLegL = it }, label = { Text("R Leg") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                scanPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (photoPath == null) "Attach Printout Photo (Private)" else "Replace Attached Scan Photo ✓")
                        }
                        if (!photoPath.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            AsyncImage(
                                model = File(photoPath!!),
                                contentDescription = "Selected InBody printout preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                            Text("Verified against original InBody printout", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val w = weight.toDoubleOrNull()
                    if (w != null && w > 0) {
                        viewModel.saveInBodyReport(
                            InBodyReportEntity(
                                id = initial?.id ?: 0,
                                testDate = date.ifBlank { DateUtils.todayIso() },
                                deviceName = device.ifBlank { "InBody" },
                                isConfirmed = confirmed,
                                weightKg = w,
                                heightCm = state.profile.heightCm,
                                bodyFatPct = bf.toDoubleOrNull(),
                                skeletalMuscleKg = smm.toDoubleOrNull(),
                                fatMassKg = fatMass.toDoubleOrNull(),
                                fatFreeMassKg = ffm.toDoubleOrNull(),
                                bmrKcal = bmr.toIntOrNull(),
                                visceralFatLevel = visceral.toIntOrNull(),
                                waistHipRatio = whr.toDoubleOrNull(),
                                inBodyScore = score.toIntOrNull(),
                                segLeanLeftArm = lArmL.toDoubleOrNull(),
                                segLeanRightArm = rArmL.toDoubleOrNull(),
                                segLeanTrunk = trunkL.toDoubleOrNull(),
                                segLeanLeftLeg = lLegL.toDoubleOrNull(),
                                segLeanRightLeg = rLegL.toDoubleOrNull(),
                                photoPath = photoPath
                            )
                        )
                        showReportDialog = false
                    }
                }) { Text(if (initial == null) "Save Confirmed Scan" else "Update Scan") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }
}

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
