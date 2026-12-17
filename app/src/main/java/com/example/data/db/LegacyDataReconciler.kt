package com.example.data.db

import com.example.core.ExerciseTrackingTypes
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedNutritionEngine

/**
 * Non-destructive, idempotent legacy Room record reconciler (Phase 5.9.1).
 *
 * Updates ONLY unmodified legacy pre-5.9 seeded default strings (identified by stable keys
 * and exact legacy wording) so upgrading users never retain stale owner-specific defaults
 * ("110g/150g", "Office Box", "indoor corporate workers", "Protein King") while ANY
 * user-customized title, note, unlock date, XP ledger entry, or historical log is preserved
 * untouched.
 */
object LegacyDataReconciler {

    data class ReconciliationReport(
        val habitsUpdated: Int = 0,
        val mealTemplatesUpdated: Int = 0,
        val supplementsUpdated: Int = 0,
        val appliancesUpdated: Int = 0,
        val achievementsUpdated: Int = 0,
        val exercisesUpdated: Int = 0
    ) {
        val totalUpdated: Int
            get() = habitsUpdated + mealTemplatesUpdated + supplementsUpdated + appliancesUpdated + achievementsUpdated + exercisesUpdated
    }

    data class HistoricalReviewAudit(
        val isOutdatedOrUnsafe: Boolean,
        val blocksPlanAcceptance: Boolean,
        val reasons: List<String>
    )

    private val legacyHabitTitles: Map<String, Set<String>> = mapOf(
        "protein_floor" to setOf(
            "Hit Practical Protein Target (≥110g/150g)",
            "Hit Practical Protein Floor (110g+)",
            "Hit Practical Protein Floor (≥110g)"
        )
    )

    private val legacyMealTemplateUpdates: Map<String, Triple<Set<String>, String, String>> = mapOf(
        "tpl_breakfast_eggs_milk" to Triple(
            setOf("before 8 AM office departure", "Fast protein breakfast before 8 AM office departure."),
            "Power Breakfast — Eggs + Milk + Banana",
            "Fast high-protein breakfast ready in under 10 minutes."
        ),
        "tpl_office_soya_rice" to Triple(
            setOf("Office Box — Soya Chunks + Rice + Salad", "Carry in leak-proof box; reheat at office microwave."),
            "Packed Box — Soya Chunks + Rice + Salad",
            "Carry in leak-proof box; reheat thoroughly before eating."
        ),
        "tpl_office_chana_curd" to Triple(
            setOf("Office Box — Kala Chana + Curd + Roti", "Zero-cost family staple office meal."),
            "Packed Box — Kala Chana + Curd + Roti",
            "Budget-friendly whole-food staple meal."
        ),
        "tpl_emergency_nocook" to Triple(
            setOf("Emergency 5-Min No-Cook Protein Box", "Zero cooking fallback when exhausted or stuck in overtime."),
            "Quick 5-Min No-Cook Protein Box",
            "Fast no-cook fallback on high-stress or low-time days."
        )
    )

    private val legacyAchievementUpdates: Map<String, Pair<Set<String>, String>> = mapOf(
        "ach_protein_7" to (setOf("Protein King") to "Protein Champion")
    )

    /**
     * Reconciles unmodified legacy seeded rows idempotently. Safe to invoke on every app launch.
     */
    suspend fun reconcileLegacyDefaultsIfNeeded(dao: BeastDao): ReconciliationReport {
        var habitsUpdated = 0
        var mealTemplatesUpdated = 0
        var supplementsUpdated = 0
        var appliancesUpdated = 0
        var achievementsUpdated = 0

        // 1. Habit definitions (preserve sortOrder, iconName, isActive; update exact legacy title only)
        val habits = dao.getHabitDefinitionsOnce()
        for (h in habits) {
            val legacyTitles = legacyHabitTitles[h.key] ?: continue
            if (h.title in legacyTitles) {
                dao.upsertHabitDefinition(h.copy(title = "Hit Daily Practical Protein Floor"))
                habitsUpdated++
            }
        }

        // 2. Meal templates (preserve user edits; update exact legacy office-departure strings only)
        val templates = dao.getMealTemplatesOnce()
        for (t in templates) {
            val spec = legacyMealTemplateUpdates[t.id] ?: continue
            val (legacyMatches, cleanName, cleanNotes) = spec
            val nameIsLegacy = t.name in legacyMatches
            val notesIsLegacy = t.notes in legacyMatches || legacyMatches.any { t.notes.equals(it, ignoreCase = true) }
            if (nameIsLegacy || notesIsLegacy) {
                dao.upsertMealTemplate(
                    t.copy(
                        name = if (nameIsLegacy) cleanName else t.name,
                        notes = if (notesIsLegacy) cleanNotes else t.notes
                    )
                )
                mealTemplatesUpdated++
            }
        }

        // 3. Supplements (preserve servings, price, purchaseDate, isActive; clean exact legacy owner notes only)
        val supplements = dao.getSupplementsOnce()
        for (s in supplements) {
            val updatedNotes = when {
                s.notes == "Optional convenience ONLY if food protein (soya/eggs/dal/curd) falls short." ->
                    "Optional convenience ONLY if whole-food protein falls short; verify dairy compatibility."
                s.notes == "Test blood levels & follow clinician dosing; common deficiency in indoor corporate workers." ||
                    s.notes == "Test blood levels & follow clinician dosing; common in indoor corporate workers." ->
                    "Test blood levels & follow clinician dosing; commonly low when sunlight exposure is limited."
                else -> null
            }
            if (updatedNotes != null) {
                dao.upsertSupplement(s.copy(notes = updatedNotes))
                supplementsUpdated++
            }
        }

        // 4. Kitchen appliances (preserve isOwned; clean exact legacy office wording only)
        val appliances = dao.getKitchenAppliancesOnce()
        for (app in appliances) {
            val updatedTip = when (app.usageTip) {
                "Boils 6–7 eggs effortlessly while getting ready for office." ->
                    "Boils 6–7 eggs hands-free for fast batch breakfast prep."
                "Pack 45–60g dry soya + rice + salad for office lunch." ->
                    "Pack batch-cooked legumes/grains + vegetables for portable meals."
                "Reheat office meals safely & steam veggies in 3 min." ->
                    "Reheat packed meals safely & steam vegetables in 3 min."
                else -> null
            }
            if (updatedTip != null) {
                dao.upsertKitchenAppliance(app.copy(usageTip = updatedTip))
                appliancesUpdated++
            }
        }

        // 5. Achievements (preserve isUnlocked, unlockedDate, currentProgress, xpReward; neutralize exact legacy title)
        val achievements = dao.getAchievementsOnce()
        for (ach in achievements) {
            val spec = legacyAchievementUpdates[ach.key] ?: continue
            val (legacyTitles, cleanTitle) = spec
            if (ach.title in legacyTitles) {
                dao.upsertAchievement(ach.copy(title = cleanTitle))
                achievementsUpdated++
            }
        }

        // 6. Exercise Library (populate trackingType, defaultDurationSec, isUnilateral cleanly if unset)
        var exercisesUpdated = 0
        val exercises = dao.getExercisesOnce()
        for (ex in exercises) {
            if (ex.trackingType.isBlank()) {
                val resolvedType = ExerciseTrackingTypes.resolveForExercise(ex)
                val defaultDur = ex.defaultDurationSec ?: ExerciseTrackingTypes.defaultDurationFor(ex.id, resolvedType)
                val unilateral = ex.isUnilateral || ExerciseTrackingTypes.defaultUnilateralFor(ex.id, resolvedType)
                dao.upsertExercise(
                    ex.copy(
                        trackingType = resolvedType.key,
                        defaultDurationSec = defaultDur,
                        isUnilateral = unilateral
                    )
                )
                exercisesUpdated++
            }
        }

        return ReconciliationReport(
            habitsUpdated = habitsUpdated,
            mealTemplatesUpdated = mealTemplatesUpdated,
            supplementsUpdated = supplementsUpdated,
            appliancesUpdated = appliancesUpdated,
            achievementsUpdated = achievementsUpdated,
            exercisesUpdated = exercisesUpdated
        )
    }

    /**
     * Audits historical [WeeklyReviewEntity] records against the user's current safety guardrails,
     * dietary preference, and allergies without deleting or rewriting historical logs.
     * Outdated or unsafe legacy reviews are flagged and blocked from "Accept Plan" activation.
     */
    fun auditHistoricalWeeklyReview(
        review: WeeklyReviewEntity,
        ageYears: Int?,
        activeSafetyFlagsCsv: String,
        dietaryPreference: String,
        allergiesCsv: String
    ): HistoricalReviewAudit {
        val reasons = mutableListOf<String>()
        val combinedText = "${review.wentWell} ${review.bottleneck} ${review.prioritiesText}".lowercase()
        val safety = PersonalizationEngine.evaluateSafetyGuardrails(
            ageYears = ageYears,
            safetyFlags = PersonalizationEngine.parseCsvSet(activeSafetyFlagsCsv)
        )

        val suggestsCalorieDeficit = listOf(
            "trimming 100", "trim 100", "-100 kcal", "calorie deficit",
            "cut calories", "lose weight", "fat loss deficit"
        ).any { it in combinedText }

        var blockAcceptance = false
        if (safety.blocksAutoCaloriePrescription && suggestsCalorieDeficit) {
            reasons.add("Contains historical calorie-deficit guidance that is blocked under your active clinical safety mode.")
            blockAcceptance = true
        }

        // Check if historical priorities suggest foods conflicting with current diet/allergies
        val foodCompat = PersonalizedNutritionEngine.evaluateTextCompatibility(
            text = review.prioritiesText,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = true
        )
        if (!foodCompat.isCompatible) {
            reasons.add("Historical meal suggestions conflict with your current diet/allergies (${foodCompat.summary}).")
            blockAcceptance = true
        }

        // Legacy hardcoded schedule/owner wording detection (flag as historical/outdated)
        if ("office snack" in combinedText || "110g/150g" in combinedText) {
            reasons.add("Generated with earlier template wording before your current personalization settings.")
        }

        return HistoricalReviewAudit(
            isOutdatedOrUnsafe = reasons.isNotEmpty(),
            blocksPlanAcceptance = blockAcceptance,
            reasons = reasons
        )
    }
}
