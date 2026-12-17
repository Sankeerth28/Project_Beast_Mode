package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BeastAutomationEngine
import com.example.core.DateUtils
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.theme.AscensionTextStyles
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Phase 7D — Automation Control Centre.
 *
 * Gives the user transparent, independent control over every intelligent automation system:
 * - Offline Personalized Morning Briefing
 * - Smart Training Prep Suggestions (next-set hints & Beast Guardian guardrails)
 * - Smart Nutrition Prep Suggestions (allergy-safe quick repeats)
 * - Deterministic Automatic Weekly & Monthly Summaries
 * - Verified Room Context for Beast Coach
 * - Restrained RPG Motion, Haptics (default OFF), and Sound Effects (default OFF)
 * - Honest Android WorkManager / Doze / OEM battery optimization disclosure
 */
@Composable
fun AutomationControlCentreScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val colors = AscensionTheme.colors
    val today = remember { DateUtils.todayIso() }
    val prefs = state.automationPreferences

    val briefing = remember(
        state.profile, state.goals, state.personalizationProfile, state.womensWellnessPreferences,
        state.sessions, state.foodLogs, state.waterLogs, state.sleepLogs,
        state.bodyDiscomfortReports, state.rpgQuests, today
    ) {
        BeastAutomationEngine.buildMorningBriefing(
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

    val trainingPrep = remember(state.sessions, state.allSets, state.bodyDiscomfortReports, state.womensWellnessPreferences) {
        BeastAutomationEngine.buildSmartTrainingPrep(
            sessions = state.sessions,
            sets = state.allSets,
            activeDiscomfortReports = state.bodyDiscomfortReports.filter { it.isActive },
            womensPrefs = state.womensWellnessPreferences
        )
    }

    val nutritionPrep = remember(state.profile, state.goals, state.personalizationProfile, state.foodLogs, today) {
        BeastAutomationEngine.buildSmartNutritionPrep(
            profile = state.profile,
            goals = state.goals,
            personalization = state.personalizationProfile,
            foodLogs = state.foodLogs,
            todayIso = today
        )
    }

    val weeklySummary = remember(
        state.sessions, state.personalRecords, state.foodLogs, state.waterLogs,
        state.sleepLogs, state.workoutLifecycleLogs, state.xpTransactions, today
    ) {
        BeastAutomationEngine.buildAutomaticPeriodSummary(
            periodLabel = "Last 7 Days",
            daysWindow = 7,
            sessions = state.sessions,
            prs = state.personalRecords,
            foodLogs = state.foodLogs,
            waterLogs = state.waterLogs,
            sleepLogs = state.sleepLogs,
            lifecycleLogs = state.workoutLifecycleLogs,
            xpTransactions = state.xpTransactions,
            todayIso = today
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("automation_control_centre_screen"),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Offline Morning Briefing Preview
        item(key = "morning_briefing_card") {
            AscensionSurfaceCard(
                elevated = true,
                accentColor = colors.spartanGold,
                modifier = Modifier.testTag("automation_morning_briefing_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.champagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = briefing.greeting.uppercase(),
                            style = AscensionTextStyles.sectionKicker,
                            color = colors.champagneGold
                        )
                    }
                    Text(
                        text = briefing.readinessHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text("• Training: ${briefing.trainingDirective}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    Text("• Fuel: ${briefing.fuelDirective}", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    Text("• Hydration Goal: ${briefing.hydrationTargetMl} ml", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    briefing.activeQuestTitle?.let { q ->
                        Text("• Active Quest: $q", style = MaterialTheme.typography.bodySmall, color = colors.lime)
                    }
                    briefing.guardianSafetyNote?.let { note ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.systemBlue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, colors.systemBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = colors.systemBlue, modifier = Modifier.size(16.dp))
                                Text(note, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                            }
                        }
                    }
                    Text(
                        text = briefing.dataHonestyNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // 2. Smart Training & Nutrition Prep Previews (never fabricates completed logs)
        item(key = "smart_prep_card") {
            AscensionSurfaceCard(
                accentColor = colors.lime.copy(alpha = 0.45f),
                modifier = Modifier.testTag("automation_smart_prep_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = colors.lime, modifier = Modifier.size(18.dp))
                        Text("SMART PREP SUGGESTIONS (NEVER AUTO-LOGS)", style = AscensionTextStyles.sectionKicker, color = colors.lime)
                    }
                    Text("Training Focus: ${trainingPrep.recommendedFocus}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text(trainingPrep.suggestedWeightNote, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    trainingPrep.safetyGuardrail?.let {
                        Text("Guardrail: $it", style = MaterialTheme.typography.labelSmall, color = colors.systemBlue, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider(color = colors.border)
                    Text("Nutrition Prep: ${nutritionPrep.headline}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    if (nutritionPrep.quickRepeatSuggestions.isNotEmpty()) {
                        Text(
                            text = "Allergy-safe quick repeats: ${nutritionPrep.quickRepeatSuggestions.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.champagneGold
                        )
                    }
                }
            }
        }

        // 3. Deterministic 7-Day Automatic Summary
        item(key = "auto_summary_card") {
            AscensionSurfaceCard(
                accentColor = colors.systemBlue.copy(alpha = 0.45f),
                modifier = Modifier.testTag("automation_weekly_summary_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("AUTOMATIC 7-DAY SUMMARY (VERIFIED ROOM DATA)", style = AscensionTextStyles.sectionKicker, color = colors.systemBlue)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Workouts: ${weeklySummary.completedWorkouts}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Text("PRs: ${weeklySummary.prsAchieved}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = colors.champagneGold)
                        Text("XP: +${weeklySummary.xpEarned}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = colors.lime)
                    }
                    Text(
                        text = "Avg Hydration: ${weeklySummary.avgDailyWaterMl} ml · Avg Protein: ${weeklySummary.avgDailyProteinG?.let { "${it}g" } ?: "Not logged"} · Avg Sleep: ${weeklySummary.avgSleepHours?.let { "${"%.1f".format(it)}h" } ?: "Not logged"} · Prime/Reset flows: ${weeklySummary.primeResetSessions}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // 4. Independent User Control Toggles
        item(key = "automation_toggles_card") {
            AscensionSurfaceCard(
                accentColor = colors.spartanGold.copy(alpha = 0.45f),
                modifier = Modifier.testTag("automation_toggles_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = colors.champagneGold, modifier = Modifier.size(18.dp))
                        Text("INDEPENDENT AUTOMATION CONTROLS", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                    }
                    Spacer(Modifier.height(4.dp))

                    AutomationToggleRow(
                        title = "Offline Morning Briefing",
                        subtitle = "Show personalized daily readiness, training & fuel briefing on Command Centre.",
                        checked = prefs.morningBriefingEnabled,
                        tag = "toggle_auto_morning_briefing"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(morningBriefingEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Smart Training Prep Hints",
                        subtitle = "Pre-fill next-set weight hints & Beast Guardian alerts (never auto-completes sets).",
                        checked = prefs.smartTrainingPrepEnabled,
                        tag = "toggle_auto_training_prep"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(smartTrainingPrepEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Smart Nutrition Suggestions",
                        subtitle = "Surface allergy-safe frequent meals and remaining protein reminders.",
                        checked = prefs.smartNutritionPrepEnabled,
                        tag = "toggle_auto_nutrition_prep"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(smartNutritionPrepEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Automatic Weekly Summaries",
                        subtitle = "Compute deterministic 7-day & 30-day progress digests offline.",
                        checked = prefs.autoSummariesEnabled,
                        tag = "toggle_auto_summaries"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(autoSummariesEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Verified Room Context in Beast Coach",
                        subtitle = "Ground offline & optional AI Coach answers in verified 7-day logs (never overrides Guardian).",
                        checked = prefs.coachContextEnabled,
                        tag = "toggle_auto_coach_context"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(coachContextEnabled = checked) } }

                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))

                    AutomationToggleRow(
                        title = "RPG Micro-Motion Language",
                        subtitle = "Subtle restrained transitions (automatically disabled if Reduced Motion is ON).",
                        checked = prefs.rpgMicroMotionEnabled,
                        tag = "toggle_auto_motion"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(rpgMicroMotionEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Optional Tactile Haptics (Default OFF)",
                        subtitle = "Subtle vibration confirmation for PRs, rank-ups, and quest claims.",
                        checked = prefs.hapticsEnabled,
                        tag = "toggle_auto_haptics"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(hapticsEnabled = checked) } }

                    AutomationToggleRow(
                        title = "Optional Sound Effects (Default OFF)",
                        subtitle = "Optional subtle audio feedback on milestone celebrations.",
                        checked = prefs.soundFxEnabled,
                        tag = "toggle_auto_sfx"
                    ) { checked -> viewModel.updateAutomationPreferences { it.copy(soundFxEnabled = checked) } }
                }
            }
        }

        // 5. Honest Android OS Scheduling Disclosure
        item(key = "os_disclosure_card") {
            AscensionSurfaceCard(
                accentColor = colors.border,
                modifier = Modifier.testTag("automation_os_disclosure_card")
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Android OS Background Disclosure: Scheduled reminders use standard Android WorkManager and respect Doze mode and OEM battery savers. Exact-minute delivery cannot be guaranteed when the device is in deep sleep or background restrictions are enabled. All briefings and summaries are computed 100% locally on-device whenever you open the app.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun AutomationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AscensionTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
