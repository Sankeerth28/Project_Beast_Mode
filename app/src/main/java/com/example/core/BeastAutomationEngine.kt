package com.example.core

import com.example.data.db.*
import kotlin.math.roundToInt

/**
 * Phase 7D — Intelligent Offline Automation Engine.
 *
 * Strictly deterministic, 100% offline-capable, and grounded in verified Room database records:
 * 1. Personalized Morning Briefing (readiness/sleep/recovery, today's training + Beast Guardian
 *    safety context, macro/protein & hydration goals respecting allergies/ED-support, active quests,
 *    and guilt-free comeback guidance).
 * 2. Smart Training & Nutrition Prep Suggestions (pre-fills recommended next weights/reps from
 *    last verified sets and frequent safe meals — NEVER fabricates completed logs).
 * 3. Deterministic Automatic Weekly / Monthly Summaries (tonnage, sessions, PRs, nutrition,
 *    hydration, sleep, mobility/prep completion, XP earned).
 * 4. Verified Room Context Snapshot for Beast Coach (grounding offline and optional AI coaching
 *    in real user facts while strictly preventing Coach from overriding Beast Guardian).
 */
object BeastAutomationEngine {

    data class MorningBriefing(
        val greeting: String,
        val dateIso: String,
        val readinessHeadline: String,
        val trainingDirective: String,
        val fuelDirective: String,
        val hydrationTargetMl: Int,
        val activeQuestTitle: String?,
        val guardianSafetyNote: String?,
        val comebackModeActive: Boolean,
        val dataHonestyNote: String
    )

    data class SmartTrainingPrepSuggestion(
        val recommendedFocus: String,
        val suggestedWeightNote: String,
        val warmUpRequired: Boolean,
        val safetyGuardrail: String?
    )

    data class SmartNutritionPrepSuggestion(
        val headline: String,
        val remainingProteinG: Int,
        val remainingKcal: Int?,
        val allergyFilterApplied: List<String>,
        val quickRepeatSuggestions: List<String>
    )

    data class AutomaticPeriodSummary(
        val periodLabel: String,
        val daysCovered: Int,
        val completedWorkouts: Int,
        val totalTonnageKg: Double,
        val prsAchieved: Int,
        val avgDailyKcal: Int?,
        val avgDailyProteinG: Int?,
        val avgDailyWaterMl: Int,
        val avgSleepHours: Double?,
        val primeResetSessions: Int,
        val xpEarned: Int
    )

    fun buildMorningBriefing(
        profile: UserProfileEntity,
        goals: FitnessGoalsEntity,
        personalization: UserPersonalizationProfileEntity?,
        womensPrefs: WomensWellnessPreferencesEntity?,
        sessions: List<WorkoutSessionEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity>,
        activeQuests: List<RpgQuestEntity>,
        todayIso: String
    ): MorningBriefing {
        val name = personalization?.preferredName?.ifBlank { profile.name } ?: profile.name.ifBlank { "Athlete" }
        val lastSleep = sleepLogs.maxByOrNull { it.localDate }
        val sleepIsRecent = lastSleep != null && DateUtils.daysBetweenIso(lastSleep.localDate, todayIso) in 0..1

        val activeInjury = activeDiscomfortReports.firstOrNull { it.isActive && (it.severity >= 3 || it.isClinicianRestriction) }
        val isPregnancy = womensPrefs?.pregnancySafetyMode == true
        val isPostpartum = womensPrefs?.postpartumRecoveryMode == true
        val safetyFlags = personalization?.safetyFlagsCsv.orEmpty().uppercase()
        val isEdSupport = safetyFlags.contains("EATING_DISORDER") || safetyFlags.contains("ED_SUPPORT")

        val lastActivityDate = listOfNotNull(
            sessions.filter { it.isCompleted }.maxOfOrNull { it.localDate },
            foodLogs.maxOfOrNull { it.localDate },
            waterLogs.maxOfOrNull { it.localDate }
        ).maxOrNull()
        val gapDays = if (lastActivityDate != null) DateUtils.daysBetweenIso(lastActivityDate, todayIso) else 0
        val comebackMode = gapDays >= 4

        val guardianNote = when {
            activeInjury != null ->
                "Beast Guardian active for ${activeInjury.bodyRegion} (severity ${activeInjury.severity}/5): avoid painful loading; prioritize gentle recovery or clinician-cleared substitutes."
            isPregnancy ->
                "Pregnancy Safety Mode active: low-impact training, balanced nourishment, zero calorie deficit targets."
            isPostpartum ->
                "Postpartum Recovery Mode active: gradual return to movement with pelvic-floor & core gentleness."
            else -> null
        }

        val readinessHeadline = when {
            activeInjury != null -> "Protected Recovery Focus — listen to ${activeInjury.bodyRegion.lowercase()} signals"
            sleepIsRecent && lastSleep != null && lastSleep.durationHours >= goals.sleepHoursTarget ->
                "Well-rested (${"%.1f".format(lastSleep.durationHours)}h sleep logged)"
            sleepIsRecent && lastSleep != null ->
                "Moderate readiness (${"%.1f".format(lastSleep.durationHours)}h sleep — prioritize warm-up & pacing)"
            else -> "Sleep not logged yet — tap Quick Log or Readiness Check-in"
        }

        val trainingDirective = when {
            activeInjury != null ->
                "Swap heavy loading on ${activeInjury.bodyRegion.lowercase()} for Reset mobility or rest."
            comebackMode ->
                "Welcome back after $gapDays days! Start with a light 15-min Prime + short session."
            else ->
                "Target ${goals.weeklyLiftingDaysTarget}x/week cadence · Start with a 5-min Prime warm-up before working sets."
        }

        val allergies = parseAllergies(profile, personalization)
        val allergyTag = if (allergies.isNotEmpty()) " (respecting allergies: ${allergies.joinToString(", ")})" else ""
        val fuelDirective = when {
            isEdSupport -> "Supportive Wellness Mode: focus on regular, nourishing meals and hydration$allergyTag."
            isPregnancy || womensPrefs?.breastfeedingNutritionMode == true ->
                "Balanced nourishment focus · ${goals.proteinTargetG}g protein target · zero restrictive deficits$allergyTag."
            else ->
                "Target ${goals.dailyCalories} kcal · ${goals.proteinTargetG}g protein$allergyTag."
        }

        val todayWater = waterLogs.filter { it.localDate == todayIso }.sumOf { it.amountMl }
        val honestyNote = if (!sleepIsRecent && todayWater == 0) {
            "Generated offline from your verified Room history (zero fabricated logs)."
        } else {
            "Grounded in your verified local Room logs for $todayIso."
        }

        return MorningBriefing(
            greeting = "Ascension Briefing for $name",
            dateIso = todayIso,
            readinessHeadline = readinessHeadline,
            trainingDirective = trainingDirective,
            fuelDirective = fuelDirective,
            hydrationTargetMl = goals.waterTargetMl,
            activeQuestTitle = activeQuests.firstOrNull { it.status == "ACTIVE" }?.title,
            guardianSafetyNote = guardianNote,
            comebackModeActive = comebackMode,
            dataHonestyNote = honestyNote
        )
    }

    fun buildSmartTrainingPrep(
        sessions: List<WorkoutSessionEntity>,
        sets: List<WorkoutSetEntity>,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity>,
        womensPrefs: WomensWellnessPreferencesEntity?
    ): SmartTrainingPrepSuggestion {
        val severe = activeDiscomfortReports.firstOrNull { it.isActive && (it.severity >= 3 || it.isClinicianRestriction) }
        val lastCompleted = sessions.filter { it.isCompleted }.maxByOrNull { it.localDate }
        val lastSessionSets = if (lastCompleted != null) sets.filter { it.sessionId == lastCompleted.id && !it.isWarmup } else emptyList()
        val avgRir = lastSessionSets.mapNotNull { it.rir }.takeIf { it.isNotEmpty() }?.average()

        val guardrail = when {
            severe != null -> "Beast Guardian active (${severe.bodyRegion}): reduce load or switch to pain-free recovery."
            womensPrefs?.pregnancySafetyMode == true -> "Pregnancy Safety Mode: avoid supine heavy strain & Valsalva maneuvers."
            else -> null
        }

        val focus = when {
            severe != null -> "Guided Recovery / Mobility Reset"
            lastCompleted == null -> "Foundational Full-Body / Technique Calibration"
            else -> "Next Scheduled Split (last: ${lastCompleted.templateTitle})"
        }

        val weightNote = when {
            severe != null -> "Hold progression until discomfort resolves."
            lastSessionSets.isEmpty() -> "Pre-fill working weights conservatively; log first set to calibrate auto-progression."
            avgRir != null && avgRir >= 2.0 -> "Last session felt controlled (avg ${"%.1f".format(avgRir)} RIR) — ready for +1 rep or +2.5 kg micro-progression."
            else -> "Match last verified working load and focus on crisp full-ROM reps."
        }

        return SmartTrainingPrepSuggestion(
            recommendedFocus = focus,
            suggestedWeightNote = weightNote,
            warmUpRequired = true,
            safetyGuardrail = guardrail
        )
    }

    fun buildSmartNutritionPrep(
        profile: UserProfileEntity,
        goals: FitnessGoalsEntity,
        personalization: UserPersonalizationProfileEntity?,
        foodLogs: List<FoodLogEntity>,
        todayIso: String
    ): SmartNutritionPrepSuggestion {
        val allergies = parseAllergies(profile, personalization)
        val safetyFlags = personalization?.safetyFlagsCsv.orEmpty().uppercase()
        val hideCalories = safetyFlags.contains("EATING_DISORDER") || safetyFlags.contains("ED_SUPPORT")

        val todayLogs = foodLogs.filter { it.localDate == todayIso }
        val loggedKcal = todayLogs.sumOf { it.kcal }.roundToInt()
        val loggedProtein = todayLogs.sumOf { it.proteinG }.roundToInt()
        val remProtein = (goals.proteinTargetG - loggedProtein).coerceAtLeast(0)
        val remKcal = if (hideCalories) null else (goals.dailyCalories - loggedKcal).coerceAtLeast(0)

        // Recommend top recent user-logged foods that do NOT match any declared allergen
        val expandedAllergenTokens = buildSet {
            allergies.forEach { raw ->
                val clean = raw.trim().lowercase()
                if (clean.length >= 3) {
                    add(clean)
                    if (clean.endsWith("s") && clean.length >= 4) add(clean.dropLast(1))
                    when {
                        clean.contains("dairy") || clean.contains("milk") || clean.contains("lactose") ->
                            addAll(listOf("milk", "paneer", "curd", "dahi", "butter", "cheese", "whey", "ghee", "yogurt", "lassi"))
                        clean.contains("peanut") ->
                            addAll(listOf("peanut", "groundnut"))
                        clean.contains("nut") ->
                            addAll(listOf("almond", "walnut", "cashew", "pistachio", "hazelnut", "pecan", "peanut"))
                        clean.contains("egg") ->
                            addAll(listOf("egg", "omelette", "omelet", "bhurji"))
                        clean.contains("gluten") || clean.contains("wheat") ->
                            addAll(listOf("wheat", "roti", "chapati", "bread", "toast", "pasta", "maida", "sooji", "semolina"))
                        clean.contains("soy") ->
                            addAll(listOf("soy", "soya", "tofu", "edamame"))
                    }
                }
            }
        }
        val frequentSafeMeals = foodLogs
            .groupBy { it.foodName.trim() }
            .entries
            .sortedByDescending { it.value.size }
            .map { it.key }
            .filter { name ->
                name.isNotBlank() && expandedAllergenTokens.none { token ->
                    name.contains(token, ignoreCase = true)
                }
            }
            .take(3)

        val headline = when {
            hideCalories -> "Nourishment Check-in · ${todayLogs.size} meals logged today"
            todayLogs.isEmpty() -> "No meals logged yet today · Scan barcode or tap Quick Repeat"
            remProtein > 25 -> "${remProtein}g protein remaining today · Try a protein-forward staple"
            else -> "Protein pacing strong (${loggedProtein}g / ${goals.proteinTargetG}g)"
        }

        return SmartNutritionPrepSuggestion(
            headline = headline,
            remainingProteinG = remProtein,
            remainingKcal = remKcal,
            allergyFilterApplied = allergies,
            quickRepeatSuggestions = frequentSafeMeals
        )
    }

    fun buildAutomaticPeriodSummary(
        periodLabel: String,
        daysWindow: Int,
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        lifecycleLogs: List<WorkoutLifecycleLogEntity>,
        xpTransactions: List<XpTransactionEntity>,
        todayIso: String
    ): AutomaticPeriodSummary {
        fun inWindow(dateIso: String): Boolean = DateUtils.daysBetweenIso(dateIso, todayIso) in 0 until daysWindow

        val winSessions = sessions.filter { it.isCompleted && inWindow(it.localDate) }
        val winPrs = prs.count { inWindow(it.localDate) }
        val winFoodByDay = foodLogs.filter { inWindow(it.localDate) }.groupBy { it.localDate }
        val winWaterByDay = waterLogs.filter { inWindow(it.localDate) }.groupBy { it.localDate }
        val winSleep = sleepLogs.filter { inWindow(it.localDate) }
        val winPrimeReset = lifecycleLogs.count { it.status == "COMPLETED" && it.phase in setOf("PRIME", "RESET", "RECOVER") && inWindow(it.localDate) }
        val winXp = xpTransactions.filter { inWindow(it.localDate) }.sumOf { it.xpAmount }

        val avgKcal = winFoodByDay.values.takeIf { it.isNotEmpty() }?.map { day -> day.sumOf { it.kcal } }?.average()?.roundToInt()
        val avgProtein = winFoodByDay.values.takeIf { it.isNotEmpty() }?.map { day -> day.sumOf { it.proteinG } }?.average()?.roundToInt()
        val avgWater = winWaterByDay.values.takeIf { it.isNotEmpty() }?.map { day -> day.sumOf { it.amountMl } }?.average()?.roundToInt() ?: 0
        val avgSleep = winSleep.takeIf { it.isNotEmpty() }?.map { it.durationHours }?.average()

        return AutomaticPeriodSummary(
            periodLabel = periodLabel,
            daysCovered = daysWindow,
            completedWorkouts = winSessions.size,
            totalTonnageKg = winSessions.sumOf { it.totalVolumeKg },
            prsAchieved = winPrs,
            avgDailyKcal = avgKcal,
            avgDailyProteinG = avgProtein,
            avgDailyWaterMl = avgWater,
            avgSleepHours = avgSleep,
            primeResetSessions = winPrimeReset,
            xpEarned = winXp
        )
    }

    /**
     * Builds a concise, privacy-respecting local context block for Beast Coach so advice is always
     * grounded in verified local Room facts and NEVER overrides Beast Guardian safety alerts.
     */
    fun buildVerifiedCoachContext(
        profile: UserProfileEntity,
        goals: FitnessGoalsEntity,
        personalization: UserPersonalizationProfileEntity?,
        womensPrefs: WomensWellnessPreferencesEntity?,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity>,
        weeklySummary: AutomaticPeriodSummary,
        activeQuests: List<RpgQuestEntity>
    ): String {
        val sb = StringBuilder()
        sb.append("Verified 7-day data: ")
        sb.append("${weeklySummary.completedWorkouts} workouts, ")
        sb.append("${weeklySummary.prsAchieved} PRs, ")
        sb.append("${weeklySummary.avgDailyWaterMl} ml avg water")
        weeklySummary.avgDailyProteinG?.let { sb.append(", ${it}g avg protein") }
        weeklySummary.avgSleepHours?.let { sb.append(", ${"%.1f".format(it)}h avg sleep") }
        sb.append(". ")

        val allergies = parseAllergies(profile, personalization)
        if (allergies.isNotEmpty()) {
            sb.append("Declared allergies (MUST EXCLUDE): ${allergies.joinToString(", ")}. ")
        }

        val activeGuardian = activeDiscomfortReports.filter { it.isActive }
        if (activeGuardian.isNotEmpty()) {
            val regions = activeGuardian.joinToString(", ") { "${it.bodyRegion} (${it.reportKind} sev ${it.severity}/5)" }
            sb.append("BEAST GUARDIAN SAFETY ACTIVE (DO NOT OVERRIDE): $regions. ")
        }

        // Strict privacy guard: never include Women's Health cycle details unless shareWithAiConsent is explicitly ON
        if (womensPrefs?.shareWithAiConsent == true) {
            if (womensPrefs.pregnancySafetyMode) sb.append("Pregnancy safety mode active. ")
            if (womensPrefs.postpartumRecoveryMode) sb.append("Postpartum recovery mode active. ")
        }

        val questTitles = activeQuests.filter { it.status == "ACTIVE" }.take(2).map { it.title }
        if (questTitles.isNotEmpty()) {
            sb.append("Active quests: ${questTitles.joinToString(", ")}.")
        }
        return sb.toString().trim()
    }

    private fun parseAllergies(
        profile: UserProfileEntity,
        personalization: UserPersonalizationProfileEntity?
    ): List<String> = buildSet {
        profile.allergies.split(",", ";", "\n").map { it.trim() }.filter { it.isNotBlank() && !it.equals("none", true) }.forEach { add(it) }
        personalization?.allergiesCsv.orEmpty().split(",", ";", "\n").map { it.trim() }.filter { it.isNotBlank() && !it.equals("none", true) }.forEach { add(it) }
    }.toList()
}
