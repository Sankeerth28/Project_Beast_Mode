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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.db.AppSettingsEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.InBodyReportEntity
import com.example.data.db.UserProfileEntity
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.theme.LocalBeastColors

/**
 * Private editable onboarding (Sections 3, 4, 34, 37).
 * Personal health data is collected privately here and stored locally in Room — never embedded in public bundles.
 */
@Composable
fun OnboardingScreen(
    onComplete: (
        UserProfileEntity,
        FitnessGoalsEntity,
        AppSettingsEntity,
        Double?,
        Double?,
        InBodyReportEntity?
    ) -> Unit
) {
    val beast = LocalBeastColors.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 5

    // Step 1/2: Profile
    var name by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("190") }
    var city by remember { mutableStateOf("") }
    var dietaryPref by remember { mutableStateOf("Eggetarian") }
    var livesWithFamily by remember { mutableStateOf(true) }
    var officeDepart by remember { mutableStateOf("08:00") }
    var officeReturn by remember { mutableStateOf("20:30") }
    var medicalNotes by remember { mutableStateOf("") }

    // Step 3: Fresh weight, targets & optional budget
    var freshWeightText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var targetWeightText by remember { mutableStateOf("97") }
    var caloriesText by remember { mutableStateOf("2500") }
    var proteinMinText by remember { mutableStateOf("110") }
    var proteinTargetText by remember { mutableStateOf("150") }
    var stepsTargetText by remember { mutableStateOf("7500") }
    var sleepTargetText by remember { mutableStateOf("7.5") }
    var availableInrText by remember { mutableStateOf("") }
    var essentialInrText by remember { mutableStateOf("") }
    var fitnessBudgetText by remember { mutableStateOf("") }
    var budgetUndecided by remember { mutableStateOf(true) }

    // Step 4: Optional Historical InBody Baseline Confirmation
    var includeInBody by remember { mutableStateOf(false) }
    var inBodyConfirmed by remember { mutableStateOf(false) }
    var inBodyDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var inBodyWeight by remember { mutableStateOf("") }
    var inBodyBf by remember { mutableStateOf("") }
    var inBodySmm by remember { mutableStateOf("") }
    var inBodyFatMass by remember { mutableStateOf("") }
    var inBodyFfm by remember { mutableStateOf("") }
    var inBodyVisceral by remember { mutableStateOf("") }
    var inBodyBmr by remember { mutableStateOf("") }
    var inBodyWhr by remember { mutableStateOf("") }

    // Step 5: Program, Ramp-Up & AI Privacy (AI OFF by default!)
    var activeProgramId by remember { mutableStateOf("greek_god_5day") }
    var firstTwoWeeksRampUp by remember { mutableStateOf(true) }
    var includeOptionalCardioDay by remember { mutableStateOf(true) }
    var enableAiCoach by remember { mutableStateOf(false) }
    var shareLogsWithAi by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Progress Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BeastBadge("STEP ${step + 1} OF $totalSteps", beast.lime)
            TextButton(
                onClick = {
                    onComplete(
                        UserProfileEntity(
                            name = name.trim(),
                            age = ageText.toIntOrNull(),
                            heightCm = heightText.toDoubleOrNull(),
                            city = city.trim(),
                            dietaryPreference = dietaryPref,
                            livesWithFamily = livesWithFamily,
                            transformationStartDate = DateUtils.todayIso(),
                            onboardingCompleted = true
                        ),
                        FitnessGoalsEntity(
                            targetWeightKg = targetWeightText.toDoubleOrNull() ?: 97.0,
                            dailyCalories = caloriesText.toIntOrNull() ?: 2500,
                            proteinMinG = proteinMinText.toIntOrNull() ?: 110,
                            proteinTargetG = proteinTargetText.toIntOrNull() ?: 150,
                            activeProgramId = activeProgramId,
                            firstTwoWeeksRampUp = firstTwoWeeksRampUp
                        ),
                        AppSettingsEntity(aiCoachEnabled = false, aiConsentGranted = false),
                        freshWeightText.toDoubleOrNull(),
                        waistText.toDoubleOrNull(),
                        null
                    )
                },
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text("Quick Start", color = beast.textMuted)
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (step + 1).toFloat() / totalSteps },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = beast.lime,
            trackColor = beast.border
        )
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (step) {
                0 -> {
                    Spacer(Modifier.height(8.dp))
                    BeastBadge("THE GREEK GOD PROJECT", beast.gold)
                    Text(
                        "PROJECT BEAST MODE",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "TRAIN. FUEL. RECOVER. EVOLVE.",
                        style = MaterialTheme.typography.titleMedium,
                        color = beast.lime,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Build Your Legacy. A private, offline-first personal fitness operating system built for a sustainable 12–24-month natural transformation alongside corporate work and Indian household nutrition.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = beast.textMuted
                    )
                    BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = "Private", tint = beast.lime)
                            Text("Private & Offline-First by Design", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• All health metrics, logs, and progress photos stay stored privately on your device.\n" +
                                "• Zero forced login, zero ads, zero trackers, zero automatic paid services.\n" +
                                "• Gemini AI Coach is strictly optional and OFF by default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                    BeastCard {
                        Text("Built For Real Life", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "• 5-Day Greek God Hybrid + Beast/Busy/Survival workout modes\n" +
                                "• Household-first Indian protein & budget planner (INR)\n" +
                                "• Honest 7-day rolling trends, InBody history & Sunday reviews",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                }

                1 -> {
                    Text("Private Profile", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "All fields are editable anytime in Settings. Skip optional medical details if you prefer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Your Name / Alias") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it },
                            label = { Text("Age (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Height (cm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City (optional, Asia/Kolkata IST)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Dietary Preference", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Eggetarian", "Vegetarian", "Non-Veg").forEach { pref ->
                            FilterChip(
                                selected = dietaryPref == pref,
                                onClick = { dietaryPref = pref },
                                label = { Text(pref) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Family cooks & buys base groceries", style = MaterialTheme.typography.titleSmall)
                            Text("Prioritizes household rice, dal, curd, soya, eggs, milk & chana.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(checked = livesWithFamily, onCheckedChange = { livesWithFamily = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = officeDepart,
                            onValueChange = { officeDepart = it },
                            label = { Text("Office Leave") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = officeReturn,
                            onValueChange = { officeReturn = it },
                            label = { Text("Office Return") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = medicalNotes,
                        onValueChange = { medicalNotes = it },
                        label = { Text("Optional Injuries / Medical Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                2 -> {
                    Text("Fresh Baseline & Editable Targets", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Enter today's fresh weight (not an old scan). Target defaults are evidence-based starting estimates you can edit anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = freshWeightText,
                            onValueChange = { freshWeightText = it },
                            label = { Text("Current Weight (kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_weight_input")
                        )
                        OutlinedTextField(
                            value = waistText,
                            onValueChange = { waistText = it },
                            label = { Text("Waist (cm, opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = targetWeightText,
                            onValueChange = { targetWeightText = it },
                            label = { Text("Long-Term Goal (kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = caloriesText,
                            onValueChange = { caloriesText = it },
                            label = { Text("Start kcal/day") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = proteinMinText,
                            onValueChange = { proteinMinText = it },
                            label = { Text("Protein Floor (g)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = proteinTargetText,
                            onValueChange = { proteinTargetText = it },
                            label = { Text("Protein Target (g)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = stepsTargetText,
                            onValueChange = { stepsTargetText = it },
                            label = { Text("Daily Steps") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sleepTargetText,
                            onValueChange = { sleepTargetText = it },
                            label = { Text("Sleep Target (h)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = beast.border)
                    Text("Optional Monthly Finance Guardrails (₹ INR)", style = MaterialTheme.typography.titleSmall, color = beast.gold)
                    Text("Essentials are ALWAYS protected before fitness purchases. Household food comes first.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Undecided / Household-Only (₹0 cap)", style = MaterialTheme.typography.titleSmall)
                            Text("Keep extra fitness budget at ₹0 until you decide later in Finance.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                        }
                        Switch(
                            checked = budgetUndecided,
                            onCheckedChange = {
                                budgetUndecided = it
                                if (it) fitnessBudgetText = ""
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = availableInrText,
                            onValueChange = { availableInrText = it },
                            label = { Text("Available ₹/mo (opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = essentialInrText,
                            onValueChange = { essentialInrText = it },
                            label = { Text("Essentials ₹/mo (opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!budgetUndecided) {
                        OutlinedTextField(
                            value = fitnessBudgetText,
                            onValueChange = { fitnessBudgetText = it },
                            label = { Text("Monthly Extra Fitness Cap (₹ INR)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                3 -> {
                    Text("Optional InBody Report Entry", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "If you have a confirmed InBody scan printout, enter verified values privately here. You can also skip and add/edit InBody reports later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    BeastCard(accentBorder = beast.recovery.copy(alpha = 0.4f)) {
                        Text("Bioelectrical Impedance Note", style = MaterialTheme.typography.titleSmall, color = beast.recovery)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "BIA readings vary with hydration, recent meals, sodium, and exercise. Historical scans are reference baselines—not today's measurement, and never judge physique by BMI alone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Add a confirmed historical InBody scan now", style = MaterialTheme.typography.titleSmall)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = inBodyWeight,
                                onValueChange = { inBodyWeight = it },
                                label = { Text("Weight (kg)") },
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
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = inBodySmm,
                                onValueChange = { inBodySmm = it },
                                label = { Text("Skeletal Muscle (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inBodyFatMass,
                                onValueChange = { inBodyFatMass = it },
                                label = { Text("Fat Mass (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = inBodyFfm,
                                onValueChange = { inBodyFfm = it },
                                label = { Text("Fat-Free Mass (kg)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inBodyVisceral,
                                onValueChange = { inBodyVisceral = it },
                                label = { Text("Visceral Fat Level") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = inBodyBmr,
                                onValueChange = { inBodyBmr = it },
                                label = { Text("BMR (kcal)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = inBodyWhr,
                                onValueChange = { inBodyWhr = it },
                                label = { Text("Waist-Hip Ratio") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = inBodyConfirmed,
                                onCheckedChange = { inBodyConfirmed = it },
                                modifier = Modifier.testTag("onboarding_inbody_confirm_cb")
                            )
                            Text(
                                "I confirm these values match my original InBody printout and understand historical scans are baselines, not today's weight.",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                        }
                    }
                }

                4 -> {
                    Text("Training Blueprint & AI Privacy", style = MaterialTheme.typography.headlineMedium)
                    BeastCard {
                        Text("Select Starting Program", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        listOf(
                            "greek_god_5day" to "Greek God 5-Day Hybrid (Recommended)",
                            "full_body_3day" to "3-Day Full Body Fallback",
                            "upper_lower_4day" to "4-Day Upper / Lower",
                            "ppl_6day" to "6-Day Push / Pull / Legs"
                        ).forEach { (id, label) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = activeProgramId == id, onClick = { activeProgramId = id })
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("First 2 Weeks: Max 2 Working Sets", style = MaterialTheme.typography.titleSmall)
                                Text("Prevents early burnout & extreme soreness while building habit.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                            Switch(checked = firstTwoWeeksRampUp, onCheckedChange = { firstTwoWeeksRampUp = it })
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Optional Thursday Conditioning / Mobility", style = MaterialTheme.typography.titleSmall)
                                Text("Light incline walk, cycling, or mobility on mid-week recovery day.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                            Switch(checked = includeOptionalCardioDay, onCheckedChange = { includeOptionalCardioDay = it })
                        }
                    }

                    BeastCard(accentBorder = beast.hydration.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = beast.hydration)
                            Text("Optional Gemini AI Coach (Off by Default)", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Your app works 100% offline with the deterministic Beast Coach. Enable Gemini AI only if you want online conversational coaching via Firebase AI Logic (no API key needed; photos are never sent).",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Optional Gemini AI", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = enableAiCoach, onCheckedChange = { enableAiCoach = it })
                        }
                        if (enableAiCoach) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow sharing summary metrics when I ask AI", style = MaterialTheme.typography.bodySmall)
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
                        val today = DateUtils.todayIso()
                        val inBodyObj = if (includeInBody && inBodyConfirmed && inBodyWeight.toDoubleOrNull() != null) {
                            InBodyReportEntity(
                                testDate = inBodyDate.ifBlank { today },
                                weightKg = inBodyWeight.toDouble(),
                                heightCm = heightText.toDoubleOrNull(),
                                bodyFatPct = inBodyBf.toDoubleOrNull(),
                                skeletalMuscleKg = inBodySmm.toDoubleOrNull(),
                                fatMassKg = inBodyFatMass.toDoubleOrNull(),
                                fatFreeMassKg = inBodyFfm.toDoubleOrNull(),
                                visceralFatLevel = inBodyVisceral.toIntOrNull(),
                                bmrKcal = inBodyBmr.toIntOrNull(),
                                waistHipRatio = inBodyWhr.toDoubleOrNull(),
                                isConfirmed = true
                            )
                        } else null

                        val effectiveBudget = if (budgetUndecided) 0.0 else (fitnessBudgetText.toDoubleOrNull() ?: 0.0)
                        onComplete(
                            UserProfileEntity(
                                name = name.trim(),
                                age = ageText.toIntOrNull(),
                                heightCm = heightText.toDoubleOrNull(),
                                city = city.trim(),
                                dietaryPreference = dietaryPref,
                                livesWithFamily = livesWithFamily,
                                officeDepartureTime = officeDepart,
                                officeReturnTime = officeReturn,
                                medicalConditions = medicalNotes.trim(),
                                totalAvailableMonthlyInr = availableInrText.toDoubleOrNull() ?: 0.0,
                                essentialExpensesMonthlyInr = essentialInrText.toDoubleOrNull() ?: 0.0,
                                monthlyFitnessBudgetInr = effectiveBudget,
                                onboardingCompleted = true,
                                transformationStartDate = today
                            ),
                            FitnessGoalsEntity(
                                baselineWeightKg = freshWeightText.toDoubleOrNull(),
                                targetWeightKg = targetWeightText.toDoubleOrNull() ?: 97.0,
                                dailyCalories = caloriesText.toIntOrNull() ?: 2500,
                                proteinMinG = proteinMinText.toIntOrNull() ?: 110,
                                proteinTargetG = proteinTargetText.toIntOrNull() ?: 150,
                                stepsTarget = stepsTargetText.toIntOrNull() ?: 7500,
                                sleepHoursTarget = sleepTargetText.toDoubleOrNull() ?: 7.5,
                                weeklyLiftingDaysTarget = when (activeProgramId) {
                                    "full_body_3day" -> 3
                                    "upper_lower_4day" -> 4
                                    "ppl_6day" -> 6
                                    else -> 5
                                },
                                activeProgramId = activeProgramId,
                                firstTwoWeeksRampUp = firstTwoWeeksRampUp
                            ),
                            AppSettingsEntity(
                                darkTheme = true,
                                aiCoachEnabled = enableAiCoach,
                                aiConsentGranted = enableAiCoach,
                                aiShareSummaryLogs = shareLogsWithAi
                            ),
                            freshWeightText.toDoubleOrNull(),
                            waistText.toDoubleOrNull(),
                            inBodyObj
                        )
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
