package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.character.AscensionHapticsGate
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastBadge
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Phase 5 Stage C — Quest Command Centre & Daily Briefings.
 *
 * Preserves 100% of existing mission logic (`AscensionEngine.buildDailyMissions`,
 * `buildMorningBriefing`, `buildEveningBriefing`, `evaluateComebackProtocol`),
 * automatic completion from real logs (zero fake claim buttons!), custom mission
 * creation/completion, Skip/Tomorrow overrides, and Comeback Protocol recovery.
 */
@Composable
fun BriefingsAndMissionsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val haptics = LocalHapticFeedback.current
    val hapticsGate = remember { AscensionHapticsGate() }
    val graphicsQuality = AscensionTheme.graphics.quality

    val today = remember { DateUtils.todayIso() }
    val totalXp = remember(state.xpTransactions) { state.xpTransactions.sumOf { it.xpAmount } }
    val rankState = remember(totalXp, state.settings.customRankThresholdsCsv) {
        AscensionEngine.computeCharacterRank(totalXp, state.settings.customRankThresholdsCsv)
    }
    val streak = remember(state.sessions, state.foodLogs, state.waterLogs, state.habitLogs, state.recoveryLogs, today) {
        val activeDates = (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.waterLogs.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val plannedRestDates = state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        FitnessCalculators.computeConsistencyStreak(activeDates, plannedRestDates, today)
    }
    val transformationDay = remember(state.profile.transformationStartDate) {
        if (state.profile.transformationStartDate.isBlank()) 1
        else DateUtils.transformationDayNumber(state.profile.transformationStartDate)
    }

    val activeProgramId = state.goals.activeProgramId.ifBlank { state.programs.firstOrNull()?.id.orEmpty() }
    val programTemplates = state.templates.filter { it.programId == activeProgramId }
    val todayTemplate = programTemplates.firstOrNull { it.dayOfWeek == DateUtils.dayOfWeekIso() }

    val missions = remember(
        todayTemplate, state.sessions, state.foodLogs, state.waterLogs, state.stepLogs,
        state.sleepLogs, state.recoveryLogs, state.supplementLogs, state.supplements,
        state.habitLogs, state.expenses, state.goals, state.missionOverrides, state.personalizationProfile
    ) {
        AscensionEngine.buildDailyMissions(
            todayIso = today,
            todayTemplate = todayTemplate,
            sessions = state.sessions,
            foodLogs = state.foodLogs,
            waterLogs = state.waterLogs,
            stepLogs = state.stepLogs,
            sleepLogs = state.sleepLogs,
            recoveryLogs = state.recoveryLogs,
            supplementLogs = state.supplementLogs,
            supplements = state.supplements,
            habitLogs = state.habitLogs,
            expenses = state.expenses,
            goals = state.goals,
            overrides = state.missionOverrides,
            personalization = state.personalizationProfile,
            profile = state.profile
        )
    }

    val comeback = remember(
        state.sessions, state.foodLogs, state.waterLogs, state.habitLogs,
        state.recoveryLogs, state.goals, state.settings.comebackThresholdDays
    ) {
        AscensionEngine.evaluateComebackProtocol(
            sessions = state.sessions,
            foodLogs = state.foodLogs,
            waterLogs = state.waterLogs,
            habitLogs = state.habitLogs,
            recoveryLogs = state.recoveryLogs,
            goals = state.goals,
            thresholdDays = state.settings.comebackThresholdDays,
            todayIso = today
        )
    }

    val activeMissions = remember(missions) { missions.filter { !it.isSkipped && !it.isRescheduled } }
    val completedActiveCount = remember(activeMissions) { activeMissions.count { it.isCompleted } }
    val earnedMissionXp = remember(activeMissions) { activeMissions.filter { it.isCompleted }.sumOf { it.xpReward } }
    val totalMissionXp = remember(activeMissions) { activeMissions.sumOf { it.xpReward } }
    val allActiveComplete = activeMissions.isNotEmpty() && completedActiveCount == activeMissions.size

    // Separate dominant Primary Workout Mission from secondary grouped objectives
    val heroWorkoutMission = remember(missions) {
        missions.firstOrNull { it.key == "m_workout" || it.key == "m_rest_day" }
    }
    val remainingPrimaries = remember(missions, heroWorkoutMission) {
        missions.filter { it.category == "PRIMARY" && it.key != heroWorkoutMission?.key }
    }
    val sideQuests = remember(missions) { missions.filter { it.category == "SIDE_QUEST" } }
    val recoveryMissions = remember(missions) { missions.filter { it.category == "RECOVERY" } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Quest Board, 1=Morning Briefing, 2=Evening Review
    var showAddMissionDialog by remember { mutableStateOf(false) }

    val morningBriefing = remember(
        state.profile, state.settings.motivationStyle, todayTemplate, state.goals, streak,
        transformationDay, state.sleepLogs, state.recoveryLogs, state.sessions, state.personalRecords,
        missions, comeback.isTriggered, today
    ) {
        val completedTodayWorkout = state.sessions.any { it.localDate == today && it.isCompleted }
        val motivation = AscensionEngine.buildMotivation(
            style = state.settings.motivationStyle,
            hourOfDay = AscensionEngine.currentHourOfDay(),
            todayTemplate = todayTemplate,
            completedTodayWorkout = completedTodayWorkout,
            hasRecentPrToday = state.personalRecords.any { it.localDate == today },
            streakDays = streak,
            transformationDay = transformationDay,
            comebackActive = comeback.isTriggered,
            allPrimaryMissionsDone = missions.filter { it.category == "PRIMARY" && !it.isSkipped }.all { it.isCompleted },
            isPlannedRest = todayTemplate?.isRestDay == true
        )
        AscensionEngine.buildMorningBriefing(
            todayIso = today,
            transformationDay = transformationDay,
            motivation = motivation,
            todayTemplate = todayTemplate,
            todaySleep = state.sleepLogs.find { it.localDate == today } ?: state.sleepLogs.firstOrNull(),
            todayRecovery = state.recoveryLogs.find { it.localDate == today } ?: state.recoveryLogs.firstOrNull(),
            goals = state.goals,
            profile = state.profile,
            missions = missions
        )
    }

    val eveningBriefing = remember(
        missions, state.sessions, state.foodLogs, state.expenses, state.goals, programTemplates, state.personalizationProfile, today
    ) {
        val todayFood = state.foodLogs.filter { it.localDate == today }
        val todaySpend = state.expenses.filter { it.localDate == today }.sumOf { it.amountInr }
        val completedTodayWorkout = state.sessions.any { it.localDate == today && it.isCompleted }
        val tomorrowDow = AscensionEngine.tomorrowDayOfWeekIso()
        AscensionEngine.buildEveningBriefing(
            todayIso = today,
            missions = missions,
            completedTodayWorkout = completedTodayWorkout,
            todayProteinG = todayFood.sumOf { it.proteinG },
            todayKcal = todayFood.sumOf { it.kcal },
            todaySpendInr = todaySpend,
            goals = state.goals,
            tomorrowTemplate = programTemplates.firstOrNull { it.dayOfWeek == tomorrowDow },
            personalization = state.personalizationProfile,
            profile = state.profile
        )
    }

    fun resolveRoute(key: String): BeastRoute = when (key) {
        "train" -> BeastRoute.TRAIN
        "nutrition" -> BeastRoute.NUTRITION
        "recovery" -> BeastRoute.RECOVERY
        "finance" -> BeastRoute.FINANCE
        "habits" -> BeastRoute.HABITS
        "home" -> BeastRoute.HOME
        else -> BeastRoute.HOME
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("briefings_missions_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. System-Interface Quest Command Header
        item(key = "quest_command_header") {
            QuestCommandHeaderCard(
                todayIso = today,
                transformationDay = transformationDay,
                rankName = rankState.currentRank.name,
                rankLevel = rankState.currentRank.level,
                completedCount = completedActiveCount,
                totalCount = activeMissions.size,
                earnedXp = earnedMissionXp,
                totalXp = totalMissionXp,
                streakDays = streak
            )
        }

        // 2. Comeback Protocol Banner (preserved with exact testTags & supportive zero-guilt copy)
        if (comeback.isTriggered) {
            item(key = "comeback_protocol_card") {
                AscensionSurfaceCard(
                    elevated = true,
                    accentColor = colors.spartanGold,
                    modifier = Modifier.testTag("comeback_protocol_card")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = colors.champagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        BeastBadge("COMEBACK PROTOCOL ACTIVE", colors.spartanGold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = comeback.supportiveHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = comeback.supportiveBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    comeback.nextDayChecklist.forEach { line ->
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary.copy(alpha = 0.88f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AscensionPrimaryButton(
                            text = "Survival Mode (15m)",
                            onClick = {
                                viewModel.completeComebackProtocol(comeback.missedDays, "SURVIVAL")
                                onNavigate(BeastRoute.TRAIN)
                            },
                            containerColor = colors.lime,
                            contentColor = Color(0xFF08090D),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comeback_survival_button")
                        )
                        AscensionSecondaryButton(
                            text = "Busy Mode (30m)",
                            onClick = {
                                viewModel.completeComebackProtocol(comeback.missedDays, "BUSY")
                                onNavigate(BeastRoute.TRAIN)
                            },
                            borderColor = colors.spartanGold.copy(alpha = 0.65f),
                            contentColor = colors.champagneGold,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comeback_busy_button")
                        )
                    }
                }
            }
        }

        // 3. Mode Switcher (Quests / Morning / Evening)
        item(key = "quest_mode_tabs") {
            val tabSpecs = listOf(
                Triple(0, "Daily Quests", Icons.Default.AutoAwesome),
                Triple(1, "Morning", Icons.Default.WbSunny),
                Triple(2, "Evening", Icons.Default.NightsStay)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardBg)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabSpecs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.systemBlue.copy(alpha = 0.20f) else Color.Transparent)
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) colors.systemBlue.copy(alpha = 0.68f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(role = Role.Tab) { selectedTab = idx }
                            .testTag("quest_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) colors.systemBlue else colors.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.textPrimary else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                // Daily All-Complete Celebration Summary
                if (allActiveComplete) {
                    item(key = "all_quests_complete_banner") {
                        AscensionSurfaceCard(
                            elevated = true,
                            accentColor = colors.emerald,
                            modifier = Modifier.testTag("quest_all_complete_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.emerald.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.emerald,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ALL DAILY OBJECTIVES CLEARED",
                                        style = AscensionTextStyles.sectionKicker,
                                        color = colors.emerald
                                    )
                                    Text(
                                        text = "Outstanding discipline — +$earnedMissionXp XP earned across ${activeMissions.size} verified objectives today.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dominant Primary Mission Hero Card (Today's Workout / Planned Rest)
                if (heroWorkoutMission != null) {
                    item(key = "primary_workout_hero") {
                        val hasActiveDraft = state.activeDraftSession != null
                        PrimaryWorkoutMissionCard(
                            mission = heroWorkoutMission,
                            hasActiveDraft = hasActiveDraft,
                            activeDraftTitle = state.activeDraftSession?.templateTitle,
                            onAction = {
                                if (hasActiveDraft) {
                                    onNavigate(BeastRoute.ACTIVE_WORKOUT)
                                } else {
                                    onNavigate(resolveRoute(heroWorkoutMission.actionRoute))
                                }
                            }
                        )
                    }
                }

                // Header + Add Custom Mission CTA
                item(key = "quest_board_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PRIMARY OBJECTIVES",
                                style = AscensionTextStyles.sectionKicker,
                                color = colors.champagneGold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "Auto-completes automatically from real logs",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        Surface(
                            onClick = { showAddMissionDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.spartanGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, colors.spartanGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("add_custom_mission_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = colors.champagneGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Custom Quest",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.champagneGold
                                )
                            }
                        }
                    }
                }

                items(remainingPrimaries, key = { it.key }) { mission ->
                    QuestObjectiveRowCard(
                        mission = mission,
                        accentColor = colors.spartanGold,
                        onGo = { onNavigate(resolveRoute(mission.actionRoute)) },
                        onMarkCustomDone = {
                            viewModel.updateMissionOverride(
                                localDate = today,
                                missionKey = mission.key,
                                category = mission.category,
                                status = "COMPLETED",
                                customTitle = mission.title,
                                customXp = mission.xpReward
                            )
                            if (hapticsGate.shouldTrigger(
                                    eventId = "mission_done_${mission.key}_$today",
                                    kind = AscensionHapticsGate.MilestoneKind.MISSION_COMPLETED,
                                    hapticsEnabled = state.settings.rankUpHapticsEnabled,
                                    reducedMotion = state.settings.reducedMotion,
                                    graphicsQuality = graphicsQuality
                                )
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onSkipOrRestore = {
                            viewModel.updateMissionOverride(
                                localDate = today,
                                missionKey = mission.key,
                                category = mission.category,
                                status = if (mission.isSkipped) "ACTIVE" else "SKIPPED",
                                customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                customXp = mission.xpReward
                            )
                        },
                        onTomorrow = {
                            viewModel.updateMissionOverride(
                                localDate = today,
                                missionKey = mission.key,
                                category = mission.category,
                                status = "RESCHEDULED",
                                customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                customXp = mission.xpReward
                            )
                        }
                    )
                }

                // Side Quests Group
                if (sideQuests.isNotEmpty()) {
                    item(key = "side_quests_header") {
                        Text(
                            text = "SIDE QUESTS",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.systemBlue,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { heading() }
                        )
                    }
                    items(sideQuests, key = { it.key }) { mission ->
                        QuestObjectiveRowCard(
                            mission = mission,
                            accentColor = colors.systemBlue,
                            onGo = { onNavigate(resolveRoute(mission.actionRoute)) },
                            onMarkCustomDone = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = "COMPLETED",
                                    customTitle = mission.title,
                                    customXp = mission.xpReward
                                )
                                if (hapticsGate.shouldTrigger(
                                        eventId = "mission_done_${mission.key}_$today",
                                        kind = AscensionHapticsGate.MilestoneKind.MISSION_COMPLETED,
                                        hapticsEnabled = state.settings.rankUpHapticsEnabled,
                                        reducedMotion = state.settings.reducedMotion,
                                        graphicsQuality = graphicsQuality
                                    )
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onSkipOrRestore = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = if (mission.isSkipped) "ACTIVE" else "SKIPPED",
                                    customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                    customXp = mission.xpReward
                                )
                            },
                            onTomorrow = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = "RESCHEDULED",
                                    customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                    customXp = mission.xpReward
                                )
                            }
                        )
                    }
                }

                // Recovery Objectives Group
                if (recoveryMissions.isNotEmpty()) {
                    item(key = "recovery_quests_header") {
                        Text(
                            text = "RECOVERY & LONGEVITY",
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.emerald,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { heading() }
                        )
                    }
                    items(recoveryMissions, key = { it.key }) { mission ->
                        QuestObjectiveRowCard(
                            mission = mission,
                            accentColor = colors.emerald,
                            onGo = { onNavigate(resolveRoute(mission.actionRoute)) },
                            onMarkCustomDone = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = "COMPLETED",
                                    customTitle = mission.title,
                                    customXp = mission.xpReward
                                )
                            },
                            onSkipOrRestore = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = if (mission.isSkipped) "ACTIVE" else "SKIPPED",
                                    customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                    customXp = mission.xpReward
                                )
                            },
                            onTomorrow = {
                                viewModel.updateMissionOverride(
                                    localDate = today,
                                    missionKey = mission.key,
                                    category = mission.category,
                                    status = "RESCHEDULED",
                                    customTitle = if (mission.key.startsWith("custom_")) mission.title else "",
                                    customXp = mission.xpReward
                                )
                            }
                        )
                    }
                }
            }

            1 -> {
                // Morning Command Briefing
                item(key = "morning_briefing_card") {
                    BriefingDetailPanel(
                        kicker = "MORNING SYSTEM BRIEFING · DAY ${morningBriefing.transformationDay}",
                        accent = colors.champagneGold,
                        headline = morningBriefing.motivationalTitle,
                        summary = "${morningBriefing.workoutTitle} · ${morningBriefing.workoutModesSummary}",
                        bullets = listOf(
                            morningBriefing.sleepRecoveryStatus,
                            "Nutrition Targets: ${morningBriefing.proteinTargetG}g protein · ${morningBriefing.calorieTarget} kcal",
                            "Schedule: ${morningBriefing.officeScheduleSummary}"
                        ) + morningBriefing.primaryMissions.map { m ->
                            "Objective: ${m.title} (${if (m.isCompleted) "Done" else m.progressText.ifBlank { "Pending" }})"
                        },
                        footer = "Start with one clean action — your rank and missions update automatically as you log.",
                        primaryCtaLabel = "Open Training",
                        onPrimaryCta = { onNavigate(BeastRoute.TRAIN) },
                        secondaryCtaLabel = "Open Nutrition",
                        onSecondaryCta = { onNavigate(BeastRoute.NUTRITION) }
                    )
                }
            }

            else -> {
                // Evening Reflection Briefing
                item(key = "evening_briefing_card") {
                    BriefingDetailPanel(
                        kicker = "EVENING SYSTEM REVIEW · ${eveningBriefing.missionsDone}/${eveningBriefing.missionsTotal} CLEARED",
                        accent = colors.systemBlue,
                        headline = eveningBriefing.workoutStatus,
                        summary = "Protein: ${eveningBriefing.proteinConsumedG}g (${eveningBriefing.proteinRemainingG}g remaining) · Calories: ${eveningBriefing.caloriesConsumed} kcal · Spend: ₹${eveningBriefing.dailySpendInr.toInt()}",
                        bullets = listOf(
                            "Tomorrow's Session: ${eveningBriefing.tomorrowWorkoutTitle}"
                        ) + eveningBriefing.prepChecklist,
                        footer = eveningBriefing.sleepWindDownTip,
                        primaryCtaLabel = "Log Sleep & Readiness",
                        onPrimaryCta = { onNavigate(BeastRoute.RECOVERY) },
                        secondaryCtaLabel = "Weekly Discipline",
                        onSecondaryCta = { onNavigate(BeastRoute.HABITS) }
                    )
                }
            }
        }
    }

    if (showAddMissionDialog) {
        AddCustomMissionDialog(
            onDismiss = { showAddMissionDialog = false },
            onAdd = { title, cat, xp ->
                viewModel.updateMissionOverride(
                    localDate = today,
                    missionKey = "custom_${System.currentTimeMillis()}",
                    category = cat,
                    status = "ACTIVE",
                    customTitle = title,
                    customXp = xp
                )
                viewModel.notify("Custom quest added.")
                showAddMissionDialog = false
            }
        )
    }
}

@Composable
private fun QuestCommandHeaderCard(
    todayIso: String,
    transformationDay: Int,
    rankName: String,
    rankLevel: Int,
    completedCount: Int,
    totalCount: Int,
    earnedXp: Int,
    totalXp: Int,
    streakDays: Int
) {
    val colors = AscensionTheme.colors
    val progress = if (totalCount == 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

    AscensionSurfaceCard(
        elevated = true,
        accentColor = colors.systemBlue.copy(alpha = 0.65f),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("quest_command_header_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SYSTEM COMMAND · DAY $transformationDay",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.systemBlue,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = DateUtils.friendlyDate(todayIso),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BeastBadge("LVL $rankLevel ${rankName.uppercase()}", colors.spartanGold)
                    if (streakDays > 0) {
                        BeastBadge("${streakDays}D STREAK", colors.lime)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$completedCount / $totalCount OBJECTIVES COMPLETE",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (progress >= 1f) colors.emerald else colors.textPrimary,
                    modifier = Modifier.testTag("quest_completion_summary")
                )
                Text(
                    text = "+$earnedXp / $totalXp XP",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.champagneGold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (progress >= 1f) colors.emerald else colors.systemBlue,
                trackColor = colors.background
            )
        }
    }
}

@Composable
private fun PrimaryWorkoutMissionCard(
    mission: AscensionEngine.DailyMission,
    hasActiveDraft: Boolean,
    activeDraftTitle: String?,
    onAction: () -> Unit
) {
    val colors = AscensionTheme.colors
    val isRest = mission.key == "m_rest_day"
    val accent = when {
        mission.isCompleted -> colors.emerald
        hasActiveDraft -> colors.lime
        isRest -> colors.systemBlue
        else -> colors.spartanGold
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF141822),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.78f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quest_primary_workout_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isRest) Icons.Default.SelfImprovement else Icons.Default.FitnessCenter,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    BeastBadge(
                        text = when {
                            mission.isCompleted -> "PRIMARY MISSION COMPLETE"
                            hasActiveDraft -> "SESSION IN PROGRESS"
                            isRest -> "SCHEDULED RECOVERY"
                            else -> "PRIMARY MISSION"
                        },
                        color = accent
                    )
                }
                if (mission.xpReward > 0) {
                    Text(
                        text = "+${mission.xpReward} XP",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (mission.isCompleted) colors.emerald else colors.champagneGold
                    )
                }
            }

            Text(
                text = if (hasActiveDraft && !activeDraftTitle.isNullOrBlank()) {
                    "Active Session: $activeDraftTitle"
                } else {
                    mission.title
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 3
            )

            Text(
                text = mission.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 3
            )

            if (mission.isCompleted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${mission.progressText} · Verified automatically from your log",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emerald
                    )
                }
            } else {
                AscensionPrimaryButton(
                    text = when {
                        hasActiveDraft -> "Resume Active Workout"
                        isRest -> "Log Active Recovery"
                        else -> "Start Today's Workout"
                    },
                    icon = if (isRest) Icons.AutoMirrored.Filled.ArrowForward else Icons.Default.PlayArrow,
                    onClick = onAction,
                    containerColor = accent,
                    contentColor = Color(0xFF08090D),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quest_primary_workout_cta")
                )
            }
        }
    }
}

@Composable
private fun QuestObjectiveRowCard(
    mission: AscensionEngine.DailyMission,
    accentColor: Color,
    onGo: () -> Unit,
    onMarkCustomDone: () -> Unit,
    onSkipOrRestore: () -> Unit,
    onTomorrow: () -> Unit
) {
    val colors = AscensionTheme.colors
    val statusAccent = when {
        mission.isCompleted -> colors.emerald
        mission.isSkipped || mission.isRescheduled -> colors.textMuted
        else -> accentColor
    }

    AscensionSurfaceCard(
        accentColor = if (mission.isCompleted) colors.emerald.copy(alpha = 0.55f) else colors.border,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("quest_item_${mission.key}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(3.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(statusAccent)
                )
                Icon(
                    imageVector = if (mission.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (mission.isCompleted) "Completed" else "Pending",
                    tint = statusAccent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (mission.isCompleted || mission.isSkipped) colors.textMuted else colors.textPrimary,
                        maxLines = 3
                    )
                    Text(
                        text = mission.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        maxLines = 3
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(statusAccent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "+${mission.xpReward} XP",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (mission.isCompleted) colors.emerald else colors.champagneGold
                        )
                    }
                    if (mission.progressText.isNotBlank()) {
                        Text(
                            text = mission.progressText,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusAccent,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    mission.isCompleted -> BeastBadge("VERIFIED COMPLETE", colors.emerald)
                    mission.isSkipped -> BeastBadge("SKIPPED TODAY", colors.textMuted)
                    mission.isRescheduled -> BeastBadge("MOVED TO TOMORROW", colors.systemBlue)
                    else -> Text(
                        text = if (mission.key.startsWith("custom_")) "Personal mission" else "Auto-verifies on log",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }

                if (!mission.isCompleted) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (mission.key.startsWith("custom_")) {
                            TextButton(
                                onClick = onMarkCustomDone,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("quest_mark_done_${mission.key}")
                            ) {
                                Text("Mark Done", color = colors.lime, fontWeight = FontWeight.Bold)
                            }
                        } else if (!mission.isSkipped && !mission.isRescheduled) {
                            TextButton(
                                onClick = onGo,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("quest_go_${mission.key}")
                            ) {
                                Text("Go", color = colors.champagneGold, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = onSkipOrRestore,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                text = if (mission.isSkipped) "Restore" else "Skip",
                                color = colors.textMuted
                            )
                        }
                        if (!mission.isSkipped && !mission.isRescheduled) {
                            TextButton(
                                onClick = onTomorrow,
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text("Tomorrow", color = colors.systemBlue)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BriefingDetailPanel(
    kicker: String,
    accent: Color,
    headline: String,
    summary: String,
    bullets: List<String>,
    footer: String,
    primaryCtaLabel: String,
    onPrimaryCta: () -> Unit,
    secondaryCtaLabel: String,
    onSecondaryCta: () -> Unit
) {
    val colors = AscensionTheme.colors
    AscensionSurfaceCard(
        elevated = true,
        accentColor = accent.copy(alpha = 0.65f),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("briefing_detail_panel")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = kicker,
                style = AscensionTextStyles.sectionKicker,
                color = accent
            )
            Text(
                text = headline,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
            HorizontalDivider(color = colors.border)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                bullets.forEach { line ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary.copy(alpha = 0.92f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.border)
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = colors.champagneGold,
                fontWeight = FontWeight.Medium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AscensionPrimaryButton(
                    text = primaryCtaLabel,
                    onClick = onPrimaryCta,
                    containerColor = accent,
                    contentColor = Color(0xFF08090D),
                    modifier = Modifier.weight(1f)
                )
                AscensionSecondaryButton(
                    text = secondaryCtaLabel,
                    onClick = onSecondaryCta,
                    borderColor = colors.border,
                    contentColor = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AddCustomMissionDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("SIDE_QUEST") }
    var xpText by remember { mutableStateOf("15") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Daily Quest") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Quest title") },
                    placeholder = { Text("e.g., 15-min shoulder mobility") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_mission_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PRIMARY", "SIDE_QUEST", "RECOVERY").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.replace("_", " ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = xpText,
                    onValueChange = { xpText = it },
                    label = { Text("XP Reward (5–30)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), category, (xpText.toIntOrNull() ?: 15).coerceIn(5, 30))
                    }
                },
                modifier = Modifier.testTag("custom_mission_confirm_btn")
            ) {
                Text("Add Quest")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
