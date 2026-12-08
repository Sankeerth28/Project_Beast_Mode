package com.example.core

import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Deterministic, offline, privacy-first Goddess Health & Performance Engine (Phase 5.5C).
 *
 * Non-negotiable medical & privacy principles:
 * - Opt-in ONLY (default OFF; never auto-enabled from gender identity).
 * - Cycle predictions are estimates only — NEVER for contraception, fertility planning, or medical diagnosis.
 * - Adaptive training recommendations are STRICTLY symptom-driven, never auto-restricting workouts
 *   solely because of a predicted cycle phase.
 * - Never diagnoses deficiencies, never prescribes medicinal dosing, never claims medical treatment.
 * - Explains water/cycle weight fluctuations calmly without classifying them as fat gain.
 */
object WomensHealthEngine {

    const val MANDATORY_CYCLE_DISCLAIMER =
        "Informational estimates only — predicted cycle or ovulation windows are NOT for contraception, avoiding pregnancy, fertility planning, or diagnosing PCOS, endometriosis, or any medical condition. Consult a qualified healthcare professional for severe pain, very heavy bleeding, missed periods, or cycle concerns."

    const val MANDATORY_NUTRITION_DISCLAIMER =
        "Educational fitness nutrition notes only — not a deficiency diagnosis or medical prescription. Confirm lab work and any therapeutic dosing with a qualified clinician."

    data class ConcerningSymptomAlert(
        val shouldShowAlert: Boolean,
        val headline: String,
        val triggers: List<String>,
        val guidance: String
    )

    data class CycleAnalysis(
        val totalLoggedCycles: Int,
        val averageCycleLengthDays: Int?,
        val minCycleLengthDays: Int?,
        val maxCycleLengthDays: Int?,
        val averagePeriodDurationDays: Int?,
        val currentCycleDay: Int?,
        val isIrregularPattern: Boolean,
        val estimatedNextStartIso: String?,
        val estimatedWindowStartIso: String?,
        val estimatedWindowEndIso: String?,
        val statusSummary: String,
        val disclaimer: String = MANDATORY_CYCLE_DISCLAIMER
    )

    data class AdaptiveTrainingRecommendation(
        val suggestedMode: String, // "BEAST", "BUSY", "SURVIVAL", "REST"
        val volumeAdjustmentPct: Int, // 0, -25, -45, -100
        val headline: String,
        val rationale: String,
        val actionTips: List<String>,
        val isSymptomDriven: Boolean = true,
        val streakPenaltyFree: Boolean = true,
        val requiresClinicianClearance: Boolean = false
    )

    data class NutritionEducationTopic(
        val id: String,
        val title: String,
        val whyItMatters: String,
        val foodFirstExamples: String,
        val cautionNote: String
    )

    data class WellnessSupportGuide(
        val id: String,
        val title: String,
        val trainingFocus: String,
        val nutritionAndRecoveryNote: String,
        val medicalDisclaimer: String
    )

    data class WeightFluctuationInsight(
        val showCycleContextNote: Boolean,
        val title: String,
        val message: String
    )

    fun analyzeCycles(
        cycles: List<MenstrualCycleEntity>,
        prefs: WomensWellnessPreferencesEntity?,
        todayIso: String = DateUtils.todayIso()
    ): CycleAnalysis {
        if (cycles.isEmpty()) {
            return CycleAnalysis(
                totalLoggedCycles = 0,
                averageCycleLengthDays = null,
                minCycleLengthDays = null,
                maxCycleLengthDays = null,
                averagePeriodDurationDays = null,
                currentCycleDay = null,
                isIrregularPattern = prefs?.irregularCycleMode == true,
                estimatedNextStartIso = null,
                estimatedWindowStartIso = null,
                estimatedWindowEndIso = null,
                statusSummary = "No cycle dates logged yet. Log a start date anytime to track history privately on this device."
            )
        }

        val sortedAsc = cycles.mapNotNull { c ->
            DateUtils.parseIso(c.startDateIso.trim())?.let { it.time to c }
        }.sortedBy { it.first }

        if (sortedAsc.isEmpty()) {
            return CycleAnalysis(
                totalLoggedCycles = cycles.size,
                averageCycleLengthDays = null,
                minCycleLengthDays = null,
                maxCycleLengthDays = null,
                averagePeriodDurationDays = null,
                currentCycleDay = null,
                isIrregularPattern = prefs?.irregularCycleMode == true,
                estimatedNextStartIso = null,
                estimatedWindowStartIso = null,
                estimatedWindowEndIso = null,
                statusSummary = "Cycle entries recorded; add valid YYYY-MM-DD start dates to compute history trends."
            )
        }

        val observedLengths = mutableListOf<Int>()
        for (i in 1 until sortedAsc.size) {
            val diff = DateUtils.signedDaysBetween(
                sortedAsc[i - 1].second.startDateIso.trim(),
                sortedAsc[i].second.startDateIso.trim()
            )
            if (diff != null && diff in 15..90) {
                observedLengths.add(diff)
            }
        }
        // Fallback to user-supplied cycleLengthDays if only 1 entry exists
        if (observedLengths.isEmpty()) {
            sortedAsc.last().second.cycleLengthDays?.takeIf { it in 18..60 }?.let { observedLengths.add(it) }
        }

        val periodDurations = sortedAsc.mapNotNull { (_, entry) ->
            entry.endDateIso?.takeIf { it.isNotBlank() }?.let { endStr ->
                DateUtils.signedDaysBetween(entry.startDateIso.trim(), endStr.trim())?.let { d ->
                    (d + 1).takeIf { it in 1..15 }
                }
            }
        }

        val avgCycle = if (observedLengths.isNotEmpty()) observedLengths.average().roundToInt() else null
        val minCycle = observedLengths.minOrNull()
        val maxCycle = observedLengths.maxOrNull()
        val avgPeriod = if (periodDurations.isNotEmpty()) periodDurations.average().roundToInt() else null

        val spreadDays = if (minCycle != null && maxCycle != null) maxCycle - minCycle else 0
        val irregularFlagged = prefs?.irregularCycleMode == true ||
            cycles.any { it.isIrregularFlag } ||
            spreadDays >= 8 ||
            (avgCycle != null && (avgCycle < 21 || avgCycle > 38))

        val effectiveTodayIso = if (DateUtils.parseIso(todayIso) != null) todayIso else DateUtils.todayIso()
        val latestStartIso = sortedAsc.last().second.startDateIso.trim()
        val dayInCycle = DateUtils.signedDaysBetween(latestStartIso, effectiveTodayIso)?.let { it + 1 }?.takeIf { it >= 1 }

        val estimateBaseLength = avgCycle ?: 28
        val uncertaintyHalfWidth = when {
            irregularFlagged -> max(5, spreadDays / 2 + 2)
            observedLengths.size < 2 -> 4
            else -> max(2, spreadDays / 2)
        }
        val nextStart = if (avgCycle != null || sortedAsc.size >= 1) DateUtils.addDays(latestStartIso, estimateBaseLength) else null
        val winStart = nextStart?.let { DateUtils.addDays(it, -uncertaintyHalfWidth) }
        val winEnd = nextStart?.let { DateUtils.addDays(it, uncertaintyHalfWidth) }

        val summary = buildString {
            if (dayInCycle != null) append("Logged cycle day $dayInCycle. ")
            if (avgCycle != null) {
                append("Observed average length: $avgCycle days")
                if (minCycle != null && maxCycle != null && minCycle != maxCycle) {
                    append(" (range $minCycle–$maxCycle d)")
                }
                append(". ")
            } else {
                append("Log one more cycle start to personalize your cycle length range. ")
            }
            if (irregularFlagged) {
                append("Irregular-cycle mode active: showing a wider ±${uncertaintyHalfWidth}-day window without forcing rigid phase labels.")
            } else if (nextStart != null) {
                append("Estimated next window: $winStart to $winEnd (±${uncertaintyHalfWidth}d estimate).")
            }
        }

        return CycleAnalysis(
            totalLoggedCycles = sortedAsc.size,
            averageCycleLengthDays = avgCycle,
            minCycleLengthDays = minCycle,
            maxCycleLengthDays = maxCycle,
            averagePeriodDurationDays = avgPeriod,
            currentCycleDay = dayInCycle,
            isIrregularPattern = irregularFlagged,
            estimatedNextStartIso = nextStart,
            estimatedWindowStartIso = winStart,
            estimatedWindowEndIso = winEnd,
            statusSummary = summary.trim()
        )
    }

    /**
     * Strictly symptom-driven adaptive training recommendation.
     * NEVER auto-restricts training purely based on predicted cycle phase.
     */
    fun buildAdaptiveTrainingRecommendation(
        latestSymptom: WellnessSymptomLogEntity?,
        prefs: WomensWellnessPreferencesEntity?
    ): AdaptiveTrainingRecommendation {
        if (prefs?.pregnancySafetyMode == true) {
            return AdaptiveTrainingRecommendation(
                suggestedMode = "BUSY",
                volumeAdjustmentPct = -25,
                headline = "Prenatal Safety — Clinician-Approved Plan Only",
                rationale = "Pregnancy Safety Mode is enabled. Beast Mode does NOT prescribe specialized prenatal workouts or calorie deficits. Use manual logging and follow only movements cleared by your obstetrician or prenatal clinician.",
                actionTips = listOf(
                    "Stop immediately and seek medical evaluation for dizziness, chest pain, headache, vaginal bleeding, fluid leakage, or abdominal pain.",
                    "Avoid breath-holding (Valsalva), supine heavy loading after first trimester, and high-fall-risk movements unless cleared.",
                    "Rest days are always penalty-free for your streak."
                ),
                requiresClinicianClearance = true
            )
        }

        if (prefs?.postpartumRecoveryMode == true) {
            return AdaptiveTrainingRecommendation(
                suggestedMode = "BUSY",
                volumeAdjustmentPct = -30,
                headline = "Postpartum Recovery — Clinician-Cleared Pacing",
                rationale = "Postpartum Recovery Mode is enabled. Beast Mode does NOT prescribe specialized postpartum rehab or calorie deficits. Prioritize gentle movement, breathing, pelvic-floor recovery, and medical clearance before resuming impact or heavy lifting.",
                actionTips = listOf(
                    "Confirm postnatal clearance with your OB-GYN or pelvic-health physiotherapist before heavy loading or running.",
                    "Stop and consult a clinician for pelvic heaviness, incontinence, abdominal doming/pain, or increased bleeding.",
                    "Log clinician-approved sessions manually; rest days remain 100% penalty-free."
                ),
                requiresClinicianClearance = true
            )
        }

        if (prefs?.breastfeedingNutritionMode == true && latestSymptom == null) {
            return AdaptiveTrainingRecommendation(
                suggestedMode = "BEAST",
                volumeAdjustmentPct = 0,
                headline = "Breastfeeding Conservative Safety Mode",
                rationale = "Breastfeeding Nutrition Mode is active: automatic calorie deficits are disabled to help protect energy availability and hydration. Train only at an energy level that feels sustainable and cleared by your healthcare provider.",
                actionTips = listOf(
                    "Keep water and nutrient-dense snacks readily accessible around sessions.",
                    "Log fatigue or sleep disruptions to switch to Busy or Recovery mode without penalty."
                ),
                requiresClinicianClearance = true
            )
        }

        if (latestSymptom == null) {
            return AdaptiveTrainingRecommendation(
                suggestedMode = "BEAST",
                volumeAdjustmentPct = 0,
                headline = "Train Normally — Symptom-Driven Readiness",
                rationale = "No high-burden symptoms logged today. Research shows many women hit PRs across any part of their cycle when sleep, nutrition, and symptoms feel good—so Beast Mode never restricts your training based on calendar phase alone.",
                actionTips = listOf(
                    "Log daily energy, cramps, or sleep only if you want tailored volume adjustments.",
                    "Use Busy Mode or penalty-free recovery anytime symptoms appear."
                )
            )
        }

        val severeSymptoms = latestSymptom.cramps >= 4 ||
            latestSymptom.fatigue >= 4 ||
            latestSymptom.headache >= 4 ||
            (latestSymptom.bleedingIntensity.equals("HEAVY", ignoreCase = true) && latestSymptom.energyLevel <= 2)

        val moderateSymptoms = latestSymptom.cramps >= 3 ||
            latestSymptom.fatigue >= 3 ||
            latestSymptom.bloating >= 4 ||
            latestSymptom.energyLevel <= 2 ||
            latestSymptom.sleepQuality <= 2 ||
            latestSymptom.stressLevel >= 4

        return when {
            severeSymptoms -> AdaptiveTrainingRecommendation(
                suggestedMode = "REST",
                volumeAdjustmentPct = -100,
                headline = "Penalty-Free Recovery or Gentle Mobility",
                rationale = "Your logged symptoms today (cramps ${latestSymptom.cramps}/5, fatigue ${latestSymptom.fatigue}/5, energy ${latestSymptom.energyLevel}/5) indicate high physical strain. Taking a recovery day or gentle 15-min walk/stretch protects long-term consistency—with zero streak or XP penalty.",
                actionTips = listOf(
                    "Log today as Symptom/Medical Rest to preserve your consistency streak cleanly.",
                    "Prioritize hydration, warm fluids, electrolytes, and iron-rich meals.",
                    "If you still feel up to moving, choose 15-min Survival Mode with light loads."
                )
            )
            moderateSymptoms -> AdaptiveTrainingRecommendation(
                suggestedMode = "BUSY",
                volumeAdjustmentPct = -25,
                headline = "Optional Busy Mode (-25% Volume, RPE 7)",
                rationale = "Moderate symptoms logged today (cramps ${latestSymptom.cramps}/5, fatigue ${latestSymptom.fatigue}/5, sleep ${latestSymptom.sleepQuality}/5). Keeping movement lighter or trimming 1–2 sets lets you stay consistent without digging a recovery hole.",
                actionTips = listOf(
                    "Switch today's session to Busy Mode (~30 min, core lifts only) or Survival Mode (~15 min).",
                    "Keep 2–3 reps in reserve (RIR) and extend rest periods slightly if needed.",
                    "You can always override and train full Beast Mode if warm-up sets feel great."
                )
            )
            else -> AdaptiveTrainingRecommendation(
                suggestedMode = "BEAST",
                volumeAdjustmentPct = 0,
                headline = "Green Light — Full Beast Mode Ready",
                rationale = "Symptoms are low and energy (${latestSymptom.energyLevel}/5) + sleep (${latestSymptom.sleepQuality}/5) look steady. Train at full planned intensity and progressive overload.",
                actionTips = listOf(
                    "Warm up progressively and chase your planned rep targets.",
                    "Hydrate well and hit your daily protein target."
                )
            )
        }
    }

    fun nutritionEducationTopics(prefs: WomensWellnessPreferencesEntity?): List<NutritionEducationTopic> = listOf(
        NutritionEducationTopic(
            id = "iron",
            title = "Iron & Energy Availability",
            whyItMatters = "Menstruating athletes have higher iron turnover; low iron stores can cause fatigue and reduced endurance.",
            foodFirstExamples = "Spinach/palak, lentils (masoor/chana/rajma), sesame/til, pumpkin seeds, eggs, poultry, fish; pair plant iron with vitamin C (lemon, amla, guava) to aid absorption.",
            cautionNote = "Never self-prescribe high-dose iron supplements without a blood test (ferritin/CBC) and doctor's guidance."
        ),
        NutritionEducationTopic(
            id = "calcium_vitd",
            title = "Calcium & Vitamin D (Bone Health)",
            whyItMatters = "Resistance training plus adequate calcium and vitamin D support lifelong bone mineral density—especially across perimenopause and menopause.",
            foodFirstExamples = "Curd/dahi, milk, paneer, ragi (finger millet), fortified plant milks, sesame seeds, tofu, safe morning sunlight.",
            cautionNote = "Confirm vitamin D status with a clinician before taking high-dose weekly capsules."
        ),
        NutritionEducationTopic(
            id = "b12_folate",
            title = "Vitamin B12 & Folate",
            whyItMatters = "Essential for red blood cell production, nervous system recovery, and energy metabolism—especially important for vegetarian and vegan athletes.",
            foodFirstExamples = "Folate: dark leafy greens, dal, chickpeas, beetroot. B12: dairy, eggs, fish, fortified cereals/plant milks.",
            cautionNote = "Vegetarian/vegan users should discuss routine B12 lab monitoring with a physician."
        ),
        NutritionEducationTopic(
            id = "protein_red_s",
            title = "Protein & Avoiding Under-Fueling (LEA)",
            whyItMatters = "Consistent protein (1.4–2.0 g/kg) and avoiding chronic low energy availability protect muscle tone, recovery, bone health, and regular hormonal function.",
            foodFirstExamples = "Dal + rice/roti pairings, soya chunks/tofu, paneer/curd, eggs, chicken/fish, sprouts, roasted chana.",
            cautionNote = "Missing periods for 3+ months alongside hard training/dieting warrants a medical evaluation."
        ),
        NutritionEducationTopic(
            id = "hydration_bloating",
            title = "Hydration, Electrolytes & Cycle Bloating",
            whyItMatters = "Hormonal shifts can increase fluid retention temporarily. Staying hydrated and eating potassium-rich foods actually helps reduce water-retention discomfort.",
            foodFirstExamples = "Water, lemon-salt electrolyte water, coconut water, banana, cucumber, curd, cooked vegetables.",
            cautionNote = if (prefs?.breastfeedingNutritionMode == true) "Breastfeeding significantly increases daily fluid needs—keep water within arm's reach." else "Avoid drastic water restriction when bloated."
        )
    )

    fun wellnessSupportGuides(prefs: WomensWellnessPreferencesEntity?): List<WellnessSupportGuide> {
        val guides = mutableListOf<WellnessSupportGuide>()
        if (prefs?.trackPcos == true) {
            guides.add(
                WellnessSupportGuide(
                    id = "pcos",
                    title = "PCOS-Aware Fitness & Nutrition Support",
                    trainingFocus = "Progressive resistance training (2–4x/week) plus daily walking strongly supports insulin sensitivity and metabolic health without punishing high-stress cardio.",
                    nutritionAndRecoveryNote = "Pair carbohydrates with protein and fibre at every meal; prioritize 7–8h sleep and stress recovery.",
                    medicalDisclaimer = "Supportive lifestyle education only — PCOS diagnosis and medication/hormone management belong with your endocrinologist or gynecologist."
                )
            )
        }
        if (prefs?.trackEndometriosis == true) {
            guides.add(
                WellnessSupportGuide(
                    id = "endometriosis",
                    title = "Endometriosis Symptom-Respectful Pacing",
                    trainingFocus = "Use flexible Beast/Busy/Survival pacing and pelvic-floor-friendly mobility on flare days; never push through sharp pelvic pain.",
                    nutritionAndRecoveryNote = "Track flare triggers neutrally, focus on anti-inflammatory whole foods, hydration, and rest without guilt.",
                    medicalDisclaimer = "Not medical treatment — work closely with your gynecologist or pelvic-health physiotherapist for pain management."
                )
            )
        }
        if (prefs?.trackPerimenopause == true || prefs?.trackMenopause == true) {
            guides.add(
                WellnessSupportGuide(
                    id = "menopause",
                    title = "Perimenopause & Menopause Strength Blueprint",
                    trainingFocus = "Heavy-enough progressive resistance training (2–4x/week) and impact/balance work protect muscle mass, joint resilience, and bone density.",
                    nutritionAndRecoveryNote = "Prioritize higher protein per meal (25–35g), calcium/vitamin D foods, fibre, and cool sleep routines.",
                    medicalDisclaimer = "Informational fitness guidance only — discuss vasomotor symptoms, bone density scans, or hormone therapy with your doctor."
                )
            )
        }
        if (prefs?.pregnancySafetyMode == true || prefs?.postpartumRecoveryMode == true || prefs?.breastfeedingNutritionMode == true) {
            guides.add(
                WellnessSupportGuide(
                    id = "maternal",
                    title = "Pregnancy, Postpartum & Breastfeeding Guardrails",
                    trainingFocus = "Aggressive deficits are paused automatically. Emphasize breathing mechanics, gentle posture/core stability, and gradual return-to-lifting after clearance.",
                    nutritionAndRecoveryNote = "Prioritize nutrient density, protein, hydration, iron/calcium-rich whole foods, and sleep support whenever possible.",
                    medicalDisclaimer = "No pregnancy or postpartum workout/calorie plan is auto-prescribed here. Always follow clearance from your OB-GYN or pelvic-floor specialist."
                )
            )
        }
        if (guides.isEmpty()) {
            guides.add(
                WellnessSupportGuide(
                    id = "general_womens_perf",
                    title = "Sustainable Strength & Hormonal Health",
                    trainingFocus = "Strength training builds lean muscle, metabolic resilience, and bone density for every woman—without requiring extreme dieting.",
                    nutritionAndRecoveryNote = "Enable any optional wellness support flags above (PCOS, Endometriosis, Perimenopause, Pregnancy/Postpartum) if relevant to you.",
                    medicalDisclaimer = "Educational wellness support only — never a substitute for clinical medical advice."
                )
            )
        }
        return guides
    }

    /**
     * Explains temporary scale fluctuations (0.5–2.0 kg) around bleeding/bloating windows
     * so users are never told normal water retention is fat gain.
     */
    fun buildWeightFluctuationInsight(
        measurements: List<BodyMeasurementEntity>,
        cycles: List<MenstrualCycleEntity>,
        symptomLogs: List<WellnessSymptomLogEntity>,
        todayIso: String = DateUtils.todayIso()
    ): WeightFluctuationInsight {
        val recentWeights = measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }.take(14)
        val latest = recentWeights.firstOrNull()
        val prev = recentWeights.getOrNull(1)
        val recentBloatingOrBleeding = symptomLogs.take(5).any {
            it.bloating >= 3 || (!it.bleedingIntensity.equals("NONE", ignoreCase = true) && it.bleedingIntensity.isNotBlank())
        }
        val latestCycleStartIso = cycles.firstOrNull()?.startDateIso?.trim()
        val effectiveTodayIso = if (DateUtils.parseIso(todayIso) != null) todayIso else DateUtils.todayIso()
        val nearCycleStart = latestCycleStartIso != null &&
            (DateUtils.signedDaysBetween(latestCycleStartIso, effectiveTodayIso)?.let { abs(it) <= 6 } == true)

        val shortTermBumpKg = if (latest != null && prev != null) latest.second - prev.second else 0.0
        val showContext = recentBloatingOrBleeding || nearCycleStart || shortTermBumpKg in 0.4..2.2

        return if (showContext) {
            WeightFluctuationInsight(
                showCycleContextNote = true,
                title = "Normal Water & Cycle Fluctuation Context",
                message = "Short-term scale shifts of 0.5–2.0 kg are completely normal around menstrual bleeding, bloating, higher sodium, or sore muscles. This reflects temporary water retention—not fat gain. Evaluate progress using 2–4 week trends, strength PRs, and measurements."
            )
        } else {
            WeightFluctuationInsight(
                showCycleContextNote = false,
                title = "Long-Term Trend Over Daily Scale Noise",
                message = "Daily body weight fluctuates naturally with hydration, glycogen, digestion, and hormones. Focus on multi-week rolling averages and performance milestones."
            )
        }
    }

    /**
     * Evaluates logged symptoms and cycle duration for red-flag patterns that warrant prompt
     * evaluation by a qualified healthcare professional (non-diagnostic clinical safety guidance).
     */
    fun evaluateConcerningSymptoms(
        latestSymptom: WellnessSymptomLogEntity?,
        cycles: List<MenstrualCycleEntity>
    ): ConcerningSymptomAlert {
        val triggers = mutableListOf<String>()
        if (latestSymptom != null) {
            if (latestSymptom.cramps >= 5) {
                triggers.add("Severe pelvic cramps/pain rated 5/5")
            }
            if (latestSymptom.headache >= 5) {
                triggers.add("Severe headache rated 5/5")
            }
            if (latestSymptom.bleedingIntensity.equals("HEAVY", ignoreCase = true) && latestSymptom.fatigue >= 4) {
                triggers.add("Heavy bleeding combined with high fatigue (${latestSymptom.fatigue}/5)")
            }
            val notesLower = latestSymptom.notes.lowercase()
            val redFlagTerms = listOf("faint", "dizzy", "dizziness", "chest pain", "soaking", "clot", "fever", "shortness of breath")
            val matchedTerms = redFlagTerms.filter { it in notesLower }
            if (matchedTerms.isNotEmpty()) {
                triggers.add("Logged red-flag symptom note (${matchedTerms.joinToString(", ")})")
            }
        }
        val prolongedCycle = cycles.firstOrNull { c ->
            val end = c.endDateIso?.takeIf { it.isNotBlank() } ?: return@firstOrNull false
            val days = DateUtils.signedDaysBetween(c.startDateIso.trim(), end.trim())?.let { it + 1 }
            days != null && days > 7
        }
        if (prolongedCycle != null) {
            triggers.add("Logged bleeding duration exceeding 7 days (${prolongedCycle.startDateIso} to ${prolongedCycle.endDateIso})")
        }

        return if (triggers.isEmpty()) {
            ConcerningSymptomAlert(
                shouldShowAlert = false,
                headline = "No Urgent Red-Flag Patterns Detected",
                triggers = emptyList(),
                guidance = "Continue tracking calmly. Seek medical advice anytime pain interferes with daily life, bleeding becomes unusually heavy, or cycles suddenly stop."
            )
        } else {
            ConcerningSymptomAlert(
                shouldShowAlert = true,
                headline = "Please Consider Prompt Medical Evaluation",
                triggers = triggers,
                guidance = "Beast Mode cannot diagnose medical conditions. Severe pain, very heavy or prolonged bleeding (>7 days), fainting/dizziness, fever, or soaking through protection quickly should be evaluated by a qualified gynecologist or healthcare professional promptly."
            )
        }
    }
}
