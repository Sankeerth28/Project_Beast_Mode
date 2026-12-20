package com.example.core

import com.example.data.db.BodyDiscomfortReportEntity
import com.example.data.db.ExerciseEntity
import com.example.data.db.RecoveryLogEntity
import com.example.data.db.SleepLogEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.WorkoutReadinessCheckinEntity
import com.example.data.db.WorkoutSetEntity

/**
 * Phase 5.8F Stage F1 — Offline-First Deterministic Beast Guardian Safety Engine.
 *
 * Non-negotiable safety & scientific honesty principles:
 * - NOT a medical diagnostic tool, NOT a medical clearance engine, and CANNOT guarantee injury prevention.
 * - NEVER outputs injury probability percentages, medical diagnoses, autonomous rehab plans, or return-to-training dates.
 * - Clearly separates self-reported facts, calculated metrics, and missing data notices.
 * - Missing health/discomfort records NEVER imply absence of injury or medical clearance.
 * - Medical red-flag symptoms immediately trigger urgent/emergency guidance and NEVER encourage completing
 *   a warm-up, main workout, or cooldown stretch.
 * - Stopping or modifying training for pain/discomfort NEVER penalizes streaks or daily missions.
 * - Private injury/discomfort notes are NEVER leaked to widgets or lock-screen notifications.
 */
object BeastGuardianSafetyEngine {

    const val NON_MEDICAL_DISCLAIMER =
        "Beast Guardian provides conservative training safety prompts based only on what you log. " +
            "It is not a medical diagnosis, cannot provide medical clearance, and cannot prevent all injuries. " +
            "When in doubt, stop the activity and consult a qualified clinician."

    /** Canonical 15-region Front & Back Interactive Body Map regions. */
    enum class BodyMapRegion(
        val key: String,
        val displayName: String,
        val frontVisible: Boolean,
        val backVisible: Boolean,
        val relatedMuscles: Set<String>,
        val sensitivePatterns: Set<String>
    ) {
        NECK("NECK", "Neck", true, true, setOf("Upper Traps", "Neck"), setOf("OVERHEAD", "BARBELL_BACK", "CRUNCH")),
        SHOULDERS("SHOULDERS", "Shoulders", true, true, setOf("Shoulders", "Front Delts", "Side Delts", "Rear Delts", "Chest"), setOf("OVERHEAD", "HORIZONTAL_PUSH", "DIP", "VERTICAL_PULL")),
        CHEST("CHEST", "Chest", true, false, setOf("Chest", "Upper Chest"), setOf("HORIZONTAL_PUSH", "DIP", "FLY")),
        UPPER_BACK("UPPER_BACK", "Upper Back", false, true, setOf("Back", "Upper Back", "Mid Back", "Lats", "Rear Delts"), setOf("ROW", "VERTICAL_PULL", "DEADLIFT")),
        LOWER_BACK("LOWER_BACK", "Lower Back", false, true, setOf("Lower Back", "Back", "Core", "Full Body"), setOf("HINGE", "DEADLIFT", "SQUAT", "ROW", "BACK_EXTENSION")),
        ELBOWS("ELBOWS", "Elbows", true, true, setOf("Arms", "Biceps", "Triceps", "Forearms"), setOf("CURL", "TRICEPS", "HORIZONTAL_PUSH", "ROW", "DIP")),
        WRISTS("WRISTS", "Wrists", true, true, setOf("Forearms", "Arms", "Chest"), setOf("PUSH_UP", "BARBELL", "CURL", "FRONT_SQUAT", "PLANK")),
        HIPS("HIPS", "Hips", true, true, setOf("Glutes", "Hip Flexors", "Legs", "Full Body"), setOf("SQUAT", "LUNGE", "HINGE", "HIP_THRUST", "ABDUCTION")),
        GLUTES("GLUTES", "Glutes", false, true, setOf("Glutes", "Legs", "Full Body"), setOf("HIP_THRUST", "GLUTE_BRIDGE", "SQUAT", "LUNGE", "HINGE")),
        QUADS("QUADS", "Quads", true, false, setOf("Quads", "Legs"), setOf("SQUAT", "LUNGE", "LEG_PRESS", "LEG_EXTENSION")),
        HAMSTRINGS("HAMSTRINGS", "Hamstrings", false, true, setOf("Hamstrings", "Legs", "Full Body"), setOf("HINGE", "DEADLIFT", "LEG_CURL", "GLUTE_BRIDGE")),
        KNEES("KNEES", "Knees", true, true, setOf("Quads", "Legs", "Hamstrings", "Calves"), setOf("SQUAT", "LUNGE", "LEG_PRESS", "LEG_EXTENSION", "JUMP", "STEP_UP", "CYCLE")),
        CALVES("CALVES", "Calves", false, true, setOf("Calves", "Legs", "Conditioning"), setOf("CALF", "JUMP", "WALK", "LUNGE")),
        ANKLES("ANKLES", "Ankles", true, true, setOf("Calves", "Legs", "Conditioning"), setOf("CALF", "JUMP", "SQUAT", "LUNGE", "WALK")),
        FEET("FEET", "Feet", true, true, setOf("Calves", "Conditioning"), setOf("CALF", "JUMP", "WALK", "CARRY"));

        companion object {
            fun fromKey(raw: String): BodyMapRegion? =
                entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) || it.displayName.equals(raw.trim(), ignoreCase = true) }
        }
    }

    /** Conservative decision hierarchy — never medical clearance or probability score. */
    enum class GuardianDecisionState(val label: String, val severityRank: Int) {
        NO_REPORTED_CONCERN("No Reported Concern", 0),
        MODIFICATION_SUGGESTED("Modification Suggested", 1),
        STOP_AFFECTED_ACTIVITY("Stop Affected Activity", 2),
        SEEK_MEDICAL_ASSESSMENT("Seek Medical Assessment", 3),
        EMERGENCY_GUIDANCE("Urgent / Emergency Guidance", 4)
    }

    /** Explicit non-color-only visual state for Body Map regions (NEVER uses green "safe/cleared"). */
    enum class BodyRegionVisualState(val label: String, val badgeSymbol: String) {
        UNKNOWN_UNREPORTED("Unreported (Not Cleared)", "?"),
        REPORTED_SORENESS("Reported Soreness", "~"),
        REPORTED_PAIN("Reported Pain", "!"),
        CLINICIAN_RESTRICTION("Clinician Restriction", "R")
    }

    /** High-priority red-flag symptoms requiring immediate stop and medical/emergency escalation. */
    enum class SafetyRedFlag(
        val key: String,
        val label: String,
        val isEmergency: Boolean,
        val guidance: String
    ) {
        CHEST_PAIN_OR_PRESSURE(
            "CHEST_PAIN_OR_PRESSURE",
            "Chest pain, tightness, or pressure",
            true,
            "Stop all physical activity immediately. Seek emergency medical care (call local emergency services) right away."
        ),
        FAINTING_OR_DIZZINESS(
            "FAINTING_OR_DIZZINESS",
            "Fainting, near-fainting, or severe dizziness",
            true,
            "Stop training immediately, sit or lie down safely, and seek urgent medical evaluation."
        ),
        SEVERE_BREATHLESSNESS(
            "SEVERE_BREATHLESSNESS",
            "Severe or unusual shortness of breath",
            true,
            "Stop immediately and seek emergency medical care if breathing does not normalize quickly or feels labored."
        ),
        SUSPECTED_SERIOUS_INJURY(
            "SUSPECTED_SERIOUS_INJURY",
            "Suspected fracture, dislocation, pop/snap, or inability to bear weight",
            true,
            "Stop all activity immediately, immobilize/protect the area, and seek urgent medical assessment."
        ),
        NEW_NEUROLOGICAL_WEAKNESS(
            "NEW_NEUROLOGICAL_WEAKNESS",
            "New numbness, tingling, radiating pain, or sudden limb weakness",
            true,
            "Stop training immediately and seek prompt medical assessment."
        ),
        DARK_COLA_URINE(
            "DARK_COLA_URINE",
            "Dark brown / cola-colored urine after strenuous exercise",
            true,
            "Stop training immediately and seek urgent medical evaluation today (possible exertional rhabdomyolysis warning sign)."
        ),
        SEVERE_UNEXPECTED_MUSCLE_PAIN(
            "SEVERE_UNEXPECTED_MUSCLE_PAIN",
            "Severe unexpected muscle pain or swelling out of proportion to training",
            false,
            "Stop training and seek medical assessment before resuming exercise."
        ),
        MARKED_POST_TRAINING_WEAKNESS(
            "MARKED_POST_TRAINING_WEAKNESS",
            "Marked weakness, swelling, or loss of function after training",
            false,
            "Stop loading the affected region and arrange medical assessment."
        ),
        ACUTE_JOINT_SWELLING_OR_INSTABILITY(
            "ACUTE_JOINT_SWELLING_OR_INSTABILITY",
            "Joint swelling, locking, catching, or giving way",
            false,
            "Stop affected movements immediately and have the joint assessed by a clinician."
        ),
        SHARP_PAIN_DURING_MOVEMENT(
            "SHARP_PAIN_DURING_MOVEMENT",
            "Sharp, stabbing, or pinching pain during movement",
            false,
            "Stop the triggering exercise immediately. Do not push through sharp pain."
        );

        companion object {
            fun fromKey(raw: String): SafetyRedFlag? =
                entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) }

            fun parseCsv(csv: String): List<SafetyRedFlag> =
                csv.split(",").mapNotNull { fromKey(it) }.distinct()
        }
    }

    data class ReadinessInput(
        val localDate: String,
        val sleepHoursSelfReported: Double? = null,
        val importedSleepLog: SleepLogEntity? = null,
        val existingRecoveryLog: RecoveryLogEntity? = null,
        val energyRating: Int? = null, // 1..5
        val sorenessRating: Int? = null, // 1..5 (5 = very sore)
        val fatigueRating: Int? = null, // 1..5 (5 = very fatigued)
        val jointDiscomfortPresent: Boolean = false,
        val availableMinutes: Int = 45,
        val reportedRedFlags: List<SafetyRedFlag> = emptyList(),
        val activeDiscomfortReports: List<BodyDiscomfortReportEntity> = emptyList(),
        val recent7DayWorkingSets: Int? = null,
        val prior28DayWeeklyAvgSets: Double? = null,
        val profile: UserPersonalizationProfileEntity? = null
    )

    data class ExerciseModificationSuggestion(
        val originalExerciseId: String,
        val originalExerciseName: String,
        val affectedRegions: List<BodyMapRegion>,
        val actionLabel: String, // "Skip / Rest Region", "Swap Exercise", "Reduce Load & ROM"
        val rationale: String,
        val safeAlternativeIds: List<String>,
        val safeAlternativeNames: List<String>
    )

    data class GuardianEvaluation(
        val decisionState: GuardianDecisionState,
        val headline: String,
        val guidanceBody: String,
        val urgentActionNotice: String?,
        val selfReportedFacts: List<String>,
        val calculatedMetrics: List<String>,
        val missingDataNotices: List<String>,
        val detectedRedFlags: List<SafetyRedFlag>,
        val affectedRegions: Set<BodyMapRegion>,
        val regionStates: Map<BodyMapRegion, BodyRegionVisualState>,
        val flaggedExerciseIds: Set<String>,
        val safeModifications: List<ExerciseModificationSuggestion>,
        val allowProceedWithTraining: Boolean,
        val allowAutoCooldownStretch: Boolean,
        val streakProtected: Boolean,
        val resolvedSleepHours: Double?,
        val resolvedSleepSource: String, // IMPORTED, SELF_REPORTED, MISSING
        val disclaimer: String = NON_MEDICAL_DISCLAIMER
    )

    /**
     * Evaluates pre-workout readiness & Beast Guardian safety deterministically and offline.
     */
    fun evaluateReadinessAndSafety(
        input: ReadinessInput,
        plannedExercises: List<ExerciseEntity>,
        allExercises: List<ExerciseEntity>
    ): GuardianEvaluation {
        val selfReported = mutableListOf<String>()
        val calculated = mutableListOf<String>()
        val missing = mutableListOf<String>()

        // 1. Resolve sleep source honestly (imported vs self-reported vs missing)
        val (sleepHours, sleepSource) = when {
            input.sleepHoursSelfReported != null && input.sleepHoursSelfReported > 0.0 -> {
                selfReported.add("Self-reported sleep: ${"%.1f".format(input.sleepHoursSelfReported)} h")
                input.sleepHoursSelfReported to "SELF_REPORTED"
            }
            input.importedSleepLog != null && input.importedSleepLog.durationHours > 0.0 -> {
                selfReported.add("Logged sleep record (${input.importedSleepLog.localDate}): ${"%.1f".format(input.importedSleepLog.durationHours)} h")
                input.importedSleepLog.durationHours to "IMPORTED"
            }
            else -> {
                missing.add("Sleep duration not logged for today — readiness assessment does not assume rested status.")
                null to "MISSING"
            }
        }

        val energy = input.energyRating ?: input.existingRecoveryLog?.energyRating
        val soreness = input.sorenessRating ?: input.existingRecoveryLog?.sorenessRating
        val fatigue = input.fatigueRating ?: input.existingRecoveryLog?.stressRating

        if (energy != null) selfReported.add("Energy rating: $energy/5") else missing.add("Energy rating not reported.")
        if (soreness != null) selfReported.add("General muscle soreness: $soreness/5") else missing.add("Soreness rating not reported.")
        if (fatigue != null) selfReported.add("Fatigue / strain rating: $fatigue/5") else missing.add("Fatigue rating not reported.")

        val activeReports = input.activeDiscomfortReports.filter { it.isActive }
        if (activeReports.isEmpty()) {
            missing.add("No body discomfort regions logged — unreported regions are marked Unknown (not medically cleared).")
        } else {
            activeReports.forEach { r ->
                val regionName = BodyMapRegion.fromKey(r.bodyRegion)?.displayName ?: r.bodyRegion
                selfReported.add("$regionName (${r.side.lowercase()}): ${r.reportKind.lowercase().replace('_', ' ')} ${r.severity}/5")
            }
        }

        // 2. Build Body Map visual state map (NEVER green/cleared)
        val regionStates = BodyMapRegion.entries.associateWith { region ->
            val matching = activeReports.filter { BodyMapRegion.fromKey(it.bodyRegion) == region }
            when {
                matching.any { it.isClinicianRestriction || it.reportKind == "CLINICIAN_RESTRICTION" } ->
                    BodyRegionVisualState.CLINICIAN_RESTRICTION
                matching.any { it.reportKind == "PAIN" } ->
                    BodyRegionVisualState.REPORTED_PAIN
                matching.any { it.reportKind == "SORENESS" } ->
                    BodyRegionVisualState.REPORTED_SORENESS
                else -> BodyRegionVisualState.UNKNOWN_UNREPORTED
            }
        }

        val affectedRegions = regionStates
            .filterValues { it != BodyRegionVisualState.UNKNOWN_UNREPORTED }
            .keys

        // 3. Detect red flags (explicit checkboxes + swelling/sudden severe pain in discomfort reports)
        val redFlags = LinkedHashSet<SafetyRedFlag>(input.reportedRedFlags)
        activeReports.forEach { r ->
            if (r.hasSwelling) redFlags.add(SafetyRedFlag.ACUTE_JOINT_SWELLING_OR_INSTABILITY)
            if (r.reportKind == "PAIN" && r.severity >= 4 && r.onset == "SUDDEN") {
                redFlags.add(SafetyRedFlag.SHARP_PAIN_DURING_MOVEMENT)
            }
        }

        // 4. Calculated training workload spike metric (strictly labeled calculated)
        var volumeSpikeFlag = false
        if (input.recent7DayWorkingSets != null && input.prior28DayWeeklyAvgSets != null && input.prior28DayWeeklyAvgSets > 0.0) {
            val ratio = input.recent7DayWorkingSets.toDouble() / input.prior28DayWeeklyAvgSets
            calculated.add("7-day working sets: ${input.recent7DayWorkingSets} vs 4-week weekly avg ${"%.1f".format(input.prior28DayWeeklyAvgSets)} (${"%.2f".format(ratio)}x)")
            if (ratio >= 1.35 && input.recent7DayWorkingSets >= 12) {
                volumeSpikeFlag = true
            }
        } else {
            missing.add("Insufficient multi-week training volume history to compute workload ratio.")
        }

        // 5. Clinical safety flags from personalization profile
        val safetyFlags = input.profile?.safetyFlagsCsv?.uppercase().orEmpty()
        val hasClinicalCaution = safetyFlags.contains("PREGNANCY") ||
            safetyFlags.contains("POSTPARTUM") ||
            safetyFlags.contains("MEDICAL_SUPERVISION")
        if (hasClinicalCaution) {
            selfReported.add("Active clinical safety guardrail on profile — conservative modifications prioritized.")
        }

        // 6. Compute conservative decision state
        val hasEmergencyFlag = redFlags.any { it.isEmergency }
        val hasMedicalFlag = redFlags.any { !it.isEmergency && it != SafetyRedFlag.SHARP_PAIN_DURING_MOVEMENT }
        val hasSeverePainOrClinician = activeReports.any {
            it.isClinicianRestriction ||
                it.reportKind == "CLINICIAN_RESTRICTION" ||
                (it.reportKind == "PAIN" && it.severity >= 4)
        }
        val hasModeratePain = activeReports.any { it.reportKind == "PAIN" && it.severity in 2..3 } ||
            input.jointDiscomfortPresent ||
            SafetyRedFlag.SHARP_PAIN_DURING_MOVEMENT in redFlags
        val hasHighFatigueOrLowSleep = (sleepHours != null && sleepHours < 5.5) ||
            (energy != null && energy <= 2) ||
            (soreness != null && soreness >= 4) ||
            (fatigue != null && fatigue >= 4) ||
            volumeSpikeFlag

        // Identify affected exercises & strictly compatible safe modifications
        val safeModifications = suggestSafeModifications(
            plannedExercises = plannedExercises,
            allExercises = allExercises,
            activeReports = activeReports,
            affectedRegions = affectedRegions
        )
        val flaggedIds = safeModifications.map { it.originalExerciseId }.toSet()

        val decisionState = when {
            hasEmergencyFlag -> GuardianDecisionState.EMERGENCY_GUIDANCE
            hasMedicalFlag -> GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT
            hasSeverePainOrClinician || SafetyRedFlag.SHARP_PAIN_DURING_MOVEMENT in redFlags ->
                GuardianDecisionState.STOP_AFFECTED_ACTIVITY
            hasModeratePain || hasHighFatigueOrLowSleep || flaggedIds.isNotEmpty() || hasClinicalCaution ->
                GuardianDecisionState.MODIFICATION_SUGGESTED
            else -> GuardianDecisionState.NO_REPORTED_CONCERN
        }

        val (headline, guidanceBody, urgentNotice) = when (decisionState) {
            GuardianDecisionState.EMERGENCY_GUIDANCE -> Triple(
                "Stop Training Immediately — Seek Urgent Medical Care",
                redFlags.filter { it.isEmergency }.joinToString(" ") { it.guidance },
                "Do NOT attempt warm-ups, main sets, or cooldown stretching right now. Seek urgent or emergency medical evaluation immediately. Your streak and missions are automatically protected."
            )
            GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT -> Triple(
                "Pause Training — Medical Assessment Recommended",
                redFlags.joinToString(" ") { it.guidance },
                "Pause affected training and have your symptoms evaluated by a qualified healthcare professional before resuming. Stopping for safety never breaks your streak."
            )
            GuardianDecisionState.STOP_AFFECTED_ACTIVITY -> Triple(
                "Stop Loading Affected Region(s)",
                "You logged pain, sharp discomfort, or a clinician restriction affecting ${affectedRegions.joinToString(", ") { it.displayName }}. Skip exercises loading those regions rather than pushing through pain.",
                "Do not stretch or load a painful/restricted region as self-treatment. You may stop the workout safely (streak protected) or perform only unaffected movements."
            )
            GuardianDecisionState.MODIFICATION_SUGGESTED -> Triple(
                "Conservative Training Modification Suggested",
                buildString {
                    if (flaggedIds.isNotEmpty()) {
                        append("${flaggedIds.size} planned exercise(s) overlap with your reported soreness or discomfort. ")
                    }
                    if (hasHighFatigueOrLowSleep) {
                        append("Low sleep, high fatigue, or a recent workload jump was noted — consider reducing working sets by 20–30% or keeping 2–3 reps in reserve. ")
                    }
                    if (hasClinicalCaution) {
                        append("Follow your clinician's guidance and avoid straining or breath-holding.")
                    }
                }.trim(),
                null
            )
            GuardianDecisionState.NO_REPORTED_CONCERN -> Triple(
                "No Reported Concern Logged Today",
                "Based on the information you shared, no specific training stop flags were detected. Start with your PRIME warm-up and stop immediately if any sharp pain or unusual symptoms appear.",
                null
            )
        }

        val allowProceed = decisionState != GuardianDecisionState.EMERGENCY_GUIDANCE &&
            decisionState != GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT
        val allowAutoCooldown = decisionState == GuardianDecisionState.NO_REPORTED_CONCERN ||
            decisionState == GuardianDecisionState.MODIFICATION_SUGGESTED

        return GuardianEvaluation(
            decisionState = decisionState,
            headline = headline,
            guidanceBody = guidanceBody,
            urgentActionNotice = urgentNotice,
            selfReportedFacts = selfReported,
            calculatedMetrics = calculated,
            missingDataNotices = missing,
            detectedRedFlags = redFlags.toList(),
            affectedRegions = affectedRegions,
            regionStates = regionStates,
            flaggedExerciseIds = flaggedIds,
            safeModifications = safeModifications,
            allowProceedWithTraining = allowProceed,
            allowAutoCooldownStretch = allowAutoCooldown,
            streakProtected = decisionState != GuardianDecisionState.NO_REPORTED_CONCERN,
            resolvedSleepHours = sleepHours,
            resolvedSleepSource = sleepSource
        )
    }

    /**
     * Checks whether a given exercise loads or stresses a given body region.
     * Deliberately conservative: e.g., knee pain flags squats, lunges, leg press, leg extensions,
     * step-ups, jumping, AND cycling/treadmill inclines rather than blindly assuming cardio is safe.
     */
    fun exerciseLoadsRegion(exercise: ExerciseEntity, region: BodyMapRegion): Boolean {
        val text = "${exercise.id} ${exercise.name} ${exercise.primaryMuscle} ${exercise.secondaryMuscles} ${exercise.equipment}".lowercase()
        return when (region) {
            BodyMapRegion.NECK ->
                text.contains("back_squat") || text.contains("ohp") || text.contains("shoulder_press") ||
                    text.contains("crunch") || text.contains("shrug") || text.contains("neck")
            BodyMapRegion.SHOULDERS ->
                text.contains("press") || text.contains("shoulder") || text.contains("delt") ||
                    text.contains("dip") || text.contains("push_up") || text.contains("push-up") ||
                    text.contains("pull_up") || text.contains("pulldown") || text.contains("fly") ||
                    text.contains("thruster") || text.contains("plank") || text.contains("swing") ||
                    text.contains("overhead") || text.contains("lateral_raise") || text.contains("pec")
            BodyMapRegion.CHEST ->
                text.contains("chest") || text.contains("bench") || text.contains("push_up") ||
                    text.contains("push-up") || text.contains("pec") || text.contains("dip") || text.contains("fly")
            BodyMapRegion.UPPER_BACK ->
                text.contains("row") || text.contains("pull_up") || text.contains("pulldown") ||
                    text.contains("deadlift") || text.contains("rear_delt") || text.contains("face_pull") ||
                    text.contains("pull_apart") || text.contains("farmer")
            BodyMapRegion.LOWER_BACK ->
                text.contains("deadlift") || text.contains("rdl") || text.contains("back_squat") ||
                    text.contains("front_squat") || text.contains("bent_over") || text.contains("swing") ||
                    text.contains("back_extension") || text.contains("rowing") || text.contains("thruster") ||
                    text.contains("hip_thrust")
            BodyMapRegion.ELBOWS ->
                text.contains("curl") || text.contains("triceps") || text.contains("skullcrusher") ||
                    text.contains("dip") || text.contains("press") || text.contains("push_up") ||
                    text.contains("pull_up") || text.contains("row")
            BodyMapRegion.WRISTS ->
                text.contains("push_up") || text.contains("push-up") || text.contains("bench") ||
                    text.contains("front_squat") || text.contains("curl") || text.contains("barbell") ||
                    text.contains("plank") || text.contains("farmer") || text.contains("mountain_climber")
            BodyMapRegion.HIPS ->
                text.contains("squat") || text.contains("lunge") || text.contains("deadlift") ||
                    text.contains("rdl") || text.contains("hip") || text.contains("glute") ||
                    text.contains("step_up") || text.contains("swing") || text.contains("leg_press")
            BodyMapRegion.GLUTES ->
                text.contains("glute") || text.contains("hip_thrust") || text.contains("squat") ||
                    text.contains("lunge") || text.contains("deadlift") || text.contains("rdl") ||
                    text.contains("step_up") || text.contains("swing")
            BodyMapRegion.QUADS ->
                text.contains("quad") || text.contains("squat") || text.contains("lunge") ||
                    text.contains("leg_press") || text.contains("leg_extension") || text.contains("step_up") ||
                    text.contains("thruster") || text.contains("rowing")
            BodyMapRegion.HAMSTRINGS ->
                text.contains("hamstring") || text.contains("deadlift") || text.contains("rdl") ||
                    text.contains("leg_curl") || text.contains("glute_bridge") || text.contains("swing") ||
                    text.contains("back_extension")
            BodyMapRegion.KNEES ->
                text.contains("squat") || text.contains("lunge") || text.contains("leg_press") ||
                    text.contains("leg_extension") || text.contains("leg_curl") || text.contains("step_up") ||
                    text.contains("jump") || text.contains("treadmill") || text.contains("cycl") ||
                    text.contains("mountain_climber") || text.contains("thruster") || text.contains("rowing")
            BodyMapRegion.CALVES ->
                text.contains("calf") || text.contains("jump") || text.contains("treadmill") ||
                    text.contains("walk") || text.contains("lunge") || text.contains("farmer")
            BodyMapRegion.ANKLES ->
                text.contains("calf") || text.contains("jump") || text.contains("squat") ||
                    text.contains("lunge") || text.contains("treadmill") || text.contains("step_up") ||
                    text.contains("farmer")
            BodyMapRegion.FEET ->
                text.contains("calf") || text.contains("jump") || text.contains("treadmill") ||
                    text.contains("farmer") || text.contains("lunge")
        }
    }

    /**
     * Suggests strictly compatible exercise modifications (skip, reduce, or swap to an exercise
     * that does NOT load any reported painful/restricted region).
     */
    fun suggestSafeModifications(
        plannedExercises: List<ExerciseEntity>,
        allExercises: List<ExerciseEntity>,
        activeReports: List<BodyDiscomfortReportEntity>,
        affectedRegions: Set<BodyMapRegion>
    ): List<ExerciseModificationSuggestion> {
        if (affectedRegions.isEmpty()) return emptyList()
        val painOrRestrictedRegions = activeReports
            .filter { it.isActive && (it.reportKind == "PAIN" || it.reportKind == "CLINICIAN_RESTRICTION" || it.isClinicianRestriction) }
            .mapNotNull { BodyMapRegion.fromKey(it.bodyRegion) }
            .toSet()

        return plannedExercises.mapNotNull { ex ->
            val overlapping = affectedRegions.filter { exerciseLoadsRegion(ex, it) }
            if (overlapping.isEmpty()) return@mapNotNull null

            val hitsPainOrRestriction = overlapping.any { it in painOrRestrictedRegions }
            val safeAlts = allExercises.filter { candidate ->
                candidate.id != ex.id &&
                    affectedRegions.none { region -> exerciseLoadsRegion(candidate, region) } &&
                    (candidate.primaryMuscle.equals(ex.primaryMuscle, ignoreCase = true) ||
                        candidate.primaryMuscle.equals("Core", ignoreCase = true) ||
                        candidate.primaryMuscle.equals("Mobility", ignoreCase = true))
            }.take(2)

            val action = when {
                hitsPainOrRestriction && safeAlts.isEmpty() -> "Skip / Rest Affected Region"
                hitsPainOrRestriction -> "Stop & Swap to Unaffected Movement"
                else -> "Reduce Load / Volume (Soreness)"
            }

            val regionLabels = overlapping.joinToString(", ") { it.displayName }
            val rationale = if (hitsPainOrRestriction) {
                "Loads reported painful/restricted region ($regionLabels). Skip this movement or choose an unaffected alternative."
            } else {
                "Targets sore region ($regionLabels). Consider trimming 1–2 sets or lowering load while monitoring comfort."
            }

            ExerciseModificationSuggestion(
                originalExerciseId = ex.id,
                originalExerciseName = ex.name,
                affectedRegions = overlapping,
                actionLabel = action,
                rationale = rationale,
                safeAlternativeIds = safeAlts.map { it.id },
                safeAlternativeNames = safeAlts.map { it.name }
            )
        }
    }

    /**
     * Builds a Room entity for logging the readiness check-in while clearly tagging sleep source
     * and Guardian decision state.
     */
    fun toReadinessCheckinEntity(
        input: ReadinessInput,
        evaluation: GuardianEvaluation,
        sessionId: Long? = null
    ): WorkoutReadinessCheckinEntity = WorkoutReadinessCheckinEntity(
        sessionId = sessionId,
        localDate = input.localDate,
        sleepHours = evaluation.resolvedSleepHours,
        sleepDataSource = evaluation.resolvedSleepSource,
        energyRating = input.energyRating ?: input.existingRecoveryLog?.energyRating ?: 3,
        sorenessRating = input.sorenessRating ?: input.existingRecoveryLog?.sorenessRating ?: 2,
        fatigueRating = input.fatigueRating ?: input.existingRecoveryLog?.stressRating ?: 2,
        jointDiscomfortPresent = input.jointDiscomfortPresent || evaluation.affectedRegions.isNotEmpty(),
        availableMinutes = input.availableMinutes.coerceIn(10, 120),
        redFlagsCsv = evaluation.detectedRedFlags.joinToString(",") { it.key },
        affectedRegionsCsv = evaluation.affectedRegions.joinToString(",") { it.key },
        guardianDecisionState = evaluation.decisionState.name
    )

    /**
     * Privacy-safe summary for Android home-screen widgets & lock-screen notifications.
     * NEVER exposes body region names, injury notes, pain severity, or reproductive health details.
     */
    fun sanitizeForWidgetOrNotification(decisionState: GuardianDecisionState): String = when (decisionState) {
        GuardianDecisionState.NO_REPORTED_CONCERN -> "Ready"
        GuardianDecisionState.MODIFICATION_SUGGESTED -> "Adapted Session"
        GuardianDecisionState.STOP_AFFECTED_ACTIVITY -> "Safety Check Active"
        GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT,
        GuardianDecisionState.EMERGENCY_GUIDANCE -> "Session Paused"
    }

    /**
     * Evaluates recent working sets strictly excluding warm-up sets (`isWarmup = true`)
     * so ramp-up sets NEVER inflate volume-spike warnings or recovery fatigue calculations.
     */
    fun countWorkingSetsOnly(sets: List<WorkoutSetEntity>): Int =
        sets.count { it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) }
}
