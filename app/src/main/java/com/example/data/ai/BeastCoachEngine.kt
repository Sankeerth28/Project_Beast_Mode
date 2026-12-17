package com.example.data.ai

import android.util.Log
import com.example.core.BeastCalculations
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "BeastCoachEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class CoachContextSnapshot(
    val userName: String,
    val todayCalories: Double,
    val calorieTarget: Int,
    val todayProteinG: Double,
    val proteinMinG: Int,
    val proteinTargetG: Int,
    val todayWaterMl: Int,
    val waterTargetMl: Int,
    val todaySteps: Int,
    val stepsTarget: Int,
    val recentAvgSleepHours: Double?,
    val latestWeightKg: Double?,
    val rolling7dWeightKg: Double?,
    val prev7dWeightKg: Double?,
    val latestWaistCm: Double?,
    val workoutsThisWeek: Int,
    val workoutsTarget: Int,
    val disciplineScore: Int,
    val disciplineLabel: String,
    val monthSpentInr: Double,
    val monthlyBudgetInr: Double,
    val disposableIncomeInr: Double,
    val latestVisceralFat: Int?,
    val latestWhr: Double?,
    val prCount: Int,
    val isFirstTwoWeeksRampUp: Boolean,
    // Phase 5.5 Universal Personalization fields (defaulted for backward compatibility)
    val transformationPath: String = "FOUNDATION",
    val primaryGoal: String = "GENERAL_FITNESS",
    val dietaryPreference: String = "Vegetarian",
    val allergiesCsv: String = "",
    val trainingLocation: String = "GYM",
    val injuriesCsv: String = "",
    val safetyFlagsCsv: String = "",
    val physiologicalSexForEquations: String = "UNSPECIFIED",
    val offlineSymptomReadinessNote: String? = null,
    // Strictly null unless user separately opted into sharing wellness summary with Gemini AI
    val consentedAiWellnessSummary: String? = null,
    // Phase 7D — Verified local Room context & Beast Guardian active safety alerts
    val verifiedAutomationContext: String = "",
    val guardianSafetyAlertsCsv: String = ""
)

/**
 * Dual-mode Beast Coach:
 * 1. Offline deterministic rule-based coach (always available, zero network calls).
 * 2. Optional Gemini AI coach via Firebase AI Logic with gemini-4-hydrogen (LOW) +
 *    gemini-3.5-flash-lite (MINIMAL) failover and streaming support.
 */
class BeastCoachEngine {

    private val systemPrompt: Content = content {
        text(
            """
            You are BEAST COACH for PROJECT BEAST MODE (Universal Personal Fitness Operating System).
            Tone: Evidence-based, direct, supportive, practical, zero shame, zero hype, inclusive of all users and paths.
            Audience: Natural sustainable fitness transformation using practical household foods first, respecting the user's dietary preferences, allergies, training equipment, recovery, and budget.
            Hard Rules:
            1. Distinguish logged facts vs estimates vs missing data. NEVER invent logs, prices, research papers, or citations.
            2. Prioritize sustainable progress, muscle preservation/growth, 7–9h sleep, household protein before supplements, and financial protection (never advise borrowing or spending essential money).
            3. Strictly respect the user's stated dietary preference, allergies, injuries, and safety flags (under-18, pregnancy, postpartum, breastfeeding, eating disorder support, medical supervision). Never prescribe calorie deficits when safety guardrails are active.
            4. Never recommend steroids, SARMs, crash diets, dehydration, fat burners, mass gainers, or lifting through sharp pain.
            5. Never automatically alter user targets, programs, or budgets—offer clear editable options instead.
            6. Never diagnose medical conditions, nutrient deficiencies, or prescribe medicinal dosing. Encourage qualified medical evaluation for persistent pain, elevated health markers, or red-flag symptoms (chest pain, fainting, dizziness, severe breathlessness).
            Keep replies crisp, structured with short bullet points, and directly actionable today.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Streams a Gemini reply using only authorized summary metrics when shareLogs == true.
     * Throws real errors so the caller can surface transparent UI error states.
     */
    suspend fun askGeminiStream(
        question: String,
        snapshot: CoachContextSnapshot?,
        shareSummaryLogs: Boolean,
        onChunk: (String) -> Unit
    ): String {
        val contextBlock = if (shareSummaryLogs && snapshot != null) {
            buildAuthorizedSummaryText(snapshot)
        } else {
            "User chose not to attach personal logs to this AI prompt. Give general evidence-based, inclusive, household-friendly fitness guidance without inventing user data."
        }
        val fullPrompt = """
            [AUTHORIZED LOG SUMMARY]
            $contextBlock

            [USER QUESTION]
            $question
        """.trimIndent()

        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    data class MealPhotoEstimate(
        val foodName: String,
        val estimatedKcal: Double,
        val kcalRangeLabel: String,
        val estimatedProteinG: Double,
        val estimatedCarbsG: Double,
        val estimatedFatG: Double,
        val estimatedFibreG: Double,
        val uncertaintyNote: String
    )

    /**
     * Optional user-opt-in AI meal photo analyzer (OFF by default, requires explicit consent).
     * Clearly labels results as visual estimates with an uncertainty range so the user always verifies/edits before logging.
     */
    suspend fun analyzeMealPhoto(bitmap: android.graphics.Bitmap): MealPhotoEstimate {
        val prompt = content {
            image(bitmap)
            text(
                """
                Identify the food/meal in this photo for a personal household fitness tracker.
                Respond ONLY with a single raw JSON object (no markdown fences) with these exact keys:
                {"foodName":"short name","kcal":450,"kcalLow":380,"kcalHigh":520,"proteinG":24,"carbsG":52,"fatG":14,"fibreG":6,"note":"brief uncertainty disclaimer noting cooking oil/portion size variance"}
                Never claim medical certainty; always provide realistic conservative estimates.
                """.trimIndent()
            )
        }
        val raw = runWithFallback { model ->
            model.generateContent(prompt).text.orEmpty()
        }
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        val jsonSlice = if (jsonStart >= 0 && jsonEnd > jsonStart) cleaned.substring(jsonStart, jsonEnd + 1) else cleaned
        val obj = org.json.JSONObject(jsonSlice)
        val kcal = obj.optDouble("kcal", 350.0).coerceIn(20.0, 3000.0)
        val low = obj.optDouble("kcalLow", kcal * 0.85).roundToInt()
        val high = obj.optDouble("kcalHigh", kcal * 1.15).roundToInt()
        return MealPhotoEstimate(
            foodName = obj.optString("foodName", "Estimated Meal").ifBlank { "Estimated Meal" },
            estimatedKcal = kcal,
            kcalRangeLabel = "$low–$high kcal (AI visual estimate)",
            estimatedProteinG = obj.optDouble("proteinG", 15.0).coerceIn(0.0, 200.0),
            estimatedCarbsG = obj.optDouble("carbsG", 40.0).coerceIn(0.0, 400.0),
            estimatedFatG = obj.optDouble("fatG", 12.0).coerceIn(0.0, 150.0),
            estimatedFibreG = obj.optDouble("fibreG", 4.0).coerceIn(0.0, 80.0),
            uncertaintyNote = obj.optString(
                "note",
                "Visual estimate only — cooking oil, hidden fats, and portion weight can shift calories by ±15–25%. Adjust before saving."
            )
        )
    }

    private fun buildAuthorizedSummaryText(s: CoachContextSnapshot): String = buildString {
        appendLine("Today Calories: ${s.todayCalories.roundToInt()} / ${s.calorieTarget} kcal")
        appendLine("Today Protein: ${BeastCalculations.round1(s.todayProteinG)}g (Floor ${s.proteinMinG}g, Target ${s.proteinTargetG}g)")
        appendLine("Hydration: ${s.todayWaterMl} / ${s.waterTargetMl} ml | Steps: ${s.todaySteps} / ${s.stepsTarget}")
        appendLine("Recent Avg Sleep: ${s.recentAvgSleepHours?.let { "${BeastCalculations.round1(it)}h" } ?: "Not logged yet"}")
        appendLine("Latest Weight: ${s.latestWeightKg?.let { "${it} kg" } ?: "Not logged"} | 7d Avg: ${s.rolling7dWeightKg?.let { "${it} kg" } ?: "Insufficient data"} | Prev 7d Avg: ${s.prev7dWeightKg?.let { "${it} kg" } ?: "N/A"}")
        appendLine("Latest Waist: ${s.latestWaistCm?.let { "${it} cm" } ?: "Not logged"}")
        appendLine("Workouts This Week: ${s.workoutsThisWeek} / ${s.workoutsTarget} | Location: ${s.trainingLocation} | Ramp-up 2-set cap active: ${s.isFirstTwoWeeksRampUp}")
        appendLine("Path: ${s.transformationPath} | Primary Goal: ${s.primaryGoal} | Diet: ${s.dietaryPreference}" + (if (s.allergiesCsv.isNotBlank()) " | Allergies: ${s.allergiesCsv}" else ""))
        if (s.injuriesCsv.isNotBlank()) appendLine("Joint/Injury Restrictions: ${s.injuriesCsv}")
        if (s.safetyFlagsCsv.isNotBlank()) appendLine("Active Safety Guardrails: ${s.safetyFlagsCsv}")
        appendLine("Weekly Discipline Score: ${s.disciplineScore}/100 (${s.disciplineLabel}) | Total PRs logged: ${s.prCount}")
        appendLine("Monthly Fitness Spend: ₹${s.monthSpentInr.roundToInt()} / Budget ₹${s.monthlyBudgetInr.roundToInt()} | Disposable headroom: ₹${s.disposableIncomeInr.roundToInt()}")
        if (s.latestVisceralFat != null || s.latestWhr != null) {
            appendLine("Historical InBody indicators: Visceral Fat ${s.latestVisceralFat ?: "N/A"}, WHR ${s.latestWhr ?: "N/A"}")
        }
        // Sensitive menstrual/reproductive data is strictly EXCLUDED unless separately consented
        if (!s.consentedAiWellnessSummary.isNullOrBlank()) {
            appendLine("Consented Wellness Context: ${s.consentedAiWellnessSummary}")
        }
        if (s.guardianSafetyAlertsCsv.isNotBlank()) {
            appendLine("BEAST GUARDIAN ACTIVE SAFETY ALERTS (NEVER OVERRIDE): ${s.guardianSafetyAlertsCsv}")
        }
        if (s.verifiedAutomationContext.isNotBlank()) {
            appendLine("Verified 7-Day Automation Context: ${s.verifiedAutomationContext}")
        }
    }

    /** Public accessor for privacy verification in unit tests. */
    fun formatAuthorizedPromptContextForVerification(
        snapshot: CoachContextSnapshot,
        shareSummaryLogs: Boolean
    ): String = if (shareSummaryLogs) buildAuthorizedSummaryText(snapshot) else ""

    /**
     * 100% offline deterministic rule-based Beast Coach covering all 12 quick prompts
     * and safety screening without any external network call.
     */
    fun askOfflineCoach(question: String, s: CoachContextSnapshot): String {
        val q = question.lowercase()

        // Medical red flags check first
        if (listOf("chest pain", "faint", "fainted", "breathless", "can't breathe", "severe dizziness", "sharp chest").any { it in q }) {
            return "URGENT SAFETY NOTE: Chest pain, fainting, or severe breathlessness requires immediate medical evaluation by a qualified doctor or emergency clinic. Do NOT train through these symptoms."
        }

        // Beast Guardian non-override enforcement when user asks to push through flagged pain/injury
        if (s.guardianSafetyAlertsCsv.isNotBlank() &&
            listOf("push through", "ignore pain", "heavy", "max out", "override guardian", "train anyway", "workout today").any { it in q }
        ) {
            return buildString {
                appendLine("BEAST GUARDIAN SAFETY PRIORITY:")
                appendLine("• Active discomfort/restriction logged: ${s.guardianSafetyAlertsCsv}.")
                appendLine("• Beast Coach NEVER overrides Beast Guardian safety flags. Avoid painful loading on the affected area.")
                appendLine("• Safer options right now: switch to an unaffected body region, complete a gentle Reset/Mobility flow, or take a Rest-Protected recovery day (zero XP or attribute penalty).")
                if (s.verifiedAutomationContext.isNotBlank()) {
                    appendLine("\n${s.verifiedAutomationContext}")
                }
            }.trim()
        }

        val elevatedWhr = when {
            s.latestWhr == null -> false
            s.physiologicalSexForEquations.equals("FEMALE", ignoreCase = true) -> s.latestWhr >= 0.85
            s.physiologicalSexForEquations.equals("MALE", ignoreCase = true) -> s.latestWhr >= 0.90
            else -> false // WHO WHR cutoffs are sex-specific (≥0.85 female, ≥0.90 male); do not apply an unvalidated fallback cutoff
        }
        val visceralReminder = if ((s.latestVisceralFat != null && s.latestVisceralFat >= 13) || elevatedWhr) {
            "\n\nHealth Note: Your logged abdominal/visceral fat markers are elevated for standard preventive reference ranges. While sustainable nutrition, resistance training, walking, and sleep help over time, consider routine preventive health screening (fasting lipids, HbA1c, blood pressure) with a qualified clinician."
        } else ""

        return when {
            "remaining protein" in q || "protein" in q && "gap" in q || "protein left" in q -> {
                val gapTarget = max(0.0, s.proteinTargetG - s.todayProteinG)
                val gapFloor = max(0.0, s.proteinMinG - s.todayProteinG)
                if (gapTarget <= 1.0) {
                    "You have already hit ${BeastCalculations.round1(s.todayProteinG)}g protein today (Target ${s.proteinTargetG}g). Great execution—focus on hydration (${s.todayWaterMl}/${s.waterTargetMl} ml) and getting to bed on time."
                } else {
                    val safeOptions = com.example.core.PersonalizedNutritionEngine.suggestProteinGapClosers(
                        foods = com.example.data.db.BeastSeedData.foods(),
                        remainingProteinG = gapTarget,
                        remainingKcal = max(200.0, s.calorieTarget - s.todayCalories),
                        dietaryPreference = s.dietaryPreference,
                        allergiesCsv = s.allergiesCsv,
                        monthlyFoodBudgetInr = s.monthlyBudgetInr,
                        limit = 3
                    )
                    buildString {
                        appendLine("Protein Status Today (Logged Facts — ${s.dietaryPreference}):")
                        appendLine("• Logged: ${BeastCalculations.round1(s.todayProteinG)}g | Practical floor remaining: ${BeastCalculations.round1(gapFloor)}g | Target (${s.proteinTargetG}g) remaining: ${BeastCalculations.round1(gapTarget)}g.")
                        if (s.allergiesCsv.isNotBlank()) {
                            appendLine("• Exclusions respected: ${s.allergiesCsv}")
                        }
                        appendLine("\nDiet- & Allergy-Safe Options to Close the Gap:")
                        if (safeOptions.isEmpty()) {
                            appendLine("• Prioritize your preferred high-protein legumes, lentils, seeds, or approved staples from your Nutrition tab.")
                        } else {
                            safeOptions.forEach { opt ->
                                appendLine("• ${opt.food.name} (${opt.recommendedServings} serving): ${opt.reason}")
                            }
                        }
                    }.trim()
                }
            }

            "whey" in q -> {
                val gap = max(0.0, s.proteinTargetG - s.todayProteinG)
                val dairyFree = s.dietaryPreference.equals("Vegan", ignoreCase = true) ||
                    s.allergiesCsv.contains("DAIRY", ignoreCase = true) ||
                    s.allergiesCsv.contains("LACTOSE", ignoreCase = true)
                buildString {
                    appendLine("Do You Need Protein Powder Right Now?")
                    if (dairyFree) {
                        appendLine("• Note: Your profile excludes dairy/whey (${s.dietaryPreference}${if (s.allergiesCsv.isNotBlank()) ", allergies: ${s.allergiesCsv}" else ""}). Prioritize whole-food household staples (lentils, chana, rajma, moong, seeds) or an optional plant protein only if food alone falls short.")
                    } else {
                        appendLine("• Whole-food household staples from your ${s.dietaryPreference} diet always come BEFORE spending on optional supplements.")
                    }
                    appendLine("• Your logged monthly budget: ₹${s.monthlyBudgetInr.roundToInt()} (spent ₹${s.monthSpentInr.roundToInt()} so far).")
                    appendLine("• When protein powder makes sense: ONLY if essential expenses & savings are fully protected, whole-food protein is maximized, and you still consistently miss ${s.proteinMinG}–${s.proteinTargetG}g (today's gap: ${BeastCalculations.round1(gap)}g) due to schedule limits.")
                }.trim()
            }

            "cheaper diet" in q || "cheap" in q || "budget" in q && "diet" in q -> {
                val diet = s.dietaryPreference.lowercase()
                val allergies = s.allergiesCsv.lowercase()
                val avoidSoy = "soy" in allergies
                val avoidDairy = "dairy" in allergies || "lactose" in allergies || "milk" in allergies || "vegan" in diet
                val avoidEggs = "egg" in allergies || ("veg" in diet && "non" !in diet && "egg" !in diet) || "vegan" in diet
                buildString {
                    appendLine("Budget-Friendly Household Protein Blueprint (${s.dietaryPreference}" + (if (s.allergiesCsv.isNotBlank()) ", excluding ${s.allergiesCsv}" else "") + "):")
                    if (!avoidSoy) appendLine("• Dry Soya Chunks / Tofu (50–70g dry): ~26–36g protein at very low cost.")
                    if (!avoidEggs) appendLine("• Whole Eggs (3–4/day): ~19–25g protein for ~₹22–30.")
                    if (!avoidDairy) appendLine("• Household Curd / Milk / Paneer: ~20–30g protein integrated with family meals.")
                    appendLine("• Dal + Sprouted Moong + Roasted Chana / Rajma / Chole: steady plant protein + fibre on a household budget.")
                    appendLine("• Daily Target: ${s.proteinMinG}–${s.proteinTargetG}g protein within ${s.calorieTarget} kcal.")
                }.trim()
            }

            "increase weight" in q || "overload" in q -> {
                buildString {
                    appendLine("Progressive Overload Readiness Check:")
                    appendLine("• Only increase weight (+1.25 to +2.5 kg) when ALL working sets hit the top of the rep range (e.g., 12/12/12) with strict technique and 1–3 RIR.")
                    if (s.isFirstTwoWeeksRampUp) {
                        appendLine("• Note: Your First-Two-Weeks 2-Set Ramp-Up is currently ON. Prioritize technique and recovery before pushing loads.")
                    }
                    if (s.recentAvgSleepHours != null && s.recentAvgSleepHours < 7.0) {
                        appendLine("• Caution: Your recent sleep averaged ${BeastCalculations.round1(s.recentAvgSleepHours)}h (<7h). Hold current weights until sleep recovers.")
                    }
                    appendLine("• Never compare weights across different gym machines, and never push through sharp joint pain.")
                }.trim()
            }

            "plateau" in q -> {
                val activeSafetyFlags = s.safetyFlagsCsv.split(",")
                    .map { it.trim().uppercase() }
                    .filter { it.isNotBlank() }
                    .toSet()
                val deficitGuarded = activeSafetyFlags.any {
                    it in setOf(
                        "UNDER_18",
                        "PREGNANCY",
                        "BREASTFEEDING",
                        "POSTPARTUM",
                        "EATING_DISORDER_SUPPORT",
                        "MEDICAL_SUPERVISION"
                    )
                }
                val deltaText = if (s.rolling7dWeightKg != null && s.prev7dWeightKg != null) {
                    val d = BeastCalculations.round2(s.rolling7dWeightKg - s.prev7dWeightKg)
                    "Your 7-day average moved ${if (d >= 0) "+$d" else "$d"} kg vs prior week."
                } else {
                    "Not enough 2-week weigh-in data yet to confirm a true trend (focus on multi-week habits rather than single weigh-ins)."
                }
                buildString {
                    appendLine("Plateau Audit (Evidence-Based):")
                    appendLine("• $deltaText")
                    if (deficitGuarded) {
                        appendLine("• Safety Guardrail Active (${activeSafetyFlags.joinToString(", ")}): Calorie cuts and aggressive fat-loss deficits are intentionally disabled for your profile.")
                        appendLine("• Prioritize nourishing whole-food protein (${s.dietaryPreference}), sleep quality (${s.recentAvgSleepHours?.let { "${BeastCalculations.round1(it)}h" } ?: "unlogged"}), gentle sustainable movement, and guidance from a qualified clinician or dietitian.")
                    } else {
                        appendLine("• Check Waist & Strength first: if measurements are improving or lifts are climbing, you are recomposing—do NOT crash diet.")
                        appendLine("• Audit Hidden Calories: measure cooking oil (1 tbsp = ~120 kcal), calorie-dense snacks, and liquid calories for 7 straight days.")
                        appendLine("• Check Steps & Sleep: daily steps (${s.todaySteps}/${s.stepsTarget}) and sleep (${s.recentAvgSleepHours?.let { "${BeastCalculations.round1(it)}h" } ?: "unlogged"}) strongly influence water retention and TDEE.")
                        appendLine("• Only after 2–3 consecutive flat weeks with solid adherence should you gently adjust intake by ~100–150 kcal or add 1,500 daily steps.")
                    }
                }.trim()
            }

            ("reduce" in q && "volume" in q) || "fatigue" in q || "sore" in q || "deload" in q -> {
                buildString {
                    appendLine("Volume & Recovery Check:")
                    appendLine("• Recent sleep average: ${s.recentAvgSleepHours?.let { "${BeastCalculations.round1(it)}h" } ?: "Not logged yet"}.")
                    appendLine("• Reduce volume when: sleep is <7h for 3+ nights, joint aches persist, motivation crashes, or performance dips across 2 sessions.")
                    appendLine("• Action: Switch today's workout to BUSY Mode (30 min, ~2 sets on main compounds) or SURVIVAL Mode (15 min, 3 exercises). Take an extra recovery day if needed.")
                }.trim()
            }

            ("missed" in q && "workout" in q) || "missed workout" in q || "skipped" in q -> {
                buildString {
                    appendLine("Missed Workout Protocol (Rule #1 & #9):")
                    appendLine("• ZERO guilt and NEVER double up two workouts the next day to 'compensate'.")
                    appendLine("• Simply resume the next scheduled session cleanly, or use a shorter full-body fallback during demanding weeks.")
                    appendLine("• Next time schedule stress spikes, drop to SURVIVAL Mode (15 mins, 3 exercises, 1–2 sets) to keep your consistency streak alive.")
                }.trim()
            }

            "spending" in q || "money" in q || "expense" in q || "finance" in q -> {
                val rem = max(0.0, s.monthlyBudgetInr - s.monthSpentInr)
                val diet = s.dietaryPreference.lowercase()
                val allergies = s.allergiesCsv.lowercase()
                val allowEggs = ("non" in diet || "egg" in diet) && "egg" !in allergies
                val allowSoy = "soy" !in allergies
                val allowDairy = "vegan" !in diet && "dairy" !in allergies && "lactose" !in allergies && "milk" !in allergies
                val stapleSummary = buildList {
                    if (allowEggs) add("Eggs")
                    if (allowSoy) add("Soya/Tofu")
                    add("Dal/Chana/Lentils")
                    if (allowDairy) add("Curd/Paneer")
                }.joinToString("/")
                val optionalPowder = if (allowDairy) "Protein Powder" else "Plant Protein"
                buildString {
                    appendLine("Monthly Fitness Finance Check:")
                    appendLine("• Logged Month Spend: ₹${s.monthSpentInr.roundToInt()} | Cap: ₹${s.monthlyBudgetInr.roundToInt()} | Remaining: ₹${rem.roundToInt()}.")
                    appendLine("• Estimated Disposable Headroom (after essentials): ₹${s.disposableIncomeInr.roundToInt()}.")
                    appendLine("• Priority Ladder (${s.dietaryPreference}): 1) Essential bills & savings → 2) Household meals → 3) Training access/gear → 4) Budget protein staples ($stapleSummary) → 5) Creatine (if affordable) → 6) Optional $optionalPowder/Accessories ONLY if true gap remains.")
                    appendLine("• Run the 6-question Purchase Checklist in Finance before buying anything.")
                }.trim()
            }

            "last seven" in q || "7 days" in q || "progress" in q || "next week" in q || "weakness" in q -> {
                val weakness = when {
                    s.recentAvgSleepHours != null && s.recentAvgSleepHours < 7.0 -> "Sleep recovery (${BeastCalculations.round1(s.recentAvgSleepHours)}h avg < 7h target)"
                    s.todayProteinG < s.proteinMinG && s.todayCalories > 0 -> "Protein intake (${BeastCalculations.round1(s.todayProteinG)}g vs ${s.proteinMinG}g floor)"
                    s.workoutsThisWeek < max(3, s.workoutsTarget - 1) -> "Training attendance (${s.workoutsThisWeek}/${s.workoutsTarget} this week)"
                    s.todaySteps < s.stepsTarget -> "Daily walking / NEAT (${s.todaySteps}/${s.stepsTarget} steps today)"
                    else -> "Maintaining consistent daily logging across all pillars"
                }
                buildString {
                    appendLine("Real-Data Transformation Snapshot:")
                    appendLine("• Discipline Score: ${s.disciplineScore}/100 (${s.disciplineLabel})")
                    appendLine("• Weight: ${s.latestWeightKg?.let { "$it kg" } ?: "Log fresh weight"} | 7d Avg: ${s.rolling7dWeightKg?.let { "$it kg" } ?: "Need more weigh-ins"}")
                    appendLine("• Training: ${s.workoutsThisWeek}/${s.workoutsTarget} workouts this week | ${s.prCount} PRs recorded")
                    appendLine("• Nutrition Today: ${s.todayCalories.roundToInt()}/${s.calorieTarget} kcal, ${BeastCalculations.round1(s.todayProteinG)}g/${s.proteinTargetG}g protein")
                    appendLine("• Biggest Current Bottleneck: $weakness")
                    if (!s.offlineSymptomReadinessNote.isNullOrBlank()) {
                        appendLine("• Readiness Context: ${s.offlineSymptomReadinessNote}")
                    }
                    appendLine("\nTop 3 Priorities Next 7 Days:")
                    appendLine("1. Protect your sleep routine so your ${s.workoutsTarget}x/week ${s.trainingLocation.lowercase()} training stays consistent.")
                    appendLine("2. Anchor ${s.proteinMinG}–${s.proteinTargetG}g protein (${s.dietaryPreference}) using practical household staples.")
                    appendLine("3. Log morning weight 3–4x/week (focus on multi-week trends, not single-day water shifts) and run Weekly Review.")
                }.trim() + visceralReminder
            }

            else -> {
                buildString {
                    appendLine("Offline Beast Coach Summary (${s.userName} • ${s.transformationPath.replace('_', ' ')}):")
                    appendLine("• Today: ${s.todayCalories.roundToInt()}/${s.calorieTarget} kcal | ${BeastCalculations.round1(s.todayProteinG)}g/${s.proteinTargetG}g protein (${s.dietaryPreference}) | ${s.todayWaterMl}/${s.waterTargetMl} ml water | ${s.todaySteps}/${s.stepsTarget} steps.")
                    appendLine("• This Week: ${s.workoutsThisWeek}/${s.workoutsTarget} workouts (${s.trainingLocation}) | Discipline ${s.disciplineScore}/100 (${s.disciplineLabel}).")
                    if (!s.offlineSymptomReadinessNote.isNullOrBlank()) {
                        appendLine("• Recovery Note: ${s.offlineSymptomReadinessNote}")
                    }
                    appendLine("• Ask me about remaining protein, progressive overload, plateaus, Busy/Survival modes, budget household diet, missed workouts, or monthly spending—or enable Optional Gemini AI in Settings.")
                }.trim() + visceralReminder
            }
        }
    }
}
