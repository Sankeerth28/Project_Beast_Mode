package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.QuickLogActivity
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.data.db.BodyMeasurementEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastBarChart
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.components.BeastLineChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    var rangeDays by remember { mutableIntStateOf(30) } // 7, 30, 90, 180, 365, 9999
    var showLogMeasurementDialog by remember { mutableStateOf(false) }

    val today = remember { DateUtils.todayIso() }
    val cutoffDate = remember(rangeDays, today) {
        if (rangeDays >= 9000) "1900-01-01" else DateUtils.addDays(today, -rangeDays)
    }

    val filteredMeasurements = remember(state.measurements, cutoffDate) {
        state.measurements.filter { it.localDate >= cutoffDate }.sortedBy { it.localDate }
    }
    val weightPoints = filteredMeasurements.mapNotNull { m -> m.weightKg?.let { DateUtils.shortDate(m.localDate) to it } }
    val waistPoints = filteredMeasurements.mapNotNull { m -> m.waistCm?.let { DateUtils.shortDate(m.localDate) to it } }
    val latest = state.measurements.firstOrNull()
    val heightCm = state.profile.heightCm?.takeIf { it > 0.0 }

    val allDatedWeights = state.measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
    val rolling7d = BeastCalculations.rolling7DayAverage(allDatedWeights, today)
    val prev7d = BeastCalculations.rolling7DayAverage(allDatedWeights, DateUtils.addDays(today, -7))

    // Daily protein bars (last 7 days real data)
    val last7Dates = remember(today) { DateUtils.lastNDates(7, today) }
    val proteinBars = last7Dates.map { d ->
        val p = state.foodLogs.filter { it.localDate == d }.sumOf { it.proteinG }
        DateUtils.shortDate(d).take(2) to p
    }
    val calorieBars = last7Dates.map { d ->
        val c = state.foodLogs.filter { it.localDate == d }.sumOf { it.kcal }
        DateUtils.shortDate(d).take(2) to c
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("progress_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ANALYTICS & BODY COMPOSITION", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Text(
                        "Transformation Progress",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("progress_heading")
                    )
                }
                Button(
                    onClick = { showLogMeasurementDialog = true },
                    modifier = Modifier.testTag("log_measurement_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log")
                }
            }
        }

        // Quick Module Links
        item {
            val links = listOf(
                Triple("InBody Reports", Icons.Default.Biotech, BeastRoute.INBODY),
                Triple("Progress Photos", Icons.Default.PhotoCamera, BeastRoute.PHOTOS),
                Triple("12–24M Roadmap", Icons.Default.Timeline, BeastRoute.ROADMAP),
                Triple("Weekly / Monthly", Icons.Default.Assessment, BeastRoute.REPORTS)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(
                        onClick = {
                            context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_INBODY))
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("progress_scan_inbody_btn")
                    ) {
                        Icon(Icons.Default.Biotech, contentDescription = "Scan InBody", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan InBody")
                    }
                }
                items(links) { (label, icon, route) ->
                    FilledTonalButton(
                        onClick = { onNavigate(route) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label)
                    }
                }
            }
        }

        // Timeframe Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(7 to "7D", 30 to "30D", 90 to "90D", 180 to "6M", 365 to "1Y", 9999 to "All")) { (d, lbl) ->
                    FilterChip(selected = rangeDays == d, onClick = { rangeDays = d }, label = { Text(lbl) })
                }
            }
        }

        // Ratios & 7-Day Rolling Summary
        item {
            val bmiVal = if (latest?.weightKg != null && heightCm != null) BeastCalculations.bmi(latest.weightKg, heightCm) else null
            val whtr = if (heightCm != null) BeastCalculations.waistToHeightRatio(latest?.waistCm, heightCm) else null
            val whr = BeastCalculations.waistToHipRatio(latest?.waistCm, latest?.hipCm)
            val swr = BeastCalculations.shoulderToWaistRatio(latest?.shouldersCm, latest?.waistCm)
            val trendDelta = if (rolling7d != null && prev7d != null) BeastCalculations.round2(rolling7d - prev7d) else null

            BeastCard(accentBorder = beast.gold.copy(alpha = 0.4f)) {
                Text("VERIFIED RATIOS & ROLLING AVERAGES", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RatioTile("7d Weight", rolling7d?.let { "$it kg" } ?: "—")
                    RatioTile("Weekly Δ", trendDelta?.let { "${if (it > 0) "+$it" else "$it"} kg" } ?: "—")
                    RatioTile("Waist/Height", whtr?.toString() ?: "—")
                    RatioTile("Shoulder/Waist", swr?.toString() ?: "—")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (heightCm == null) {
                        "WHR: ${whr ?: "—"} • BMI: — (Add your height in Personalization or Profile to compute BMI & Waist/Height ratio)."
                    } else {
                        "WHR: ${whr ?: "—"} • BMI: ${bmiVal ?: "—"} (Never judge athletic physique by BMI alone; prioritize waist, strength & 7-day averages)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
            }
        }

        // Weight Trend Chart (Honest Real Data Only)
        item {
            BeastCard {
                Text("WEIGHT TREND (REAL LOGGED POINTS ONLY)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                Spacer(Modifier.height(8.dp))
                BeastLineChart(
                    points = weightPoints,
                    lineColor = beast.lime,
                    unitLabel = "kg",
                    emptyMessage = "Log morning weigh-ins 3–4x/week to plot your honest trend."
                )
            }
        }

        // Waist Trend Chart
        item {
            BeastCard {
                Text("WAIST CIRCUMFERENCE TREND (CM)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                Spacer(Modifier.height(8.dp))
                BeastLineChart(
                    points = waistPoints,
                    lineColor = beast.gold,
                    unitLabel = "cm",
                    emptyMessage = "Measure waist at navel level weekly to track fat loss & recomposition."
                )
            }
        }

        // 7-Day Protein & Calorie Bar Charts
        item {
            BeastCard {
                Text("LAST 7 DAYS — PROTEIN (g)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                Spacer(Modifier.height(8.dp))
                BeastBarChart(
                    bars = proteinBars,
                    barColor = beast.gold,
                    targetLine = state.goals.proteinTargetG.toDouble(),
                    unitLabel = "g"
                )
                Spacer(Modifier.height(14.dp))
                Text("LAST 7 DAYS — CALORIES (kcal)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                Spacer(Modifier.height(8.dp))
                BeastBarChart(
                    bars = calorieBars,
                    barColor = beast.lime,
                    targetLine = state.goals.dailyCalories.toDouble(),
                    unitLabel = "kcal"
                )
            }
        }

        // Recent Measurements History
        item {
            Text("MEASUREMENT HISTORY (${state.measurements.size})", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
        }
        if (state.measurements.isEmpty()) {
            item {
                BeastEmptyState(
                    icon = Icons.Default.Straighten,
                    title = "No Measurements Logged Yet",
                    description = "Record your fresh morning weight, waist, chest, shoulders, and arms to track real progress.",
                    actionLabel = "Log First Measurement",
                    onAction = { showLogMeasurementDialog = true }
                )
            }
        } else {
            items(state.measurements.take(15), key = { it.id }) { m ->
                BeastCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DateUtils.friendlyDate(m.localDate), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val summary = buildList {
                                m.weightKg?.let { add("${it}kg") }
                                m.waistCm?.let { add("Waist ${it}cm") }
                                m.shouldersCm?.let { add("Shoulders ${it}cm") }
                                m.chestCm?.let { add("Chest ${it}cm") }
                                m.upperArmCm?.let { add("Arm ${it}cm") }
                            }.joinToString(" • ")
                            Text(summary.ifBlank { "Check-in logged" }, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            if (m.notes.isNotBlank()) {
                                Text(m.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteMeasurement(m) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = beast.textMuted)
                        }
                    }
                }
            }
        }
    }

    if (showLogMeasurementDialog) {
        var weight by remember { mutableStateOf("") }
        var waist by remember { mutableStateOf("") }
        var hip by remember { mutableStateOf("") }
        var chest by remember { mutableStateOf("") }
        var shoulders by remember { mutableStateOf("") }
        var arm by remember { mutableStateOf("") }
        var thigh by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showLogMeasurementDialog = false },
            title = { Text("Log Body Measurements") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Measure morning fasted, tape snug without indenting skin.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight kg") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text("Waist cm") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hip, onValueChange = { hip = it }, label = { Text("Hip cm") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = shoulders, onValueChange = { shoulders = it }, label = { Text("Shoulders cm") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = chest, onValueChange = { chest = it }, label = { Text("Chest cm") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = arm, onValueChange = { arm = it }, label = { Text("Arm cm") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = thigh, onValueChange = { thigh = it }, label = { Text("Thigh cm (optional)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val m = BodyMeasurementEntity(
                        localDate = today,
                        weightKg = weight.toDoubleOrNull(),
                        waistCm = waist.toDoubleOrNull(),
                        hipCm = hip.toDoubleOrNull(),
                        chestCm = chest.toDoubleOrNull(),
                        shouldersCm = shoulders.toDoubleOrNull(),
                        upperArmCm = arm.toDoubleOrNull(),
                        thighCm = thigh.toDoubleOrNull(),
                        notes = notes.trim()
                    )
                    if (m.weightKg != null || m.waistCm != null || m.chestCm != null || m.shouldersCm != null) {
                        viewModel.logMeasurement(m)
                        showLogMeasurementDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showLogMeasurementDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RatioTile(label: String, value: String) {
    val beast = LocalBeastColors.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
        Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}
