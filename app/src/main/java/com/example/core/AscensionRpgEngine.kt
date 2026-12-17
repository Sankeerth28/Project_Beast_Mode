package com.example.core

import com.example.data.db.*
import kotlin.math.roundToInt

/**
 * Phase 7B — Unified Ascension 4.0 RPG Progression Engine.
 *
 * Ethical & Safety Commitments:
 * 1. All 7 Virtual Gameplay Attributes are explicitly labeled non-clinical gameplay metrics.
 *    Users can hide them anytime, and medical/injury/pregnancy/ED-support rest periods NEVER
 *    impose attribute or streak penalties.
 * 2. All 6 Skill Tree branches unlock cosmetics, titles, aura themes, and educational milestones
 *    ONLY — never gating workouts, nutrition tools, Beast Guardian, or Women's Health.
 * 3. Cosmetics are 100% progression-earned (zero loot boxes, gambling, or pay-to-win).
 * 4. Quests and Boss Campaigns can be replaced or paused anytime with zero penalty and never
 *    incentivize extreme restriction, dehydration, or training through pain.
 */
object AscensionRpgEngine {

    enum class CosmeticSlot(val key: String, val label: String) {
        ARMOR_FINISH("ARMOR_FINISH", "Armour Finish"),
        CROWN("CROWN", "Crown & Crest"),
        CAPE("CAPE", "Cloak & Mantle"),
        AURA("AURA", "Ascension Aura"),
        PEDESTAL("PEDESTAL", "Sanctuary Pedestal"),
        POSE("POSE", "Chamber Idle Stance")
    }

    data class CosmeticRewardSpec(
        val cosmeticId: String,
        val slot: CosmeticSlot,
        val displayName: String,
        val description: String,
        val unlockConditionLabel: String,
        val requiredRankIndex: Int = 0,
        val unlockedByDefault: Boolean = false
    )

    data class VirtualRpgAttribute(
        val key: String,
        val label: String,
        val score: Int, // 0..100 gameplay score
        val tierLabel: String,
        val basisSummary: String,
        val restProtected: Boolean = false,
        val isNonClinicalGameplayMetric: Boolean = true
    )

    data class SkillBranchSummary(
        val branchKey: String,
        val displayName: String,
        val tagline: String,
        val unlockedCount: Int,
        val totalCount: Int,
        val nodes: List<SkillTreeNodeEntity>
    )

    data class RpgSnapshot(
        val attributes: List<VirtualRpgAttribute>,
        val restProtectionActive: Boolean,
        val restProtectionReason: String?,
        val skillBranches: List<SkillBranchSummary>,
        val activeQuests: List<RpgQuestEntity>,
        val completedQuestsCount: Int,
        val campaigns: List<RpgCampaignEntity>,
        val unlockedCosmeticIds: Set<String>
    )

    // =========================================================================
    // 1. HONEST PROGRESSION-EARNED COSMETIC CATALOG (24 ITEMS — ZERO LOOT BOXES)
    // =========================================================================

    val COSMETIC_CATALOG: List<CosmeticRewardSpec> = listOf(
        // Armour Finishes
        CosmeticRewardSpec("default_rank", CosmeticSlot.ARMOR_FINISH, "Rank Native Finish", "Matches your current Ascension rank material.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("armor_bronze_spartan", CosmeticSlot.ARMOR_FINISH, "Spartan Burnished Bronze", "Warm hammered bronze & antique gold plate.", "Reach Rank 3 (Warrior) or 1,500 XP", 2),
        CosmeticRewardSpec("armor_obsidian_gold", CosmeticSlot.ARMOR_FINISH, "Sovereign Obsidian-Gold", "Matte obsidian steel with radiant gold trim.", "Reach Rank 5 (Titan) or Complete Forge Campaign", 4),
        CosmeticRewardSpec("armor_emerald_forge", CosmeticSlot.ARMOR_FINISH, "Electric Forge Emerald", "Deep emerald titanium with electric lime accents.", "Unlock Mobility or Fuel Skill Tier 2", 3),
        CosmeticRewardSpec("armor_platinum_aegis", CosmeticSlot.ARMOR_FINISH, "Celestial Platinum Aegis", "Brushed platinum bevels with cyan energy trim.", "Reach Rank 7 (Ascendant)", 6),
        CosmeticRewardSpec("armor_marble_olympus", CosmeticSlot.ARMOR_FINISH, "Olympian Ivory Marble", "Sculpted ivory marble framed in gold filigree.", "Reach Rank 8 (Demigod / Paragon)", 7),

        // Crowns & Crests
        CosmeticRewardSpec("default_rank", CosmeticSlot.CROWN, "Rank Native Crest", "Appears automatically from Level 6 Olympian upward.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("crown_none", CosmeticSlot.CROWN, "No Crown / Bare Helm", "Clean unencumbered silhouette.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("crown_spartan_laurel", CosmeticSlot.CROWN, "Laurel Crest of Discipline", "Forged laurel crest earned through consistency.", "Complete Discipline Trials or Reach 2,500 XP", 3),
        CosmeticRewardSpec("crown_sovereign_gold", CosmeticSlot.CROWN, "Sovereign Sunburst Crown", "Radiant sovereign diadem for dedicated athletes.", "Reach Rank 6 (Olympian)", 5),
        CosmeticRewardSpec("crown_celestial_halo", CosmeticSlot.CROWN, "Celestial Apex Diadem", "Legacy crown earned at the highest ranks.", "Reach Rank 9 (Sovereign / Greek God)", 8),

        // Capes & Cloaks
        CosmeticRewardSpec("default_rank", CosmeticSlot.CAPE, "Rank Native Cloak", "Equips automatically from Level 4 onward.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("cape_none", CosmeticSlot.CAPE, "No Cloak", "Minimalist athletic training profile.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("cape_crimson_spartan", CosmeticSlot.CAPE, "Crimson Vanguard Cloak", "Classic deep-crimson warrior mantle.", "Reach Rank 4 or Log 5 Workouts", 3),
        CosmeticRewardSpec("cape_emerald_vanguard", CosmeticSlot.CAPE, "Emerald Sentinel Mantle", "Forest-emerald recovery & mobility cloak.", "Complete 3 Prime/Recovery Lifecycles", 2),
        CosmeticRewardSpec("cape_obsidian_sovereign", CosmeticSlot.CAPE, "Obsidian Sovereign Mantle", "Matte obsidian cloak for high-discipline runs.", "Reach Rank 6 or 10,000 XP", 5),
        CosmeticRewardSpec("cape_ivory_paragon", CosmeticSlot.CAPE, "Ivory Paragon Mantle", "Ceremonial ivory cloak for apex mastery.", "Reach Rank 8", 7),

        // Ascension Auras
        CosmeticRewardSpec("default_rank", CosmeticSlot.AURA, "Rank Native Aura", "Luminous halo activating at Rank 7 Ascendant.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("aura_none", CosmeticSlot.AURA, "No Aura (Grounded)", "Disable halo ring for grounded realism.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("aura_electric_lime", CosmeticSlot.AURA, "Electric Lime Pulse", "Signature Beast Mode kinetic lime halo.", "Complete 3 Daily Quests", 1),
        CosmeticRewardSpec("aura_solar_gold", CosmeticSlot.AURA, "Solar Gold Sanctuary", "Warm golden sanctuary light ring.", "Reach Rank 5 or Complete Consistency Campaign", 4),
        CosmeticRewardSpec("aura_system_cyan", CosmeticSlot.AURA, "System Blue Meridian", "Precision cyan aura for recovery & clarity.", "Log 7 Sleep / Recovery Check-ins", 2),
        CosmeticRewardSpec("aura_violet_aether", CosmeticSlot.AURA, "Aether Violet Crown", "Deep ultraviolet meditation & focus halo.", "Unlock Recovery Mastery Tier 2", 4),

        // Pedestals
        CosmeticRewardSpec("default_rank", CosmeticSlot.PEDESTAL, "Obsidian Sanctuary Base", "Classic matte obsidian chamber pedestal.", "Unlocked at Start", 0, true),
        CosmeticRewardSpec("pedestal_gold_sanctuary", CosmeticSlot.PEDESTAL, "Gilded Sanctuary Ring", "Metallic gold rim pedestal.", "Reach Rank 2 (Recruit)", 1),
        CosmeticRewardSpec("pedestal_electric_lime", CosmeticSlot.PEDESTAL, "Kinetic Lime Arena", "Electric lime illuminated base ring.", "Log 3 Workouts or 500 XP", 1),
        CosmeticRewardSpec("pedestal_platinum_cyber", CosmeticSlot.PEDESTAL, "Platinum Meridian Ring", "Cool cyan-platinum telemetry base.", "Reach Rank 6 (Olympian)", 5)
    )

    // =========================================================================
    // 2. 6-BRANCH SKILL TREE (18 NODES — COSMETICS, TITLES & INSIGHTS ONLY)
    // =========================================================================

    fun defaultSkillTreeSeed(): List<SkillTreeNodeEntity> = listOf(
        // Branch 1: Strength Mastery
        SkillTreeNodeEntity("str_1", "STRENGTH", "Iron Foundation", "Complete 3 strength workouts. Unlocks Bronze Forge badge & Training Prep flair.", false, null, 250, "3 workouts logged"),
        SkillTreeNodeEntity("str_2", "STRENGTH", "Progressive Overload Tactician", "Record 3 Personal Records. Unlocks Sovereign Obsidian-Gold armour finish.", false, null, 1500, "3 PRs achieved"),
        SkillTreeNodeEntity("str_3", "STRENGTH", "Titan of Tonnage", "Complete 25 strength sessions. Unlocks Title 'Iron Sovereign'.", false, null, 5000, "25 workouts logged"),

        // Branch 2: Endurance Engine
        SkillTreeNodeEntity("end_1", "ENDURANCE", "Stride Initiator", "Log 3 cardio sessions or 30,000 weekly steps. Unlocks Kinetic Lime Pedestal.", false, null, 250, "3 cardio sessions or 30k steps"),
        SkillTreeNodeEntity("end_2", "ENDURANCE", "Aerobic Engine", "Log 10 cardio sessions. Unlocks Emerald Vanguard cloak.", false, null, 1500, "10 cardio sessions"),
        SkillTreeNodeEntity("end_3", "ENDURANCE", "Relentless Horizon", "Reach 100,000 logged steps. Unlocks Title 'Relentless Strider'.", false, null, 4500, "100,000 lifetime steps"),

        // Branch 3: Fuel Discipline
        SkillTreeNodeEntity("fuel_1", "FUEL", "Precision Fuelling", "Log 5 balanced meals. Unlocks Electric Lime Aura.", false, null, 200, "5 food logs"),
        SkillTreeNodeEntity("fuel_2", "FUEL", "Macro Architect", "Log 30 meals or 5 Fuel Scans. Unlocks Electric Forge Emerald armour.", false, null, 1200, "30 food logs"),
        SkillTreeNodeEntity("fuel_3", "FUEL", "Alchemist of Sustenance", "Hit hydration target 10 days. Unlocks Title 'Master of Fuel'.", false, null, 3500, "10 hydrated days"),

        // Branch 4: Mobility & Resilience
        SkillTreeNodeEntity("mob_1", "MOBILITY", "Prime & Prepare", "Complete 2 Pre-Workout Prime warm-ups. Unlocks Emerald Vanguard cloak.", false, null, 200, "2 Prime sessions"),
        SkillTreeNodeEntity("mob_2", "MOBILITY", "Joint Guardian", "Complete 5 Prime/Reset mobility flows. Unlocks System Blue Meridian aura.", false, null, 1000, "5 Prime/Reset logs"),
        SkillTreeNodeEntity("mob_3", "MOBILITY", "Unbreakable Frame", "Complete 15 lifecycle prep/cooldown logs. Unlocks Title 'Resilient Vanguard'.", false, null, 3000, "15 lifecycle logs"),

        // Branch 5: Recovery Mastery
        SkillTreeNodeEntity("rec_1", "RECOVERY", "Rest Is Training", "Log 3 sleep or recovery check-ins. Unlocks Meditation Recovery pose preset.", false, null, 200, "3 sleep/recovery logs"),
        SkillTreeNodeEntity("rec_2", "RECOVERY", "Sanctuary Steward", "Log 10 sleep/recovery logs. Unlocks Aether Violet aura.", false, null, 1200, "10 sleep/recovery logs"),
        SkillTreeNodeEntity("rec_3", "RECOVERY", "Master of Restoration", "Log 30 sleep/recovery logs. Unlocks Title 'Sanctuary Sage'.", false, null, 3500, "30 sleep/recovery logs"),

        // Branch 6: Consistency & Focus
        SkillTreeNodeEntity("con_1", "CONSISTENCY", "Daily Ritual", "Complete 5 habit check-ins. Unlocks Gilded Sanctuary Pedestal.", false, null, 200, "5 habit logs"),
        SkillTreeNodeEntity("con_2", "CONSISTENCY", "Unbroken Rhythm", "Complete 5 RPG Quests. Unlocks Laurel Crest of Discipline.", false, null, 1500, "5 quests completed"),
        SkillTreeNodeEntity("con_3", "CONSISTENCY", "Ascension Legend", "Reach 10,000 lifetime XP. Unlocks Obsidian Sovereign Mantle.", false, null, 10000, "10,000 lifetime XP")
    )

    // =========================================================================
    // 3. OPTIONAL PAUSABLE BOSS CAMPAIGNS (6 CAMPAIGNS — ZERO PENALTY ON PAUSE)
    // =========================================================================

    fun defaultCampaignSeed(): List<RpgCampaignEntity> = listOf(
        RpgCampaignEntity("camp_discipline", "Discipline Trials", "Guardian of Excuses", "CONSISTENCY", 5, 0, "ACTIVE", false, "", null),
        RpgCampaignEntity("camp_strength", "Forge of Strength", "Iron Colossus", "STRENGTH", 6, 0, "NOT_STARTED", false, "", null),
        RpgCampaignEntity("camp_mobility", "Temple of Mobility", "Stiffness Sentinel", "MOBILITY", 5, 0, "NOT_STARTED", false, "", null),
        RpgCampaignEntity("camp_guardian", "Guardian's Path", "Overtraining Phantom", "RECOVERY", 5, 0, "NOT_STARTED", false, "", null),
        RpgCampaignEntity("camp_consistency", "Consistency Campaign", "Inertia Titan", "CONSISTENCY", 7, 0, "NOT_STARTED", false, "", null),
        RpgCampaignEntity("camp_ascension", "Ascension Trials", "Shadow of Doubt", "STRENGTH", 8, 0, "NOT_STARTED", false, "", null)
    )

    // =========================================================================
    // 4. DYNAMIC QUEST GENERATOR (DAILY / WEEKLY / RECOVERY / COMEBACK)
    // =========================================================================

    fun generateFreshQuestsForDate(
        todayIso: String,
        hasActiveSafetyOrInjury: Boolean,
        isReturningAfterGap: Boolean
    ): List<RpgQuestEntity> {
        val list = mutableListOf<RpgQuestEntity>()
        val weekKey = todayIso.take(7) // YYYY-MM grouping for stable weekly/long-term IDs

        if (isReturningAfterGap) {
            list.add(
                RpgQuestEntity(
                    questId = "comeback_$todayIso",
                    cadence = "COMEBACK",
                    category = "CONSISTENCY",
                    title = "Gentle Comeback Step",
                    description = "Log any 1 healthy action today (hydration, short walk, meal, or mobility). Zero guilt, pure momentum.",
                    targetCount = 1,
                    currentProgress = 0,
                    rewardXp = 60,
                    rewardCosmeticId = "aura_electric_lime",
                    status = "ACTIVE",
                    createdDateIso = todayIso,
                    expiresDateIso = todayIso
                )
            )
        }

        // Safe daily quests (never incentivize restriction or pushing through pain)
        list.add(
            RpgQuestEntity(
                questId = "daily_hydration_$todayIso",
                cadence = "DAILY",
                category = "FUEL",
                title = "Vitality Reservoir",
                description = "Log at least 1,500 ml of water today.",
                targetCount = 1500,
                currentProgress = 0,
                rewardXp = 40,
                status = "ACTIVE",
                createdDateIso = todayIso,
                expiresDateIso = todayIso
            )
        )

        list.add(
            RpgQuestEntity(
                questId = "daily_fuel_$todayIso",
                cadence = "DAILY",
                category = "FUEL",
                title = "Mindful Fuelling",
                description = "Record at least 2 meals or snacks honestly today.",
                targetCount = 2,
                currentProgress = 0,
                rewardXp = 45,
                status = "ACTIVE",
                createdDateIso = todayIso,
                expiresDateIso = todayIso
            )
        )

        if (hasActiveSafetyOrInjury) {
            list.add(
                RpgQuestEntity(
                    questId = "daily_recovery_$todayIso",
                    cadence = "RECOVERY",
                    category = "RECOVERY",
                    title = "Beast Guardian Restoration",
                    description = "Log a readiness check-in, gentle mobility reset, or sleep recovery entry today.",
                    targetCount = 1,
                    currentProgress = 0,
                    rewardXp = 60,
                    rewardCosmeticId = "aura_system_cyan",
                    status = "ACTIVE",
                    createdDateIso = todayIso,
                    expiresDateIso = todayIso
                )
            )
        } else {
            list.add(
                RpgQuestEntity(
                    questId = "daily_train_or_prep_$todayIso",
                    cadence = "DAILY",
                    category = "TRAINING",
                    title = "Arena Readiness",
                    description = "Complete a workout session, cardio session, or Pre-Workout Prime warm-up today.",
                    targetCount = 1,
                    currentProgress = 0,
                    rewardXp = 75,
                    status = "ACTIVE",
                    createdDateIso = todayIso,
                    expiresDateIso = todayIso
                )
            )
        }

        // Weekly quests
        list.add(
            RpgQuestEntity(
                questId = "weekly_sessions_$weekKey",
                cadence = "WEEKLY",
                category = "TRAINING",
                title = "Weekly Warrior Cadence",
                description = "Complete 3 training or active recovery sessions this month/week cycle.",
                targetCount = 3,
                currentProgress = 0,
                rewardXp = 150,
                rewardCosmeticId = "pedestal_electric_lime",
                status = "ACTIVE",
                createdDateIso = todayIso,
                expiresDateIso = ""
            )
        )

        list.add(
            RpgQuestEntity(
                questId = "weekly_recovery_$weekKey",
                cadence = "WEEKLY",
                category = "RECOVERY",
                title = "Sanctuary Sleep & Rest",
                description = "Log 4 sleep or recovery entries to build sustainable resilience.",
                targetCount = 4,
                currentProgress = 0,
                rewardXp = 120,
                rewardCosmeticId = "aura_system_cyan",
                status = "ACTIVE",
                createdDateIso = todayIso,
                expiresDateIso = ""
            )
        )

        return list
    }

    // =========================================================================
    // 5. 7 VIRTUAL GAMEPLAY ATTRIBUTES (NON-CLINICAL, REST-PROTECTED)
    // =========================================================================

    fun computeVirtualAttributes(
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        stepLogs: List<StepLogEntity>,
        cardioSessions: List<CardioSessionEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        habitLogs: List<HabitLogEntity>,
        lifecycleLogs: List<WorkoutLifecycleLogEntity>,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity>,
        womensPrefs: WomensWellnessPreferencesEntity?,
        personalization: UserPersonalizationProfileEntity?,
        goals: FitnessGoalsEntity,
        todayIso: String
    ): Pair<List<VirtualRpgAttribute>, String?> {
        val safetyFlags = personalization?.safetyFlagsCsv.orEmpty().uppercase()
        val hasMedicalOrInjuryRest = activeDiscomfortReports.any { it.isActive && (it.severity >= 3 || it.isClinicianRestriction) }
        val hasPregnancyOrPostpartum = womensPrefs?.pregnancySafetyMode == true || womensPrefs?.postpartumRecoveryMode == true
        val hasEdSupport = safetyFlags.contains("EATING_DISORDER") || safetyFlags.contains("ED_SUPPORT")
        val restProtectionReason = when {
            hasPregnancyOrPostpartum -> "Rest-Protected Mode: Pregnancy / Postpartum safety active — zero attribute decay."
            hasMedicalOrInjuryRest -> "Rest-Protected Mode: Active Beast Guardian recovery alert — zero training penalty."
            hasEdSupport -> "Supportive Wellness Mode: Nutrition adherence scoring softened — zero food guilt."
            else -> null
        }

        val completedSessions = sessions.filter { it.isCompleted }
        val recentSessions14d = completedSessions.count { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..14 }
        val recentCardio14d = cardioSessions.count { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..14 }
        val recentStepsAvg = stepLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }
            .map { it.steps }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val recentSleepAvg = sleepLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }
            .map { it.durationHours }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val recentMobilityCount = lifecycleLogs.count {
            it.status == "COMPLETED" && it.phase in setOf("PRIME", "RESET", "RECOVER") &&
                DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..14
        }
        val recentHabits = habitLogs.count { it.isCompleted && DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }
        val activeDays14d = buildSet {
            completedSessions.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
            foodLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
            waterLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
            sleepLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
            habitLogs.filter { it.isCompleted && DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
            recoveryLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }.forEach { add(it.localDate) }
        }.size

        val recentFoodDays = foodLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }
            .groupBy { it.localDate }
        val recentWaterDays = waterLogs.filter { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 }
            .groupBy { it.localDate }
            .count { (_, logs) -> logs.sumOf { it.amountMl } >= (goals.waterTargetMl * 0.7).roundToInt() }

        // Rest floor ensures zero punitive drop during injury/medical/pregnancy rest
        val restFloor = if (restProtectionReason != null) 55 else 0

        val strengthScore = maxOf(
            restFloor,
            ((recentSessions14d * 14) + (prs.size.coerceAtMost(10) * 4)).coerceIn(0, 100)
        )
        val enduranceScore = maxOf(
            restFloor,
            ((recentCardio14d * 18) + ((recentStepsAvg / goals.stepsTarget.coerceAtLeast(3000)) * 55).roundToInt()).coerceIn(0, 100)
        )
        val disciplineScore = maxOf(
            restFloor,
            ((recentHabits * 5) + (activeDays14d * 4)).coerceIn(0, 100)
        )
        val consistencyScore = maxOf(
            restFloor,
            ((activeDays14d / 14.0) * 100.0).roundToInt().coerceIn(0, 100)
        )
        val mobilityScore = maxOf(
            restFloor,
            ((recentMobilityCount * 16) + (recoveryLogs.size.coerceAtMost(5) * 6)).coerceIn(0, 100)
        )
        val sleepComponent = if (recentSleepAvg > 0.0) {
            ((recentSleepAvg / goals.sleepHoursTarget.coerceAtLeast(6.5)) * 70.0).roundToInt()
        } else 0
        val recoveryScore = maxOf(
            restFloor,
            (sleepComponent + (recoveryLogs.count { DateUtils.daysBetweenIso(it.localDate, todayIso) in 0..13 } * 8)).coerceIn(0, 100)
        )
        val nutritionScore = if (hasEdSupport) {
            // Supportive mode rewards gentle nourishment check-ins without calorie targets
            maxOf(60, ((recentFoodDays.size * 6) + (recentWaterDays * 5)).coerceIn(0, 100))
        } else {
            val balancedDays = recentFoodDays.count { (_, logs) ->
                val p = logs.sumOf { it.proteinG }
                p >= goals.proteinMinG * 0.75
            }
            maxOf(restFloor, ((balancedDays * 9) + (recentWaterDays * 5)).coerceIn(0, 100))
        }

        fun tier(s: Int): String = when {
            s >= 85 -> "Mythic"
            s >= 65 -> "Vanguard"
            s >= 40 -> "Forging"
            s > 0 -> "Awakening"
            else -> "Baseline"
        }

        val attrs = listOf(
            VirtualRpgAttribute("strength", "Strength", strengthScore, tier(strengthScore), "${completedSessions.size} workouts · ${prs.size} PRs", restProtectionReason != null),
            VirtualRpgAttribute("endurance", "Endurance", enduranceScore, tier(enduranceScore), "$recentCardio14d cardio (14d) · ${recentStepsAvg.roundToInt()} avg steps", restProtectionReason != null),
            VirtualRpgAttribute("discipline", "Discipline", disciplineScore, tier(disciplineScore), "$recentHabits habits completed (14d)", restProtectionReason != null),
            VirtualRpgAttribute("consistency", "Consistency", consistencyScore, tier(consistencyScore), "$activeDays14d of 14 active days", restProtectionReason != null),
            VirtualRpgAttribute("mobility", "Mobility", mobilityScore, tier(mobilityScore), "$recentMobilityCount Prime/Reset/Recover flows (14d)", restProtectionReason != null),
            VirtualRpgAttribute("recovery", "Recovery", recoveryScore, tier(recoveryScore), if (recentSleepAvg > 0) "${"%.1f".format(recentSleepAvg)}h avg sleep (14d)" else "Log sleep/recovery to calibrate", restProtectionReason != null),
            VirtualRpgAttribute("nutrition_adherence", "Fuel Adherence", nutritionScore, tier(nutritionScore), if (hasEdSupport) "Supportive nourishment check-ins" else "${recentFoodDays.size} fuel days · $recentWaterDays hydrated days", restProtectionReason != null)
        )
        return attrs to restProtectionReason
    }

    /**
     * Evaluates which skill tree nodes & cosmetics are eligible to unlock based on verified Room
     * data — strictly deterministic and idempotent.
     */
    fun evaluateEligibleSkillNodeIds(
        totalXp: Int,
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        cardioSessions: List<CardioSessionEntity>,
        stepLogs: List<StepLogEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        habitLogs: List<HabitLogEntity>,
        lifecycleLogs: List<WorkoutLifecycleLogEntity>,
        completedQuestsCount: Int,
        waterTargetMl: Int
    ): Set<String> {
        val unlocked = linkedSetOf<String>()
        val completedWorkouts = sessions.count { it.isCompleted }
        val totalSteps = stepLogs.sumOf { it.steps }
        val hydratedDays = waterLogs.groupBy { it.localDate }.count { (_, logs) -> logs.sumOf { it.amountMl } >= waterTargetMl }
        val primeCount = lifecycleLogs.count { it.status == "COMPLETED" && it.phase == "PRIME" }
        val lifecycleCompleted = lifecycleLogs.count { it.status == "COMPLETED" }
        val restCount = sleepLogs.size + recoveryLogs.size
        val completedHabits = habitLogs.count { it.isCompleted }

        if (completedWorkouts >= 3 || totalXp >= 500) unlocked.add("str_1")
        if (prs.size >= 3 || totalXp >= 2500) unlocked.add("str_2")
        if (completedWorkouts >= 25 || totalXp >= 10000) unlocked.add("str_3")

        if (cardioSessions.size >= 3 || totalSteps >= 30_000) unlocked.add("end_1")
        if (cardioSessions.size >= 10) unlocked.add("end_2")
        if (totalSteps >= 100_000) unlocked.add("end_3")

        if (foodLogs.size >= 5) unlocked.add("fuel_1")
        if (foodLogs.size >= 30) unlocked.add("fuel_2")
        if (hydratedDays >= 10) unlocked.add("fuel_3")

        if (primeCount >= 2) unlocked.add("mob_1")
        if (lifecycleCompleted >= 5) unlocked.add("mob_2")
        if (lifecycleCompleted >= 15) unlocked.add("mob_3")

        if (restCount >= 3) unlocked.add("rec_1")
        if (restCount >= 10) unlocked.add("rec_2")
        if (restCount >= 30) unlocked.add("rec_3")

        if (completedHabits >= 5) unlocked.add("con_1")
        if (completedQuestsCount >= 5) unlocked.add("con_2")
        if (totalXp >= 10_000) unlocked.add("con_3")

        return unlocked
    }

    /**
     * Evaluates all unlocked cosmetic IDs from rank progression, unlocked skill nodes, and explicitly
     * earned cosmetic records.
     */
    fun resolveUnlockedCosmeticIds(
        currentRankIndex: Int,
        persistedUnlocked: List<UnlockedCosmeticEntity>,
        unlockedSkillNodeIds: Set<String>
    ): Set<String> {
        val result = linkedSetOf<String>()
        COSMETIC_CATALOG.forEach { spec ->
            if (spec.unlockedByDefault || currentRankIndex >= spec.requiredRankIndex) {
                result.add(spec.cosmeticId)
            }
        }
        persistedUnlocked.forEach { result.add(it.cosmeticId) }
        if ("str_2" in unlockedSkillNodeIds) result.add("armor_obsidian_gold")
        if ("fuel_1" in unlockedSkillNodeIds) result.add("aura_electric_lime")
        if ("fuel_2" in unlockedSkillNodeIds) result.add("armor_emerald_forge")
        if ("end_1" in unlockedSkillNodeIds) result.add("pedestal_electric_lime")
        if ("end_2" in unlockedSkillNodeIds || "mob_1" in unlockedSkillNodeIds) result.add("cape_emerald_vanguard")
        if ("mob_2" in unlockedSkillNodeIds) result.add("aura_system_cyan")
        if ("rec_2" in unlockedSkillNodeIds) result.add("aura_violet_aether")
        if ("con_1" in unlockedSkillNodeIds) result.add("pedestal_gold_sanctuary")
        if ("con_2" in unlockedSkillNodeIds) result.add("crown_spartan_laurel")
        if ("con_3" in unlockedSkillNodeIds) result.add("cape_obsidian_sovereign")
        return result
    }

    /**
     * Builds a deterministic idempotency event ID so duplicate actions never double-award RPG XP.
     */
    fun buildIdempotentRewardEventId(sourceType: String, sourceRefId: String): String =
        "rpg_${sourceType.lowercase().trim()}_${sourceRefId.lowercase().trim()}"
}
