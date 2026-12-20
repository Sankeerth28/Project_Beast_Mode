package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.data.db.AppSettingsEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.InBodyReportEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.theme.LocalBeastColors

/**
 * Universal Personalization Onboarding (Phase 5.5).
 *
 * - Zero hardcoded personal owner metrics (no 190 cm / 97 kg / 2500 kcal / 110–150 g presets).
 * - Strictly separates gender identity from optional physiological BMR equation input.
 * - Enforces adult-only & clinical safety guardrails before prescribing calorie deficits.
 * - Goddess Health & Performance Centre is strictly opt-in (OFF by default).
 * - Every step is skippable via Quick Start and editable anytime in Personalization Centre.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (
        UserProfileEntity,
        FitnessGoalsEntity,
        AppSettingsEntity,
        Double?,
        Double?,
        InBodyReportEntity?
    ) -> Unit,
    onCompleteUniversal: ((
        UserProfileEntity,
        UserPersonalizationProfileEntity,
        FitnessGoalsEntity,
        AppSettingsEntity,
        Double?,
        Double?,
        InBodyReportEntity?,
        Boolean
    ) -> Unit)? = null
) {
    val beast = LocalBeastColors.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 5

    // Step 0: Identity, Path & Inclusive Character Style
    var name by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var genderIdentity by remember { mutableStateOf("PREFER_NOT_TO_SAY") }
    var physiologicalSex by remember { mutableStateOf(PersonalizationEngine.SEX_EQ_UNSPECIFIED) }
    var transformationPath by remember { mutableStateOf(PersonalizationEngine.PATH_FOUNDATION) }
    var appearanceStyle by remember { mutableStateOf(AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR.name) }
    var enableGoddessHealthOptIn by remember { mutableStateOf(false) }

    // Step 1: Body Metrics & Safety Guardrails (intentionally blank by default!)
    var heightText by remember { mutableStateOf("") }
    var freshWeightText by remember { mutableStateOf("") }
    var targetWeightText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var selectedSafetyFlags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var medicalNotes by remember { mutableStateOf("") }

    // Step 2: Goals, Experience & Training Blueprint
    var primaryGoal by remember { mutableStateOf(PersonalizationEngine.GOAL_GENERAL) }
    var experienceLevel by remember { mutableStateOf("BEGINNER") }
    var availableTrainingDays by remember { mutableIntStateOf(4) }
    var trainingLocation by remember { mutableStateOf("GYM") }
    var selectedEquipment by remember { mutableStateOf(setOf("GYM_FULL")) }
    var musclePriority by remember { mutableStateOf("BALANCED") }
    var occupationActivity by remember { mutableStateOf("MODERATE") }
    var selectedInjuries by remember { mutableStateOf<Set<String>>(emptySet()) }
    var firstTwoWeeksRampUp by remember { mutableStateOf(true) }

    // Step 3: Nutrition, Allergies, Budget & Dynamic Targets Preview
    var dietaryPref by remember { mutableStateOf("Vegetarian") }
    var livesWithFamily by remember { mutableStateOf(true) }
    var selectedAllergies by remember { mutableStateOf<Set<String>>(emptySet()) }
    var regionalCuisine by remember { mutableStateOf("Indian") }
    var monthlyFoodBudgetText by remember { mutableStateOf("") }
    var manualOverrideEnabled by remember { mutableStateOf(false) }
    var caloriesOverrideText by remember { mutableStateOf("") }
    var proteinMinOverrideText by remember { mutableStateOf("") }
    var proteinTargetOverrideText by remember { mutableStateOf("") }

    // Optional InBody Scan (collapsible)
    var includeInBody by remember { mutableStateOf(false) }
    var inBodyConfirmed by remember { mutableStateOf(false) }
    var inBodyDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var inBodyWeight by remember { mutableStateOf("") }
    var inBodyBf by remember { mutableStateOf("") }
    var inBodySmm by remember { mutableStateOf("") }

    // Step 4: Privacy & Optional Gemini AI (OFF by default!)
    var enableAiCoach by remember { mutableStateOf(false) }
    var shareLogsWithAi by remember { mutableStateOf(false) }

    // Live deterministic target calculation (never uses owner presets)
    val liveCalc = remember(
        ageText, heightText, freshWeightText, targetWeightText,
        physiologicalSex, genderIdentity, occupationActivity,
        availableTrainingDays, experienceLevel, primaryGoal, selectedSafetyFlags
    ) {
        PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = ageText.toIntOrNull(),
                heightCm = heightText.toDoubleOrNull(),
                currentWeightKg = freshWeightText.toDoubleOrNull(),
                targetWeightKg = targetWeightText.toDoubleOrNull(),
                physiologicalSexForEquations = physiologicalSex,
                genderIdentity = genderIdentity,
                occupationActivityLevel = occupationActivity,
                trainingDaysPerWeek = availableTrainingDays,
                experienceLevel = experienceLevel,
                primaryGoal = primaryGoal,
                safetyFlags = selectedSafetyFlags
            )
        )
    }

    fun finishSetup(quickStart: Boolean) {
        val today = DateUtils.todayIso()
        val finalCalories = if (!quickStart && manualOverrideEnabled) {
            caloriesOverrideText.toIntOrNull() ?: liveCalc.recommendedCalories
        } else {
            liveCalc.recommendedCalories
        }
        val finalProtMin = if (!quickStart && manualOverrideEnabled) {
            proteinMinOverrideText.toIntOrNull() ?: liveCalc.proteinMinG
        } else {
            liveCalc.proteinMinG
        }
        val finalProtTarget = if (!quickStart && manualOverrideEnabled) {
            proteinTargetOverrideText.toIntOrNull() ?: liveCalc.proteinTargetG
        } else {
            liveCalc.proteinTargetG
        }

        val parsedCurrentWeight = freshWeightText.toDoubleOrNull()
        val parsedTargetWeight = targetWeightText.toDoubleOrNull() ?: parsedCurrentWeight ?: 0.0

        val profileEntity = UserProfileEntity(
            name = name.trim(),
            age = ageText.toIntOrNull(),
            heightCm = heightText.toDoubleOrNull(),
            dietaryPreference = dietaryPref,
            livesWithFamily = livesWithFamily,
            medicalConditions = medicalNotes.trim(),
            monthlyFitnessBudgetInr = monthlyFoodBudgetText.toDoubleOrNull() ?: 0.0,
            onboardingCompleted = true,
            transformationStartDate = today
        )

        val personalizationEntity = UserPersonalizationProfileEntity(
            id = 1,
            preferredName = name.trim(),
            genderIdentity = genderIdentity,
            physiologicalSexForEquations = physiologicalSex,
            primaryGoal = primaryGoal,
            experienceLevel = experienceLevel,
            availableTrainingDays = availableTrainingDays,
            trainingLocation = trainingLocation,
            availableEquipmentCsv = selectedEquipment.joinToString(","),
            musclePrioritiesCsv = musclePriority,
            injuriesRestrictionsCsv = selectedInjuries.joinToString(","),
            occupationActivityLevel = occupationActivity,
            allergiesCsv = selectedAllergies.joinToString(","),
            regionalCuisine = regionalCuisine.trim().ifBlank { "Indian" },
            monthlyFoodBudgetInr = monthlyFoodBudgetText.toDoubleOrNull() ?: 0.0,
            transformationPath = transformationPath,
            characterAppearanceStyle = appearanceStyle,
            usesManualMacroOverrides = !quickStart && manualOverrideEnabled,
            safetyFlagsCsv = selectedSafetyFlags.joinToString(","),
            profileCompleted = !quickStart,
            updatedAt = System.currentTimeMillis()
        )

        val programId = PersonalizedWorkoutGenerator.PERSONALIZED_PROGRAM_ID
        val goalsEntity = FitnessGoalsEntity(
            baselineWeightKg = parsedCurrentWeight,
            targetWeightKg = parsedTargetWeight,
            dailyCalories = finalCalories,
            proteinMinG = finalProtMin,
            proteinTargetG = finalProtTarget,
            proteinHighG = liveCalc.proteinHighG.coerceAtLeast(finalProtTarget),
            carbsG = liveCalc.carbsG,
            fatG = liveCalc.fatG,
            fibreG = liveCalc.fibreG,
            waterTargetMl = liveCalc.waterTargetMl,
            stepsTarget = liveCalc.stepsTarget,
            sleepHoursTarget = liveCalc.sleepHoursTarget,
            weeklyLiftingDaysTarget = availableTrainingDays,
            activeProgramId = programId,
            firstTwoWeeksRampUp = firstTwoWeeksRampUp,
            milestoneWeightsCsv = liveCalc.suggestedMilestonesCsv
        )

        val settingsEntity = AppSettingsEntity(
            darkTheme = true,
            aiCoachEnabled = !quickStart && enableAiCoach,
            aiConsentGranted = !quickStart && enableAiCoach,
            aiShareSummaryLogs = !quickStart && enableAiCoach && shareLogsWithAi
        )

        val inBodyObj = if (!quickStart && includeInBody && inBodyConfirmed && inBodyWeight.toDoubleOrNull() != null) {
            InBodyReportEntity(
                testDate = inBodyDate.ifBlank { today },
                weightKg = inBodyWeight.toDouble(),
                heightCm = heightText.toDoubleOrNull(),
                bodyFatPct = inBodyBf.toDoubleOrNull(),
                skeletalMuscleKg = inBodySmm.toDoubleOrNull(),
                isConfirmed = true
            )
        } else null

        if (onCompleteUniversal != null) {
            onCompleteUniversal.invoke(
                profileEntity,
                personalizationEntity,
                goalsEntity,
                settingsEntity,
                parsedCurrentWeight,
                waistText.toDoubleOrNull(),
                inBodyObj,
                !quickStart && enableGoddessHealthOptIn
            )
        } else {
            onComplete(
                profileEntity,
                goalsEntity,
                settingsEntity,
                parsedCurrentWeight,
                waistText.toDoubleOrNull(),
                inBodyObj
            )
        }
    }

    val headingColor = MaterialTheme.colorScheme.onBackground
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("onboarding_screen"),
        color = MaterialTheme.colorScheme.background,
        contentColor = headingColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface)
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
        // Header with Step Indicator & Skippable Quick Start
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeastBadge("STEP ${step + 1} OF $totalSteps", beast.spartanGold)
            TextButton(
                onClick = { finishSetup(quickStart = true) },
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text("Quick Start", color = beast.textMuted)
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (step + 1).toFloat() / totalSteps },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = beast.spartanGold,
            trackColor = beast.border
        )
        Spacer(Modifier.height(16.dp))

        val scrollState = rememberScrollState()
        LaunchedEffect(step) {
            scrollState.scrollTo(0)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (step) {
                0 -> {
                    BeastBadge("ASCENSION 3.0 • UNIVERSAL EDITION", beast.spartanGold)
                    Text(
                        "PROJECT BEAST MODE",
                        style = MaterialTheme.typography.displaySmall,
                        color = headingColor,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("onboarding_step_heading")
                    )
                    Text(
                        "A private, offline-first personal fitness operating system tailored to your body, goals, equipment, diet, and schedule.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = beast.textMuted
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Preferred Name / Alias (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                    )

                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Age in years (optional — used for adult guardrails & BMR)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Transformation Path", style = MaterialTheme.typography.labelLarge, color = beast.spartanGold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PersonalizationEngine.allTransformationPaths.forEach { (id, label) ->
                            FilterChip(
                                selected = transformationPath == id,
                                onClick = {
                                    transformationPath = id
                                    when (id) {
                                        PersonalizationEngine.PATH_GREEK_GOD -> {
                                            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION.name
                                        }
                                        PersonalizationEngine.PATH_GODDESS -> {
                                            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name
                                        }
                                        else -> Unit
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Character Evolution Style (Equal XP & Ranks)", style = MaterialTheme.typography.labelLarge, color = beast.spartanGold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AscensionEngine.CharacterAppearanceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = appearanceStyle == style.name,
                                onClick = { appearanceStyle = style.name },
                                label = { Text(style.label) }
                            )
                        }
                    }

                    Text(
                        "Gender Identity (Optional — never forces a path or BMR formula)",
                        style = MaterialTheme.typography.labelLarge,
                        color = headingColor
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "PREFER_NOT_TO_SAY" to "Prefer not to say",
                            "FEMALE" to "Female",
                            "MALE" to "Male",
                            "NON_BINARY" to "Non-Binary"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = genderIdentity == key,
                                onClick = { genderIdentity = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(
                        "Physiological Equation Reference (Optional for Mifflin-St Jeor BMR)",
                        style = MaterialTheme.typography.labelLarge,
                        color = headingColor
                    )
                    Text(
                        "Separate from gender identity. Choose Unspecified to use the safe midpoint estimate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            PersonalizationEngine.SEX_EQ_UNSPECIFIED to "Unspecified (Midpoint)",
                            PersonalizationEngine.SEX_EQ_FEMALE to "Female Reference",
                            PersonalizationEngine.SEX_EQ_MALE to "Male Reference"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = physiologicalSex == key,
                                onClick = { physiologicalSex = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    BeastCard(accentBorder = beast.spartanGold.copy(alpha = 0.35f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Goddess Health & Performance Centre (Opt-In)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = beast.textPrimary
                                )
                                Text(
                                    "OFF by default. Enables private cycle & symptom logging, symptom-driven workout adaptation, and women's nutrition guidance. Strictly excluded from widgets & Gemini AI.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = beast.textMuted
                                )
                            }
                            Switch(
                                checked = enableGoddessHealthOptIn,
                                onCheckedChange = { enableGoddessHealthOptIn = it },
                                modifier = Modifier.testTag("onboarding_goddess_optin_switch")
                            )
                        }
                    }
                }

                1 -> {
                    Text(
                        "Body Baseline & Safety Guardrails",
                        style = MaterialTheme.typography.headlineMedium,
                        color = headingColor,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("onboarding_step_heading")
                    )
                    Text(
                        "Leave any field blank if you prefer to fill it later in Personalization Centre. Nothing is prefilled with another person's measurements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (cm)") },
                            placeholder = { Text("e.g. 168") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_height_input")
                        )
                        OutlinedTextField(
                            value = freshWeightText,
                            onValueChange = { freshWeightText = it },
                            label = { Text("Current Weight (kg)") },
                            placeholder = { Text("e.g. 68") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_weight_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = targetWeightText,
                            onValueChange = { targetWeightText = it },
                            label = { Text("Goal Weight (kg, opt)") },
                            placeholder = { Text("Optional") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_target_weight_input")
                        )
                        OutlinedTextField(
                            value = waistText,
                            onValueChange = { waistText = it },
                            label = { Text("Waist (cm, opt)") },
                            placeholder = { Text("Optional") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Optional Safety & Clinical Context Flags", style = MaterialTheme.typography.labelLarge, color = beast.spartanGold)
                    Text(
                        "Selecting any flag automatically disables aggressive calorie deficits and adapts workout safety.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            PersonalizationEngine.FLAG_PREGNANCY to "Pregnancy",
                            PersonalizationEngine.FLAG_BREASTFEEDING to "Breastfeeding",
                            PersonalizationEngine.FLAG_POSTPARTUM to "Postpartum",
                            PersonalizationEngine.FLAG_ED_SUPPORT to "ED Recovery Support",
                            PersonalizationEngine.FLAG_MEDICAL_SUPERVISION to "Medical Supervision"
                        ).forEach { (flag, label) ->
                            val selected = flag in selectedSafetyFlags
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedSafetyFlags = if (selected) selectedSafetyFlags - flag else selectedSafetyFlags + flag
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (liveCalc.safety.banners.isNotEmpty()) {
                        BeastCard(
                            accentBorder = beast.warning,
                            modifier = Modifier.testTag("onboarding_safety_banner")
                        ) {
                            Text("SAFETY GUARDRAIL ACTIVE", style = MaterialTheme.typography.labelSmall, color = beast.warning)
                            Spacer(Modifier.height(4.dp))
                            liveCalc.safety.banners.forEach { banner ->
                                Text("• $banner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = medicalNotes,
                        onValueChange = { medicalNotes = it },
                        label = { Text("Optional Medical / Joint Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Add a confirmed InBody baseline scan (optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = headingColor,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = includeInBody, onCheckedChange = { includeInBody = it })
                    }
                    if (includeInBody) {
                        OutlinedTextField(
                            value = inBodyDate,
                            onValueChange = { inBodyDate = it },
                            label = { Text("Scan Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = inBodyWeight,
                                onValueChange = { inBodyWeight = it },
                                label = { Text("Scan Weight (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inBodyBf,
                                onValueChange = { inBodyBf = it },
                                label = { Text("Body Fat (%)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inBodySmm,
                                onValueChange = { inBodySmm = it },
                                label = { Text("Muscle (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = inBodyConfirmed,
                                onCheckedChange = { inBodyConfirmed = it },
                                modifier = Modifier.testTag("onboarding_inbody_confirm_cb")
                            )
                            Text(
                                "I confirm these values match my original InBody printout.",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }
                    }
                }

                2 -> {
                    Text(
                        "Goals & Training Blueprint",
                        style = MaterialTheme.typography.headlineMedium,
                        color = headingColor,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("onboarding_step_heading")
                    )

                    Text("Primary Goal", style = MaterialTheme.typography.labelLarge, color = beast.spartanGold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PersonalizationEngine.allPrimaryGoals.forEach { (id, label) ->
                            FilterChip(
                                selected = primaryGoal == id,
                                onClick = { primaryGoal = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Experience Level", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BEGINNER" to "Beginner", "INTERMEDIATE" to "Intermediate", "ADVANCED" to "Advanced").forEach { (id, label) ->
                            FilterChip(
                                selected = experienceLevel == id,
                                onClick = { experienceLevel = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Training Days / Week: $availableTrainingDays", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (2..6).forEach { days ->
                            FilterChip(
                                selected = availableTrainingDays == days,
                                onClick = { availableTrainingDays = days },
                                label = { Text("${days}d") }
                            )
                        }
                    }

                    Text("Training Location & Equipment", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GYM" to "Gym", "HOME" to "Home", "HYBRID" to "Hybrid").forEach { (id, label) ->
                            FilterChip(
                                selected = trainingLocation == id,
                                onClick = {
                                    trainingLocation = id
                                    selectedEquipment = when (id) {
                                        "HOME" -> setOf("BODYWEIGHT", "DUMBBELLS")
                                        "HYBRID" -> setOf("GYM_FULL", "DUMBBELLS")
                                        else -> setOf("GYM_FULL")
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "GYM_FULL" to "Full Gym",
                            "DUMBBELLS" to "Dumbbells",
                            "BODYWEIGHT" to "Bodyweight",
                            "BARBELL" to "Barbell",
                            "BANDS" to "Resistance Bands"
                        ).forEach { (eq, label) ->
                            val selected = eq in selectedEquipment
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) selectedEquipment - eq else selectedEquipment + eq
                                    selectedEquipment = next.ifEmpty { setOf("BODYWEIGHT") }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Muscle Focus Priority", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "BALANCED" to "Balanced",
                            "LOWER_GLUTES" to "Lower Body & Glutes",
                            "UPPER_BODY" to "Upper Body & V-Taper",
                            "STRENGTH_COMPOUNDS" to "Strength Compounds"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = musclePriority == id,
                                onClick = { musclePriority = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("Daily Activity Level", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PersonalizationEngine.allActivityLevels.forEach { (id, label) ->
                            FilterChip(
                                selected = occupationActivity == id,
                                onClick = { occupationActivity = id },
                                label = { Text(label.substringBefore(" (")) }
                            )
                        }
                    }

                    Text("Injuries / Joint Restrictions (Optional)", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("KNEE" to "Knee", "LOWER_BACK" to "Lower Back", "SHOULDER" to "Shoulder", "WRIST" to "Wrist").forEach { (id, label) ->
                            val selected = id in selectedInjuries
                            FilterChip(
                                selected = selected,
                                onClick = { selectedInjuries = if (selected) selectedInjuries - id else selectedInjuries + id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("First 2 Weeks: Ramp-Up Volume Cap", style = MaterialTheme.typography.titleSmall, color = headingColor)
                            Text("Caps initial working sets at 2 to prevent severe soreness.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(checked = firstTwoWeeksRampUp, onCheckedChange = { firstTwoWeeksRampUp = it })
                    }
                }

                3 -> {
                    Text(
                        "Nutrition, Allergies & Calculated Targets",
                        style = MaterialTheme.typography.headlineMedium,
                        color = headingColor,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("onboarding_step_heading")
                    )

                    Text("Dietary Preference", style = MaterialTheme.typography.labelLarge, color = beast.spartanGold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Vegetarian", "Eggetarian", "Non-Veg", "Vegan", "Other").forEach { pref ->
                            FilterChip(
                                selected = dietaryPref == pref,
                                onClick = { dietaryPref = pref },
                                label = { Text(pref) }
                            )
                        }
                    }

                    Text("Allergies / Intolerances (Strictly Excluded)", style = MaterialTheme.typography.labelLarge, color = headingColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("DAIRY" to "Dairy", "SOY" to "Soy", "NUTS" to "Nuts", "EGG" to "Egg", "GLUTEN" to "Gluten", "SEAFOOD" to "Seafood").forEach { (id, label) ->
                            val selected = id in selectedAllergies
                            FilterChip(
                                selected = selected,
                                onClick = { selectedAllergies = if (selected) selectedAllergies - id else selectedAllergies + id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = regionalCuisine,
                            onValueChange = { regionalCuisine = it },
                            label = { Text("Cuisine Style") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyFoodBudgetText,
                            onValueChange = { monthlyFoodBudgetText = it },
                            label = { Text("Extra Budget ₹/mo (opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Household / Family Base Meals", style = MaterialTheme.typography.titleSmall, color = headingColor)
                            Text("Prioritizes home-cooked meals before paid supplements.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(checked = livesWithFamily, onCheckedChange = { livesWithFamily = it })
                    }

                    // Live Transparent Personalization Preview
                    BeastCard(accentBorder = beast.spartanGold.copy(alpha = 0.5f)) {
                        BeastBadge(
                            if (liveCalc.isInformationalOnly) "INFORMATIONAL ESTIMATE" else "CALCULATED PERSONAL TARGETS",
                            beast.spartanGold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${liveCalc.recommendedCalories} kcal • Protein ${liveCalc.proteinMinG}–${liveCalc.proteinTargetG}g • Carbs ${liveCalc.carbsG}g • Fat ${liveCalc.fatG}g",
                            style = MaterialTheme.typography.titleMedium,
                            color = beast.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "BMR ~${liveCalc.bmrKcal} kcal (${liveCalc.equationLabel}) • TDEE ~${liveCalc.tdeeKcal} kcal • Water ${liveCalc.waterTargetMl} ml • Fibre ${liveCalc.fibreG}g",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        if (liveCalc.bmi != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "BMI ${"%.1f".format(liveCalc.bmi)} (${liveCalc.bmiCategory}) — ${liveCalc.bmiLimitationNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.textMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Customize calories / protein manually",
                            style = MaterialTheme.typography.titleSmall,
                            color = headingColor,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = manualOverrideEnabled, onCheckedChange = { manualOverrideEnabled = it })
                    }
                    if (manualOverrideEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = caloriesOverrideText,
                                onValueChange = { caloriesOverrideText = it },
                                label = { Text("kcal") },
                                placeholder = { Text("${liveCalc.recommendedCalories}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = proteinMinOverrideText,
                                onValueChange = { proteinMinOverrideText = it },
                                label = { Text("Prot Min") },
                                placeholder = { Text("${liveCalc.proteinMinG}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = proteinTargetOverrideText,
                                onValueChange = { proteinTargetOverrideText = it },
                                label = { Text("Prot Goal") },
                                placeholder = { Text("${liveCalc.proteinTargetG}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                4 -> {
                    Text(
                        "Privacy, AI Consent & Launch",
                        style = MaterialTheme.typography.headlineMedium,
                        color = headingColor,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("onboarding_step_heading")
                    )

                    BeastCard(accentBorder = beast.spartanGold.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = "Private Storage", tint = beast.spartanGold)
                            Text("Local-First & Honest Privacy", style = MaterialTheme.typography.titleMedium, color = beast.textPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• All records are stored locally on your device in Room SQLite with zero forced account, ads, or trackers.\n" +
                                "• Menstrual & reproductive health data (if opted in) is strictly excluded from home-screen widgets, standard notifications, and Gemini AI prompts unless you explicitly consent separately.\n" +
                                "• Optional Biometric Lock (in Settings) protects UI access; rely on Android device encryption & secure backup handling for files you export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }

                    BeastCard(accentBorder = beast.hydration.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = beast.hydration)
                            Text("Optional Gemini AI Coach (OFF by Default)", style = MaterialTheme.typography.titleMedium, color = beast.textPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "The deterministic Offline Coach works 100% offline. Enable Gemini AI only if you want optional online coaching via Firebase AI Logic (photos and menstrual logs are never sent automatically).",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Send Coach questions and requested AI meal text to Gemini", style = MaterialTheme.typography.titleSmall, color = beast.textPrimary, modifier = Modifier.weight(1f))
                            Switch(checked = enableAiCoach, onCheckedChange = { enableAiCoach = it; if (!it) shareLogsWithAi = false })
                        }
                        if (enableAiCoach) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Share nutrition, hydration, steps and training totals when asking Gemini", style = MaterialTheme.typography.bodySmall, color = beast.textPrimary, modifier = Modifier.weight(1f))
                                Switch(checked = shareLogsWithAi, onCheckedChange = { shareLogsWithAi = it })
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text("Back")
                }
            }
            Button(
                onClick = {
                    if (step < totalSteps - 1) {
                        step++
                    } else {
                        finishSetup(quickStart = false)
                    }
                },
                modifier = Modifier
                    .weight(if (step > 0) 2f else 1f)
                    .height(52.dp)
                    .testTag("onboarding_next_button")
            ) {
                Text(
                    if (step < totalSteps - 1) "Continue" else "Launch Project Beast Mode",
                    fontWeight = FontWeight.Bold
                )
            }
        }
            }
        }
    }
}
