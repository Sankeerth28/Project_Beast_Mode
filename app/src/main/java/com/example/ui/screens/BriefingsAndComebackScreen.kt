package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.theme.LocalBeastColors

@Composable
fun BriefingsAndMissionsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val beast = LocalBeastColors.current
    val today = remember { DateUtils.todayIso() }
    val hour = remember { AscensionEngine.currentHourOfDay() }
    val dow = remember { DateUtils.dayOfWeekIso() }
    val tomorrowDow = remember { AscensionEngine.tomorrowDayOfWeekIso() }
    val dayNum = remember(state.profile.transformationStartDate) {
        DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }

    val programTemplates = remember(state.templates, state.goals.activeProgramId) {
        state.templates.filter { it.programId == state.goals.activeProgramId }
    }
    val todayTemplate = remember(programTemplates, dow) {
        programTemplates.find { it.dayOfWeek == dow } ?: programTemplates.firstOrNull()
    }
    val tomorrowTemplate = remember(programTemplates, tomorrowDow) {
        programTemplates.find { it.dayOfWeek == tomorrowDow } ?: programTemplates.firstOrNull()
    }

    val completedTodayWorkout = state.sessions.any { it.localDate == today && it.isCompleted }
    val hasPrToday = state.personalRecords.any { it.localDate == today }
    val streak = remember(state.sessions, state.foodLogs, state.waterLogs, state.habitLogs, state.recoveryLogs) {
        val active = (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.waterLogs.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val rest = state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        FitnessCalculators.computeConsistencyStreak(active, rest, today)
    }

    val comeback = remember(
        state.sessions, state.foodLogs, state.waterLogs, state.habitLogs,
        state.recoveryLogs, state.goals, state.settings.comebackThresholdDays
    ) {
        AscensionEngine.evaluateComebackProtocol(
            sessions = state.sessions, foodLogs = state.foodLogs, waterLogs = state.waterLogs,
            habitLogs = state.habitLogs, recoveryLogs = state.recoveryLogs,
            goals = state.goals, thresholdDays = state.settings.comebackThresholdDays, todayIso = today
        )
    }

    val missions = remember(
        todayTemplate, state.sessions, state.foodLogs, state.waterLogs, state.sleepLogs,
        state.stepLogs, state.recoveryLogs, state.supplementLogs, state.supplements,
        state.habitLogs, state.expenses, state.goals, state.missionOverrides
    ) {
        AscensionEngine.buildDailyMissions(
            todayIso = today, todayTemplate = todayTemplate, sessions = state.sessions,
            foodLogs = state.foodLogs, waterLogs = state.waterLogs, sleepLogs = state.sleepLogs,
            stepLogs = state.stepLogs, recoveryLogs = state.recoveryLogs,
            supplementLogs = state.supplementLogs, supplements = state.supplements,
            habitLogs = state.habitLogs, expenses = state.expenses,
            goals = state.goals, overrides = state.missionOverrides
        )
    }

    val activePrimary = missions.filter { it.category == "PRIMARY" && !it.isSkipped }
    val motivation = remember(state.settings.motivationStyle, hour, todayTemplate, completedTodayWorkout, hasPrToday, streak, dayNum, comeback.isTriggered, activePrimary) {
        AscensionEngine.buildMotivation(
            style = state.settings.motivationStyle, hourOfDay = hour, todayTemplate = todayTemplate,
            completedTodayWorkout = completedTodayWorkout, hasRecentPrToday = hasPrToday,
            streakDays = streak, transformationDay = dayNum, comebackActive = comeback.isTriggered,
            allPrimaryMissionsDone = activePrimary.isNotEmpty() && activePrimary.all { it.isCompleted },
            isPlannedRest = todayTemplate?.isRestDay == true
        )
    }

    val morningBriefing = remember(dayNum, motivation, todayTemplate, state.sleepLogs, state.recoveryLogs, state.goals, state.profile, missions) {
        AscensionEngine.buildMorningBriefing(
            todayIso = today, transformationDay = dayNum, motivation = motivation,
            todayTemplate = todayTemplate,
            todaySleep = state.sleepLogs.firstOrNull { it.localDate == today },
            todayRecovery = state.recoveryLogs.firstOrNull { it.localDate == today },
            goals = state.goals, profile = state.profile, missions = missions
        )
    }

    val todayFood = remember(state.foodLogs, today) { state.foodLogs.filter { it.localDate == today } }
    val todaySpend = remember(state.expenses, today) {
        state.expenses.filter { it.localDate == today && it.payerType == "Personal" }.sumOf { it.amountInr }
    }
    val eveningBriefing = remember(missions, completedTodayWorkout, todayFood, todaySpend, state.goals, tomorrowTemplate) {
        AscensionEngine.buildEveningBriefing(
            todayIso = today, missions = missions, completedTodayWorkout = completedTodayWorkout,
            todayProteinG = todayFood.sumOf { it.proteinG }, todayKcal = todayFood.sumOf { it.kcal },
            todaySpendInr = todaySpend, goals = state.goals, tomorrowTemplate = tomorrowTemplate
        )
    }

    var selectedTab by remember { mutableIntStateOf(if (hour >= 17) 1 else 0) }
    var showAddMissionDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("briefings_missions_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Comeback Protocol Card (when triggered or available)
        if (comeback.isTriggered) {
            item {
                BeastCard(accentBorder = beast.recovery) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BeastBadge("COMEBACK PROTOCOL", beast.recovery)
                        BeastBadge("+50 XP RETURN", beast.gold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(comeback.supportiveHeadline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(comeback.supportiveBody, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Spacer(Modifier.height(10.dp))
                    comeback.nextDayChecklist.forEach { step ->
                        Text("• $step", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.completeComebackProtocol(comeback.missedDays, "SURVIVAL")
                                todayTemplate?.let { tpl ->
                                    viewModel.startWorkout(tpl, "SURVIVAL") { onNavigate(BeastRoute.ACTIVE_WORKOUT) }
                                } ?: onNavigate(BeastRoute.TRAIN)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comeback_survival_button")
                        ) { Text("15m Survival") }
                        OutlinedButton(
                            onClick = {
                                viewModel.completeComebackProtocol(comeback.missedDays, "BUSY")
                                todayTemplate?.let { tpl ->
                                    viewModel.startWorkout(tpl, "BUSY") { onNavigate(BeastRoute.ACTIVE_WORKOUT) }
                                } ?: onNavigate(BeastRoute.TRAIN)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comeback_busy_button")
                        ) { Text("30m Busy") }
                    }
                }
            }
        }

        // Briefing Switcher (Morning / Evening / Missions)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Morning") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Evening") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("Missions") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    BeastCard(accentBorder = beast.lime.copy(alpha = 0.7f)) {
                        BeastBadge("DAY ${morningBriefing.transformationDay} · ${morningBriefing.dateIso}", beast.lime)
                        Spacer(Modifier.height(6.dp))
                        Text(morningBriefing.motivationalTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Workout: ${morningBriefing.workoutTitle}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(morningBriefing.workoutModesSummary, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        Spacer(Modifier.height(8.dp))
                        Text("Recovery: ${morningBriefing.sleepRecoveryStatus}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Nutrition Targets: ${morningBriefing.calorieTarget} kcal · ${morningBriefing.proteinTargetG}g protein", style = MaterialTheme.typography.bodySmall, color = beast.gold)
                        Spacer(Modifier.height(6.dp))
                        Text(morningBriefing.officeScheduleSummary, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onNavigate(BeastRoute.TRAIN) }, modifier = Modifier.weight(1f)) {
                                Text("Open Workout")
                            }
                            OutlinedButton(onClick = { onNavigate(BeastRoute.NUTRITION) }, modifier = Modifier.weight(1f)) {
                                Text("Plan Meals")
                            }
                        }
                    }
                }
            }
            1 -> {
                item {
                    BeastCard(accentBorder = beast.gold.copy(alpha = 0.7f)) {
                        BeastBadge("EVENING BRIEFING · ${eveningBriefing.dateIso}", beast.gold)
                        Spacer(Modifier.height(6.dp))
                        Text("Missions Completed: ${eveningBriefing.missionsDone} / ${eveningBriefing.missionsTotal}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("Workout: ${eveningBriefing.workoutStatus}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (state.settings.privacyHideNutrition) "Nutrition hidden (Privacy ON)"
                            else "Nutrition: ${eveningBriefing.caloriesConsumed} kcal · ${eveningBriefing.proteinConsumedG}g protein (${eveningBriefing.proteinRemainingG}g remaining)",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        if (!state.settings.privacyHideFinance) {
                            Text("Today's Personal Fitness Spend: ₹${eveningBriefing.dailySpendInr.toInt()}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Tomorrow's Session: ${eveningBriefing.tomorrowWorkoutTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = beast.lime)
                        Text(eveningBriefing.sleepWindDownTip, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        Spacer(Modifier.height(8.dp))
                        Text("Tonight's 5-Minute Prep Checklist:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        eveningBriefing.prepChecklist.forEach { c ->
                            Text("• $c", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            else -> {
                item {
                    BeastSectionHeader(
                        title = "Daily Missions",
                        subtitle = "Auto-completed from real logs — skip, reschedule, or add custom missions",
                        actionLabel = "+ Custom",
                        onAction = { showAddMissionDialog = true }
                    )
                }
            }
        }

        // Always display Daily Missions list grouped cleanly below briefing
        val grouped = listOf(
            "PRIMARY" to "Primary Missions",
            "SIDE_QUEST" to "Optional Side Quests",
            "RECOVERY" to "Recovery Missions"
        )
        grouped.forEach { (catKey, catTitle) ->
            val catMissions = missions.filter { it.category == catKey }
            if (catMissions.isNotEmpty()) {
                item {
                    Text(catTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = beast.lime)
                }
                items(catMissions, key = { it.key }) { mission ->
                    BeastCard(accentBorder = if (mission.isCompleted) beast.success.copy(alpha = 0.7f) else null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    mission.isCompleted -> Icons.Default.CheckCircle
                                    mission.isSkipped -> Icons.Default.DoNotDisturbOn
                                    else -> Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = mission.title,
                                tint = if (mission.isCompleted) beast.success else beast.textMuted
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mission.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(mission.subtitle, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                Text(
                                    "${mission.progressText} · +${mission.xpReward} XP${if (mission.isRescheduled) " · Rescheduled" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (mission.isCompleted) beast.success else beast.gold
                                )
                            }
                        }
                        if (!mission.isCompleted) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (mission.key.startsWith("custom_")) {
                                    Button(onClick = { viewModel.updateMissionOverride(today, mission.key, mission.category, "COMPLETED", mission.title, mission.xpReward) }) {
                                        Text("Mark Done")
                                    }
                                } else {
                                    Button(onClick = {
                                        val route = when (mission.actionRoute) {
                                            "workout" -> BeastRoute.TRAIN
                                            "nutrition" -> BeastRoute.NUTRITION
                                            "recovery" -> BeastRoute.RECOVERY
                                            "habits" -> BeastRoute.HABITS
                                            "finance" -> BeastRoute.FINANCE
                                            else -> BeastRoute.HOME
                                        }
                                        onNavigate(route)
                                    }) {
                                        Text("Go")
                                    }
                                }
                                OutlinedButton(onClick = {
                                    val newStatus = if (mission.isSkipped) "ACTIVE" else "SKIPPED"
                                    viewModel.updateMissionOverride(today, mission.key, mission.category, newStatus, mission.title, mission.xpReward)
                                }) {
                                    Text(if (mission.isSkipped) "Restore" else "Skip")
                                }
                                TextButton(onClick = {
                                    viewModel.updateMissionOverride(today, mission.key, mission.category, "RESCHEDULED", mission.title, mission.xpReward)
                                }) {
                                    Text("Tomorrow")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMissionDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("SIDE_QUEST") }
        AlertDialog(
            onDismissRequest = { showAddMissionDialog = false },
            title = { Text("Add Custom Daily Mission") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Mission title (e.g., 15-min shoulder mobility)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PRIMARY", "SIDE_QUEST", "RECOVERY").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.replace("_", " ")) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.updateMissionOverride(
                                localDate = today,
                                missionKey = "custom_${System.currentTimeMillis()}",
                                category = category,
                                status = "ACTIVE",
                                customTitle = title.trim(),
                                customXp = 15
                            )
                            showAddMissionDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMissionDialog = false }) { Text("Cancel") }
            }
        )
    }
}
