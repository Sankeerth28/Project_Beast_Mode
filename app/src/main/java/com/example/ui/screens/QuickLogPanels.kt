package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AiNutritionEngine
import com.example.core.BandTensionLevel
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.core.TargetSummarySpec
import com.example.data.db.ExerciseEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.SupplementEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.theme.LocalBeastColors

@Composable
fun QuickHydrationPanel(
    todayWaterMl: Int,
    waterTargetMl: Int,
    bottleSizeMl: Int,
    onAddWater: (Int) -> Unit,
    onUndoWater: () -> Unit
) {
    val colors = LocalBeastColors.current
    var customText by remember { mutableStateOf("350") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Today: $todayWaterMl / $waterTargetMl ml",
            style = MaterialTheme.typography.titleMedium,
            color = colors.hydration,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(100, 250, 500, bottleSizeMl).distinct().forEach { ml ->
                Button(
                    onClick = { onAddWater(ml) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_water_$ml"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Text("+$ml", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customText,
                onValueChange = { customText = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Custom ml") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val v = customText.toIntOrNull()
                    if (v != null && v in 50..3000) onAddWater(v)
                }
            ) {
                Text("Add")
            }
            OutlinedButton(onClick = onUndoWater) {
                Text("Undo")
            }
        }
    }
}

data class QuickSetLogSubmission(
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val durationSec: Int? = null,
    val distanceMeters: Double? = null,
    val bandColorOrTension: String? = null,
    val leftReps: Int? = null,
    val rightReps: Int? = null,
    val leftDurationSec: Int? = null,
    val rightDurationSec: Int? = null
)

@Composable
fun QuickWorkoutSetPanel(
    draftSession: WorkoutSessionEntity?,
    focusedSet: WorkoutSetEntity?,
    focusedExercise: ExerciseEntity? = null,
    finishConfirmMode: Boolean,
    onStartWorkout: () -> Unit,
    onLogSet: (QuickSetLogSubmission) -> Unit,
    onUndoSet: () -> Unit,
    onNextExercise: () -> Unit,
    onTogglePause: () -> Unit,
    onConfirmFinish: (String) -> Unit,
    previousPerfLabel: String? = null
) {
    val colors = LocalBeastColors.current
    val trackingType = remember(focusedSet?.id, focusedSet?.trackingType, focusedExercise?.trackingType) {
        if (focusedSet != null) ExerciseTrackingTypes.resolveForSet(focusedSet, focusedExercise)
        else ExerciseTrackingType.WEIGHTED_STRENGTH
    }
    val descriptor = remember(trackingType) { ExerciseTrackingTypes.descriptorFor(trackingType) }

    var weightText by remember(focusedSet?.id) {
        mutableStateOf(
            focusedSet?.weightKg?.let { if (it == 0.0) "" else if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()
        )
    }
    var repsText by remember(focusedSet?.id) {
        mutableStateOf(focusedSet?.reps?.takeIf { it > 0 }?.toString() ?: if (descriptor.usesReps && !descriptor.repsOptional) "10" else "")
    }
    var durationText by remember(focusedSet?.id) {
        val initDur = focusedSet?.durationSec ?: focusedSet?.targetDurationSec ?: descriptor.defaultTargetDurationSec ?: 30
        mutableStateOf(initDur.toString())
    }
    var leftDurText by remember(focusedSet?.id) {
        val initL = focusedSet?.leftDurationSec ?: focusedSet?.targetDurationSec ?: descriptor.defaultTargetDurationSec ?: 30
        mutableStateOf(initL.toString())
    }
    var rightDurText by remember(focusedSet?.id) {
        val initR = focusedSet?.rightDurationSec ?: focusedSet?.targetDurationSec ?: descriptor.defaultTargetDurationSec ?: 30
        mutableStateOf(initR.toString())
    }
    var leftRepsText by remember(focusedSet?.id) {
        mutableStateOf(focusedSet?.leftReps?.toString() ?: focusedSet?.reps?.takeIf { it > 0 }?.toString() ?: "10")
    }
    var rightRepsText by remember(focusedSet?.id) {
        mutableStateOf(focusedSet?.rightReps?.toString() ?: focusedSet?.reps?.takeIf { it > 0 }?.toString() ?: "10")
    }
    var distanceText by remember(focusedSet?.id) {
        mutableStateOf(focusedSet?.distanceMeters?.takeIf { it > 0.0 }?.toInt()?.toString() ?: "100")
    }
    var selectedBand by remember(focusedSet?.id) {
        mutableStateOf(focusedSet?.bandColorOrTension?.ifBlank { null } ?: BandTensionLevel.MEDIUM.key)
    }
    var finishNotes by remember { mutableStateOf("") }

    if (draftSession == null) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "No active workout session in progress.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
            Button(
                onClick = onStartWorkout,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_start_workout_btn")
            ) {
                Text("Start Today's Workout")
            }
        }
        return
    }

    if (finishConfirmMode) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Finish ${draftSession.templateTitle}?",
                style = MaterialTheme.typography.titleMedium,
                color = colors.gold,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Confirming calculates total tonnage, detects PRs, awards duplicate-safe XP, and clears the active workout notification.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
            OutlinedTextField(
                value = finishNotes,
                onValueChange = { finishNotes = it },
                label = { Text("Optional session note") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onConfirmFinish(finishNotes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_confirm_finish_workout_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Confirm & Complete Workout")
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                focusedSet?.exerciseName ?: draftSession.templateTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.gold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (focusedSet != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.lime.copy(alpha = 0.14f)
                ) {
                    Text(
                        trackingType.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.lime,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        if (focusedSet != null) {
            val targetStr = ExerciseTrackingTypes.formatTarget(
                TargetSummarySpec(
                    trackingType = trackingType,
                    targetRepMin = focusedSet.targetRepMin,
                    targetRepMax = focusedSet.targetRepMax,
                    targetDurationSec = focusedSet.targetDurationSec ?: focusedExercise?.defaultDurationSec,
                    isUnilateral = focusedExercise?.isUnilateral == true
                )
            )
            val metaLine = buildString {
                append("Set ${focusedSet.setNumber} · Target $targetStr")
                if (!previousPerfLabel.isNullOrBlank()) append(" · Last: $previousPerfLabel")
            }
            Text(
                metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )

            when (trackingType) {
                ExerciseTrackingType.ISOMETRIC_HOLD,
                ExerciseTrackingType.STATIC_STRETCH,
                ExerciseTrackingType.BREATHING_RECOVERY -> {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Hold / Duration (seconds)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("quick_duration_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-5 to "-5s", 5 to "+5s", 15 to "+15s").forEach { (delta, lbl) ->
                            OutlinedButton(
                                onClick = {
                                    val cur = durationText.toIntOrNull() ?: 30
                                    durationText = (cur + delta).coerceIn(5, 1800).toString()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text(lbl) }
                        }
                    }
                }

                ExerciseTrackingType.UNILATERAL_TIMED -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = leftDurText,
                            onValueChange = { leftDurText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Left (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("quick_left_duration_input")
                        )
                        OutlinedTextField(
                            value = rightDurText,
                            onValueChange = { rightDurText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Right (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("quick_right_duration_input")
                        )
                    }
                }

                ExerciseTrackingType.UNILATERAL_REPS -> {
                    if (descriptor.usesWeight) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Weight per side (kg, optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = leftRepsText,
                            onValueChange = { leftRepsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Left Reps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rightRepsText,
                            onValueChange = { rightRepsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Right Reps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ExerciseTrackingType.RESISTANCE_BAND -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BandTensionLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedBand.equals(lvl.key, ignoreCase = true),
                                onClick = { selectedBand = lvl.key },
                                label = { Text(lvl.label.substringBefore(" (")) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Reps") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ExerciseTrackingType.CARDIO_DURATION_DISTANCE,
                ExerciseTrackingType.LOADED_CARRY -> {
                    if (trackingType == ExerciseTrackingType.LOADED_CARRY) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Weight per hand (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = distanceText,
                            onValueChange = { distanceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Distance (m)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Duration (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ExerciseTrackingType.DYNAMIC_MOBILITY,
                ExerciseTrackingType.CONDITIONING -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Duration (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Reps (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ExerciseTrackingType.BODYWEIGHT_REPS,
                ExerciseTrackingType.INDEPENDENT_WEIGHTS,
                ExerciseTrackingType.WEIGHTED_STRENGTH -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = {
                                Text(
                                    when (trackingType) {
                                        ExerciseTrackingType.BODYWEIGHT_REPS -> "Added Load (kg, opt)"
                                        ExerciseTrackingType.INDEPENDENT_WEIGHTS -> "Per Hand (kg)"
                                        else -> "Weight (kg)"
                                    }
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Reps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val w = weightText.toDoubleOrNull() ?: focusedSet.weightKg
                        val r = repsText.toIntOrNull() ?: focusedSet.reps
                        val dur = durationText.toIntOrNull()
                        val lDur = leftDurText.toIntOrNull()
                        val rDur = rightDurText.toIntOrNull()
                        val lReps = leftRepsText.toIntOrNull()
                        val rReps = rightRepsText.toIntOrNull()
                        val dist = distanceText.toDoubleOrNull()
                        val submission = when (trackingType) {
                            ExerciseTrackingType.ISOMETRIC_HOLD,
                            ExerciseTrackingType.STATIC_STRETCH,
                            ExerciseTrackingType.BREATHING_RECOVERY -> QuickSetLogSubmission(
                                durationSec = (dur ?: 30).coerceAtLeast(1)
                            )
                            ExerciseTrackingType.UNILATERAL_TIMED -> {
                                val l = (lDur ?: 30).coerceAtLeast(1)
                                val rt = (rDur ?: 30).coerceAtLeast(1)
                                QuickSetLogSubmission(
                                    durationSec = l + rt,
                                    leftDurationSec = l,
                                    rightDurationSec = rt
                                )
                            }
                            ExerciseTrackingType.UNILATERAL_REPS -> QuickSetLogSubmission(
                                weightKg = w,
                                reps = maxOf(lReps ?: 0, rReps ?: 0, r),
                                leftReps = lReps,
                                rightReps = rReps
                            )
                            ExerciseTrackingType.RESISTANCE_BAND -> QuickSetLogSubmission(
                                reps = r.coerceAtLeast(1),
                                bandColorOrTension = selectedBand
                            )
                            ExerciseTrackingType.CARDIO_DURATION_DISTANCE,
                            ExerciseTrackingType.LOADED_CARRY -> QuickSetLogSubmission(
                                weightKg = if (trackingType == ExerciseTrackingType.LOADED_CARRY) w else 0.0,
                                durationSec = dur,
                                distanceMeters = dist
                            )
                            ExerciseTrackingType.DYNAMIC_MOBILITY,
                            ExerciseTrackingType.CONDITIONING -> QuickSetLogSubmission(
                                reps = r,
                                durationSec = dur
                            )
                            else -> QuickSetLogSubmission(weightKg = w, reps = r.coerceAtLeast(1))
                        }
                        onLogSet(submission)
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .heightIn(min = 48.dp)
                        .testTag("quick_log_set_btn")
                ) {
                    Text("Log Set")
                }
                OutlinedButton(
                    onClick = onUndoSet,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Undo") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onNextExercise,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Next Exercise") }
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(if (draftSession.pausedAtMs != null) "Resume" else "Pause")
                }
            }
        }
    }
}

@Composable
fun QuickBarcodeAndLabelPanel(
    barcodes: List<PackagedFoodBarcodeEntity>,
    barcodeLookupResult: com.example.data.nutrition.BarcodeProductLookupService.ProductLookupResult?,
    detailedOcrPreview: com.example.core.FuelScannerIntelligence.DetailedNutritionLabel?,
    prefillBarcodeForOcr: String,
    onScanBarcodeCamera: () -> Unit,
    onScanLabelCamera: () -> Unit,
    onPickLabelFromGallery: () -> Unit,
    onLookupBarcode: (String) -> Unit,
    onStartManualCreateForBarcode: (String) -> Unit,
    onDismissBarcodeLookup: () -> Unit,
    onDismissDetailedOcr: () -> Unit,
    onSavePackagedFood: (PackagedFoodBarcodeEntity) -> Unit
) {
    val colors = LocalBeastColors.current
    var barcodeInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Live Camera Barcode & Nutrition Label OCR",
            style = MaterialTheme.typography.titleSmall,
            color = colors.gold,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onScanBarcodeCamera,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("quick_scan_barcode_camera_btn")
            ) {
                Text("Scan Barcode", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onScanLabelCamera,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("quick_scan_label_ocr_btn")
            ) {
                Text("Scan Label", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = barcodeInput,
                onValueChange = { barcodeInput = it.filter { c -> c.isDigit() }.take(18) },
                label = { Text("Manual Barcode (EAN/UPC)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_barcode_input")
            )
            Button(
                onClick = { onLookupBarcode(barcodeInput) },
                enabled = barcodeInput.length >= 6,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_barcode_lookup_btn")
            ) {
                Text("Lookup")
            }
        }

        OutlinedButton(
            onClick = onPickLabelFromGallery,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("quick_pick_label_gallery_btn")
        ) {
            Text("Select Nutrition Label Photo from Gallery")
        }

        barcodeLookupResult?.let { lookup ->
            com.example.ui.scanner.BarcodeLookupStatusCard(
                result = lookup,
                onScanLabelForBarcode = { _ -> onScanLabelCamera() },
                onCreateManuallyForBarcode = { code -> onStartManualCreateForBarcode(code) },
                onRetryScan = onScanBarcodeCamera,
                onDismiss = onDismissBarcodeLookup
            )
        }

        detailedOcrPreview?.let { label ->
            com.example.ui.scanner.DetailedNutritionLabelReviewCard(
                label = label,
                prefillBarcode = prefillBarcodeForOcr.ifBlank { barcodeInput },
                onSavePackagedFood = onSavePackagedFood,
                onDismiss = onDismissDetailedOcr
            )
        }

        if (barcodes.isNotEmpty()) {
            Text("Saved Local Barcodes:", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
            barcodes.take(4).forEach { bc ->
                OutlinedButton(
                    onClick = { onLookupBarcode(bc.barcode) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${bc.productName} (${bc.servingSizeG.toInt()}g · ${bc.barcode})", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun QuickSupplementsAndRecoveryPanel(
    mode: String,
    activeSupplements: List<SupplementEntity>,
    takenTodayIds: Set<Long>,
    onTakeSupplement: (Long) -> Unit,
    onLogSleepRecovery: (Double?, Int, Int, Boolean) -> Unit,
    onLogBody: (Double?, Double?) -> Unit,
    onLogExpense: (Double, String, String) -> Unit,
    onLogCardio: (String, Int) -> Unit,
    onLogJournal: (String) -> Unit
) {
    val colors = LocalBeastColors.current
    var sleepText by remember { mutableStateOf("7.5") }
    var soreness by remember { mutableIntStateOf(2) }
    var energy by remember { mutableIntStateOf(4) }
    var weightText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var expNote by remember { mutableStateOf("") }
    var cardioMinText by remember { mutableStateOf("20") }
    var journalText by remember { mutableStateOf("") }

    when (mode) {
        "SUPPLEMENTS" -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Active Supplements", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                if (activeSupplements.isEmpty()) {
                    Text("No active supplements configured.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }
                activeSupplements.forEach { s ->
                    val taken = s.id in takenTodayIds
                    OutlinedButton(
                        onClick = { if (!taken) onTakeSupplement(s.id) },
                        enabled = !taken,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (taken) "✓ ${s.name} (Taken)" else "Mark Taken: ${s.name} (${s.doseText})")
                    }
                }
            }
        }
        "BODY" -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Body Check-In", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Weight (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = waistText,
                        onValueChange = { waistText = it },
                        label = { Text("Waist (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = { onLogBody(weightText.toDoubleOrNull(), waistText.toDoubleOrNull()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Measurement")
                }
            }
        }
        "EXPENSE" -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Fitness Expense", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = expNote,
                    onValueChange = { expNote = it },
                    label = { Text("Note (e.g., Eggs & Groceries)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt != null && amt > 0.0) onLogExpense(amt, "Food & Groceries", expNote)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Log Expense")
                }
            }
        }
        "CARDIO" -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Cardio / Walk", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = cardioMinText,
                    onValueChange = { cardioMinText = it.filter { c -> c.isDigit() } },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onLogCardio("Brisk Walk", cardioMinText.toIntOrNull() ?: 20) }, modifier = Modifier.weight(1f)) {
                        Text("Log Walk")
                    }
                    OutlinedButton(onClick = { onLogCardio("Cycling / Run", cardioMinText.toIntOrNull() ?: 20) }, modifier = Modifier.weight(1f)) {
                        Text("Log Cardio")
                    }
                }
            }
        }
        "JOURNAL" -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Reflection Note", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = journalText,
                    onValueChange = { journalText = it },
                    label = { Text("What went well today?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { if (journalText.isNotBlank()) onLogJournal(journalText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Journal Note")
                }
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sleep & Recovery Check-In", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = sleepText,
                    onValueChange = { sleepText = it },
                    label = { Text("Sleep Hours (e.g. 7.5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onLogSleepRecovery(sleepText.toDoubleOrNull(), soreness, energy, false) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Sleep & Recovery")
                    }
                    OutlinedButton(
                        onClick = { onLogSleepRecovery(null, soreness, energy, true) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mark Rest Day")
                    }
                }
            }
        }
    }
}
