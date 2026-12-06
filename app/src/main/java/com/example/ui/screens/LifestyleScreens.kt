package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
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
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    val last7 = remember(today) { DateUtils.lastNDates(7, today) }
    val discipline = remember(state.sessions, state.foodLogs, state.sleepLogs, state.stepLogs, state.expenses, state.goals) {
        viewModel.computeCurrentWeekDiscipline(state)
    }
    val todayMap = state.habitLogs.filter { it.localDate == today }.associate { it.habitKey to it.isCompleted }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habits & Discipline") },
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("WEEKLY DISCIPLINE SCORE", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            Text("${discipline.score} / 100", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                            Text("Data completeness: ${discipline.dataCompletenessPct}% • Rest/medical rest not penalized", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        BeastBadge(discipline.classification.uppercase(), beast.lime)
                    }
                    Spacer(Modifier.height(10.dp))
                    discipline.breakdown.forEach { (pillar, pts) ->
                        val maxPts = when (pillar) {
                            "Workouts" -> 30.0; "Protein", "Sleep" -> 20.0; else -> 10.0
                        }
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pillar, style = MaterialTheme.typography.bodySmall)
                            Text("${pts}/${maxPts.roundToInt()}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        }
                    }
                }
            }

            item {
                Text("TODAY'S NON-NEGOTIABLES (${DateUtils.shortDate(today)})", style = MaterialTheme.typography.labelSmall, color = beast.lime)
            }

            items(state.habitDefinitions, key = { it.key }) { habit ->
                val checked = todayMap[habit.key] == true
                BeastCard(onClick = { viewModel.toggleHabit(habit.key, !checked, today) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            // 7-day heatmap mini-strip
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                last7.forEach { d ->
                                    val done = state.habitLogs.any { it.localDate == d && it.habitKey == habit.key && it.isCompleted }
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp, 8.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (done) beast.lime else beast.border)
                                    )
                                }
                            }
                        }
                        Checkbox(checked = checked, onCheckedChange = { viewModel.toggleHabit(habit.key, it, today) })
                    }
                }
            }
        }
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
                    RatingSelectorRow("Office Stress (1–5)", stress) { stress = it }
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
        }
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
                            Text("Level ${level.levelIndex} • ${level.name}", style = MaterialTheme.typography.headlineMedium)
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
