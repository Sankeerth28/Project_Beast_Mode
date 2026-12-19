package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.data.health.BeastHealthConnectManager
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlin.math.roundToInt

// =============================================================================
// 1. HABITS & WEEKLY DISCIPLINE SYSTEM (Section 21)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val colors = com.example.ui.theme.AscensionTheme.colors
    val today = remember { DateUtils.todayIso() }
    val last7 = remember(today) { DateUtils.lastNDates(7, today) }
    val discipline = remember(state.sessions, state.foodLogs, state.sleepLogs, state.stepLogs, state.expenses, state.goals) {
        viewModel.computeCurrentWeekDiscipline(state)
    }
    val todayMap = remember(state.habitLogs, today) {
        state.habitLogs.filter { it.localDate == today }.associate { it.habitKey to it.isCompleted }
    }

    // Honest 7-day activity classification: Active Log vs Planned/Medical Rest vs No Log Recorded
    val plannedRestDates = remember(state.recoveryLogs) {
        state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
    }
    val activeLoggedDates = remember(state.sessions, state.foodLogs, state.sleepLogs, state.stepLogs, state.habitLogs) {
        (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.sleepLogs.map { it.localDate } +
                state.stepLogs.filter { it.steps > 0 }.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
    }
    val completedHabitsToday = state.habitDefinitions.count { todayMap[it.key] == true }
    var showScoringRules by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    titleContentColor = colors.textPrimary
                ),
                title = {
                    Text(
                        "Weekly Discipline",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .testTag("weekly_discipline_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Weekly Discipline Score Hero Card + 6 Pillar Breakdown
            item(key = "discipline_hero") {
                val classAccent = when (discipline.classification) {
                    "Exceptional" -> colors.lime
                    "Strong" -> colors.emerald
                    "Foundation" -> colors.champagneGold
                    "Adjust" -> colors.systemBlue
                    else -> colors.textMuted
                }
                com.example.ui.components.AscensionSurfaceCard(
                    elevated = true,
                    accentColor = colors.spartanGold.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.testTag("weekly_discipline_score_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "WEEKLY DISCIPLINE SCORE",
                                    style = com.example.ui.theme.AscensionTextStyles.sectionKicker,
                                    color = colors.champagneGold
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${discipline.score}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        modifier = Modifier.testTag("weekly_discipline_score_value")
                                    )
                                    Text(
                                        text = "/ 100",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textMuted,
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                                Text(
                                    text = "Data completeness: ${discipline.dataCompletenessPct}% · Rest days honored",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            com.example.ui.components.AscensionNutritionRing(
                                progress = (discipline.score / 100f).coerceIn(0f, 1f),
                                centerValue = "${discipline.score}%",
                                centerSubtitle = discipline.classification,
                                ringColor = classAccent,
                                size = 94.dp,
                                strokeWidth = 9.dp
                            )
                        }

                        HorizontalDivider(color = colors.border)

                        // 6 Pillar Visual Bars (preserving exact weights: 30/20/20/10/10/10)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            discipline.breakdown.forEach { (pillar, pts) ->
                                val maxPts = when (pillar) {
                                    "Workouts" -> 30.0
                                    "Protein", "Sleep" -> 20.0
                                    else -> 10.0
                                }
                                val barColor = when (pillar) {
                                    "Workouts" -> colors.lime
                                    "Protein" -> colors.spartanGold
                                    "Sleep" -> colors.violet
                                    "Steps" -> colors.systemBlue
                                    "Calories" -> colors.emerald
                                    else -> colors.champagneGold
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pillar,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "$pts / ${maxPts.roundToInt()} pts",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (pts / maxPts).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = barColor,
                                        trackColor = colors.background
                                    )
                                }
                            }
                        }

                        // Expandable Scoring Rules Transparency Disclosure
                        TextButton(
                            onClick = { showScoringRules = !showScoringRules },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("discipline_rules_toggle")
                        ) {
                            Text(
                                text = if (showScoringRules) "Hide Scoring Rules" else "How Weekly Discipline Is Scored",
                                color = colors.systemBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (showScoringRules) {
                            Text(
                                text = "Weights: Workouts (30), Protein (20), Sleep (20), Steps (10), Calorie Logging (10), Fitness Budget (10). Planned and medical rest days are never penalized. Missing logs are shown separately as unlogged days rather than judged as failures.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.testTag("discipline_rules_explanation")
                            )
                        }
                    }
                }
            }

            // 2. 7-Day Calendar Activity Matrix (Active vs Planned Rest vs No Log)
            item(key = "discipline_calendar_matrix") {
                com.example.ui.components.AscensionSurfaceCard(
                    accentColor = colors.systemBlue.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("weekly_discipline_calendar_matrix")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LAST 7 DAYS ACTIVITY",
                                style = com.example.ui.theme.AscensionTextStyles.sectionKicker,
                                color = colors.systemBlue
                            )
                            Text(
                                text = "${last7.count { it in activeLoggedDates }} / 7 logged",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.champagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            last7.forEach { dateIso ->
                                val isRest = dateIso in plannedRestDates
                                val isLogged = dateIso in activeLoggedDates
                                val isToday = dateIso == today
                                val cellBg = when {
                                    isLogged -> colors.emerald.copy(alpha = 0.22f)
                                    isRest -> colors.systemBlue.copy(alpha = 0.20f)
                                    else -> colors.background
                                }
                                val cellBorder = when {
                                    isToday -> colors.champagneGold
                                    isLogged -> colors.emerald.copy(alpha = 0.72f)
                                    isRest -> colors.systemBlue.copy(alpha = 0.65f)
                                    else -> colors.border
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cellBg)
                                        .border(if (isToday) 1.5.dp else 1.dp, cellBorder, RoundedCornerShape(10.dp))
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = DateUtils.shortDate(dateIso).take(3),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) colors.champagneGold else colors.textMuted,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = when {
                                            isLogged -> Icons.Default.CheckCircle
                                            isRest -> Icons.Default.SelfImprovement
                                            else -> Icons.Default.Remove
                                        },
                                        contentDescription = when {
                                            isLogged -> "$dateIso logged"
                                            isRest -> "$dateIso planned rest"
                                            else -> "$dateIso no log recorded"
                                        },
                                        tint = when {
                                            isLogged -> colors.emerald
                                            isRest -> colors.systemBlue
                                            else -> colors.textMuted
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DisciplineLegendDot("Logged", colors.emerald)
                            DisciplineLegendDot("Planned Rest", colors.systemBlue)
                            DisciplineLegendDot("No Log Yet", colors.textMuted)
                        }
                    }
                }
            }

            // 3. Today's Non-Negotiables Header
            item(key = "habits_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TODAY'S NON-NEGOTIABLES (${DateUtils.shortDate(today)})",
                        style = com.example.ui.theme.AscensionTextStyles.sectionKicker,
                        color = colors.lime
                    )
                    BeastBadge("$completedHabitsToday / ${state.habitDefinitions.size}", colors.lime)
                }
            }

            // 4. Compact Habit Rows with 7-day strip & 48dp accessible toggle
            items(state.habitDefinitions, key = { it.key }) { habit ->
                val checked = todayMap[habit.key] == true
                val weekCount = last7.count { d ->
                    state.habitLogs.any { it.localDate == d && it.habitKey == habit.key && it.isCompleted }
                }
                com.example.ui.components.AscensionSurfaceCard(
                    accentColor = if (checked) colors.emerald.copy(alpha = 0.65f) else colors.border,
                    onClick = { viewModel.toggleHabit(habit.key, !checked, today) },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("habit_row_${habit.key}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$weekCount/7d",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (weekCount >= 5) colors.emerald else colors.textMuted
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                last7.forEach { d ->
                                    val done = state.habitLogs.any { it.localDate == d && it.habitKey == habit.key && it.isCompleted }
                                    val restDay = d in plannedRestDates
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                when {
                                                    done -> colors.lime
                                                    restDay -> colors.systemBlue.copy(alpha = 0.45f)
                                                    else -> colors.border
                                                }
                                            )
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { viewModel.toggleHabit(habit.key, it, today) },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("habit_toggle_${habit.key}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DisciplineLegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = com.example.ui.theme.AscensionTheme.colors.textMuted
        )
    }
}

// =============================================================================
// 2. SLEEP, RECOVERY, CARDIO, HYDRATION & STEPS (Sections 23 & 24)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    val today = remember { DateUtils.todayIso() }
    val todayWater = state.waterLogs.filter { it.localDate == today }.sumOf { it.amountMl }
    val todaySteps = state.stepLogs.find { it.localDate == today }?.steps ?: 0

    val hcAvailability = remember(context) { BeastHealthConnectManager.checkAvailability(context) }

    var sleepHours by remember { mutableStateOf("7.5") }
    var bedTime by remember { mutableStateOf("22:00") }
    var wakeTime by remember { mutableStateOf("05:30") }
    var sleepQuality by remember { mutableIntStateOf(4) }

    var energy by remember { mutableIntStateOf(4) }
    var soreness by remember { mutableIntStateOf(2) }
    var stress by remember { mutableIntStateOf(3) }
    var isPlannedRest by remember { mutableStateOf(false) }

    var cardioType by remember { mutableStateOf("Incline Walk") }
    var cardioMins by remember { mutableStateOf("20") }
    var stepsInput by remember(todaySteps) { mutableStateOf(if (todaySteps > 0) todaySteps.toString() else "") }

    val avgSleep7d = remember(state.sleepLogs) {
        val last7 = state.sleepLogs.take(7)
        if (last7.isEmpty()) null else BeastCalculations.round1(last7.map { it.durationHours }.average())
    }
    var showGuardianDialog by remember { mutableStateOf(false) }
    var previewRecoveryMovement by remember { mutableStateOf<com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sleep, Recovery & Cardio") },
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
            if (avgSleep7d != null && avgSleep7d < 7.0) {
                item {
                    BeastCard(accentBorder = beast.recovery) {
                        Text("SLEEP SHIELD ALERT", style = MaterialTheme.typography.labelSmall, color = beast.recovery)
                        Text(
                            "Recent sleep averaged ${avgSleep7d}h (< 7.0h target). Prioritize a 10 PM bedtime, consider Busy Mode (30m) or reduced volume today, and hold weights steady.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Sleep Logger
            item {
                BeastCard {
                    Text("LOG SLEEP (TARGET 7–9 HOURS)", style = MaterialTheme.typography.labelSmall, color = beast.recovery)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = bedTime, onValueChange = { bedTime = it }, label = { Text("Bed") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = wakeTime, onValueChange = { wakeTime = it }, label = { Text("Wake") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sleepHours, onValueChange = { sleepHours = it }, label = { Text("Hours") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Quality:", style = MaterialTheme.typography.labelMedium)
                        (1..5).forEach { q ->
                            FilterChip(selected = sleepQuality == q, onClick = { sleepQuality = q }, label = { Text("$q") })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            sleepHours.toDoubleOrNull()?.let {
                                viewModel.logSleep(bedTime, wakeTime, it, sleepQuality, "", today)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Save Sleep Log") }
                }
            }

            // Readiness Check-In (Conservative, Not Clinical)
            item {
                BeastCard {
                    Text("DAILY READINESS CHECK-IN (CONSERVATIVE)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Text("Subjective check-in, not a clinical score.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Spacer(Modifier.height(8.dp))
                    RatingSelectorRow("Energy (1–5)", energy) { energy = it }
                    RatingSelectorRow("Soreness (1–5)", soreness) { soreness = it }
                    RatingSelectorRow("Daily Stress (1–5)", stress) { stress = it }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Planned / Medical Rest Day (No penalty)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = isPlannedRest, onCheckedChange = { isPlannedRest = it })
                    }
                    Button(
                        onClick = { viewModel.saveRecovery(energy, soreness, stress, null, isPlannedRest, "", today) },
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) { Text("Save Readiness") }
                }
            }

            // Hydration & Manual Steps
            item {
                BeastCard {
                    Text("HYDRATION & MANUAL STEPS", style = MaterialTheme.typography.labelSmall, color = beast.hydration)
                    Text("Today's Fluids: $todayWater / ${state.goals.waterTargetMl} ml", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(250, 500, 750).forEach { ml ->
                            OutlinedButton(onClick = { viewModel.addWater(ml, today) }, modifier = Modifier.weight(1f)) {
                                Text("+${ml}ml")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = stepsInput,
                            onValueChange = { stepsInput = it },
                            label = { Text("Manual Steps (Target ${state.goals.stepsTarget})") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { stepsInput.toIntOrNull()?.let { viewModel.saveSteps(it, today) } },
                            modifier = Modifier.height(54.dp)
                        ) { Text("Save") }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (hcAvailability == BeastHealthConnectManager.AvailabilityStatus.AVAILABLE) {
                        val hcPermLauncher = rememberLauncherForActivityResult(
                            contract = PermissionController.createRequestPermissionResultContract()
                        ) { granted ->
                            if (granted.isNotEmpty()) {
                                viewModel.saveSettings(state.settings.copy(healthConnectEnabled = true))
                                viewModel.syncHealthConnect()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.syncHealthConnect() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Health Connect")
                            }
                            TextButton(onClick = { hcPermLauncher.launch(BeastHealthConnectManager.readPermissions) }) {
                                Text("Permissions", color = beast.hydration)
                            }
                        }
                    } else {
                        Text(
                            "Manual step & sleep logging works 100% offline. Optional Health Connect sync activates automatically on supported devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                }
            }

            // Cardio & Mobility Logger (Thursday Option)
            item {
                BeastCard {
                    Text("CARDIO & MOBILITY (NO AUTO CALORIE ADDITIONS)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Incline Walk", "Cycling", "Walking", "Mobility")) { c ->
                            FilterChip(selected = cardioType == c, onClick = { cardioType = c }, label = { Text(c) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = cardioMins,
                            onValueChange = { cardioMins = it },
                            label = { Text("Duration (min)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                cardioMins.toIntOrNull()?.let { m ->
                                    if (m > 0) viewModel.logCardio(cardioType, m, null, "Moderate", null, "")
                                }
                            },
                            modifier = Modifier.height(54.dp)
                        ) { Text("Log") }
                    }
                    if (state.cardioSessions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        state.cardioSessions.take(5).forEach { cs ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${DateUtils.shortDate(cs.localDate)} • ${cs.activityType}", style = MaterialTheme.typography.bodySmall)
                                Text("${cs.durationMin} min", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            }
                        }
                    }
                }
            }

            // Phase 5.8F — Active Recovery, Complete Rest Day & Heuristic Muscle Recovery
            item {
                ActiveRecoveryAndMuscleHeuristicSection(
                    state = state,
                    onPreview3D = { mov -> previewRecoveryMovement = mov },
                    onLogRecovery = { isRest, durSec, summary, movIds ->
                        viewModel.logActiveRecoveryOrRestDay(isRest, durSec, summary, movIds)
                    },
                    onOpenGuardian = { showGuardianDialog = true }
                )
            }
        }
    }

    if (showGuardianDialog) {
        GuardianSafetyCentreDialog(
            state = state,
            sessionId = state.activeDraftSession?.id,
            onSaveDiscomfort = { regionKey, side, kind, sev, onset, swelling, clinician, notes ->
                viewModel.saveBodyDiscomfortReport(regionKey, side, kind, sev, onset, swelling, clinician, notes)
            },
            onResolveDiscomfort = { id -> viewModel.resolveBodyDiscomfortReport(id) },
            onTriggerSafetyStop = { reason -> viewModel.triggerGuardianSafetyStop(state.activeDraftSession?.id, reason) },
            onDismiss = { showGuardianDialog = false }
        )
    }

    previewRecoveryMovement?.let { mov ->
        com.example.ui.three_d.FullscreenExercise3DDialog(
            exerciseId = mov.id,
            exerciseName = mov.displayName,
            primaryMuscle = mov.targetMuscles.firstOrNull() ?: "Mobility",
            secondaryMuscles = mov.targetMuscles.drop(1).joinToString(", "),
            equipment = mov.requiredEquipment,
            techniqueCues = mov.coachingCue,
            safetyNotes = mov.safetyPrecaution,
            onGraphicsQualityChange = { tier -> com.example.ui.three_d.AscensionGraphicsPreferences.setQuality(context, tier) },
            onDismiss = { previewRecoveryMovement = null }
        )
    }
}

@Composable
private fun RatingSelectorRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..5).forEach { n ->
                FilterChip(selected = value == n, onClick = { onChange(n) }, label = { Text("$n") })
            }
        }
    }
}

// =============================================================================
// 3. CHALLENGES, ACHIEVEMENTS & BEAST XP (Section 22)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengesXpScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val totalXp = state.xpTransactions.sumOf { it.xpAmount }
    val level = BeastCalculations.levelForXp(totalXp)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Challenges & Beast XP") },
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
                BeastCard(accentBorder = beast.gold) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("BEAST RANK (NO SPENDING REQUIRED)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            Text(
                                "Level ${level.levelIndex} • ${level.name}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = beast.textPrimary,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                "${level.currentXp} XP" + (level.nextLevelXp?.let { " / $it XP to next rank" } ?: " • MAX RANK"),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.lime
                            )
                        }
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = beast.gold, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { level.progressFraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = beast.gold,
                        trackColor = beast.border
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "XP rules: Beast 50, Busy 35, Survival 25, Protein 20, Sleep 20, Steps 15, Hydration 10, Prep 10, Review 50, PR 30, Recovery 20. Duplicate XP is automatically blocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }

            item { Text("ACTIVE & AVAILABLE CHALLENGES", style = MaterialTheme.typography.labelSmall, color = beast.lime) }
            items(state.challenges, key = { it.key }) { ch ->
                BeastCard(accentBorder = if (ch.isActive) beast.lime.copy(alpha = 0.5f) else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(ch.description, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${ch.completedDays} / ${ch.durationDays} days" + if (ch.isCompleted) " • COMPLETED" else "",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.gold
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ch.isActive && !ch.isCompleted) {
                            Button(onClick = { viewModel.advanceChallengeDay(ch) }, modifier = Modifier.weight(1f)) {
                                Text("Check In Day +1")
                            }
                        }
                        OutlinedButton(onClick = { viewModel.toggleChallenge(ch) }, modifier = Modifier.weight(1f)) {
                            Text(if (ch.isActive) "Pause" else "Start Challenge")
                        }
                    }
                }
            }

            item { Text("ACHIEVEMENTS (${state.achievements.count { it.isUnlocked }}/${state.achievements.size})", style = MaterialTheme.typography.labelSmall, color = beast.gold) }
            items(state.achievements, key = { it.key }) { ach ->
                BeastCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(ach.description, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        BeastBadge(
                            if (ach.isUnlocked) "UNLOCKED" else "+${ach.xpReward} XP",
                            if (ach.isUnlocked) beast.lime else beast.textMuted
                        )
                    }
                }
            }
        }
    }
}
