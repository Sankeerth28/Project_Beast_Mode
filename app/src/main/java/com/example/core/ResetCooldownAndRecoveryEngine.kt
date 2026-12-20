package com.example.core

import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState
import com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement
import com.example.data.db.BodyDiscomfortReportEntity
import com.example.data.db.ExerciseEntity
import com.example.data.db.RecoveryLogEntity
import com.example.data.db.SleepLogEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.WorkoutSetEntity

/**
 * Phase 5.8F Stage F3 — RESET Post-Workout Cooldown, Active Recovery & Heuristic Muscle Recovery Engine.
 *
 * Scientific Honesty & Safety Commitments:
 * - Cooldown routines are matched strictly to *actual completed working exercises & muscles trained*,
 *   NOT blindly to the originally planned template.
 * - NEVER auto-triggers mandatory stretching when a session was stopped for pain, discomfort, or a
 *   Guardian red flag, and NEVER prescribes stretching an injured/painful region as self-treatment.
 * - ZERO scientifically unfounded claims ("flushes toxins", "eliminates lactic acid", "prevents all
 *   injuries", "guarantees zero muscle soreness", "releases fascia").
 * - Muscle-group recovery statuses are explicitly labeled as **Heuristic Estimates** derived from
 *   logged training load, sleep, soreness, and rest days — NEVER rigid universal 24/48/72h biological
 *   countdowns or claims of measuring cellular muscle repair / CNS / hormones.
 * - Rest days are celebrated as planned recovery and NEVER treated as failed training days.
 */
object ResetCooldownAndRecoveryEngine {

    const val COOLDOWN_HONEST_NOTE =
        "A short cooldown supports gradual heart-rate settling, comfortable joint range of motion, and post-session relaxation. " +
            "Hold stretches at mild, comfortable tension (10–30s) and never stretch into sharp pain."

    const val RECOVERY_HEURISTIC_DISCLAIMER =
        "Muscle recovery indicators are heuristic estimates based on your logged working sets, sleep, soreness, and rest days. " +
            "They do not directly measure biological tissue repair, hormone levels, or nervous-system recovery."

    data class CooldownStep(
        val movement: PrepRecoveryMovement,
        val subPhase: String, // "1. Intensity Taper", "2. Comfortable Static Stretches", "3. Relaxed Breathing"
        val holdSecondsPerSide: Int,
        val bilateralNote: String?
    )

    data class CooldownPlan(
        val autoTriggerAllowed: Boolean,
        val suppressionReason: String?,
        val trainedMuscles: Set<String>,
        val estimatedMinutes: Int,
        val steps: List<CooldownStep>,
        val excludedForSafetyCount: Int,
        val honestGuidanceNote: String = COOLDOWN_HONEST_NOTE
    )

    data class ActiveRecoveryPlan(
        val modeTitle: String,
        val isCompleteRestDayOption: Boolean,
        val estimatedMinutes: Int,
        val movements: List<PrepRecoveryMovement>,
        val foamRollingSafetyNotice: String,
        val streakProtectedMessage: String
    )

    enum class HeuristicRecoveryBand(val label: String) {
        LIGHT_LOAD_ESTIMATE("Fresh / Light Recent Load (Heuristic)"),
        MODERATE_LOAD_ESTIMATE("Moderate Recent Load (Heuristic)"),
        HIGH_LOAD_ESTIMATE("High Recent Load — Prioritize Recovery (Heuristic)"),
        DISCOMFORT_FLAGGED("Reported Discomfort / Restriction Active"),
        INSUFFICIENT_DATA("Insufficient Recent Logs (Unknown)")
    }

    data class MuscleGroupRecoveryEstimate(
        val muscleGroup: String,
        val band: HeuristicRecoveryBand,
        val recent72hWorkingSets: Int,
        val rationale: String,
        val isHeuristicEstimate: Boolean = true
    )

    data class RecoveryCentreSummary(
        val muscleEstimates: List<MuscleGroupRecoveryEstimate>,
        val overallGuidance: String,
        val clinicalGuardrailActive: Boolean,
        val disclaimer: String = RECOVERY_HEURISTIC_DISCLAIMER
    )

    /**
     * Generates a 5–10 minute RESET post-workout cooldown matched to ACTUAL completed working sets.
     *
     * If `stoppedForSafety == true` or `guardianDecision >= STOP_AFFECTED_ACTIVITY`, returns
     * `autoTriggerAllowed = false` with zero mandatory stretches for affected regions.
     */
    fun generateCooldownPlan(
        completedSets: List<WorkoutSetEntity>,
        exercisesById: Map<String, ExerciseEntity>,
        holdSeconds: Int = 25,
        stoppedForSafety: Boolean = false,
        guardianDecision: GuardianDecisionState = GuardianDecisionState.NO_REPORTED_CONCERN,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity> = emptyList()
    ): CooldownPlan {
        val safeHold = holdSeconds.coerceIn(10, 30)

        // Strictly count ONLY completed non-warmup working sets
        val actualWorkingSets = completedSets.filter { it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) }
        val trainedMuscles = LinkedHashSet<String>()
        actualWorkingSets.forEach { set ->
            trainedMuscles.add(set.primaryMuscle)
            exercisesById[set.exerciseId]?.secondaryMuscles
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.forEach { trainedMuscles.add(it) }
        }

        // Safety gate: NEVER auto-trigger mandatory stretching after a safety stop or red-flag escalation
        if (stoppedForSafety ||
            guardianDecision == GuardianDecisionState.EMERGENCY_GUIDANCE ||
            guardianDecision == GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT ||
            guardianDecision == GuardianDecisionState.STOP_AFFECTED_ACTIVITY
        ) {
            return CooldownPlan(
                autoTriggerAllowed = false,
                suppressionReason = "Cooldown stretching is paused because this session involved pain, discomfort, or a safety stop. " +
                    "Do not stretch an injured or painful area as self-treatment; rest comfortably and seek medical evaluation if needed.",
                trainedMuscles = trainedMuscles,
                estimatedMinutes = 0,
                steps = emptyList(),
                excludedForSafetyCount = 0
            )
        }

        val blockedRegions = activeDiscomfortReports
            .filter { it.isActive && (it.reportKind == "PAIN" || it.reportKind == "CLINICIAN_RESTRICTION" || it.isClinicianRestriction) }
            .mapNotNull { BodyMapRegion.fromKey(it.bodyRegion) }
            .toSet()

        val steps = mutableListOf<CooldownStep>()
        var excludedCount = 0

        // 1. Intensity taper (easy walk if lower body has no pain/restriction)
        val walk = PrepRecoveryCatalog.byId["incline_treadmill_walk"]
        if (walk != null) {
            if (walk.loadedRegions.any { it in blockedRegions }) {
                excludedCount++
            } else {
                steps.add(
                    CooldownStep(
                        movement = walk.copy(displayName = "Easy Taper Walk (2–3 min)"),
                        subPhase = "1. Intensity Taper",
                        holdSecondsPerSide = 120,
                        bilateralNote = null
                    )
                )
            }
        }

        // 2. Match static stretches strictly to ACTUALLY trained muscles
        val musclesLower = trainedMuscles.map { it.lowercase() }
        val stretchCandidates = PrepRecoveryCatalog.byCategory(PrepRecoveryCatalog.MovementCategory.COOLDOWN_STRETCH)
        val matchedStretches = if (musclesLower.isEmpty()) {
            // Light general wind-down stretches if user logged an untagged cardio/custom session
            listOfNotNull(
                PrepRecoveryCatalog.byId["stretch_upper_back"],
                PrepRecoveryCatalog.byId["stretch_hip_flexor_kneel"],
                PrepRecoveryCatalog.byId["stretch_standing_calf"]
            )
        } else {
            stretchCandidates.filter { st ->
                st.targetMuscles.any { tm ->
                    val tml = tm.lowercase()
                    musclesLower.any { m -> m.contains(tml) || tml.contains(m) }
                }
            }
        }

        matchedStretches.take(6).forEach { stretch ->
            if (stretch.loadedRegions.any { it in blockedRegions }) {
                excludedCount++
            } else {
                steps.add(
                    CooldownStep(
                        movement = stretch,
                        subPhase = "2. Comfortable Static Stretches",
                        holdSecondsPerSide = safeHold,
                        bilateralNote = if (stretch.isBilateralPerSide) "Left ${safeHold}s, then Right ${safeHold}s" else "Hold ${safeHold}s"
                    )
                )
            }
        }

        // 3. Relaxed breathing down-regulation
        PrepRecoveryCatalog.byId["recovery_box_breathing"]?.let { breathing ->
            steps.add(
                CooldownStep(
                    movement = breathing,
                    subPhase = "3. Relaxed Breathing",
                    holdSecondsPerSide = 60,
                    bilateralNote = null
                )
            )
        }

        val totalSec = steps.sumOf { step ->
            if (step.movement.isBilateralPerSide) step.holdSecondsPerSide * 2 else step.holdSecondsPerSide
        }
        val estMin = ((totalSec + 59) / 60).coerceIn(4, 10)

        return CooldownPlan(
            autoTriggerAllowed = true,
            suppressionReason = null,
            trainedMuscles = trainedMuscles,
            estimatedMinutes = estMin,
            steps = steps,
            excludedForSafetyCount = excludedCount
        )
    }

    /**
     * Generates an Active Recovery or Complete Rest Day plan while protecting streaks & missions.
     */
    fun generateActiveRecoveryPlan(
        includeOptionalFoamRolling: Boolean = false,
        completeRestDay: Boolean = false,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity> = emptyList()
    ): ActiveRecoveryPlan {
        val foamSafety =
            "Optional foam rolling provides temporary comfort only—avoid rolling injured areas, joints, bones, neck, or lower spine."
        val streakMsg =
            "Rest and active recovery days are planned progression days—your streak and weekly consistency stay fully protected."

        if (completeRestDay) {
            return ActiveRecoveryPlan(
                modeTitle = "Complete Rest Day",
                isCompleteRestDayOption = true,
                estimatedMinutes = 0,
                movements = listOfNotNull(PrepRecoveryCatalog.byId["recovery_box_breathing"]),
                foamRollingSafetyNotice = foamSafety,
                streakProtectedMessage = streakMsg
            )
        }

        val blockedRegions = activeDiscomfortReports
            .filter { it.isActive && (it.reportKind == "PAIN" || it.reportKind == "CLINICIAN_RESTRICTION" || it.isClinicianRestriction) }
            .mapNotNull { BodyMapRegion.fromKey(it.bodyRegion) }
            .toSet()

        val desiredIds = mutableListOf(
            "incline_treadmill_walk",
            "cat_cow_mobility",
            "thoracic_open_book",
            "hip_90_90_switches",
            "warmup_ankle_mobility",
            "recovery_box_breathing"
        )
        if (includeOptionalFoamRolling) {
            desiredIds.add("recovery_foam_roll_upper_back")
            desiredIds.add("recovery_foam_roll_glutes_quads")
        }

        val safeMovements = desiredIds.mapNotNull { PrepRecoveryCatalog.byId[it] }
            .filter { mov -> mov.loadedRegions.none { it in blockedRegions } }

        val estMin = (safeMovements.sumOf { it.defaultDurationSec } / 60).coerceIn(8, 20)
        return ActiveRecoveryPlan(
            modeTitle = "Active Recovery & Mobility Flow",
            isCompleteRestDayOption = false,
            estimatedMinutes = estMin,
            movements = safeMovements,
            foamRollingSafetyNotice = foamSafety,
            streakProtectedMessage = streakMsg
        )
    }

    /**
     * Computes personalized HEURISTIC muscle-group recovery estimates from recent actual working sets
     * (excluding `isWarmup = true`), sleep, soreness, and active discomfort reports.
     */
    fun evaluateMuscleRecovery(
        recent72hSets: List<WorkoutSetEntity>,
        latestSleep: SleepLogEntity?,
        latestRecovery: RecoveryLogEntity?,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity>,
        profile: UserPersonalizationProfileEntity? = null
    ): RecoveryCentreSummary {
        val workingOnly = recent72hSets.filter { it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) }
        val activeRegions = activeDiscomfortReports
            .filter { it.isActive }
            .mapNotNull { BodyMapRegion.fromKey(it.bodyRegion) }
            .toSet()

        val lowSleepPenalty = if (latestSleep != null && latestSleep.durationHours < 6.0) 1 else 0
        val highSorenessPenalty = if (latestRecovery != null && latestRecovery.sorenessRating >= 4) 1 else 0

        val majorGroups = listOf("Chest", "Back", "Shoulders", "Arms", "Quads", "Hamstrings", "Glutes", "Core")
        val estimates = majorGroups.map { group ->
            val groupSets = workingOnly.count { it.primaryMuscle.contains(group, ignoreCase = true) ||
                (group == "Arms" && (it.primaryMuscle.contains("Bicep", true) || it.primaryMuscle.contains("Tricep", true))) ||
                (group == "Quads" && it.primaryMuscle.equals("Legs", true)) }
            val hasDiscomfort = activeRegions.any { r -> r.relatedMuscles.any { it.equals(group, ignoreCase = true) } }

            val band = when {
                hasDiscomfort -> HeuristicRecoveryBand.DISCOMFORT_FLAGGED
                workingOnly.isEmpty() && latestSleep == null && latestRecovery == null ->
                    HeuristicRecoveryBand.INSUFFICIENT_DATA
                groupSets + lowSleepPenalty * 3 + highSorenessPenalty * 3 >= 10 ->
                    HeuristicRecoveryBand.HIGH_LOAD_ESTIMATE
                groupSets >= 4 ->
                    HeuristicRecoveryBand.MODERATE_LOAD_ESTIMATE
                else ->
                    HeuristicRecoveryBand.LIGHT_LOAD_ESTIMATE
            }

            val rationale = when (band) {
                HeuristicRecoveryBand.DISCOMFORT_FLAGGED ->
                    "Active soreness/pain/restriction logged nearby — avoid heavy loading until comfortable."
                HeuristicRecoveryBand.INSUFFICIENT_DATA ->
                    "No recent workouts or sleep logs recorded yet — status is unknown."
                HeuristicRecoveryBand.HIGH_LOAD_ESTIMATE ->
                    "$groupSets working set(s) in last 72h${if (lowSleepPenalty > 0) " + short sleep" else ""}${if (highSorenessPenalty > 0) " + elevated soreness" else ""}."
                HeuristicRecoveryBand.MODERATE_LOAD_ESTIMATE ->
                    "$groupSets working set(s) in last 72h — monitor warm-up feel before pushing intensity."
                HeuristicRecoveryBand.LIGHT_LOAD_ESTIMATE ->
                    "$groupSets working set(s) logged in last 72h."
            }

            MuscleGroupRecoveryEstimate(
                muscleGroup = group,
                band = band,
                recent72hWorkingSets = groupSets,
                rationale = rationale,
                isHeuristicEstimate = true
            )
        }

        val safetyFlags = profile?.safetyFlagsCsv?.uppercase().orEmpty()
        val clinicalGuardrail = safetyFlags.contains("PREGNANCY") ||
            safetyFlags.contains("POSTPARTUM") ||
            safetyFlags.contains("EATING_DISORDER") ||
            safetyFlags.contains("MEDICAL_SUPERVISION")

        val overallGuidance = buildString {
            if (clinicalGuardrail) {
                append("Clinical safety profile active — prioritize gentle recovery, adequate fueling, and clinician guidance. ")
            }
            if (activeRegions.isNotEmpty()) {
                append("Active discomfort logged in ${activeRegions.joinToString(", ") { it.displayName }}; modify affected sessions or take a protected rest day. ")
            } else if (lowSleepPenalty > 0 || highSorenessPenalty > 0) {
                append("Sleep or general soreness signals elevated fatigue — an Active Recovery flow or reduced-volume session is a smart option today.")
            } else {
                append("Use these heuristic workload indicators alongside how your body actually feels during your PRIME warm-up.")
            }
        }.trim()

        return RecoveryCentreSummary(
            muscleEstimates = estimates,
            overallGuidance = overallGuidance,
            clinicalGuardrailActive = clinicalGuardrail
        )
    }
}
