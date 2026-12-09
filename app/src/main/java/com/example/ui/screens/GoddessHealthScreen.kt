package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.core.WomensHealthEngine
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionPrimaryButton
import com.example.ui.components.AscensionSecondaryButton
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastBadge
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Phase 5.5C — Opt-In Goddess Health & Performance Centre.
 *
 * - Strictly opt-in (default OFF; never auto-assumed from gender identity).
 * - Uses the same premium Ascension 3.0 Obsidian & Gold design system (zero stereotypical pink/blue themes).
 * - Symptom-driven adaptive training (never auto-restricts workouts purely from predicted cycle phase).
 * - Explicit non-contraception, non-fertility, non-diagnostic disclaimers.
 * - Strictly excluded from widgets, notifications, and Gemini AI prompts by default.
 * - Includes one-tap sensitive health data deletion with confirmation.
 */
@Composable
fun GoddessHealthScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val prefs = state.womensWellnessPreferences ?: WomensWellnessPreferencesEntity()
    val today = remember { DateUtils.todayIso() }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Cycle&Symptoms, 1=Training, 2=Nutrition&Support, 3=Privacy
    var showLogCycleDialog by remember { mutableStateOf(false) }
    var editingCycle by remember { mutableStateOf<MenstrualCycleEntity?>(null) }
    var showLogSymptomDialog by remember { mutableStateOf(false) }
    var editingSymptom by remember { mutableStateOf<WellnessSymptomLogEntity?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val cycleAnalysis = remember(state.menstrualCycles, prefs, today) {
        WomensHealthEngine.analyzeCycles(state.menstrualCycles, prefs, today)
    }
    val todaySymptom = remember(state.wellnessSymptomLogs, today) {
        state.wellnessSymptomLogs.firstOrNull { it.localDate == today }
            ?: state.wellnessSymptomLogs.firstOrNull()
    }
    val concerningAlert = remember(todaySymptom, state.menstrualCycles) {
        WomensHealthEngine.evaluateConcerningSymptoms(todaySymptom, state.menstrualCycles)
    }
    val adaptiveRec = remember(todaySymptom, prefs) {
        WomensHealthEngine.buildAdaptiveTrainingRecommendation(todaySymptom, prefs)
    }
    val weightInsight = remember(state.measurements, state.menstrualCycles, state.wellnessSymptomLogs, today) {
        WomensHealthEngine.buildWeightFluctuationInsight(
            measurements = state.measurements,
            cycles = state.menstrualCycles,
            symptomLogs = state.wellnessSymptomLogs,
            todayIso = today
        )
    }
    val nutritionTopics = remember(prefs) { WomensHealthEngine.nutritionEducationTopics(prefs) }
    val supportGuides = remember(prefs) { WomensHealthEngine.wellnessSupportGuides(prefs) }

    if (!prefs.moduleEnabled) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .testTag("goddess_health_opt_in_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AscensionSurfaceCard(
                    accentColor = colors.spartanGold,
                    elevated = true
                ) {
                    Text(
                        text = "OPT-IN PRIVACY MODULE",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.champagneGold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Goddess Health & Performance Centre",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "An optional, private, evidence-based companion for menstrual cycle logging, symptom-driven workout adaptation, women's nutrition education, and wellness support (PCOS, Endometriosis, Perimenopause, Pregnancy/Postpartum safety).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardElevated,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("PRIVACY & CLINICAL GUARANTEES", style = AscensionTextStyles.sectionKicker, color = colors.systemBlue)
                            Text("• Off by default and never auto-enabled from your profile gender.", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                            Text("• Stored locally on this device only — excluded from widgets, notifications, and Gemini AI by default.", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                            Text("• Training suggestions are driven by your logged symptoms, never forced by predicted cycle phase.", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                            Text("• Cycle estimates are NOT for contraception, fertility planning, or medical diagnosis.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                            Text("• You can disable this module or delete all cycle & symptom data in one tap anytime.", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    AscensionPrimaryButton(
                        text = "Enable Goddess Health & Performance",
                        icon = Icons.Default.Favorite,
                        onClick = {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(moduleEnabled = true))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enable_goddess_health_btn")
                    )
                }
            }
        }
        return
    }

    val tabTitles = listOf("Cycle & Symptoms", "Adaptive Train", "Nutrition & Care", "Privacy")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("goddess_health_active_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabTitles.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(tabTitles[idx]) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("goddess_tab_$idx")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (concerningAlert.shouldShowAlert) {
                    item {
                        AscensionSurfaceCard(accentColor = colors.crimson, elevated = true) {
                            Text(
                                text = "CLINICAL SAFETY GUIDANCE",
                                style = AscensionTextStyles.sectionKicker,
                                color = colors.crimson
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = concerningAlert.headline,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                modifier = Modifier.testTag("concerning_symptom_alert_headline")
                            )
                            Spacer(Modifier.height(4.dp))
                            concerningAlert.triggers.forEach { tr ->
                                Text("• $tr", style = MaterialTheme.typography.bodySmall, color = colors.crimson)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = concerningAlert.guidance,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
                // Cycle Summary Card + Mandatory Disclaimer
                item {
                    AscensionSurfaceCard(accentColor = colors.spartanGold, elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CYCLE & SYMPTOM OVERVIEW", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                            BeastBadge(
                                text = if (cycleAnalysis.isIrregularPattern) "IRREGULAR-AWARE" else "ON-DEVICE ONLY",
                                color = if (cycleAnalysis.isIrregularPattern) colors.systemBlue else colors.emerald
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = cycleAnalysis.statusSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        if (cycleAnalysis.averageCycleLengthDays != null || cycleAnalysis.averagePeriodDurationDays != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Avg cycle: ${cycleAnalysis.averageCycleLengthDays ?: "—"}d  •  Avg period: ${cycleAnalysis.averagePeriodDurationDays ?: "—"}d  •  Logged: ${cycleAnalysis.totalLoggedCycles}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.champagneGold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = cycleAnalysis.disclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.testTag("goddess_cycle_disclaimer")
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AscensionPrimaryButton(
                                text = "Log Cycle",
                                icon = Icons.Default.CalendarMonth,
                                onClick = { showLogCycleDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("log_cycle_btn")
                            )
                            AscensionSecondaryButton(
                                text = "Log Symptoms",
                                icon = Icons.Default.EditNote,
                                onClick = { showLogSymptomDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("log_symptoms_btn")
                            )
                        }
                    }
                }

                // Irregular Cycle Mode + Penalty-Free Rest Shortcut
                item {
                    AscensionSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Irregular Cycle Mode", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    "Uses wider estimate ranges and avoids rigid phase assumptions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            Switch(
                                checked = prefs.irregularCycleMode,
                                onCheckedChange = {
                                    viewModel.saveWomensWellnessPreferences(prefs.copy(irregularCycleMode = it))
                                },
                                modifier = Modifier.testTag("irregular_cycle_switch")
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.logSymptomRecoveryRestDay("Logged symptom recovery rest (streak protected)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("log_symptom_rest_btn")
                        ) {
                            Icon(Icons.Default.SelfImprovement, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Mark Today as Penalty-Free Symptom Rest")
                        }
                    }
                }

                // Recent Symptom Logs
                item {
                    Text(
                        text = "RECENT SYMPTOM CHECK-INS (${state.wellnessSymptomLogs.size})",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.textMuted
                    )
                }
                if (state.wellnessSymptomLogs.isEmpty()) {
                    item {
                        AscensionSurfaceCard {
                            Text(
                                "No symptom check-ins yet. Logging cramps, fatigue, sleep, or energy lets Beast Mode suggest gentler training days when needed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                } else {
                    items(state.wellnessSymptomLogs.take(10), key = { "symptom_${it.id}" }) { log ->
                        AscensionSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(DateUtils.friendlyDate(log.localDate), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    BeastBadge(log.bleedingIntensity, colors.spartanGold)
                                    IconButton(
                                        onClick = { editingSymptom = log },
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("edit_symptom_btn_${log.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit symptom entry", tint = colors.champagneGold)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteWellnessSymptomLog(log) },
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete symptom entry", tint = colors.textMuted)
                                    }
                                }
                            }
                            Text(
                                "Cramps ${log.cramps}/5 • Fatigue ${log.fatigue}/5 • Bloating ${log.bloating}/5 • Energy ${log.energyLevel}/5 • Sleep ${log.sleepQuality}/5",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.champagneGold
                            )
                            if (log.notes.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(log.notes, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                            }
                        }
                    }
                }

                // Cycle History
                item {
                    Text(
                        text = "CYCLE HISTORY (${state.menstrualCycles.size})",
                        style = AscensionTextStyles.sectionKicker,
                        color = colors.textMuted
                    )
                }
                items(state.menstrualCycles.take(12), key = { "cycle_${it.id}" }) { cycle ->
                    AscensionSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Start: ${cycle.startDateIso}" + (cycle.endDateIso?.takeIf { it.isNotBlank() }?.let { " -> $it" } ?: ""),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Flow: ${cycle.bleedingIntensity}" + (if (cycle.isIrregularFlag) " • Marked Irregular" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingCycle = cycle },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("edit_cycle_btn_${cycle.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit cycle entry", tint = colors.champagneGold)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteMenstrualCycle(cycle) },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete cycle entry", tint = colors.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Symptom-Driven Adaptive Training Card
                item {
                    AscensionSurfaceCard(accentColor = colors.lime, elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("SYMPTOM-DRIVEN TRAINING READINESS", style = AscensionTextStyles.sectionKicker, color = colors.lime)
                            BeastBadge("MODE: ${adaptiveRec.suggestedMode}", colors.spartanGold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(adaptiveRec.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(adaptiveRec.rationale, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        Spacer(Modifier.height(8.dp))
                        adaptiveRec.actionTips.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AscensionPrimaryButton(
                                text = "Open Train Hub",
                                icon = Icons.Default.FitnessCenter,
                                onClick = { onNavigate(BeastRoute.TRAIN) },
                                modifier = Modifier.weight(1f)
                            )
                            AscensionSecondaryButton(
                                text = "Log Rest Day",
                                icon = Icons.Default.SelfImprovement,
                                onClick = { viewModel.logSymptomRecoveryRestDay("Adaptive symptom rest day") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Female Progress / Water Weight Reassurance Insight
                item {
                    AscensionSurfaceCard(accentColor = colors.systemBlue) {
                        Text("PROGRESS & WEIGHT FLUCTUATION INSIGHT", style = AscensionTextStyles.sectionKicker, color = colors.systemBlue)
                        Spacer(Modifier.height(6.dp))
                        Text(weightInsight.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(weightInsight.message, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                }
            }

            2 -> {
                // Optional Wellness Support Toggles
                item {
                    AscensionSurfaceCard(accentColor = colors.spartanGold) {
                        Text("OPTIONAL WELLNESS & SAFETY SUPPORT PREFERENCES", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Enable only what applies to you. These tailor educational guides and safety guardrails (zero medical diagnoses or clinical claims).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        WellnessToggleRow("PCOS Fitness & Nutrition Support", prefs.trackPcos) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(trackPcos = it))
                        }
                        WellnessToggleRow("Endometriosis Symptom-Respectful Pacing", prefs.trackEndometriosis) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(trackEndometriosis = it))
                        }
                        WellnessToggleRow("Perimenopause Strength & Recovery", prefs.trackPerimenopause) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(trackPerimenopause = it))
                        }
                        WellnessToggleRow("Menopause Bone & Muscle Focus", prefs.trackMenopause) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(trackMenopause = it))
                        }
                        WellnessToggleRow("Pregnancy Safety Mode (Pauses deficits)", prefs.pregnancySafetyMode) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(pregnancySafetyMode = it))
                        }
                        WellnessToggleRow("Postpartum Recovery Mode", prefs.postpartumRecoveryMode) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(postpartumRecoveryMode = it))
                        }
                        WellnessToggleRow("Breastfeeding Nutrition Mode", prefs.breastfeedingNutritionMode) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(breastfeedingNutritionMode = it))
                        }
                    }
                }

                items(supportGuides, key = { it.id }) { guide ->
                    AscensionSurfaceCard {
                        Text(guide.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.champagneGold)
                        Spacer(Modifier.height(4.dp))
                        Text("Training: ${guide.trainingFocus}", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Nutrition & Recovery: ${guide.nutritionAndRecoveryNote}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(guide.medicalDisclaimer, style = MaterialTheme.typography.labelSmall, color = colors.systemBlue)
                    }
                }

                item {
                    AscensionSurfaceCard(accentColor = colors.emerald) {
                        Text("WOMEN'S EVIDENCE-BASED NUTRITION EDUCATION", style = AscensionTextStyles.sectionKicker, color = colors.emerald)
                        Spacer(Modifier.height(4.dp))
                        Text(WomensHealthEngine.MANDATORY_NUTRITION_DISCLAIMER, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                }

                items(nutritionTopics, key = { it.id }) { topic ->
                    AscensionSurfaceCard {
                        Text(topic.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(topic.whyItMatters, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        Spacer(Modifier.height(4.dp))
                        Text("Food-first ideas: ${topic.foodFirstExamples}", style = MaterialTheme.typography.bodySmall, color = colors.champagneGold)
                        Spacer(Modifier.height(4.dp))
                        Text(topic.cautionNote, style = MaterialTheme.typography.labelSmall, color = colors.systemBlue)
                    }
                }
            }

            3 -> {
                // Privacy, AI Consent, Disabling & One-Tap Deletion
                item {
                    AscensionSurfaceCard(accentColor = colors.systemBlue, elevated = true) {
                        Text("STRICT SENSITIVE HEALTH PRIVACY", style = AscensionTextStyles.sectionKicker, color = colors.systemBlue)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• Home-Screen Widgets: Menstrual & reproductive records are ALWAYS excluded from all 12 home-screen widgets.\n" +
                                "• Notifications: Sensitive cycle terms are excluded from standard reminder notifications by default.\n" +
                                "• Exports & Backups: Ordinary JSON/ZIP/CSV exports EXCLUDE menstrual & symptom records by default. Use password-protected AES-256-GCM Encrypted Backups if you choose to back them up.\n" +
                                "• Local Storage & Biometric Disclosure: Local data is stored in private Android Room SQLite storage (not SQLCipher-encrypted on disk). Biometric Lock provides UI access control only; protect shared devices with Android screen lock. Deleting local data cannot remotely erase previously exported backup files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        WellnessToggleRow(
                            label = "Discreet private check-in reminder (neutral wording, OFF by default)",
                            checked = prefs.privateCycleRemindersEnabled
                        ) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(privateCycleRemindersEnabled = it))
                        }
                        WellnessToggleRow(
                            label = "Allow Gemini AI Coach to see non-sensitive wellness summary (OFF by default)",
                            checked = prefs.shareWithAiConsent
                        ) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(shareWithAiConsent = it))
                        }
                        WellnessToggleRow(
                            label = "Goddess Health Module Active",
                            checked = prefs.moduleEnabled
                        ) {
                            viewModel.saveWomensWellnessPreferences(prefs.copy(moduleEnabled = it))
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showDeleteAllDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("delete_all_womens_health_btn")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = colors.crimson)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete All Menstrual & Wellness Data", color = colors.crimson)
                        }
                    }
                }
            }
        }
    }

    if (showLogCycleDialog || editingCycle != null) {
        val target = editingCycle
        var startDate by remember(target) { mutableStateOf(target?.startDateIso ?: today) }
        var endDate by remember(target) { mutableStateOf(target?.endDateIso.orEmpty()) }
        var flow by remember(target) { mutableStateOf(target?.bleedingIntensity ?: "MODERATE") }
        var irregular by remember(target) { mutableStateOf(target?.isIrregularFlag ?: prefs.irregularCycleMode) }
        var notes by remember(target) { mutableStateOf(target?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                showLogCycleDialog = false
                editingCycle = null
            },
            title = { Text(if (target == null) "Log Menstrual Cycle" else "Edit Historical Cycle Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("End Date (optional YYYY-MM-DD)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("SPOTTING", "LIGHT", "MODERATE", "HEAVY")) { opt ->
                            FilterChip(selected = flow == opt, onClick = { flow = opt }, label = { Text(opt) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Irregular cycle entry", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = irregular, onCheckedChange = { irregular = it })
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Optional Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (startDate.trim().matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                        viewModel.logMenstrualCycle(
                            MenstrualCycleEntity(
                                id = target?.id ?: 0L,
                                startDateIso = startDate.trim(),
                                endDateIso = endDate.trim().takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) },
                                cycleLengthDays = target?.cycleLengthDays,
                                bleedingIntensity = flow,
                                isIrregularFlag = irregular,
                                notes = notes.trim(),
                                createdAt = target?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                        showLogCycleDialog = false
                        editingCycle = null
                    } else {
                        viewModel.notify("Please enter start date as YYYY-MM-DD.")
                    }
                }) { Text(if (target == null) "Save" else "Update") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogCycleDialog = false
                    editingCycle = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showLogSymptomDialog || editingSymptom != null) {
        val target = editingSymptom
        var logDate by remember(target) { mutableStateOf(target?.localDate ?: today) }
        var cramps by remember(target) { mutableIntStateOf(target?.cramps ?: todaySymptom?.cramps ?: 0) }
        var fatigue by remember(target) { mutableIntStateOf(target?.fatigue ?: todaySymptom?.fatigue ?: 1) }
        var bloating by remember(target) { mutableIntStateOf(target?.bloating ?: todaySymptom?.bloating ?: 0) }
        var energy by remember(target) { mutableIntStateOf(target?.energyLevel ?: todaySymptom?.energyLevel ?: 3) }
        var sleepQ by remember(target) { mutableIntStateOf(target?.sleepQuality ?: todaySymptom?.sleepQuality ?: 3) }
        var bleeding by remember(target) { mutableStateOf(target?.bleedingIntensity ?: todaySymptom?.bleedingIntensity ?: "NONE") }
        var notes by remember(target) { mutableStateOf(target?.notes ?: todaySymptom?.notes ?: "") }

        AlertDialog(
            onDismissRequest = {
                showLogSymptomDialog = false
                editingSymptom = null
            },
            title = { Text(if (target == null) "Daily Symptom Check-In" else "Edit Symptom Check-In (${target.localDate})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (target != null) {
                        OutlinedTextField(value = logDate, onValueChange = { logDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    }
                    Text("Cramps: $cramps/5", style = MaterialTheme.typography.labelMedium)
                    Slider(value = cramps.toFloat(), onValueChange = { cramps = it.toInt() }, valueRange = 0f..5f, steps = 4)
                    Text("Fatigue: $fatigue/5", style = MaterialTheme.typography.labelMedium)
                    Slider(value = fatigue.toFloat(), onValueChange = { fatigue = it.toInt() }, valueRange = 0f..5f, steps = 4)
                    Text("Bloating: $bloating/5", style = MaterialTheme.typography.labelMedium)
                    Slider(value = bloating.toFloat(), onValueChange = { bloating = it.toInt() }, valueRange = 0f..5f, steps = 4)
                    Text("Energy: $energy/5 • Sleep Quality: $sleepQ/5", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = energy.toFloat(), onValueChange = { energy = it.toInt() }, valueRange = 1f..5f, steps = 3, modifier = Modifier.weight(1f))
                        Slider(value = sleepQ.toFloat(), onValueChange = { sleepQ = it.toInt() }, valueRange = 1f..5f, steps = 3, modifier = Modifier.weight(1f))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("NONE", "SPOTTING", "LIGHT", "MODERATE", "HEAVY")) { b ->
                            FilterChip(selected = bleeding == b, onClick = { bleeding = b }, label = { Text(b) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Optional Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanDate = logDate.trim().takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: today
                    viewModel.logWellnessSymptoms(
                        WellnessSymptomLogEntity(
                            id = target?.id ?: 0L,
                            localDate = cleanDate,
                            cramps = cramps,
                            fatigue = fatigue,
                            bloating = bloating,
                            headache = target?.headache ?: 0,
                            moodScore = target?.moodScore ?: 3,
                            energyLevel = energy,
                            sleepQuality = sleepQ,
                            stressLevel = target?.stressLevel ?: 2,
                            bleedingIntensity = bleeding,
                            notes = notes.trim(),
                            createdAt = target?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                    showLogSymptomDialog = false
                    editingSymptom = null
                }) { Text(if (target == null) "Save Check-In" else "Update Check-In") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogSymptomDialog = false
                    editingSymptom = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete All Menstrual & Wellness Data?") },
            text = {
                Text("This permanently erases all logged cycles, daily symptom check-ins, and resets Goddess Health preferences on this device. Your workouts, nutrition, and XP are untouched. Note: this cannot remotely delete any backup files you previously exported to external folders or cloud storage.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllSensitiveWomensHealthData()
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.crimson)
                ) { Text("Delete Sensitive Data") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WellnessToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AscensionTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
