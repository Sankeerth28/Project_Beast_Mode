package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import android.content.Intent
import com.example.BuildConfig
import com.example.QuickLogActivity
import com.example.core.AscensionEngine
import com.example.core.BetaFeedbackBuilder
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.data.backup.EncryptedBackupCrypto
import com.example.data.db.LegacyDataReconciler
import com.example.data.db.ReminderConfigEntity
import com.example.data.health.BeastHealthConnectManager
import com.example.data.logging.WidgetPreferencesStore
import com.example.notifications.BeastNotificationHelper
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.theme.BeastThemeCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import java.util.Locale
import kotlin.math.roundToInt

// =============================================================================
// 1. AUTOMATIC WEEKLY REVIEW & MONTHLY TRANSFORMATION REPORT (Sections 29 & 30)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onExportMonthlyText: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    var monthlyPreview by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.measurements.size, state.sessions.size, state.foodLogs.size) {
        monthlyPreview = viewModel.repository.buildMonthlyReportText(DateUtils.monthKey())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Weekly & Monthly Reports") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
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
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.5f)) {
                    Text("AUTOMATIC WEEKLY REVIEW ENGINE", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Analyzes your real 7-day averages, attendance, protein, sleep, steps, discipline score, and spending. Never alters targets automatically—you accept or reject suggestions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.runWeeklyReview() },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_weekly_review_btn")
                    ) {
                        Icon(Icons.Default.AutoGraph, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate This Week's Review (+50 XP)")
                    }
                }
            }

            if (state.weeklyReviews.isEmpty()) {
                item {
                    BeastEmptyState(
                        icon = Icons.Default.Assessment,
                        title = "No Weekly Reviews Yet",
                        description = "Tap above on Sunday (or anytime) to run your real-data weekly review."
                    )
                }
            } else {
                val activeDiet = state.profile.dietaryPreference
                val activeAllergies = state.personalizationProfile?.allergiesCsv ?: ""
                val activeSafetyCsv = state.personalizationProfile?.safetyFlagsCsv ?: ""
                val effectiveAge = state.personalizationProfile?.dateOfBirthIso?.let {
                    PersonalizationEngine.computeAgeFromDob(it)
                } ?: state.profile.age
                items(state.weeklyReviews, key = { it.id }) { rev ->
                    val reviewAudit = remember(rev, activeSafetyCsv, activeDiet, activeAllergies, effectiveAge) {
                        LegacyDataReconciler.auditHistoricalWeeklyReview(
                            review = rev,
                            ageYears = effectiveAge,
                            activeSafetyFlagsCsv = activeSafetyCsv,
                            dietaryPreference = activeDiet,
                            allergiesCsv = activeAllergies
                        )
                    }
                    BeastCard(
                        accentBorder = if (reviewAudit.isOutdatedOrUnsafe) beast.warning.copy(alpha = 0.65f) else null
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Week ${DateUtils.shortDate(rev.weekStartDate)} – ${DateUtils.shortDate(rev.weekEndDate)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            BeastBadge(
                                if (reviewAudit.blocksPlanAcceptance) "HISTORICAL · BLOCKED" else rev.decisionStatus,
                                when {
                                    reviewAudit.blocksPlanAcceptance -> beast.warning
                                    rev.decisionStatus == "ACCEPTED" -> beast.lime
                                    else -> beast.gold
                                }
                            )
                        }
                        if (reviewAudit.isOutdatedOrUnsafe) {
                            Spacer(Modifier.height(6.dp))
                            BeastBadge(
                                "HISTORICAL RECORD — OUTDATED GUIDANCE",
                                beast.warning,
                                modifier = Modifier.testTag("weekly_review_outdated_badge_${rev.id}")
                            )
                            Spacer(Modifier.height(4.dp))
                            reviewAudit.reasons.forEach { reason ->
                                Text("• $reason", style = MaterialTheme.typography.bodySmall, color = beast.warning)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Discipline: ${rev.disciplineScore}/100 • Workouts: ${rev.workoutsCompleted}/${rev.workoutsTarget} • Avg Wt: ${rev.avgWeightKg ?: "—"} kg",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.lime
                        )
                        Text(
                            "Avg Cal: ${rev.avgCalories?.roundToInt() ?: "—"} • Avg Protein: ${rev.avgProteinG ?: "—"}g • Sleep: ${rev.avgSleepHours ?: "—"}h • Spent: ₹${rev.totalSpentInr.roundToInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("What Went Well: ${rev.wentWell}", style = MaterialTheme.typography.bodySmall)
                        Text("Main Bottleneck: ${rev.bottleneck}", style = MaterialTheme.typography.bodySmall, color = beast.recovery)
                        if (rev.prioritiesText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Top 3 Priorities:\n${rev.prioritiesText}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.updateWeeklyReviewDecision(rev, "ACCEPTED") },
                                enabled = !reviewAudit.blocksPlanAcceptance,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("accept_weekly_review_${rev.id}")
                            ) {
                                Text(if (reviewAudit.blocksPlanAcceptance) "Blocked (Unsafe)" else "Accept Plan")
                            }
                            OutlinedButton(
                                onClick = { viewModel.updateWeeklyReviewDecision(rev, "REJECTED") },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Dismiss") }
                        }
                    }
                }
            }

            item {
                BeastCard(accentBorder = beast.gold.copy(alpha = 0.5f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("MONTHLY TRANSFORMATION REPORT", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                        TextButton(onClick = onExportMonthlyText) { Text("Share / Export", color = beast.lime) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        monthlyPreview ?: "Calculating real monthly metrics...",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

// =============================================================================
// 2. SETTINGS & CUSTOMIZATION (Sections 34 & 36)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onBack: () -> Unit,
    onNavigate: ((com.example.ui.BeastRoute) -> Unit)? = null
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val context = LocalContext.current

    var name by remember(state.profile.name) { mutableStateOf(state.profile.name) }
    var height by remember(state.profile.heightCm) { mutableStateOf(state.profile.heightCm?.toString() ?: "") }
    var targetWeight by remember(state.goals.targetWeightKg) { mutableStateOf(state.goals.targetWeightKg.toString()) }
    var dailyKcal by remember(state.goals.dailyCalories) { mutableStateOf(state.goals.dailyCalories.toString()) }
    var protMin by remember(state.goals.proteinMinG) { mutableStateOf(state.goals.proteinMinG.toString()) }
    var protTarget by remember(state.goals.proteinTargetG) { mutableStateOf(state.goals.proteinTargetG.toString()) }
    var waterTarget by remember(state.goals.waterTargetMl) { mutableStateOf(state.goals.waterTargetMl.toString()) }
    var stepsTarget by remember(state.goals.stepsTarget) { mutableStateOf(state.goals.stepsTarget.toString()) }
    var sleepTarget by remember(state.goals.sleepHoursTarget) { mutableStateOf(state.goals.sleepHoursTarget.toString()) }

    var showWipeDialog by remember { mutableStateOf(false) }
    var confirmWipeText by remember { mutableStateOf("") }
    var editingReminder by remember { mutableStateOf<ReminderConfigEntity?>(null) }

    var hasNotifPerm by remember { mutableStateOf(BeastNotificationHelper.hasNotificationPermission(context)) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted || BeastNotificationHelper.hasNotificationPermission(context)
        if (hasNotifPerm) {
            viewModel.setMasterRemindersEnabled(true)
        } else {
            viewModel.notify("Notification permission denied. You can enable it later in Android App Settings.")
        }
    }

    val hcAvailability = remember(context) { BeastHealthConnectManager.checkAvailability(context) }
    var hcPermissionsGranted by remember { mutableStateOf(false) }
    var hcSyncStatus by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hcAvailability) {
        if (hcAvailability == BeastHealthConnectManager.AvailabilityStatus.AVAILABLE) {
            hcPermissionsGranted = BeastHealthConnectManager.hasAllReadPermissions(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Customization") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onNavigate != null) {
                item {
                    BeastCard(accentBorder = beast.spartanGold.copy(alpha = 0.45f)) {
                        Text("UNIVERSAL PERSONALIZATION & WELLNESS", style = MaterialTheme.typography.labelSmall, color = beast.spartanGold)
                        Spacer(Modifier.height(6.dp))
                        val pathLabel = (state.personalizationProfile?.transformationPath ?: "FOUNDATION").replace('_', ' ')
                        val styleLabel = (state.personalizationProfile?.characterAppearanceStyle ?: "NEUTRAL_WARRIOR").replace('_', ' ')
                        val goddessStatus = if (state.womensWellnessPreferences?.moduleEnabled == true) "Enabled" else "Off (Opt-In)"
                        Text(
                            "Path: $pathLabel • Style: $styleLabel • Goddess Health: $goddessStatus",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigate(com.example.ui.BeastRoute.PERSONALIZATION) },
                                modifier = Modifier.weight(1f).testTag("settings_open_personalization_btn")
                            ) {
                                Text("Personalization")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(com.example.ui.BeastRoute.WOMENS_HEALTH) },
                                modifier = Modifier.weight(1f).testTag("settings_open_goddess_health_btn")
                            ) {
                                Text("Goddess Health")
                            }
                        }
                    }
                }
            }
            item {
                BeastCard {
                    Text("APPEARANCE & SYSTEM TOGGLES", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Dark Athletic Theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.settings.darkTheme,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(darkTheme = it)) },
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Beast XP & Gamification", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.settings.gamificationEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(gamificationEnabled = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional Gemini AI Coach", style = MaterialTheme.typography.bodyMedium)
                            Text("Uses Firebase AI Logic (no API key). Turn off for 100% offline.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = state.settings.aiCoachEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.saveSettings(
                                    state.settings.copy(aiCoachEnabled = enabled, aiConsentGranted = enabled)
                                )
                            }
                        )
                    }
                    if (state.settings.aiCoachEnabled) {
                        val usedToday = viewModel.aiRequestsUsedToday(state.settings)
                        Text(
                            "Rate-limit protection active: $usedToday / ${state.settings.aiDailyCap} Gemini calls used today (5s cooldown).",
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.hydration
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Share numeric log summary with Gemini", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = state.settings.aiShareSummaryLogs,
                                onCheckedChange = { viewModel.saveSettings(state.settings.copy(aiShareSummaryLogs = it)) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional AI Meal Photo Analysis", style = MaterialTheme.typography.bodyMedium)
                            Text("OFF by default. Separate opt-in consent. Meal photos are resized in memory (not saved locally unless requested); private progress photos are never uploaded.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = state.settings.aiMealPhotoEnabled && state.settings.aiMealPhotoConsent,
                            onCheckedChange = {
                                viewModel.saveSettings(
                                    state.settings.copy(aiMealPhotoEnabled = it, aiMealPhotoConsent = it)
                                )
                            },
                            modifier = Modifier.testTag("settings_ai_meal_photo_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional InBody Cloud AI Fallback", style = MaterialTheme.typography.bodyMedium)
                            Text("OFF by default. On explicit tap only, sends PII-redacted InBody OCR text (names/IDs/phones stripped) to Gemini via Firebase AI Logic.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = state.settings.aiInBodyEnabled && state.settings.aiInBodyConsent,
                            onCheckedChange = { viewModel.setInBodyCloudAiConsent(it) },
                            modifier = Modifier.testTag("settings_ai_inbody_switch")
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Cloud AI Privacy Disclosure: When optional Gemini AI, Meal Photo Analysis, or InBody Cloud AI Fallback is enabled, only your meal text/resized meal photo, dietary/allergy restrictions, or PII-redacted InBody OCR text are transmitted to Google Firebase AI Logic / Gemini under Google's service terms. Women's Health, private journal, finance, raw PDFs, and progress photos are never sent.",
                        style = MaterialTheme.typography.labelSmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    val todayKey = remember { DateUtils.todayIso() }
                    val usedToday = if (state.settings.aiDailyRequestDate == todayKey) state.settings.aiDailyRequestCount else 0
                    Text(
                        "AI Daily Quota: $usedToday / ${state.settings.aiDailyCap} used today • Offline NLP & on-device ML Kit InBody OCR always work with zero network calls.",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = beast.gold
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearInBodyTempCache() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_clear_inbody_cache_btn")
                    ) {
                        Text("Clear InBody Scan Temp Cache")
                    }
                }
            }

            // PHASE 6: INTERACTIVE WIDGET SYSTEM 2.0 & INSTANT LOGGING SETTINGS
            item {
                var widgetConfig by remember { mutableStateOf(WidgetPreferencesStore.loadConfig(context)) }
                val womensHealthEnabled = state.womensWellnessPreferences?.moduleEnabled == true
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WIDGET SYSTEM 2.0 & QUICK LOG", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                        TextButton(
                            onClick = {
                                context.startActivity(QuickLogActivity.createIntent(context, QuickLogActivity.MODE_COMMAND))
                            },
                            modifier = Modifier.testTag("settings_open_quick_log_btn")
                        ) {
                            Text("Open Quick Log")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Live Workout Widget Weight Increment", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(1.25, 2.5, 5.0)) { inc ->
                            FilterChip(
                                selected = kotlin.math.abs(widgetConfig.weightIncrementKg - inc) < 0.01,
                                onClick = {
                                    WidgetPreferencesStore.setWeightIncrementKg(context, inc)
                                    widgetConfig = WidgetPreferencesStore.loadConfig(context)
                                    viewModel.refreshWidgetsNow()
                                },
                                label = { Text("${inc} kg") }
                            )
                        }
                        items(listOf("KG", "LB")) { unit ->
                            FilterChip(
                                selected = widgetConfig.weightUnit == unit,
                                onClick = {
                                    WidgetPreferencesStore.setWeightUnit(context, unit)
                                    widgetConfig = WidgetPreferencesStore.loadConfig(context)
                                    viewModel.refreshWidgetsNow()
                                },
                                label = { Text("Unit: $unit") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Hydration Widget Bottle Button Size", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(500, 750, 1000)) { bottleMl ->
                            FilterChip(
                                selected = widgetConfig.bottleSizeMl == bottleMl,
                                onClick = {
                                    WidgetPreferencesStore.setBottleSizeMl(context, bottleMl)
                                    widgetConfig = WidgetPreferencesStore.loadConfig(context)
                                    viewModel.refreshWidgetsNow()
                                },
                                label = { Text("${bottleMl} ml") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Direct Home-Screen Widget Actions", style = MaterialTheme.typography.bodySmall)
                            Text("Turn off to make widgets read-only display surfaces.", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = widgetConfig.widgetQuickActionsEnabled,
                            onCheckedChange = { enabled ->
                                WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, enabled)
                                widgetConfig = WidgetPreferencesStore.loadConfig(context)
                                viewModel.refreshWidgetsNow()
                            },
                            modifier = Modifier.testTag("settings_widget_quick_actions_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Device Unlock for Sensitive Quick Logs", style = MaterialTheme.typography.bodySmall)
                            Text("Protects body weight, journal, expenses, and wellness shortcuts when Biometric Lock is active.", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = widgetConfig.requireUnlockForSensitive,
                            onCheckedChange = { req ->
                                WidgetPreferencesStore.setRequireUnlockForSensitive(context, req)
                                widgetConfig = WidgetPreferencesStore.loadConfig(context)
                            },
                            modifier = Modifier.testTag("settings_widget_unlock_sensitive_switch")
                        )
                    }
                    if (womensHealthEnabled) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Discreet Wellness Shortcut on Command Centre", style = MaterialTheme.typography.bodySmall)
                                Text("Opens private in-app check-in only. Zero menstrual/cycle data is ever displayed on any widget.", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            }
                            Switch(
                                checked = widgetConfig.showDiscreetWellnessShortcut,
                                onCheckedChange = { enabled ->
                                    WidgetPreferencesStore.setDiscreetWellnessShortcut(context, enabled)
                                    widgetConfig = WidgetPreferencesStore.loadConfig(context)
                                    viewModel.refreshWidgetsNow()
                                },
                                modifier = Modifier.testTag("settings_discreet_wellness_shortcut_switch")
                            )
                        }
                    }
                }
            }

            // ASCENSION 2.0: THEMES, MOTIVATION STYLE, MOTION & FEEDBACK
            item {
                val totalXp = state.xpTransactions.sumOf { it.xpAmount }
                val rankState = AscensionEngine.computeCharacterRank(totalXp, state.settings.customRankThresholdsCsv)
                BeastCard(accentBorder = beast.gold.copy(alpha = 0.45f)) {
                    Text("ASCENSION 2.0 • THEMES & MOTIVATION", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(6.dp))
                    Text("Unlockable Visual Theme (Rank: ${rankState.currentRank.name})", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BeastThemeCatalog) { themeOption ->
                            val unlocked = themeOption.id in rankState.unlockedThemeIds
                            FilterChip(
                                selected = state.settings.selectedThemeId == themeOption.id,
                                enabled = unlocked,
                                onClick = {
                                    if (unlocked) {
                                        viewModel.saveSettings(state.settings.copy(selectedThemeId = themeOption.id))
                                    }
                                },
                                label = {
                                    Text(if (unlocked) themeOption.name else "${themeOption.name} (${themeOption.requiredRankName})")
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Motivational Style", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AscensionEngine.motivationStyles) { style ->
                            FilterChip(
                                selected = state.settings.motivationStyle == style,
                                onClick = { viewModel.saveSettings(state.settings.copy(motivationStyle = style)) },
                                label = { Text(style) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Optional Daily Motivational Splash", style = MaterialTheme.typography.bodyMedium)
                            Text("Brief skippable once-daily header; never blocks workout or widget shortcuts.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = state.settings.dailySplashEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(dailySplashEnabled = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Reduced Motion Accessibility", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.settings.reducedMotion,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(reducedMotion = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Rank-Up Haptic Feedback", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.settings.rankUpHapticsEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(rankUpHapticsEnabled = it)) }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Comeback Protocol Inactivity Threshold", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(2, 3, 5, 7)) { days ->
                            FilterChip(
                                selected = state.settings.comebackThresholdDays == days,
                                onClick = { viewModel.saveSettings(state.settings.copy(comebackThresholdDays = days)) },
                                label = { Text("$days days") }
                            )
                        }
                    }
                }
            }

            // BIOMETRIC APP LOCK & PER-FEATURE PRIVACY + WIDGET PRIVACY
            item {
                BeastCard(accentBorder = beast.hydration.copy(alpha = 0.5f)) {
                    Text("BIOMETRIC LOCK & PRIVACY CONTROLS", style = MaterialTheme.typography.labelSmall, color = beast.hydration)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric / Device Credential Lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Gates app UI access using Android BiometricPrompt / screen lock. Note: this protects UI access and does NOT encrypt the local SQLite database file on disk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }
                        Switch(
                            checked = state.settings.biometricLockEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(biometricLockEnabled = it)) },
                            modifier = Modifier.testTag("settings_biometric_lock_switch")
                        )
                    }
                    HorizontalDivider(color = beast.border, modifier = Modifier.padding(vertical = 6.dp))
                    Text("In-App Privacy Masking", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mask Progress Photos Until Revealed", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.privacyHidePhotos,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(privacyHidePhotos = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mask Future-Self Journal Until Revealed", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.privacyHideJournal,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(privacyHideJournal = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mask Weight / Finance on Home Dashboard", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.privacyHideWeight || state.settings.privacyHideFinance,
                            onCheckedChange = {
                                viewModel.saveSettings(state.settings.copy(privacyHideWeight = it, privacyHideFinance = it))
                            }
                        )
                    }
                    HorizontalDivider(color = beast.border, modifier = Modifier.padding(vertical = 6.dp))
                    Text("Home-Screen Widget Privacy", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Weight Numbers on Body Widget", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.widgetPrivacyHideWeight,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(widgetPrivacyHideWeight = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Calories/Protein on Nutrition Widget", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.widgetPrivacyHideNutrition,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(widgetPrivacyHideNutrition = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Cult Membership Value on Widgets", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.widgetPrivacyHideCultValue,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(widgetPrivacyHideCultValue = it)) },
                            modifier = Modifier.testTag("settings_widget_hide_cult_value_switch")
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Home-Screen Widgets (15 Available): Long-press your Android home screen → Widgets → Project Beast Mode to add Transformation, Live Interactive Workout, Fuel Command Nutrition, Discipline, Body Progress, Rank & XP, Hydration (+100/+250/+500/Bottle/Undo), Daily Motivation, Supplements Quick Log, Sleep & Recovery, Beast Command Centre, Cult Attendance, Cult Membership, Gym Mission & Cult, or Cult Value.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.lime
                    )
                }
            }

            // NATIVE ANDROID WORKMANAGER REMINDERS
            item {
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NATIVE REMINDERS (WORKMANAGER)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            Text("Local on-device notifications — zero cloud push.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = state.settings.remindersEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setMasterRemindersEnabled(enabled)
                                }
                            },
                            modifier = Modifier.testTag("settings_reminders_master_switch")
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.sendTestNotification()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Test Alert")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Quiet Hours: ${state.settings.quietHoursStartHour}:00–${state.settings.quietHoursEndHour}:00 • Daily Cap: ${state.settings.maxDailyNotifications}/day",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = beast.gold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(2 to "Max 2/d", 4 to "Max 4/d", 6 to "Max 6/d", 10 to "Max 10/d")) { (cap, label) ->
                            FilterChip(
                                selected = state.settings.maxDailyNotifications == cap,
                                onClick = { viewModel.saveSettings(state.settings.copy(maxDailyNotifications = cap)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notification Sound", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.notificationSoundEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(notificationSoundEnabled = it)) }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notification Vibration", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = state.settings.notificationVibrateEnabled,
                            onCheckedChange = { viewModel.saveSettings(state.settings.copy(notificationVibrateEnabled = it)) }
                        )
                    }
                    Text(
                        "Android WorkManager runs battery-friendly background reminders; exact delivery timing may vary slightly under Android Doze or OEM battery optimization.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = beast.border)
                    Spacer(Modifier.height(6.dp))
                    state.reminderConfigs.forEach { r ->
                        val timeText = String.format(Locale.US, "%02d:%02d", r.hourOfDay, r.minute)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("$timeText • ${r.frequency}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                            }
                            TextButton(onClick = { editingReminder = r }) {
                                Text("Time", color = beast.gold)
                            }
                            Switch(
                                checked = r.enabled,
                                onCheckedChange = { checked ->
                                    if (checked && !state.settings.remindersEnabled) {
                                        viewModel.setMasterRemindersEnabled(true)
                                    }
                                    viewModel.updateReminderConfig(r.copy(enabled = checked))
                                }
                            )
                        }
                    }
                }
            }

            // OPTIONAL ANDROID HEALTH CONNECT (READ-ONLY)
            item {
                BeastCard(accentBorder = beast.hydration.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("OPTIONAL HEALTH CONNECT", style = MaterialTheme.typography.labelSmall, color = beast.hydration)
                        BeastBadge(hcAvailability.label, if (hcAvailability == BeastHealthConnectManager.AvailabilityStatus.AVAILABLE) beast.lime else beast.textMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Optional read-only import for Steps, Sleep, Weight, and Exercise sessions. Duplicate-safe — manual logging always works 100% independently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    if (hcAvailability == BeastHealthConnectManager.AvailabilityStatus.AVAILABLE) {
                        val hcPermissionLauncher = rememberLauncherForActivityResult(
                            contract = PermissionController.createRequestPermissionResultContract()
                        ) { granted ->
                            hcPermissionsGranted = granted.containsAll(BeastHealthConnectManager.readPermissions)
                            if (granted.isNotEmpty()) {
                                viewModel.saveSettings(state.settings.copy(healthConnectEnabled = true))
                                viewModel.syncHealthConnect { summary -> hcSyncStatus = summary.message }
                            } else {
                                hcSyncStatus = "Health Connect permissions not granted. Manual logging remains 100% active."
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { hcPermissionLauncher.launch(BeastHealthConnectManager.readPermissions) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (hcPermissionsGranted) "Permissions ✓" else "Grant Read Access")
                            }
                            Button(
                                onClick = {
                                    viewModel.syncHealthConnect { summary -> hcSyncStatus = summary.message }
                                },
                                modifier = Modifier.weight(1f).testTag("settings_hc_sync_btn")
                            ) {
                                Text("Sync 7 Days")
                            }
                        }
                    } else {
                        Text(
                            "Health Connect is not available on this device/OS version. All manual trackers remain fully active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.gold
                        )
                    }
                    Text(
                        "Source: Health Connect (read-only) • Last sync: ${DateUtils.formatTimestamp(state.settings.lastHealthConnectSyncMs)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = beast.textMuted
                    )
                    val detectedOrigins = remember(state.settings.lastHealthConnectOriginsCsv) {
                        state.settings.lastHealthConnectOriginsCsv
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                    }
                    if (detectedOrigins.isNotEmpty()) {
                        val hasCultOrigin = detectedOrigins.any { it.equals("fit.cure.android", ignoreCase = true) }
                        val formattedOrigins = detectedOrigins.joinToString(", ") {
                            CultCommandEngine.formatHealthConnectOriginLabel(it)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Detected Origins: $formattedOrigins",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.hydration
                        )
                        Text(
                            if (hasCultOrigin) {
                                "Cult.fit (fit.cure.android) records detected via Health Connect."
                            } else {
                                "No Cult.fit (fit.cure.android) records detected in Health Connect — imported records keep their true origin and are never mislabeled as Cult.fit."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Cult.fit does not currently provide a guaranteed Health Connect write toggle; Beast Mode labels every imported record by its actual Android package origin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                    hcSyncStatus?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = beast.lime)
                    }
                }
            }

            item {
                BeastCard {
                    Text("PROFILE & DAILY TARGETS (ALL EDITABLE)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name / Alias") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = height, onValueChange = { height = it }, label = { Text("Height cm") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = targetWeight, onValueChange = { targetWeight = it }, label = { Text("Goal Wt kg") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dailyKcal, onValueChange = { dailyKcal = it }, label = { Text("Calories") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = protMin, onValueChange = { protMin = it }, label = { Text("Prot Floor g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = protTarget, onValueChange = { protTarget = it }, label = { Text("Prot Goal g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = waterTarget, onValueChange = { waterTarget = it }, label = { Text("Water ml") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = stepsTarget, onValueChange = { stepsTarget = it }, label = { Text("Steps") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sleepTarget, onValueChange = { sleepTarget = it }, label = { Text("Sleep h") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.saveProfile(state.profile.copy(name = name.trim(), heightCm = height.toDoubleOrNull()))
                            viewModel.saveManualNutritionGoals(
                                state.goals.copy(
                                    targetWeightKg = targetWeight.toDoubleOrNull() ?: state.goals.targetWeightKg,
                                    dailyCalories = dailyKcal.toIntOrNull() ?: state.goals.dailyCalories,
                                    proteinMinG = protMin.toIntOrNull() ?: state.goals.proteinMinG,
                                    proteinTargetG = protTarget.toIntOrNull() ?: state.goals.proteinTargetG,
                                    waterTargetMl = waterTarget.toIntOrNull() ?: state.goals.waterTargetMl,
                                    stepsTarget = stepsTarget.toIntOrNull() ?: state.goals.stepsTarget,
                                    sleepHoursTarget = sleepTarget.toDoubleOrNull() ?: state.goals.sleepHoursTarget
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Profile & Manual Targets") }
                }
            }

            item {
                var showFeedbackDialog by remember { mutableStateOf(false) }
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.5f)) {
                    Text("FRIENDS BETA FEEDBACK (MANUAL SHARE ONLY)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Found a bug or layout issue? Generate a local sanitized feedback report (app version, device model, OS, module & steps) and share manually via Android Share Sheet. Zero automatic upload and zero personal health, weight, menstrual, photo, or AI chat data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showFeedbackDialog = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_beta_feedback_btn")
                    ) {
                        Icon(Icons.Default.BugReport, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create Local Beta Feedback Report")
                    }
                }
                if (showFeedbackDialog) {
                    var selectedModule by remember { mutableStateOf(BetaFeedbackBuilder.feedbackModules.first()) }
                    var bugDesc by remember { mutableStateOf("") }
                    var reproSteps by remember { mutableStateOf("") }
                    var includeDiag by remember { mutableStateOf(true) }
                    AlertDialog(
                        onDismissRequest = { showFeedbackDialog = false },
                        title = { Text("Friends Beta Feedback Report") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Module", style = MaterialTheme.typography.labelMedium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BetaFeedbackBuilder.feedbackModules) { mod ->
                                        FilterChip(selected = selectedModule == mod, onClick = { selectedModule = mod }, label = { Text(mod) })
                                    }
                                }
                                OutlinedTextField(
                                    value = bugDesc,
                                    onValueChange = { bugDesc = it },
                                    label = { Text("What happened?") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = reproSteps,
                                    onValueChange = { reproSteps = it },
                                    label = { Text("Steps to reproduce (optional)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Include sanitized app diagnostics (zero health data)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Switch(checked = includeDiag, onCheckedChange = { includeDiag = it })
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                val report = BetaFeedbackBuilder.buildShareableReport(
                                    BetaFeedbackBuilder.FeedbackInput(
                                        appVersionName = BuildConfig.VERSION_NAME,
                                        appVersionCode = BuildConfig.VERSION_CODE,
                                        moduleName = selectedModule,
                                        bugDescription = bugDesc,
                                        reproductionSteps = reproSteps,
                                        includeSanitizedDiagnostics = includeDiag,
                                        diagnostics = BetaFeedbackBuilder.SanitizedDiagnostics(
                                            exerciseCatalogCount = state.exercises.size,
                                            reducedMotionEnabled = state.settings.reducedMotion,
                                            themeId = state.settings.selectedThemeId,
                                            activeTransformationPath = state.personalizationProfile?.transformationPath ?: "FOUNDATION",
                                            characterAppearanceStyle = state.personalizationProfile?.characterAppearanceStyle ?: "GOD_ASCENSION",
                                            aiCoachEnabled = state.settings.aiCoachEnabled,
                                            biometricLockEnabled = state.settings.biometricLockEnabled
                                        )
                                    )
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Project Beast Mode Beta Feedback — $selectedModule")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Beta Feedback"))
                                }
                                showFeedbackDialog = false
                            }) { Text("Share Manually") }
                        },
                        dismissButton = { TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") } }
                    )
                }
            }

            item {
                BeastCard(accentBorder = beast.warning.copy(alpha = 0.5f)) {
                    Text("PRIVACY, LOCAL STORAGE & BIOMETRIC DISCLOSURE", style = MaterialTheme.typography.labelSmall, color = beast.warning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "All logs and photos stay strictly in private on-device Android storage with zero ads or trackers. Note: Local Room SQLite storage is not SQLCipher-encrypted on disk, and in-app Biometric Lock provides UI access control only—protect shared devices with Android screen lock. Uninstalling or clearing app data erases local records, and erasing local records cannot remotely delete previously exported backup files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showWipeDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Erase All Personal Logs (Requires Confirmation)", color = beast.warning)
                    }
                }
            }
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Confirm Destructive Reset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type DELETE to erase all personal logs (workouts, nutrition, measurements, InBody, photos, expenses). Export a JSON backup first!")
                    OutlinedTextField(value = confirmWipeText, onValueChange = { confirmWipeText = it }, label = { Text("Type DELETE") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (confirmWipeText == "DELETE") {
                            viewModel.wipeAllUserRecordsConfirmed()
                            confirmWipeText = ""
                            showWipeDialog = false
                        }
                    },
                    enabled = confirmWipeText == "DELETE",
                    colors = ButtonDefaults.buttonColors(containerColor = beast.warning)
                ) { Text("Erase Everything") }
            },
            dismissButton = { TextButton(onClick = { showWipeDialog = false }) { Text("Cancel") } }
        )
    }

    editingReminder?.let { rem ->
        var hourText by remember(rem) { mutableStateOf(rem.hourOfDay.toString()) }
        var minText by remember(rem) { mutableStateOf(rem.minute.toString()) }
        AlertDialog(
            onDismissRequest = { editingReminder = null },
            title = { Text("Edit Time — ${rem.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Use 24-hour local time (0–23 hours, 0–59 minutes).", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hourText, onValueChange = { hourText = it }, label = { Text("Hour (0–23)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minText, onValueChange = { minText = it }, label = { Text("Minute (0–59)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = (hourText.toIntOrNull() ?: rem.hourOfDay).coerceIn(0, 23)
                    val m = (minText.toIntOrNull() ?: rem.minute).coerceIn(0, 59)
                    viewModel.updateReminderConfig(rem.copy(hourOfDay = h, minute = m, enabled = true))
                    editingReminder = null
                }) { Text("Save & Schedule") }
            },
            dismissButton = { TextButton(onClick = { editingReminder = null }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 3. DATA BACKUP, RESTORE & CSV EXPORT (Section 33)
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onShareExportFile: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    var lastStatus by remember { mutableStateOf<String?>(null) }
    // Phase 5.6 Security Hardening: ordinary JSON/ZIP exports EXCLUDE sensitive reproductive health data by default!
    var includeSensitiveWomensHealth by remember { mutableStateOf(false) }
    var pendingExportAction by remember { mutableStateOf<String?>(null) } // "SAF_JSON", "SAF_ZIP", "SHARE_JSON"
    var showEncryptExportDialog by remember { mutableStateOf(false) }
    var pendingEncryptedExportPassword by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedIncludeSensitive by remember { mutableStateOf(false) }
    var pendingEncryptedRestorePayload by remember { mutableStateOf<String?>(null) }

    val hasSensitiveWomensHealth = remember(
        state.womensWellnessPreferences,
        state.menstrualCycles,
        state.wellnessSymptomLogs
    ) {
        (state.womensWellnessPreferences?.moduleEnabled == true) ||
            state.menstrualCycles.isNotEmpty() ||
            state.wellnessSymptomLogs.isNotEmpty()
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { text ->
                if (EncryptedBackupCrypto.isEncryptedBackupPayload(text)) {
                    pendingEncryptedRestorePayload = text
                } else {
                    viewModel.restoreJsonBackup(text) { res ->
                        lastStatus = res.summary
                    }
                }
            }
        }
    }

    val saveEncryptedSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingEncryptedExportPassword
        pendingEncryptedExportPassword = null
        if (uri != null && !pw.isNullOrEmpty()) {
            lastStatus = "Encrypting backup with AES-256-GCM + PBKDF2..."
            viewModel.writeEncryptedBackupToUri(uri, pw, pendingEncryptedIncludeSensitive) { _, msg ->
                lastStatus = msg
            }
        }
    }

    val saveJsonSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.writeBackupJsonToUri(uri, includeSensitiveWomensHealth)
            lastStatus = "Saving full JSON backup (v9) to your selected folder..."
        }
    }

    val saveZipSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.writeCompleteZipToUri(uri, includeSensitiveWomensHealth)
            lastStatus = "Exporting complete ZIP archive (JSON v9 + CSVs + ICS + private photos)..."
        }
    }

    fun executeExport(action: String) {
        when (action) {
            "SAF_JSON" -> saveJsonSafLauncher.launch("beast_mode_backup_${DateUtils.todayIso()}.json")
            "SAF_ZIP" -> saveZipSafLauncher.launch("beast_mode_complete_archive_${DateUtils.todayIso()}.zip")
            "SHARE_JSON" -> viewModel.exportJsonBackup(includeSensitiveWomensHealth) { json ->
                onShareExportFile("beast_mode_backup_${DateUtils.todayIso()}.json", json)
                lastStatus = "Full JSON backup (v9) ready to share (${json.length} bytes)."
            }
        }
    }

    fun requestExport(action: String) {
        if (hasSensitiveWomensHealth && includeSensitiveWomensHealth) {
            pendingExportAction = action
        } else {
            executeExport(action)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup & Export") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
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
                BeastCard(accentBorder = beast.warning.copy(alpha = 0.55f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = beast.warning)
                        Text("LOCAL DATA SAFETY & PRIVACY DISCLOSURE", style = MaterialTheme.typography.labelSmall, color = beast.warning)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "All logs and photos stay 100% offline inside private Android storage (Room SQLite is not SQLCipher-encrypted on disk; Biometric Lock is UI access control only). Uninstalling the app or clearing app storage permanently erases local records, and deleting local data cannot remotely erase previously exported files. Prefer password-protected Encrypted Backups if including sensitive wellness data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }

            item {
                BeastCard(accentBorder = beast.gold.copy(alpha = 0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = beast.gold)
                        Text("PASSWORD-PROTECTED ENCRYPTED BACKUP (AES-256-GCM)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Authenticated AES-256-GCM encryption with PBKDF2-HMAC-SHA256 key derivation (210,000 iterations), random salt & IV, and in-memory GZIP compression (zero plaintext temporary files). Safe for storing in personal cloud folders; wrong passwords or corrupted files are rejected before touching your database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showEncryptExportDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = beast.gold, contentColor = MaterialTheme.colorScheme.background),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_encrypted_backup_btn")
                        ) {
                            Icon(Icons.Default.EnhancedEncryption, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Encrypt & Save")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_any_backup_btn")
                        ) {
                            Text("Restore Backup")
                        }
                    }
                }
            }

            item {
                BeastCard(accentBorder = beast.lime.copy(alpha = 0.5f)) {
                    Text("STANDARD JSON BACKUP (SCHEMA V9) & ZIP ARCHIVE", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Local DB holds ${state.sessions.size} workouts (${state.allSets.size} sets, ${state.personalRecords.size} PRs), ${state.foodLogs.size} food logs, ${state.recipes.size} recipes, ${state.measurements.size} measurements, ${state.inBodyReports.size} InBody scans, ${state.progressPhotos.size} private photos, ${state.nutritionTargetHistory.size} target-history records, and ${state.expenses.size} expenses. Backward-compatible with v1–v9 backups. Ordinary JSON/ZIP exports EXCLUDE sensitive menstrual & wellness records by default.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    if (hasSensitiveWomensHealth) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Opt-in: include sensitive menstrual & wellness records in unencrypted export (OFF by default)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = includeSensitiveWomensHealth,
                                onCheckedChange = { includeSensitiveWomensHealth = it },
                                modifier = Modifier.testTag("backup_include_womens_health_switch")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { requestExport("SAF_JSON") },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_json_saf_btn")
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Standard JSON to Folder (SAF)")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { requestExport("SAF_ZIP") },
                        colors = ButtonDefaults.buttonColors(containerColor = beast.gold, contentColor = MaterialTheme.colorScheme.background),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_zip_saf_btn")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Standard ZIP (JSON + CSV + ICS + Photos)")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { requestExport("SHARE_JSON") },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_backup_btn")
                        ) {
                            Text("Share JSON")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_json_backup_btn")
                        ) {
                            Text("Restore JSON")
                        }
                    }
                    lastStatus?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = beast.lime, modifier = Modifier.testTag("backup_status_text"))
                    }
                }
            }

            item {
                BeastCard {
                    Text("INDIVIDUAL CSV, REPORT & CALENDAR EXPORTS", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "All CSV and report exports strictly exclude sensitive menstrual & reproductive health records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "WORKOUTS" to "Export Workouts CSV",
                        "NUTRITION" to "Export Nutrition Logs CSV",
                        "MEASUREMENTS" to "Export Body Measurements CSV",
                        "EXPENSES" to "Export Fitness Expenses CSV",
                        "GYM_ATTENDANCE" to "Export Cult Gym Attendance CSV",
                        "CULT_CLASSES" to "Export Cult Planned Classes CSV",
                        "CULT_CLASSES_ICS" to "Export Cult Planned Classes (.ics)",
                        "TRAINER_FEEDBACK" to "Export Trainer Feedback Journal CSV",
                        "MONTHLY_REPORT" to "Export Monthly Transformation Report (.txt)",
                        "ICS" to "Export Daily Schedule (.ics)"
                    ).forEach { (type, label) ->
                        OutlinedButton(
                            onClick = {
                                viewModel.exportCsv(type) { name, content ->
                                    onShareExportFile(name, content)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }
    }

    if (showEncryptExportDialog) {
        var pw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        var includeSens by remember { mutableStateOf(hasSensitiveWomensHealth) }
        val pwError = when {
            pw.isNotEmpty() && pw.length < EncryptedBackupCrypto.MIN_PASSWORD_LENGTH ->
                "Password must be at least ${EncryptedBackupCrypto.MIN_PASSWORD_LENGTH} characters."
            confirmPw.isNotEmpty() && pw != confirmPw ->
                "Passwords do not match."
            else -> null
        }
        val canProceed = pw.length >= EncryptedBackupCrypto.MIN_PASSWORD_LENGTH && pw == confirmPw

        AlertDialog(
            onDismissRequest = { showEncryptExportDialog = false },
            title = { Text("Create AES-256-GCM Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose a strong passphrase (8+ characters). Keep it safe—without this password the backup cannot be decrypted.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        label = { Text("Backup Passphrase (min 8 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("encrypt_password_field")
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text("Confirm Passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("encrypt_confirm_password_field")
                    )
                    if (hasSensitiveWomensHealth) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Include encrypted Goddess Health records", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = includeSens, onCheckedChange = { includeSens = it })
                        }
                    }
                    pwError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = beast.warning)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canProceed,
                    onClick = {
                        pendingEncryptedExportPassword = pw
                        pendingEncryptedIncludeSensitive = includeSens
                        showEncryptExportDialog = false
                        saveEncryptedSafLauncher.launch("beast_mode_encrypted_${DateUtils.todayIso()}.beastenc")
                    }
                ) { Text("Save .beastenc") }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptExportDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingEncryptedRestorePayload?.let { encryptedText ->
        var restorePw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingEncryptedRestorePayload = null },
            title = { Text("Unlock Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the passphrase used to encrypt this backup. If the password is wrong or the file was tampered with, your existing local data stays completely untouched.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = restorePw,
                        onValueChange = { restorePw = it },
                        label = { Text("Backup Passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("decrypt_password_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = restorePw.isNotEmpty(),
                    onClick = {
                        val payload = encryptedText
                        val pass = restorePw
                        pendingEncryptedRestorePayload = null
                        lastStatus = "Decrypting and verifying backup integrity..."
                        viewModel.restoreEncryptedBackup(payload, pass) { res ->
                            lastStatus = res.summary
                        }
                    }
                ) { Text("Decrypt & Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingEncryptedRestorePayload = null }) { Text("Cancel") }
            }
        )
    }

    pendingExportAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingExportAction = null },
            title = { Text("Unencrypted Sensitive Health Data Warning") },
            text = {
                Text("This standard backup file is unencrypted JSON/ZIP and will include your private menstrual cycle and symptom records. Prefer using the AES-256-GCM Encrypted Backup option above, or toggle 'Opt-in: include sensitive menstrual & wellness records' OFF before exporting.")
            },
            confirmButton = {
                Button(onClick = {
                    val act = action
                    pendingExportAction = null
                    executeExport(act)
                }) { Text("I Understand — Export") }
            },
            dismissButton = {
                TextButton(onClick = { pendingExportAction = null }) { Text("Cancel") }
            }
        )
    }
}
