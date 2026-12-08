package com.example.core

import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.SleepLogEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WorkoutSessionEntity
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Deterministic, offline, evidence-based Universal Personalization Engine (Phase 5.5).
 *
 * Design principles:
 * - Strictly separates gender identity from physiological BMR equation input (`MALE`, `FEMALE`, `UNSPECIFIED`).
 * - Enforces adult-only and clinical safety guardrails before generating calorie deficits.
 * - Produces transparent Mifflin-St Jeor BMR, TDEE, BMI (with muscle-mass disclaimer), macro,
 *   fibre, hydration, and milestone recommendations with zero hardcoded personal owner defaults.
 * - Progress-based adjustments are strictly advisory and never mutate user targets automatically.
 */
object PersonalizationEngine {

    const val SEX_EQ_MALE = "MALE"
    const val SEX_EQ_FEMALE = "FEMALE"
    const val SEX_EQ_UNSPECIFIED = "UNSPECIFIED"

    const val GOAL_FAT_LOSS = "FAT_LOSS"
    const val GOAL_RECOMP = "BODY_RECOMPOSITION"
    const val GOAL_MUSCLE_GAIN = "MUSCLE_GAIN"
    const val GOAL_STRENGTH = "STRENGTH"
    const val GOAL_ATHLETIC = "ATHLETIC_PERFORMANCE"
    const val GOAL_GENERAL = "GENERAL_FITNESS"
    const val GOAL_MAINTENANCE = "MAINTENANCE"

    const val PATH_GREEK_GOD = "GREEK_GOD"
    const val PATH_GODDESS = "GODDESS_ASCENSION"
    const val PATH_ATHLETE = "ATHLETE"
    const val PATH_FOUNDATION = "FOUNDATION"
    const val PATH_STRENGTH = "STRENGTH"
    const val PATH_FAT_LOSS_RECOMP = "FAT_LOSS_RECOMP"
    const val PATH_CUSTOM = "CUSTOM"

    const val FLAG_PREGNANCY = "PREGNANCY"
    const val FLAG_BREASTFEEDING = "BREASTFEEDING"
    const val FLAG_POSTPARTUM = "POSTPARTUM"
    const val FLAG_ED_SUPPORT = "EATING_DISORDER_SUPPORT"
    const val FLAG_MEDICAL_SUPERVISION = "MEDICAL_SUPERVISION"

    val allPrimaryGoals: List<Pair<String, String>> = listOf(
        GOAL_FAT_LOSS to "Fat Loss",
        GOAL_RECOMP to "Body Recomposition",
        GOAL_MUSCLE_GAIN to "Muscle Gain",
        GOAL_STRENGTH to "Strength",
        GOAL_ATHLETIC to "Athletic Performance",
        GOAL_GENERAL to "General Fitness & Energy",
        GOAL_MAINTENANCE to "Maintenance"
    )

    val allTransformationPaths: List<Pair<String, String>> = listOf(
        PATH_GREEK_GOD to "Greek God",
        PATH_GODDESS to "Goddess Ascension",
        PATH_ATHLETE to "Athlete Mode",
        PATH_FOUNDATION to "Foundation Mode",
        PATH_STRENGTH to "Strength Mode",
        PATH_FAT_LOSS_RECOMP to "Fat Loss & Recomposition",
        PATH_CUSTOM to "Custom Transformation"
    )

    val allActivityLevels: List<Pair<String, String>> = listOf(
        "SEDENTARY" to "Sedentary (Desk / Minimal walking)",
        "LIGHT" to "Lightly Active (Walking / Standing)",
        "MODERATE" to "Moderately Active (On feet regularly)",
        "ACTIVE" to "Active (Physical job / High daily steps)",
        "VERY_ACTIVE" to "Very Active (Heavy physical labor / 2x sports)"
    )

    data class PersonalizationInput(
        val ageYears: Int?,
        val heightCm: Double?,
        val currentWeightKg: Double?,
        val targetWeightKg: Double?,
        val physiologicalSexForEquations: String = SEX_EQ_UNSPECIFIED,
        val genderIdentity: String = "PREFER_NOT_TO_SAY",
        val occupationActivityLevel: String = "MODERATE",
        val trainingDaysPerWeek: Int = 4,
        val experienceLevel: String = "BEGINNER",
        val primaryGoal: String = GOAL_GENERAL,
        val safetyFlags: Set<String> = emptySet()
    )

    data class SafetyGuardrailAssessment(
        val isUnder18: Boolean,
        val hasPregnancyFlag: Boolean,
        val hasBreastfeedingFlag: Boolean,
        val hasPostpartumFlag: Boolean,
        val hasEatingDisorderSupportFlag: Boolean,
        val hasMedicalSupervisionFlag: Boolean,
        val blocksAutoCaloriePrescription: Boolean,
        val blocksAggressiveDeficit: Boolean,
        val banners: List<String>
    )

    data class PersonalizationCalculationResult(
        val safety: SafetyGuardrailAssessment,
        val isInformationalOnly: Boolean,
        val bmrKcal: Int,
        val bmrRangeLow: Int,
        val bmrRangeHigh: Int,
        val activityMultiplier: Double,
        val tdeeKcal: Int,
        val tdeeRangeLow: Int = (tdeeKcal * 0.93).roundToInt(),
        val tdeeRangeHigh: Int = (tdeeKcal * 1.07).roundToInt(),
        val bmi: Double?,
        val bmiCategory: String,
        val bmiLimitationNote: String,
        val recommendedCalories: Int,
        val calorieRangeLow: Int = (recommendedCalories - 100).coerceAtLeast(1200),
        val calorieRangeHigh: Int = recommendedCalories + 100,
        val proteinMinG: Int,
        val proteinTargetG: Int,
        val proteinHighG: Int,
        val fatG: Int,
        val carbsG: Int,
        val fibreG: Int,
        val waterTargetMl: Int,
        val stepsTarget: Int,
        val sleepHoursTarget: Double,
        val weeklyWeightTrendMinKg: Double,
        val weeklyWeightTrendMaxKg: Double,
        val suggestedMilestonesCsv: String,
        val equationLabel: String,
        val uncertaintyNote: String = "",
        val inputValidationWarnings: List<String> = emptyList(),
        val methodologyExplanation: String
    )

    data class ProgressAdjustmentSuggestion(
        val shouldSuggestAdjustment: Boolean,
        val currentCalories: Int,
        val suggestedCalories: Int,
        val deltaKcal: Int,
        val observedWeeklyTrendKg: Double?,
        val headline: String,
        val rationale: String,
        val requiresExplicitConfirmation: Boolean = true
    )

    fun parseCsvSet(csv: String): Set<String> =
        csv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()

    fun computeAgeFromDob(dobIso: String, todayIso: String = DateUtils.todayIso()): Int? {
        if (dobIso.isBlank()) return null
        val dobDate = DateUtils.parseIso(dobIso.trim()) ?: return null
        val todayDate = DateUtils.parseIso(todayIso.trim()) ?: return null
        if (dobDate.after(todayDate)) return null
        val tz = DateUtils.timeZone()
        val dobCal = Calendar.getInstance(tz).apply { time = dobDate }
        val todayCal = Calendar.getInstance(tz).apply { time = todayDate }
        var years = todayCal.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
        val todayMonth = todayCal.get(Calendar.MONTH)
        val dobMonth = dobCal.get(Calendar.MONTH)
        if (todayMonth < dobMonth || (todayMonth == dobMonth && todayCal.get(Calendar.DAY_OF_MONTH) < dobCal.get(Calendar.DAY_OF_MONTH))) {
            years--
        }
        return years.coerceAtLeast(0)
    }

    fun evaluateSafetyGuardrails(
        ageYears: Int?,
        safetyFlags: Set<String>
    ): SafetyGuardrailAssessment {
        val normalized = safetyFlags.map { it.trim().uppercase() }.toSet()
        val under18 = ageYears != null && ageYears in 0..17
        val pregnancy = FLAG_PREGNANCY in normalized
        val breastfeeding = FLAG_BREASTFEEDING in normalized
        val postpartum = FLAG_POSTPARTUM in normalized
        val edSupport = FLAG_ED_SUPPORT in normalized
        val medical = FLAG_MEDICAL_SUPERVISION in normalized

        // Pregnancy, breastfeeding, and postpartum modes strictly pause automated calorie/weight-loss
        // prescriptions; only conservative maintenance references, manual logging, and clinician plans apply.
        val blocksAuto = under18 || pregnancy || breastfeeding || postpartum || edSupport || medical
        val blocksDeficit = blocksAuto

        val banners = buildList {
            if (under18) {
                add("Adult-Only Guardrail: Automatic calorie deficits and weight-loss targets are disabled for users under 18. Focus on enjoyable movement, balanced nutrition, and guidance from a parent/guardian or healthcare professional.")
            }
            if (pregnancy) {
                add("Pregnancy Safety Mode Active: Automatic calorie prescriptions, deficits, and prenatal workout prescriptions are disabled. Use manual logging and follow your obstetrician or qualified prenatal clinician for individualized nutrition and exercise clearance.")
            }
            if (breastfeeding) {
                add("Breastfeeding Nutrition Mode Active: Automatic calorie deficits and automated calorie prescriptions are disabled to help protect energy availability and milk supply. Follow your healthcare provider or registered dietitian for individualized needs.")
            }
            if (postpartum) {
                add("Postpartum Recovery Mode Active: Automatic calorie deficits and specialized postpartum workout prescriptions are disabled. Prioritize gradual movement, core/pelvic-floor recovery, and medical clearance before resuming intense training.")
            }
            if (edSupport) {
                add("Eating-Disorder Support Guardrail: Calorie deficits and scale-focused targets are disabled. Consider working with a registered dietitian or clinician; you can track habits, strength, and wellbeing without numeric calorie goals.")
            }
            if (medical) {
                add("Medical Supervision Flag: Automatic calorie prescriptions are paused. Follow the specific targets set by your physician or registered dietitian (you can enter clinician-approved values manually).")
            }
        }

        return SafetyGuardrailAssessment(
            isUnder18 = under18,
            hasPregnancyFlag = pregnancy,
            hasBreastfeedingFlag = breastfeeding,
            hasPostpartumFlag = postpartum,
            hasEatingDisorderSupportFlag = edSupport,
            hasMedicalSupervisionFlag = medical,
            blocksAutoCaloriePrescription = blocksAuto,
            blocksAggressiveDeficit = blocksDeficit,
            banners = banners
        )
    }

    fun calculateTargets(input: PersonalizationInput): PersonalizationCalculationResult {
        val warnings = mutableListOf<String>()

        val validAge = input.ageYears?.takeIf { it in 1..120 }
        if (input.ageYears != null && validAge == null) {
            warnings.add("Age (${input.ageYears}) is outside a valid physiological range (1–120); using a conservative adult reference for estimates until corrected.")
        } else if (input.ageYears == null) {
            warnings.add("Age not entered yet; using a 28-year reference estimate. Enter your age or date of birth for personalized estimates.")
        }

        val validHeight = input.heightCm?.takeIf { it.isFinite() && it in 110.0..235.0 }
        if (input.heightCm != null && validHeight == null) {
            warnings.add("Height (${input.heightCm} cm) is outside the supported equation range (110–235 cm); clamped safely for estimate calculation.")
        } else if (input.heightCm == null) {
            warnings.add("Height not entered yet; using a 168 cm reference estimate until you enter your height.")
        }

        val validWeight = input.currentWeightKg?.takeIf { it.isFinite() && it in 30.0..250.0 }
        if (input.currentWeightKg != null && validWeight == null) {
            warnings.add("Current weight (${input.currentWeightKg} kg) is outside the supported equation range (30–250 kg); clamped safely for estimate calculation.")
        } else if (input.currentWeightKg == null) {
            warnings.add("Current weight not entered yet; using a 68 kg reference estimate until you log your body weight.")
        }

        val validTargetWeight = input.targetWeightKg?.takeIf { it.isFinite() && it in 30.0..250.0 }
        if (input.targetWeightKg != null && validTargetWeight == null) {
            warnings.add("Target weight (${input.targetWeightKg} kg) is outside 30–250 kg and was omitted from milestone suggestions.")
        }

        val safety = evaluateSafetyGuardrails(validAge, input.safetyFlags)
        val safeAge = (validAge ?: 28).coerceIn(18, 90)
        val safeHeightCm = (validHeight ?: 168.0).coerceIn(130.0, 230.0)
        val safeWeightKg = (validWeight ?: 68.0).coerceIn(35.0, 220.0)
        val eqSex = input.physiologicalSexForEquations.trim().uppercase().ifBlank { SEX_EQ_UNSPECIFIED }

        // Mifflin-St Jeor equation — explicitly uses physiological equation input only (never gender identity)
        val baseBmr = (10.0 * safeWeightKg) + (6.25 * safeHeightCm) - (5.0 * safeAge)
        val femaleBmr = (baseBmr - 161.0).roundToInt().coerceAtLeast(1000)
        val maleBmr = (baseBmr + 5.0).roundToInt().coerceAtLeast(1050)
        val midpointBmr = (baseBmr - 78.0).roundToInt().coerceAtLeast(1025)

        val bmrKcal = when (eqSex) {
            SEX_EQ_MALE -> maleBmr
            SEX_EQ_FEMALE -> femaleBmr
            else -> midpointBmr
        }
        val bmrLow = if (eqSex == SEX_EQ_UNSPECIFIED) femaleBmr else (bmrKcal * 0.93).roundToInt()
        val bmrHigh = if (eqSex == SEX_EQ_UNSPECIFIED) maleBmr else (bmrKcal * 1.07).roundToInt()

        val occupationBase = when (input.occupationActivityLevel.trim().uppercase()) {
            "SEDENTARY" -> 1.20
            "LIGHT" -> 1.32
            "MODERATE" -> 1.44
            "ACTIVE" -> 1.56
            "VERY_ACTIVE" -> 1.68
            else -> 1.40
        }
        val trainingBoost = (input.trainingDaysPerWeek.coerceIn(0, 7) * 0.035)
        val activityMultiplier = (occupationBase + trainingBoost).coerceIn(1.20, 1.85)
        val tdeeKcal = (bmrKcal * activityMultiplier).roundToInt()
        val tdeeRangeLow = (bmrLow * max(1.15, activityMultiplier - 0.06)).roundToInt()
        val tdeeRangeHigh = (bmrHigh * min(1.95, activityMultiplier + 0.06)).roundToInt()

        // BMI with transparent muscle-mass disclaimer (only computed when real valid height & weight were supplied)
        val heightM = safeHeightCm / 100.0
        val bmi = if (validHeight != null && validWeight != null && heightM > 0.0) {
            ((safeWeightKg / (heightM * heightM)) * 10.0).roundToInt() / 10.0
        } else null
        val bmiCategory = when {
            bmi == null -> "Not calculated"
            bmi < 18.5 -> "Below standard range"
            bmi < 25.0 -> "Standard reference range"
            bmi < 30.0 -> "Above standard range"
            else -> "Elevated BMI range"
        }
        val bmiDisclaimer = "BMI is a simple height-weight ratio. It does not distinguish skeletal muscle from body fat or reflect body frame, age, or ethnicity; use it alongside waist measurements, strength trends, and energy levels."

        val safeCalorieFloor = when (eqSex) {
            SEX_EQ_FEMALE -> 1250
            SEX_EQ_MALE -> 1500
            else -> 1350
        }

        val goal = input.primaryGoal.trim().uppercase()
        val rawCalories = when {
            safety.blocksAutoCaloriePrescription -> tdeeKcal
            goal == GOAL_FAT_LOSS -> {
                val deficit = min((tdeeKcal * 0.20).roundToInt(), 500).coerceAtLeast(250)
                max(safeCalorieFloor, tdeeKcal - deficit)
            }
            goal == GOAL_RECOMP -> {
                val mildDeficit = min((tdeeKcal * 0.10).roundToInt(), 250).coerceAtLeast(100)
                max(safeCalorieFloor, tdeeKcal - mildDeficit)
            }
            goal == GOAL_MUSCLE_GAIN -> tdeeKcal + 250
            goal == GOAL_STRENGTH -> tdeeKcal + 150
            goal == GOAL_ATHLETIC -> tdeeKcal + 100
            else -> tdeeKcal
        }
        val recommendedCalories = ((rawCalories + 25) / 50) * 50
        val calDeltaFromTdee = recommendedCalories - tdeeKcal
        val calorieRangeLow = max(safeCalorieFloor, ((tdeeRangeLow + calDeltaFromTdee + 25) / 50) * 50)
        val calorieRangeHigh = max(calorieRangeLow + 100, ((tdeeRangeHigh + calDeltaFromTdee + 25) / 50) * 50)

        // Protein target: scale to reference/lean-adjusted weight when BMI > 30 to avoid unrealistic extremes
        val referenceWeightKg = if (bmi != null && bmi > 30.0) {
            val idealAt25 = 25.0 * heightM * heightM
            idealAt25 + 0.35 * (safeWeightKg - idealAt25)
        } else safeWeightKg

        val proteinFactorTarget = when (goal) {
            GOAL_FAT_LOSS, GOAL_RECOMP -> 1.8
            GOAL_MUSCLE_GAIN, GOAL_STRENGTH -> 1.75
            GOAL_ATHLETIC -> 1.65
            else -> 1.5
        }
        val proteinTargetG = (referenceWeightKg * proteinFactorTarget).roundToInt().coerceIn(60, 210)
        val proteinMinG = (referenceWeightKg * max(1.2, proteinFactorTarget - 0.35)).roundToInt().coerceIn(50, proteinTargetG - 10)
        val proteinHighG = (proteinTargetG + 20).coerceAtMost(230)

        // Fat target: 25-28% of calories with a minimum hormonal-health floor of 0.65 g/kg
        val fatMinG = (referenceWeightKg * 0.65).roundToInt().coerceAtLeast(40)
        val fatFromKcal = ((recommendedCalories * 0.27) / 9.0).roundToInt()
        val fatG = max(fatMinG, fatFromKcal).coerceAtMost(((recommendedCalories * 0.35) / 9.0).roundToInt())

        // Remaining calories to carbohydrates (safe minimum 90g)
        val usedKcal = (proteinTargetG * 4) + (fatG * 9)
        val carbsG = max(90, ((recommendedCalories - usedKcal) / 4.0).roundToInt())

        // Fibre: ~14g per 1000 kcal (bounded 22..45g)
        val fibreG = ((recommendedCalories / 1000.0) * 14.0).roundToInt().coerceIn(22, 45)

        // Hydration: ~35 ml/kg + 350 ml active training allowance, rounded to 100 ml
        val rawWater = (safeWeightKg * 35.0 + if (input.trainingDaysPerWeek >= 3) 350.0 else 150.0).roundToInt()
        val waterTargetMl = (((rawWater + 50) / 100) * 100).coerceIn(2000, 5000)

        val stepsTarget = when (goal) {
            GOAL_FAT_LOSS -> 9500
            GOAL_RECOMP, GOAL_ATHLETIC -> 8500
            else -> 8000
        }
        val sleepHoursTarget = if (input.trainingDaysPerWeek >= 5 || goal == GOAL_ATHLETIC) 8.0 else 7.5

        val (trendMin, trendMax) = when {
            safety.blocksAggressiveDeficit -> 0.0 to 0.0
            goal == GOAL_FAT_LOSS -> -0.6 to -0.25
            goal == GOAL_RECOMP -> -0.25 to 0.0
            goal == GOAL_MUSCLE_GAIN -> 0.15 to 0.35
            goal == GOAL_STRENGTH -> 0.0 to 0.25
            else -> -0.1 to 0.1
        }

        val milestonesCsv = buildMilestonesCsv(safeWeightKg, validTargetWeight, safety.blocksAutoCaloriePrescription)

        val equationLabel = when (eqSex) {
            SEX_EQ_MALE -> "Mifflin-St Jeor (Male physiological equation)"
            SEX_EQ_FEMALE -> "Mifflin-St Jeor (Female physiological equation)"
            else -> "Unvalidated Mathematical Midpoint (-78) between Female (-161) and Male (+5) Mifflin-St Jeor ($bmrLow–$bmrHigh kcal BMR range)"
        }

        val uncertaintyNote = when (eqSex) {
            SEX_EQ_UNSPECIFIED ->
                "Notice: Unspecified physiological sex uses the unvalidated mathematical midpoint (-78) between the published Female (-161) and Male (+5) Mifflin-St Jeor constants—it is NOT a separately validated clinical equation. Your estimated maintenance range spans $tdeeRangeLow–$tdeeRangeHigh kcal/day (goal range $calorieRangeLow–$calorieRangeHigh kcal/day). You can choose a reference equation or set manual targets anytime."
            else ->
                "Predictive BMR/TDEE equations are starting estimates with typical ±7–10% individual metabolic variation (estimated TDEE range $tdeeRangeLow–$tdeeRangeHigh kcal/day; goal range $calorieRangeLow–$calorieRangeHigh kcal/day). Track 2–4 week trends and edit targets manually whenever needed."
        }

        val explanation = buildString {
            append("$equationLabel -> Est. BMR $bmrKcal kcal (range $bmrLow–$bmrHigh) × ${String.format(java.util.Locale.US, "%.2f", activityMultiplier)} activity = $tdeeKcal kcal TDEE (range $tdeeRangeLow–$tdeeRangeHigh kcal). ")
            if (safety.blocksAutoCaloriePrescription) {
                append("Auto calorie prescription is paused due to active safety guardrails; maintenance estimate is shown for educational reference only—follow clinician-approved or manual targets. ")
            } else {
                append("Goal ($goal) starting target: $recommendedCalories kcal/day (range $calorieRangeLow–$calorieRangeHigh kcal), Protein ${proteinMinG}–${proteinTargetG}g, Fat ${fatG}g, Carbs ${carbsG}g, Fibre ${fibreG}g, Water ${waterTargetMl} ml. ")
            }
            if (warnings.isNotEmpty()) {
                append("Input notices: ${warnings.joinToString(" ")} ")
            }
            append("All targets are fully editable and manual targets are never silently overwritten.")
        }

        return PersonalizationCalculationResult(
            safety = safety,
            isInformationalOnly = safety.blocksAutoCaloriePrescription,
            bmrKcal = bmrKcal,
            bmrRangeLow = bmrLow,
            bmrRangeHigh = bmrHigh,
            activityMultiplier = activityMultiplier,
            tdeeKcal = tdeeKcal,
            tdeeRangeLow = tdeeRangeLow,
            tdeeRangeHigh = tdeeRangeHigh,
            bmi = bmi,
            bmiCategory = bmiCategory,
            bmiLimitationNote = bmiDisclaimer,
            recommendedCalories = recommendedCalories,
            calorieRangeLow = calorieRangeLow,
            calorieRangeHigh = calorieRangeHigh,
            proteinMinG = proteinMinG,
            proteinTargetG = proteinTargetG,
            proteinHighG = proteinHighG,
            fatG = fatG,
            carbsG = carbsG,
            fibreG = fibreG,
            waterTargetMl = waterTargetMl,
            stepsTarget = stepsTarget,
            sleepHoursTarget = sleepHoursTarget,
            weeklyWeightTrendMinKg = trendMin,
            weeklyWeightTrendMaxKg = trendMax,
            suggestedMilestonesCsv = milestonesCsv,
            equationLabel = equationLabel,
            uncertaintyNote = uncertaintyNote,
            inputValidationWarnings = warnings,
            methodologyExplanation = explanation
        )
    }

    fun buildMilestonesCsv(
        currentWeightKg: Double,
        targetWeightKg: Double?,
        disableWeightTargets: Boolean = false
    ): String {
        if (disableWeightTargets || targetWeightKg == null || abs(currentWeightKg - targetWeightKg) < 1.0) {
            return ""
        }
        val diff = targetWeightKg - currentWeightKg
        val steps = 4
        val points = (1..steps).map { idx ->
            val raw = currentWeightKg + (diff * idx / steps.toDouble())
            ((raw * 2.0).roundToInt() / 2.0)
        }.distinct()
        return points.joinToString(",") {
            if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it)
        }
    }

    /**
     * Evaluates recent 14-day rolling weight, calorie logging adherence, workouts, and sleep
     * to propose an OPTIONAL target adjustment. Never mutates targets automatically.
     */
    fun evaluateProgressAdjustment(
        profile: UserProfileEntity,
        personalization: UserPersonalizationProfileEntity?,
        goals: FitnessGoalsEntity,
        measurements: List<BodyMeasurementEntity>,
        foodLogs: List<FoodLogEntity>,
        sessions: List<WorkoutSessionEntity>,
        sleepLogs: List<SleepLogEntity>,
        todayIso: String = DateUtils.todayIso()
    ): ProgressAdjustmentSuggestion {
        val safety = evaluateSafetyGuardrails(
            ageYears = personalization?.dateOfBirthIso?.let { computeAgeFromDob(it, todayIso) } ?: profile.age,
            safetyFlags = parseCsvSet(personalization?.safetyFlagsCsv.orEmpty())
        )
        if (safety.blocksAggressiveDeficit) {
            return ProgressAdjustmentSuggestion(
                shouldSuggestAdjustment = false,
                currentCalories = goals.dailyCalories,
                suggestedCalories = goals.dailyCalories,
                deltaKcal = 0,
                observedWeeklyTrendKg = null,
                headline = "Automatic Calorie Suggestions Paused",
                rationale = "Safety mode is active; review any nutrition adjustments with your healthcare professional."
            )
        }

        val datedWeights = measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
        val recent7 = BeastCalculations.rolling7DayAverage(datedWeights, todayIso)
        val prev7 = BeastCalculations.rolling7DayAverage(datedWeights, DateUtils.addDays(todayIso, -7))
        val prev14 = BeastCalculations.rolling7DayAverage(datedWeights, DateUtils.addDays(todayIso, -14))

        val last14Days = (0 until 14).map { DateUtils.addDays(todayIso, -it) }.toSet()
        val loggedFoodDays = foodLogs.filter { it.localDate in last14Days }.map { it.localDate }.toSet().size
        val completedWorkouts14 = sessions.count { it.isCompleted && it.localDate in last14Days }
        val avgSleep14 = sleepLogs.filter { it.localDate in last14Days }.map { it.durationHours }.takeIf { it.isNotEmpty() }?.average()

        if (recent7 == null || prev14 == null || loggedFoodDays < 8) {
            return ProgressAdjustmentSuggestion(
                shouldSuggestAdjustment = false,
                currentCalories = goals.dailyCalories,
                suggestedCalories = goals.dailyCalories,
                deltaKcal = 0,
                observedWeeklyTrendKg = if (recent7 != null && prev7 != null) recent7 - prev7 else null,
                headline = "Keep Logging to Unlock Trend Calibration",
                rationale = "Need at least 2 weeks of weigh-ins and 8+ logged nutrition days ($loggedFoodDays/8 so far) before proposing an optional target tweak."
            )
        }

        val weeklyTrend = (recent7 - prev14) / 2.0
        val goal = personalization?.primaryGoal ?: GOAL_FAT_LOSS
        val eqSex = personalization?.physiologicalSexForEquations ?: SEX_EQ_UNSPECIFIED
        val floorKcal = when (eqSex) {
            SEX_EQ_FEMALE -> 1250
            SEX_EQ_MALE -> 1500
            else -> 1350
        }

        val (delta, headline, reason) = when (goal) {
            GOAL_FAT_LOSS -> when {
                weeklyTrend > -0.15 && (avgSleep14 == null || avgSleep14 >= 6.5) -> Triple(
                    -100,
                    "Optional -100 kcal Refinement",
                    "14-day weight trend is ${"%.2f".format(weeklyTrend)} kg/week across $loggedFoodDays logged days & $completedWorkouts14 workouts. A small -100 kcal trim (or +1,500 daily steps) can restart steady fat loss."
                )
                weeklyTrend < -0.9 -> Triple(
                    150,
                    "Optional +150 kcal Recovery Buffer",
                    "Weight is dropping fast (${"%.2f".format(weeklyTrend)} kg/week). Adding +150 kcal helps protect lean muscle mass, training performance, and hormones."
                )
                else -> Triple(
                    0,
                    "Targets Are On Track",
                    "Your 2-week trend (${"%.2f".format(weeklyTrend)} kg/week) is inside the sustainable fat-loss zone. No calorie change needed."
                )
            }
            GOAL_MUSCLE_GAIN -> when {
                weeklyTrend < 0.05 -> Triple(
                    150,
                    "Optional +150 kcal Lean Surplus",
                    "14-day trend is flat (${"%.2f".format(weeklyTrend)} kg/week). Adding +150 kcal supports progressive overload and lean hypertrophy."
                )
                weeklyTrend > 0.55 -> Triple(
                    -100,
                    "Optional -100 kcal Surplus Trim",
                    "Weight is rising faster than lean-gain pace (${"%.2f".format(weeklyTrend)} kg/week). Trimming 100 kcal minimizes unnecessary fat gain."
                )
                else -> Triple(
                    0,
                    "Lean Gain Pace On Track",
                    "2-week trend (${"%.2f".format(weeklyTrend)} kg/week) matches steady lean muscle growth."
                )
            }
            else -> Triple(
                0,
                "Maintenance / Recomposition Steady",
                "2-week trend is ${"%.2f".format(weeklyTrend)} kg/week across $completedWorkouts14 workouts. Keep prioritizing protein floor and progressive overload."
            )
        }

        val proposed = max(floorKcal, goals.dailyCalories + delta)
        val effectiveDelta = proposed - goals.dailyCalories
        return ProgressAdjustmentSuggestion(
            shouldSuggestAdjustment = effectiveDelta != 0,
            currentCalories = goals.dailyCalories,
            suggestedCalories = proposed,
            deltaKcal = effectiveDelta,
            observedWeeklyTrendKg = weeklyTrend,
            headline = headline,
            rationale = reason,
            requiresExplicitConfirmation = true
        )
    }

    fun calculateTargetsForProfile(
        profile: UserProfileEntity,
        personalization: UserPersonalizationProfileEntity,
        currentWeightKg: Double?,
        targetWeightKg: Double?,
        todayIso: String = DateUtils.todayIso()
    ): PersonalizationCalculationResult {
        val age = computeAgeFromDob(personalization.dateOfBirthIso, todayIso) ?: profile.age
        return calculateTargets(
            PersonalizationInput(
                ageYears = age,
                heightCm = profile.heightCm,
                currentWeightKg = currentWeightKg,
                targetWeightKg = targetWeightKg,
                physiologicalSexForEquations = personalization.physiologicalSexForEquations,
                genderIdentity = personalization.genderIdentity,
                occupationActivityLevel = personalization.occupationActivityLevel,
                trainingDaysPerWeek = personalization.availableTrainingDays,
                experienceLevel = personalization.experienceLevel,
                primaryGoal = personalization.primaryGoal,
                safetyFlags = parseCsvSet(personalization.safetyFlagsCsv)
            )
        )
    }

    data class SafeGoalActivationResult(
        val goals: FitnessGoalsEntity,
        val blockedAutoDeficit: Boolean,
        val sourceTag: String,
        val methodologySummary: String
    )

    /**
     * Enforces clinical safety boundaries when persisting [FitnessGoalsEntity] during onboarding
     * or profile recalculation.
     *
     * When [PersonalizationCalculationResult.safety.blocksAutoCaloriePrescription] is true:
     * - Automatic calorie deficits and weight-loss milestones are NEVER activated.
     * - Unless the user explicitly enabled clinician-approved manual overrides, `dailyCalories`
     *   is held at the educational maintenance reference (`calc.tdeeKcal`) and `milestoneWeightsCsv`
     *   is cleared (`""`).
     * - Under `EATING_DISORDER_SUPPORT`, weight-loss target divergence is also neutralized.
     */
    fun resolveSafeGoalsForActivation(
        baseGoals: FitnessGoalsEntity,
        personalization: UserPersonalizationProfileEntity,
        calc: PersonalizationCalculationResult,
        currentWeightKg: Double?,
        requestedTargetWeightKg: Double?,
        keepManual: Boolean
    ): SafeGoalActivationResult {
        val baseline = currentWeightKg ?: baseGoals.baselineWeightKg
        val safetyFlags = parseCsvSet(personalization.safetyFlagsCsv)
        val edActive = FLAG_ED_SUPPORT in safetyFlags
        val safetyBlocked = calc.safety.blocksAutoCaloriePrescription

        if (keepManual) {
            val safeMilestones = if (safetyBlocked) "" else calc.suggestedMilestonesCsv.ifBlank { baseGoals.milestoneWeightsCsv }
            val safeTargetWeight = when {
                edActive -> baseline ?: baseGoals.targetWeightKg
                requestedTargetWeightKg != null -> requestedTargetWeightKg
                else -> baseGoals.targetWeightKg
            }
            return SafeGoalActivationResult(
                goals = baseGoals.copy(
                    baselineWeightKg = baseline,
                    targetWeightKg = safeTargetWeight,
                    milestoneWeightsCsv = safeMilestones,
                    weeklyLiftingDaysTarget = personalization.availableTrainingDays,
                    updatedAt = System.currentTimeMillis()
                ),
                blockedAutoDeficit = safetyBlocked,
                sourceTag = "MANUAL_PRESERVED",
                methodologySummary = if (safetyBlocked) {
                    "Manual clinician-guided targets preserved under active clinical safety mode"
                } else {
                    "Manual nutrition targets preserved by user preference"
                }
            )
        }

        if (safetyBlocked) {
            val safeTargetWeight = when {
                edActive || (requestedTargetWeightKg != null && baseline != null && requestedTargetWeightKg < baseline) ->
                    baseline ?: baseGoals.targetWeightKg
                requestedTargetWeightKg != null -> requestedTargetWeightKg
                else -> baseline ?: baseGoals.targetWeightKg
            }
            return SafeGoalActivationResult(
                goals = baseGoals.copy(
                    baselineWeightKg = baseline,
                    targetWeightKg = safeTargetWeight,
                    milestoneWeightsCsv = "",
                    dailyCalories = calc.tdeeKcal,
                    proteinMinG = calc.proteinMinG,
                    proteinTargetG = calc.proteinTargetG,
                    proteinHighG = calc.proteinHighG,
                    carbsG = calc.carbsG,
                    fatG = calc.fatG,
                    fibreG = calc.fibreG,
                    waterTargetMl = calc.waterTargetMl,
                    stepsTarget = calc.stepsTarget,
                    sleepHoursTarget = calc.sleepHoursTarget,
                    weeklyLiftingDaysTarget = personalization.availableTrainingDays,
                    updatedAt = System.currentTimeMillis()
                ),
                blockedAutoDeficit = true,
                sourceTag = "SAFETY_INFORMATIONAL_ONLY",
                methodologySummary = "Clinical safety mode active (${safetyFlags.joinToString(", ").ifBlank { "UNDER_18" }}): auto calorie deficit & weight-loss milestones blocked; maintenance reference only."
            )
        }

        return SafeGoalActivationResult(
            goals = baseGoals.copy(
                baselineWeightKg = baseline,
                targetWeightKg = requestedTargetWeightKg ?: baseGoals.targetWeightKg,
                milestoneWeightsCsv = calc.suggestedMilestonesCsv.ifBlank { baseGoals.milestoneWeightsCsv },
                dailyCalories = calc.recommendedCalories,
                proteinMinG = calc.proteinMinG,
                proteinTargetG = calc.proteinTargetG,
                proteinHighG = calc.proteinHighG,
                carbsG = calc.carbsG,
                fatG = calc.fatG,
                fibreG = calc.fibreG,
                waterTargetMl = calc.waterTargetMl,
                stepsTarget = calc.stepsTarget,
                sleepHoursTarget = calc.sleepHoursTarget,
                weeklyLiftingDaysTarget = personalization.availableTrainingDays,
                updatedAt = System.currentTimeMillis()
            ),
            blockedAutoDeficit = false,
            sourceTag = "CALCULATED",
            methodologySummary = calc.equationLabel
        )
    }
}
