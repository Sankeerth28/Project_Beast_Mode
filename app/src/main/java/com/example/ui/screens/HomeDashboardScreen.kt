package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.QuickLogActivity
import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.core.BeastSmartSuggestionsEngine
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.cult.CultIntegrationsHelper
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionDashboardCustomizeSheet
import com.example.ui.components.BeastCard
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.LocalBeastColors

// =============================================================================
// ASCENSION 3.0 — CINEMATIC HOME DASHBOARD
// Preserves 100% of existing business logic, Room data, customization CSVs,
// privacy settings, active workout resume, quick logging, quests, and Cult Hub.
// =============================================================================

@Composable
fun HomeDashboardScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit,
    onOpenMore: () -> Unit,
    onOpenQuickAdd: () -> Unit
) {
    val context = LocalContext.current
    val today = remember { DateUtils.todayIso() }
    val dow = remember { DateUtils.dayOfWeekMon1Sun7(today) }
    val monthKey = remember { DateUtils.monthKey(today) }

    // Play subtle staggered entrance at most once per app process (never replays when returning Home)
    val shouldAnimateEntrance = remember { !HomeEntranceSessionTracker.hasPlayedInitialEntrance }
    LaunchedEffect(Unit) {
        HomeEntranceSessionTracker.hasPlayedInitialEntrance = true
    }

    val transformationDay = remember(state.profile.transformationStartDate, today) {
        if (state.profile.transformationStartDate.isNotBlank()) {
            DateUtils.daysBetweenInclusive(state.profile.transformationStartDate, today)
        } else null
    }
    val appearanceStyle = remember(state.personalizationProfile?.characterAppearanceStyle) {
        AscensionEngine.resolveAppearanceStyle(state.personalizationProfile)
    }
    val phaseLabel = remember(transformationDay, appearanceStyle) {
        AscensionEngine.transformationPhase(transformationDay ?: 1, appearanceStyle)
    }

    // Real recorded daily metrics (never fabricated)
    val todayFoods = remember(state.foodLogs, today) { state.foodLogs.filter { it.localDate == today } }
    val todayKcal = remember(todayFoods) { todayFoods.sumOf { it.kcal } }
    val todayProtein = remember(todayFoods) { todayFoods.sumOf { it.proteinG } }
    val todayCarbs = remember(todayFoods) { todayFoods.sumOf { it.carbsG } }
    val todayFat = remember(todayFoods) { todayFoods.sumOf { it.fatG } }
    val todayFibre = remember(todayFoods) { todayFoods.sumOf { it.fibreG } }

    val todayWater = remember(state.waterLogs, today) { state.waterLogs.filter { it.localDate == today }.sumOf { it.amountMl } }
    val todaySteps = remember(state.stepLogs, today) { state.stepLogs.find { it.localDate == today }?.steps }
    val latestSleep = remember(state.sleepLogs, today) {
        state.sleepLogs.firstOrNull { it.localDate == today } ?: state.sleepLogs.firstOrNull()
    }

    val datedWeights = remember(state.measurements) {
        state.measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
    }
    val currentWeight = datedWeights.firstOrNull()?.second
    val rolling7dWeight = remember(datedWeights, today) { BeastCalculations.rolling7DayAverage(datedWeights, today) }
    val baselineWeight = state.goals.baselineWeightKg ?: datedWeights.lastOrNull()?.second
    val latestBf = remember(state.inBodyReports, state.measurements) {
        state.inBodyReports.firstOrNull()?.bodyFatPct
            ?: state.measurements.firstOrNull { it.bodyFatPct != null }?.bodyFatPct
    }

    val discipline = remember(state.sessions, state.foodLogs, state.sleepLogs, state.stepLogs, state.expenses, state.goals) {
        viewModel.computeCurrentWeekDiscipline(state)
    }
    val totalXp = remember(state.xpTransactions) { state.xpTransactions.sumOf { it.xpAmount } }
    val rankState = remember(totalXp, state.settings.customRankThresholdsCsv) {
        AscensionEngine.computeCharacterRank(totalXp, state.settings.customRankThresholdsCsv)
    }
    val equippedTitle = state.settings.selectedTitleOverride.ifBlank {
        AscensionEngine.rankDisplayTitle(rankState.currentRank.index, appearanceStyle)
    }

    val monthSpent = remember(state.expenses, monthKey) {
        state.expenses.filter { it.localDate.startsWith(monthKey) && it.payerType == "Personal" }.sumOf { it.amountInr }
    }
    val todayTemplate = remember(state.templates, state.goals.activeProgramId, dow) {
        state.templates.find { it.programId == state.goals.activeProgramId && it.dayOfWeek == dow }
            ?: state.templates.firstOrNull { it.programId == state.goals.activeProgramId }
    }
    val showRampUpBadge = state.goals.firstTwoWeeksRampUp && (transformationDay == null || transformationDay <= 14)
    val missionSummary = remember(todayTemplate, state.exercises, showRampUpBadge) {
        HomeMissionPresenter.summarize(todayTemplate, state.exercises, showRampUpBadge)
    }

    val todayHabitMap = remember(state.habitLogs, today) {
        state.habitLogs.filter { it.localDate == today }.associate { it.habitKey to it.isCompleted }
    }
    val creatineDone = todayHabitMap["creatine"] == true
    val habitsDoneCount = todayHabitMap.values.count { it }
    val habitsTotalCount = state.habitDefinitions.count { it.isActive }.coerceAtLeast(1)

    val streakDays = remember(state.sessions, state.foodLogs, state.waterLogs, state.habitLogs, state.recoveryLogs, today) {
        val activeDates = (
            state.sessions.filter { it.isCompleted }.map { it.localDate } +
                state.foodLogs.map { it.localDate } +
                state.waterLogs.map { it.localDate } +
                state.habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val restDates = state.recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        FitnessCalculators.computeConsistencyStreak(activeDates, restDates, today)
    }

    val comebackStatus = remember(
        state.sessions, state.foodLogs, state.waterLogs, state.habitLogs,
        state.recoveryLogs, state.goals, state.settings.comebackThresholdDays, today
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

    val dailyMissions = remember(
        state.sessions, state.foodLogs, state.waterLogs, state.sleepLogs, state.stepLogs,
        state.recoveryLogs, state.supplementLogs, state.supplements, state.habitLogs,
        state.expenses, state.goals, state.missionOverrides, state.personalizationProfile, todayTemplate, today
    ) {
        AscensionEngine.buildDailyMissions(
            todayIso = today,
            todayTemplate = todayTemplate,
            sessions = state.sessions,
            foodLogs = state.foodLogs,
            waterLogs = state.waterLogs,
            sleepLogs = state.sleepLogs,
            stepLogs = state.stepLogs,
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
    val activeMissions = remember(dailyMissions) { dailyMissions.filter { !it.isSkipped } }
    val completedMissionsCount = remember(activeMissions) { activeMissions.count { it.isCompleted } }
    val primaryMissions = remember(activeMissions) { activeMissions.filter { it.category == "PRIMARY" } }
    val allPrimaryDone = primaryMissions.isNotEmpty() && primaryMissions.all { it.isCompleted }

    val motivation = remember(
        state.settings.motivationStyle, todayTemplate, state.sessions, state.personalRecords,
        streakDays, transformationDay, comebackStatus.isTriggered, allPrimaryDone, today
    ) {
        AscensionEngine.buildMotivation(
            style = state.settings.motivationStyle,
            hourOfDay = AscensionEngine.currentHourOfDay(),
            todayTemplate = todayTemplate,
            completedTodayWorkout = state.sessions.any { it.localDate == today && it.isCompleted },
            hasRecentPrToday = state.personalRecords.any { it.localDate == today },
            streakDays = streakDays,
            transformationDay = transformationDay ?: 1,
            comebackActive = comebackStatus.isTriggered,
            allPrimaryMissionsDone = allPrimaryDone,
            isPlannedRest = todayTemplate?.isRestDay == true
        )
    }

    val cultMetrics = remember(state.cultMembership, state.gymAttendance, today) {
        CultCommandEngine.computeMembershipMetrics(state.cultMembership, state.gymAttendance, today)
    }
    val cultAnalytics = remember(state.gymAttendance, state.recoveryLogs, state.cultMembership, today) {
        CultCommandEngine.computeAttendanceAnalytics(
            attendance = state.gymAttendance,
            recoveryLogs = state.recoveryLogs,
            plannedWeeklyVisits = state.cultMembership?.plannedWeeklyVisits ?: state.goals.weeklyLiftingDaysTarget,
            todayIso = today
        )
    }

    // Persisted dashboard card visibility and order (preserved verbatim)
    val hiddenCards = remember(state.settings.hiddenDashboardCardsCsv) {
        HomeDashboardOrderHelper.parseHidden(state.settings.hiddenDashboardCardsCsv)
    }
    val normalizedOrder = remember(state.settings.dashboardCardOrderCsv) {
        HomeDashboardOrderHelper.normalizeOrder(state.settings.dashboardCardOrderCsv)
    }
    val visibleCards = remember(normalizedOrder, hiddenCards) {
        normalizedOrder.filter { it !in hiddenCards }
    }
    val renderUnifiedBento = remember(visibleCards) {
        HomeDashboardOrderHelper.canRenderUnifiedVitalsBento(visibleCards)
    }

    // Place Daily Quests & Cult Command Centre right after Vitals (or Mission if Vitals hidden)
    val questsAndCultAnchorId = remember(visibleCards) {
        when {
            "hydration_steps" in visibleCards -> "hydration_steps"
            "macros" in visibleCards -> "macros"
            "mission" in visibleCards -> "mission"
            else -> null
        }
    }

    var showCustomizeSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AscensionTheme.spacing.maxReadableWidth)
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // A. COMPACT APPLICATION HEADER (no unnecessary outer card)
            item(key = "home_header") {
                HomeCompactAppHeader(
                    userName = state.profile.name,
                    todayIso = today,
                    transformationDay = transformationDay,
                    onOpenCustomize = { showCustomizeSheet = true },
                    onOpenAllModules = onOpenMore
                )
            }

            // PRIORITY: ACTIVE WORKOUT RESUME BANNER (never obscured by Character Hero!)
            state.activeDraftSession?.let { activeDraft ->
                item(key = "active_draft_priority") {
                    ActiveWorkoutPriorityBanner(
                        activeDraft = activeDraft,
                        onResume = { onNavigate(BeastRoute.ACTIVE_WORKOUT) }
                    )
                }
            }

            // B. CINEMATIC CHARACTER HERO (Visual Centerpiece — collapsible via Compact Mode)
            if (!state.characterLoadout.compactDashboardMode) {
                item(key = "character_hero") {
                    val heroStyle = remember(state.personalizationProfile?.characterAppearanceStyle) {
                        AscensionEngine.CharacterAppearanceStyle.fromKey(state.personalizationProfile?.characterAppearanceStyle)
                    }
                    AscensionStaggeredReveal(index = 0, shouldAnimateEntrance = shouldAnimateEntrance) {
                        CinematicCharacterHero(
                            rankState = rankState,
                            equippedTitle = equippedTitle,
                            phaseLabel = phaseLabel,
                            transformationDay = transformationDay,
                            motivationLine = if (state.settings.motivationStyle != "Disabled") motivation.title else null,
                            gamificationEnabled = state.settings.gamificationEnabled,
                            onOpenEvolution = { onNavigate(BeastRoute.CHARACTER) },
                            appearanceStyle = heroStyle
                        )
                    }
                }
            }

            // PHASE 7C & 7D: ASCENSION COMMAND CENTRE STRIP (Morning Briefing + RPG Quests + Compact Mode + Automation)
            item(key = "ascension4_command_strip") {
                val beast = LocalBeastColors.current
                val briefing = remember(
                    state.profile, state.goals, state.personalizationProfile, state.womensWellnessPreferences,
                    state.sessions, state.foodLogs, state.waterLogs, state.sleepLogs,
                    state.bodyDiscomfortReports, state.rpgQuests, today
                ) {
                    com.example.core.BeastAutomationEngine.buildMorningBriefing(
                        profile = state.profile,
                        goals = state.goals,
                        personalization = state.personalizationProfile,
                        womensPrefs = state.womensWellnessPreferences,
                        sessions = state.sessions,
                        foodLogs = state.foodLogs,
                        waterLogs = state.waterLogs,
                        sleepLogs = state.sleepLogs,
                        activeDiscomfortReports = state.bodyDiscomfortReports.filter { it.isActive },
                        activeQuests = state.rpgQuests,
                        todayIso = today
                    )
                }
                val activeQuestCount = remember(state.rpgQuests) { state.rpgQuests.count { it.status == "ACTIVE" } }
                val activeCampaign = remember(state.rpgCampaigns) {
                    state.rpgCampaigns.firstOrNull { it.status == "ACTIVE" && !it.isPaused }
                }

                BeastCard(
                    accentBorder = beast.gold.copy(alpha = 0.45f),
                    modifier = Modifier.testTag("ascension4_command_centre_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.characterLoadout.compactDashboardMode) {
                                "ASCENSION COMMAND • LVL ${rankState.currentRank.level}"
                            } else {
                                "MORNING BRIEFING & RPG COMMAND"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = beast.gold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = { viewModel.setCompactDashboardMode(!state.characterLoadout.compactDashboardMode) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("toggle_compact_dashboard_btn")
                            ) {
                                Text(
                                    text = if (state.characterLoadout.compactDashboardMode) "Expand Hero" else "Compact",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.systemBlue
                                )
                            }
                            TextButton(
                                onClick = { onNavigate(BeastRoute.AUTOMATION_CENTRE) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("open_automation_centre_btn")
                            ) {
                                Text(
                                    text = "Automation",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = beast.lime
                                )
                            }
                        }
                    }

                    if (state.automationPreferences.morningBriefingEnabled) {
                        Text(
                            text = briefing.readinessHeadline,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = beast.textPrimary
                        )
                        Text(
                            text = "${briefing.trainingDirective} · ${briefing.fuelDirective}",
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.textMuted,
                            maxLines = 2
                        )
                        briefing.guardianSafetyNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.systemBlue,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onNavigate(BeastRoute.CHARACTER) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("open_3d_chamber_from_home_btn")
                        ) {
                            Text(
                                text = "3D Chamber ($activeQuestCount Quests)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (activeCampaign != null) {
                            OutlinedButton(
                                onClick = { onNavigate(BeastRoute.CHARACTER) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("open_active_campaign_from_home_btn")
                            ) {
                                Text(
                                    text = "${activeCampaign.title} (${activeCampaign.completedMilestones}/${activeCampaign.totalMilestones})",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // PHASE 6C & 6D: INSTANT COMMAND BAR & LOCAL SMART SUGGESTIONS
            item(key = "phase6_instant_command_strip") {
                val beast = LocalBeastColors.current
                val smartSuggestions = remember(
                    state.foodLogs, state.savedMealCombos, state.foods, state.waterLogs,
                    state.allSets, state.expenses, state.recoveryLogs, state.goals,
                    state.profile, state.personalizationProfile, state.settings.privacyHideNutrition,
                    todayProtein, todayWater, today
                ) {
                    BeastSmartSuggestionsEngine.buildSuggestions(
                        foodLogs = state.foodLogs,
                        savedCombos = state.savedMealCombos,
                        foods = state.foods,
                        waterLogs = state.waterLogs,
                        workoutSets = state.allSets,
                        expenses = state.expenses,
                        recoveryLogs = state.recoveryLogs,
                        todayIso = today,
                        dietaryPreference = state.profile.dietaryPreference,
                        allergiesCsv = state.personalizationProfile?.allergiesCsv?.ifBlank { state.profile.allergies }
                            ?: state.profile.allergies,
                        safetyFlagsCsv = state.personalizationProfile?.safetyFlagsCsv.orEmpty(),
                        remainingProteinG = (state.goals.proteinTargetG - todayProtein).coerceAtLeast(0.0),
                        remainingWaterMl = (state.goals.waterTargetMl - todayWater).coerceAtLeast(0),
                        hideSensitiveNutrition = state.settings.privacyHideNutrition
                    ).take(2)
                }
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("INSTANT COMMAND • LESS LOGGING", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        TextButton(
                            onClick = {
                                context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_COMMAND))
                            },
                            modifier = Modifier.testTag("home_quick_command_btn")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Command")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_AI_MEAL)) },
                                label = { Text("AI Meal") },
                                leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("home_quick_ai_meal_chip")
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_VOICE_MEAL)) },
                                label = { Text("Voice") },
                                leadingIcon = { Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("home_quick_voice_chip")
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_HYDRATION)) },
                                label = { Text("+Water") },
                                leadingIcon = { Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("home_quick_water_chip")
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_WORKOUT_SET)) },
                                label = { Text("Quick Set") },
                                leadingIcon = { Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("home_quick_set_chip")
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_INBODY)) },
                                label = { Text("Scan InBody") },
                                leadingIcon = { Icon(Icons.Default.Biotech, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("home_quick_inbody_chip")
                            )
                        }
                    }
                    if (smartSuggestions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        smartSuggestions.forEach { sug ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sug.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(sug.subtitle, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                                }
                                TextButton(
                                    onClick = {
                                        context.startActivity(
                                            QuickLogActivity.createIntent(context, sug.quickLogMode, sug.commandPayload)
                                        )
                                    },
                                    modifier = Modifier.testTag("home_suggestion_${sug.id}")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(sug.actionLabel)
                                }
                            }
                        }
                    }
                }
            }

            // CONDITIONAL: COMEBACK PROTOCOL (only when inactivity threshold reached)
            if (comebackStatus.isTriggered) {
                item(key = "comeback_protocol") {
                    ComebackProtocolBanner(
                        comebackStatus = comebackStatus,
                        onOpenBriefings = { onNavigate(BeastRoute.BRIEFINGS) }
                    )
                }
            }

            // CONDITIONAL: POST-WORKOUT LOCAL GYM VISIT SUGGESTION
            state.pendingAttendanceSuggestion?.let { suggestion ->
                val gymLabel = state.cultMembership?.preferredGymName?.ifBlank { "Preferred Cult Gym" }
                    ?: "Preferred Cult Gym"
                item(key = "cult_post_workout_prompt") {
                    PostWorkoutGymVisitBanner(
                        suggestion = suggestion,
                        gymLabel = gymLabel,
                        onConfirm = { viewModel.confirmPostWorkoutAttendance() },
                        onDismiss = { viewModel.dismissPostWorkoutAttendanceSuggestion() }
                    )
                }
            }

            // If user hid Mission, Macros, and Hydration, still surface Daily Quests & Cult cleanly
            if (questsAndCultAnchorId == null) {
                item(key = "section_daily_quests") {
                    DailyQuestRpgSection(
                        activeMissions = activeMissions,
                        completedCount = completedMissionsCount,
                        streakDays = streakDays,
                        onOpenBriefings = { onNavigate(BeastRoute.BRIEFINGS) },
                        onOpenMissionRoute = onNavigate
                    )
                }
                item(key = "section_cult_command") {
                    CultCommandCompactSection(
                        preferredGymName = state.cultMembership?.preferredGymName,
                        metrics = cultMetrics,
                        analytics = cultAnalytics,
                        privacyHideFinance = state.settings.privacyHideFinance,
                        onOpenCultApp = {
                            val res = CultIntegrationsHelper.openCultAppOrFallback(context)
                            viewModel.notify(res.message)
                        },
                        onOpenCultHub = { onNavigate(BeastRoute.CULT_HUB) },
                        onOpenGymPrep = { onNavigate(BeastRoute.GYM_PREP) }
                    )
                }
            }

            // C, D, E, F, G: CONFIGURABLE ORDERED SECTIONS
            var bentoEmitted = false
            visibleCards.forEachIndexed { visualIdx, cardId ->
                when (cardId) {
                    "mission" -> item(key = "card_mission") {
                        AscensionStaggeredReveal(index = 1, shouldAnimateEntrance = shouldAnimateEntrance) {
                            PrimaryMissionHeroCard(
                                template = todayTemplate,
                                missionSummary = missionSummary,
                                hasActiveDraft = state.activeDraftSession != null,
                                showRampUpBadge = showRampUpBadge,
                                topResumeBannerVisible = state.activeDraftSession != null,
                                onStartWorkout = { tpl, mode ->
                                    viewModel.startWorkout(tpl, mode) {
                                        onNavigate(BeastRoute.ACTIVE_WORKOUT)
                                    }
                                },
                                onResumeActiveWorkout = { onNavigate(BeastRoute.ACTIVE_WORKOUT) },
                                onOpenRecovery = { onNavigate(BeastRoute.RECOVERY) },
                                onOpenAllWorkouts = { onNavigate(BeastRoute.TRAIN) }
                            )
                        }
                    }

                    "macros", "hydration_steps" -> {
                        if (renderUnifiedBento) {
                            if (!bentoEmitted) {
                                bentoEmitted = true
                                item(key = "card_vitals_bento") {
                                    AscensionStaggeredReveal(index = 2, shouldAnimateEntrance = shouldAnimateEntrance) {
                                        DailyVitalsBentoSection(
                                            todayKcal = todayKcal,
                                            todayProtein = todayProtein,
                                            todayCarbs = todayCarbs,
                                            todayFat = todayFat,
                                            todayFibre = todayFibre,
                                            todayFoodCount = todayFoods.size,
                                            todayWaterMl = todayWater,
                                            todaySteps = todaySteps,
                                            goals = state.goals,
                                            privacyHideNutrition = state.settings.privacyHideNutrition,
                                            onOpenNutrition = { onNavigate(BeastRoute.NUTRITION) },
                                            onAddWater = { ml -> viewModel.addWater(ml) },
                                            onOpenQuickAdd = onOpenQuickAdd
                                        )
                                    }
                                }
                            }
                        } else if (cardId == "macros") {
                            item(key = "card_macros") {
                                NutritionStandaloneSection(
                                    todayKcal = todayKcal,
                                    todayProtein = todayProtein,
                                    todayCarbs = todayCarbs,
                                    todayFat = todayFat,
                                    todayFibre = todayFibre,
                                    todayFoodCount = todayFoods.size,
                                    goals = state.goals,
                                    privacyHideNutrition = state.settings.privacyHideNutrition,
                                    onOpenNutrition = { onNavigate(BeastRoute.NUTRITION) }
                                )
                            }
                        } else {
                            item(key = "card_hydration_steps") {
                                HydrationStepsStandaloneSection(
                                    todayWaterMl = todayWater,
                                    todaySteps = todaySteps,
                                    goals = state.goals,
                                    onAddWater = { ml -> viewModel.addWater(ml) },
                                    onOpenQuickAdd = onOpenQuickAdd
                                )
                            }
                        }
                    }

                    "weight" -> item(key = "card_weight") {
                        WeightBodyCompSection(
                            currentWeight = currentWeight,
                            rolling7dWeight = rolling7dWeight,
                            baselineWeight = baselineWeight,
                            latestBf = latestBf,
                            targetWeightKg = state.goals.targetWeightKg,
                            privacyHideWeight = state.settings.privacyHideWeight,
                            onOpenProgress = { onNavigate(BeastRoute.PROGRESS) },
                            onScanInBody = {
                                context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_INBODY))
                            }
                        )
                    }

                    "discipline" -> item(key = "card_discipline") {
                        DisciplineHabitsSection(
                            discipline = discipline,
                            habitsDoneCount = habitsDoneCount,
                            habitsTotalCount = habitsTotalCount,
                            creatineDone = creatineDone,
                            onToggleCreatine = { viewModel.toggleHabit("creatine", !creatineDone, today) },
                            onOpenHabits = { onNavigate(BeastRoute.HABITS) }
                        )
                    }

                    "finance" -> item(key = "card_finance") {
                        FinanceBudgetSection(
                            monthKey = monthKey,
                            monthSpent = monthSpent,
                            monthlyBudgetInr = state.profile.monthlyFitnessBudgetInr,
                            privacyHideFinance = state.settings.privacyHideFinance,
                            onOpenFinance = { onNavigate(BeastRoute.FINANCE) }
                        )
                    }

                    "pr_milestones" -> item(key = "card_pr") {
                        PrMilestonesSection(
                            latestPr = state.personalRecords.firstOrNull(),
                            nextMilestone = state.roadmapMilestones.firstOrNull { !it.isCompleted },
                            onOpenRoadmap = { onNavigate(BeastRoute.ROADMAP) }
                        )
                    }

                    "recovery" -> item(key = "card_recovery") {
                        SleepRecoverySection(
                            latestSleep = latestSleep,
                            sleepTargetHours = state.goals.sleepHoursTarget,
                            onOpenRecovery = { onNavigate(BeastRoute.RECOVERY) }
                        )
                    }
                }

                // E & F: Daily Quests + Cult Command Centre immediately following Daily Vitals Bento
                if (cardId == questsAndCultAnchorId) {
                    item(key = "section_daily_quests") {
                        AscensionStaggeredReveal(index = 3, shouldAnimateEntrance = shouldAnimateEntrance) {
                            DailyQuestRpgSection(
                                activeMissions = activeMissions,
                                completedCount = completedMissionsCount,
                                streakDays = streakDays,
                                onOpenBriefings = { onNavigate(BeastRoute.BRIEFINGS) },
                                onOpenMissionRoute = onNavigate
                            )
                        }
                    }
                    item(key = "section_cult_command") {
                        AscensionStaggeredReveal(index = 4, shouldAnimateEntrance = shouldAnimateEntrance) {
                            CultCommandCompactSection(
                                preferredGymName = state.cultMembership?.preferredGymName,
                                metrics = cultMetrics,
                                analytics = cultAnalytics,
                                privacyHideFinance = state.settings.privacyHideFinance,
                                onOpenCultApp = {
                                    val res = CultIntegrationsHelper.openCultAppOrFallback(context)
                                    viewModel.notify(res.message)
                                },
                                onOpenCultHub = { onNavigate(BeastRoute.CULT_HUB) },
                                onOpenGymPrep = { onNavigate(BeastRoute.GYM_PREP) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeSheet) {
        AscensionDashboardCustomizeSheet(
            orderedIds = normalizedOrder,
            hiddenIds = hiddenCards,
            onMoveUp = { idx ->
                val updated = HomeDashboardOrderHelper.moveUp(normalizedOrder, idx)
                viewModel.saveSettings(state.settings.copy(dashboardCardOrderCsv = updated.joinToString(",")))
            },
            onMoveDown = { idx ->
                val updated = HomeDashboardOrderHelper.moveDown(normalizedOrder, idx)
                viewModel.saveSettings(state.settings.copy(dashboardCardOrderCsv = updated.joinToString(",")))
            },
            onToggleVisible = { id, visible ->
                val updatedHidden = HomeDashboardOrderHelper.toggleVisibility(hiddenCards, id, visible)
                viewModel.saveSettings(state.settings.copy(hiddenDashboardCardsCsv = updatedHidden.joinToString(",")))
            },
            onResetDefaults = {
                viewModel.saveSettings(
                    state.settings.copy(
                        dashboardCardOrderCsv = HomeDashboardOrderHelper.defaultCardOrder.joinToString(","),
                        hiddenDashboardCardsCsv = ""
                    )
                )
            },
            onDismiss = { showCustomizeSheet = false }
        )
    }
}
