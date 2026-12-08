package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.data.db.UserPersonalizationProfileEntity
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
 * Phase 5.5A/B — Universal Personalization Centre.
 *
 * Allows existing and new users to edit their complete profile, choose Transformation Path and
 * Character Appearance Style, review transparent BMR/TDEE/BMI methodology, apply optional
 * progress-based target calibration (strictly user-confirmed), inspect Nutrition Target History,
 * and regenerate their personalized 2–6 day workout split without touching historical logs.
 */
@Composable
fun PersonalizationCenterScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val colors = AscensionTheme.colors
    val today = remember { DateUtils.todayIso() }
    val currentPers = state.personalizationProfile ?: UserPersonalizationProfileEntity(
        preferredName = state.profile.name,
        availableTrainingDays = state.goals.weeklyLiftingDaysTarget.coerceIn(2, 6),
        allergiesCsv = state.profile.allergies,
        injuriesRestrictionsCsv = state.profile.injuries
    )

    var preferredName by remember(currentPers.preferredName) { mutableStateOf(currentPers.preferredName.ifBlank { state.profile.name }) }
    var ageText by remember(state.profile.age) { mutableStateOf(state.profile.age?.toString() ?: "") }
    var heightText by remember(state.profile.heightCm) { mutableStateOf(state.profile.heightCm?.toString() ?: "") }
    val latestWeight = remember(state.measurements, state.goals.baselineWeightKg) {
        state.measurements.firstOrNull { it.weightKg != null }?.weightKg ?: state.goals.baselineWeightKg
    }
    var currentWeightText by remember(latestWeight) { mutableStateOf(latestWeight?.toString() ?: "") }
    var targetWeightText by remember(state.goals.targetWeightKg) { mutableStateOf(state.goals.targetWeightKg.toString()) }

    var genderIdentity by remember(currentPers.genderIdentity) { mutableStateOf(currentPers.genderIdentity) }
    var eqSex by remember(currentPers.physiologicalSexForEquations) { mutableStateOf(currentPers.physiologicalSexForEquations) }
    var primaryGoal by remember(currentPers.primaryGoal) { mutableStateOf(currentPers.primaryGoal) }
    var transformationPath by remember(currentPers.transformationPath) { mutableStateOf(currentPers.transformationPath) }
    var appearanceStyle by remember(currentPers.characterAppearanceStyle) { mutableStateOf(currentPers.characterAppearanceStyle) }
    var activityLevel by remember(currentPers.occupationActivityLevel) { mutableStateOf(currentPers.occupationActivityLevel) }
    var experienceLevel by remember(currentPers.experienceLevel) { mutableStateOf(currentPers.experienceLevel) }
    var trainingDays by remember(currentPers.availableTrainingDays) { mutableIntStateOf(currentPers.availableTrainingDays.coerceIn(2, 6)) }
    var sessionDuration by remember(currentPers.sessionDurationMin) { mutableIntStateOf(currentPers.sessionDurationMin.coerceIn(15, 90)) }
    var trainingLocation by remember(currentPers.trainingLocation) { mutableStateOf(currentPers.trainingLocation) }
    var equipmentCsv by remember(currentPers.availableEquipmentCsv) { mutableStateOf(currentPers.availableEquipmentCsv) }
    var musclePriority by remember(currentPers.musclePrioritiesCsv) { mutableStateOf(currentPers.musclePrioritiesCsv.ifBlank { "BALANCED" }) }
    var dietaryPref by remember(state.profile.dietaryPreference) { mutableStateOf(state.profile.dietaryPreference.ifBlank { "Vegetarian" }) }
    var allergiesText by remember(currentPers.allergiesCsv) { mutableStateOf(currentPers.allergiesCsv) }
    var injuriesText by remember(currentPers.injuriesRestrictionsCsv) { mutableStateOf(currentPers.injuriesRestrictionsCsv) }
    var safetyFlags by remember(currentPers.safetyFlagsCsv) { mutableStateOf(PersonalizationEngine.parseCsvSet(currentPers.safetyFlagsCsv)) }
    var regenerateWorkout by remember { mutableStateOf(true) }
    var preserveManualTargets by remember(currentPers.usesManualMacroOverrides) { mutableStateOf(currentPers.usesManualMacroOverrides) }

    val liveCalc = remember(
        ageText, heightText, currentWeightText, targetWeightText, eqSex, genderIdentity,
        activityLevel, trainingDays, experienceLevel, primaryGoal, safetyFlags
    ) {
        PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = ageText.toIntOrNull(),
                heightCm = heightText.toDoubleOrNull(),
                currentWeightKg = currentWeightText.toDoubleOrNull(),
                targetWeightKg = targetWeightText.toDoubleOrNull(),
                physiologicalSexForEquations = eqSex,
                genderIdentity = genderIdentity,
                occupationActivityLevel = activityLevel,
                trainingDaysPerWeek = trainingDays,
                experienceLevel = experienceLevel,
                primaryGoal = primaryGoal,
                safetyFlags = safetyFlags
            )
        )
    }

    val progressSuggestion = remember(
        state.profile, state.personalizationProfile, state.goals,
        state.measurements, state.foodLogs, state.sessions, state.sleepLogs, today
    ) {
        PersonalizationEngine.evaluateProgressAdjustment(
            profile = state.profile,
            personalization = state.personalizationProfile,
            goals = state.goals,
            measurements = state.measurements,
            foodLogs = state.foodLogs,
            sessions = state.sessions,
            sleepLogs = state.sleepLogs,
            todayIso = today
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("personalization_center_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Optional Progress-Based Calibration Card (never auto-mutates!)
        item {
            AscensionSurfaceCard(
                accentColor = if (progressSuggestion.shouldSuggestAdjustment) colors.spartanGold else colors.systemBlue,
                elevated = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PROGRESS-BASED CALIBRATION", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                    BeastBadge(if (progressSuggestion.shouldSuggestAdjustment) "OPTIONAL REVIEW" else "STEADY", colors.systemBlue)
                }
                Spacer(Modifier.height(4.dp))
                Text(progressSuggestion.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(progressSuggestion.rationale, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                if (progressSuggestion.shouldSuggestAdjustment) {
                    Spacer(Modifier.height(10.dp))
                    AscensionPrimaryButton(
                        text = "Apply ${progressSuggestion.suggestedCalories} kcal (${if (progressSuggestion.deltaKcal > 0) "+" else ""}${progressSuggestion.deltaKcal} kcal)",
                        icon = Icons.Default.Check,
                        onClick = { viewModel.applyProgressTargetAdjustment(progressSuggestion) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apply_progress_calibration_btn")
                    )
                }
            }
        }

        // Safety Guardrail Banners (if any active)
        if (liveCalc.safety.banners.isNotEmpty()) {
            item {
                AscensionSurfaceCard(accentColor = colors.crimson) {
                    Text("ACTIVE SAFETY GUARDRAILS", style = AscensionTextStyles.sectionKicker, color = colors.crimson)
                    Spacer(Modifier.height(4.dp))
                    liveCalc.safety.banners.forEach { msg ->
                        Text("• $msg", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Live Calculation Preview + Transparent Methodology
        item {
            AscensionSurfaceCard(accentColor = colors.lime) {
                Text("LIVE PERSONALIZATION PREVIEW", style = AscensionTextStyles.sectionKicker, color = colors.lime)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${liveCalc.recommendedCalories} kcal (range ${liveCalc.calorieRangeLow}–${liveCalc.calorieRangeHigh}) • P ${liveCalc.proteinMinG}–${liveCalc.proteinTargetG}g • F ${liveCalc.fatG}g • C ${liveCalc.carbsG}g • Water ${liveCalc.waterTargetMl} ml",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.champagneGold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Est. TDEE range: ${liveCalc.tdeeRangeLow}–${liveCalc.tdeeRangeHigh} kcal/day",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.systemBlue
                )
                if (liveCalc.uncertaintyNote.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = liveCalc.uncertaintyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.testTag("personalization_uncertainty_note")
                    )
                }
                if (liveCalc.inputValidationWarnings.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    liveCalc.inputValidationWarnings.forEach { warn ->
                        Text(
                            text = "Note: $warn",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.spartanGold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Est. BMR ${liveCalc.bmrKcal} kcal • TDEE ${liveCalc.tdeeKcal} kcal" +
                        (liveCalc.bmi?.let { " • BMI $it (${liveCalc.bmiCategory})" } ?: ""),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(liveCalc.methodologyExplanation, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                Spacer(Modifier.height(4.dp))
                Text(liveCalc.bmiLimitationNote, style = MaterialTheme.typography.labelSmall, color = colors.systemBlue)
            }
        }

        // Core Identity, Body & Equation Input (strictly separates gender identity from physiology)
        item {
            AscensionSurfaceCard {
                Text("PROFILE & PHYSIOLOGICAL EQUATION INPUT", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = preferredName, onValueChange = { preferredName = it }, label = { Text("Preferred Name / Alias") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ageText, onValueChange = { ageText = it.filter(Char::isDigit) }, label = { Text("Age (yrs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = heightText, onValueChange = { heightText = it }, label = { Text("Height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = currentWeightText, onValueChange = { currentWeightText = it }, label = { Text("Current Wt (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = targetWeightText, onValueChange = { targetWeightText = it }, label = { Text("Goal Wt (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text("Gender Identity (optional — never determines BMR formula)", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("MALE" to "Male", "FEMALE" to "Female", "NON_BINARY" to "Non-Binary", "PREFER_NOT_TO_SAY" to "Prefer not to say")) { (k, label) ->
                        FilterChip(selected = genderIdentity == k, onClick = { genderIdentity = k }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("BMR Equation Physiological Input (separate from gender)", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("UNSPECIFIED" to "Unspecified (Midpoint)", "FEMALE" to "Female Formula", "MALE" to "Male Formula")) { (k, label) ->
                        FilterChip(selected = eqSex == k, onClick = { eqSex = k }, label = { Text(label) })
                    }
                }
            }
        }

        // Transformation Path, Character Style, Goal & Activity
        item {
            AscensionSurfaceCard {
                Text("PATH, GOAL & TRAINING SETUP", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                Spacer(Modifier.height(6.dp))
                Text("Primary Fitness Goal", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PersonalizationEngine.allPrimaryGoals) { (k, label) ->
                        FilterChip(selected = primaryGoal == k, onClick = { primaryGoal = k }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Transformation Path", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PersonalizationEngine.allTransformationPaths) { (k, label) ->
                        FilterChip(selected = transformationPath == k, onClick = { transformationPath = k }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Character Title & Style (independent of gender)", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AscensionEngine.CharacterAppearanceStyle.entries) { st ->
                        FilterChip(selected = appearanceStyle == st.key, onClick = { appearanceStyle = st.key }, label = { Text(st.label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Training Days/Week: $trainingDays  •  Duration: ~${sessionDuration} min", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(2, 3, 4, 5, 6)) { d ->
                        FilterChip(selected = trainingDays == d, onClick = { trainingDays = d }, label = { Text("${d}d") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Location & Equipment", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("GYM" to "Gym", "HOME" to "Home", "HYBRID" to "Hybrid")) { (k, label) ->
                        FilterChip(selected = trainingLocation == k, onClick = {
                            trainingLocation = k
                            if (k == "HOME" && equipmentCsv == "GYM_FULL") equipmentCsv = "DUMBBELLS,BODYWEIGHT"
                            if (k == "GYM" && equipmentCsv == "DUMBBELLS,BODYWEIGHT") equipmentCsv = "GYM_FULL"
                        }, label = { Text(label) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("BALANCED" to "Balanced", "LOWER_GLUTES" to "Lower & Glutes", "UPPER_BODY" to "Upper Body", "STRENGTH_COMPOUNDS" to "Strength")) { (k, label) ->
                        FilterChip(selected = musclePriority == k, onClick = { musclePriority = k }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Daily Occupation Activity", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PersonalizationEngine.allActivityLevels) { (k, label) ->
                        FilterChip(selected = activityLevel == k, onClick = { activityLevel = k }, label = { Text(label.substringBefore(" (")) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Dietary Preference", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Vegetarian", "Eggetarian", "Non-Veg", "Vegan", "Other")) { d ->
                        FilterChip(selected = dietaryPref == d, onClick = { dietaryPref = d }, label = { Text(d) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = allergiesText, onValueChange = { allergiesText = it }, label = { Text("Allergies / Intolerances (e.g. dairy, soy, peanuts, gluten)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = injuriesText, onValueChange = { injuriesText = it }, label = { Text("Joint / Injury Filters (e.g. knee, lower back, shoulder)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Safety Guardrail Flags (optional)", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            PersonalizationEngine.FLAG_PREGNANCY to "Pregnancy",
                            PersonalizationEngine.FLAG_BREASTFEEDING to "Breastfeeding",
                            PersonalizationEngine.FLAG_POSTPARTUM to "Postpartum",
                            PersonalizationEngine.FLAG_ED_SUPPORT to "ED Support",
                            PersonalizationEngine.FLAG_MEDICAL_SUPERVISION to "Medical Supervision"
                        )
                    ) { (flag, label) ->
                        val active = flag in safetyFlags
                        FilterChip(
                            selected = active,
                            onClick = {
                                safetyFlags = if (active) safetyFlags - flag else safetyFlags + flag
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Preserve my existing manual calorie & macro targets",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = preserveManualTargets,
                        onCheckedChange = { preserveManualTargets = it },
                        modifier = Modifier.testTag("preserve_manual_targets_switch")
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Regenerate personalized workout split", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = regenerateWorkout, onCheckedChange = { regenerateWorkout = it })
                }
                Spacer(Modifier.height(10.dp))
                AscensionPrimaryButton(
                    text = "Save Personalization & Update Plan",
                    icon = Icons.Default.AutoAwesome,
                    onClick = {
                        val updatedPers = currentPers.copy(
                            preferredName = preferredName.trim(),
                            genderIdentity = genderIdentity,
                            physiologicalSexForEquations = eqSex,
                            primaryGoal = primaryGoal,
                            experienceLevel = experienceLevel,
                            availableTrainingDays = trainingDays,
                            sessionDurationMin = sessionDuration,
                            trainingLocation = trainingLocation,
                            availableEquipmentCsv = equipmentCsv,
                            musclePrioritiesCsv = musclePriority,
                            injuriesRestrictionsCsv = injuriesText.trim(),
                            occupationActivityLevel = activityLevel,
                            allergiesCsv = allergiesText.trim(),
                            transformationPath = transformationPath,
                            characterAppearanceStyle = appearanceStyle,
                            safetyFlagsCsv = safetyFlags.sorted().joinToString(","),
                            usesManualMacroOverrides = preserveManualTargets,
                            profileCompleted = true,
                            updatedAt = System.currentTimeMillis()
                        )
                        viewModel.savePersonalizationAndRecalculate(
                            profile = state.profile.copy(
                                name = preferredName.trim().ifBlank { state.profile.name },
                                age = ageText.toIntOrNull(),
                                heightCm = heightText.toDoubleOrNull(),
                                dietaryPreference = dietaryPref,
                                allergies = allergiesText.trim(),
                                injuries = injuriesText.trim(),
                                trainingDaysPerWeek = trainingDays
                            ),
                            personalization = updatedPers,
                            currentWeightKg = currentWeightText.toDoubleOrNull(),
                            targetWeightKg = targetWeightText.toDoubleOrNull(),
                            regenerateWorkoutPlan = regenerateWorkout,
                            preserveManualTargets = preserveManualTargets
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_personalization_btn")
                )
            }
        }

        // Shortcut to Opt-In Goddess Health & Performance Centre
        item {
            AscensionSurfaceCard(accentColor = colors.spartanGold.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("OPT-IN WOMEN'S HEALTH MODULE", style = AscensionTextStyles.sectionKicker, color = colors.champagneGold)
                        Text(
                            text = if (state.womensWellnessPreferences?.moduleEnabled == true) {
                                "Goddess Health & Performance Centre is active on this device."
                            } else {
                                "Off by default. Open to review privacy guarantees or opt in."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    AscensionSecondaryButton(
                        text = "Open",
                        onClick = { onNavigate(BeastRoute.WOMENS_HEALTH) },
                        modifier = Modifier.testTag("open_goddess_health_shortcut_btn")
                    )
                }
            }
        }

        // Nutrition Target History Ledger
        item {
            Text(
                text = "NUTRITION TARGET HISTORY (${state.nutritionTargetHistory.size})",
                style = AscensionTextStyles.sectionKicker,
                color = colors.textMuted
            )
        }
        if (state.nutritionTargetHistory.isEmpty()) {
            item {
                AscensionSurfaceCard {
                    Text(
                        "No target history entries recorded yet. Saving your personalized targets creates a timestamped audit trail here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        } else {
            items(state.nutritionTargetHistory.take(12), key = { it.id }) { hist ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardBg,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(hist.effectiveDateIso, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                            BeastBadge(hist.source, colors.spartanGold)
                        }
                        Text(
                            "${hist.calories} kcal • P ${hist.proteinMinG}–${hist.proteinTargetG}g • F ${hist.fatG}g • C ${hist.carbsG}g • Water ${hist.waterMl} ml",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.champagneGold
                        )
                        if (hist.methodologySummary.isNotBlank()) {
                            Text(hist.methodologySummary, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
