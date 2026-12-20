package com.example.core

import com.example.data.db.*
import org.json.JSONArray
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Project Beast Mode 2.0 — The Ascension Core Engine.
 * 100% deterministic, offline, JVM-testable domain logic covering:
 * - 10 Character Evolution Ranks (editable XP thresholds) & cosmetic unlocks
 * - 6 Transparent Character Attributes (non-medical, real-data only)
 * - Dynamic Contextual Motivational Engine across 6 user-selectable styles
 * - Daily Mission System (Primary, Side Quests, Recovery) with real-data auto-completion
 * - 21+ Achievement Evaluation with real progress & predefined difficulty rarity
 * - Comeback Protocol (preserves lifetime XP, honors planned/medical rest)
 * - 16-Muscle Anatomical Development Map (direct 1.0x vs secondary 0.5x working sets)
 * - Monthly / Yearly / Anniversary Beast Mode Wrapped real-data recap
 * - Smart Morning & Evening Briefings
 */
object AscensionEngine {

    // -------------------------------------------------------------------------
    // 1. CHARACTER EVOLUTION — 10 RANKS & COSMETIC UNLOCKS
    // -------------------------------------------------------------------------

    data class CharacterRankSpec(
        val index: Int, // 0..9
        val level: Int, // 1..10
        val name: String,
        val defaultXp: Int,
        val unlockSummary: String,
        val unlockedThemeId: String?,
        val unlockedTitle: String
    )

    val defaultRankSpecs: List<CharacterRankSpec> = listOf(
        CharacterRankSpec(0, 1, "Initiate", 0, "Beast Lime Default Theme & Initiate Shield", "beast_lime", "Iron Initiate"),
        CharacterRankSpec(1, 2, "Recruit", 500, "Recruit Chevron Emblem & Daily Motivation Style Pack", null, "Disciplined Recruit"),
        CharacterRankSpec(2, 3, "Warrior", 1500, "Spartan Gold Theme & Warrior Blade Title", "spartan_gold", "Dawn Warrior"),
        CharacterRankSpec(3, 4, "Spartan", 2500, "Obsidian Black Theme & Spartan Crest Emblem", "obsidian_black", "Corporate Spartan"),
        CharacterRankSpec(4, 5, "Titan", 5000, "Titan Crimson Theme & Titan Lightning Emblem", "titan_crimson", "Unbroken Titan"),
        CharacterRankSpec(5, 6, "Olympian", 10000, "Olympian Blue Theme & Laurel Crown Emblem", "olympian_blue", "Natural Olympian"),
        CharacterRankSpec(6, 7, "Ascendant", 20000, "Emerald Ascension Theme & Ascendant Halo", "emerald_ascension", "The Ascendant"),
        CharacterRankSpec(7, 8, "Demigod", 35000, "Greek Marble Theme & Meander Shield Emblem", "greek_marble", "Aesthetic Demigod"),
        CharacterRankSpec(8, 9, "Greek God", 50000, "Golden Sovereign Title & Radiant Laurel Crest", null, "Greek God Architect"),
        CharacterRankSpec(9, 10, "Living Legacy", 100000, "All Themes, Emblems, Widget Themes & Legacy Crest", null, "Living Legacy")
    )

    enum class CharacterAppearanceStyle(
        val key: String,
        val label: String,
        val subtitle: String
    ) {
        GOD_ASCENSION(
            key = "GOD_ASCENSION",
            label = "God Ascension",
            subtitle = "Classical Spartan & Olympian titles (Initiate -> Greek God -> Living Legacy)"
        ),
        GODDESS_ASCENSION(
            key = "GODDESS_ASCENSION",
            label = "Goddess Ascension",
            subtitle = "Mythic Valkyrie & Goddess titles (Initiate -> Greek Goddess -> Eternal Legacy)"
        ),
        NEUTRAL_WARRIOR(
            key = "NEUTRAL_WARRIOR",
            label = "Neutral Warrior",
            subtitle = "Gender-neutral Sovereign titles (Initiate -> Sovereign -> Eternal Legacy)"
        );

        companion object {
            fun fromKey(key: String?): CharacterAppearanceStyle =
                entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: GOD_ASCENSION
        }
    }

    fun rankDisplayName(rankIndex: Int, style: CharacterAppearanceStyle): String {
        val idx = rankIndex.coerceIn(0, 9)
        return when (style) {
            CharacterAppearanceStyle.GOD_ASCENSION -> defaultRankSpecs[idx].name
            CharacterAppearanceStyle.GODDESS_ASCENSION -> when (idx) {
                0 -> "Initiate"
                1 -> "Recruit"
                2 -> "Warrior"
                3 -> "Valkyrie"
                4 -> "Titaness"
                5 -> "Olympian"
                6 -> "Ascendant"
                7 -> "Demigoddess"
                8 -> "Greek Goddess"
                else -> "Eternal Legacy"
            }
            CharacterAppearanceStyle.NEUTRAL_WARRIOR -> when (idx) {
                0 -> "Initiate"
                1 -> "Recruit"
                2 -> "Warrior"
                3 -> "Vanguard"
                4 -> "Titan"
                5 -> "Olympian"
                6 -> "Ascendant"
                7 -> "Paragon"
                8 -> "Sovereign"
                else -> "Eternal Legacy"
            }
        }
    }

    fun rankDisplayTitle(rankIndex: Int, style: CharacterAppearanceStyle): String {
        val idx = rankIndex.coerceIn(0, 9)
        return when (style) {
            CharacterAppearanceStyle.GOD_ASCENSION -> defaultRankSpecs[idx].unlockedTitle
            CharacterAppearanceStyle.GODDESS_ASCENSION -> when (idx) {
                0 -> "Iron Initiate"
                1 -> "Disciplined Recruit"
                2 -> "Dawn Warrior"
                3 -> "Shield Valkyrie"
                4 -> "Unbroken Titaness"
                5 -> "Natural Olympian"
                6 -> "The Ascendant"
                7 -> "Aesthetic Demigoddess"
                8 -> "Greek Goddess Architect"
                else -> "Eternal Legacy"
            }
            CharacterAppearanceStyle.NEUTRAL_WARRIOR -> when (idx) {
                0 -> "Iron Initiate"
                1 -> "Disciplined Recruit"
                2 -> "Dawn Warrior"
                3 -> "Iron Vanguard"
                4 -> "Unbroken Titan"
                5 -> "Natural Olympian"
                6 -> "The Ascendant"
                7 -> "Aesthetic Paragon"
                8 -> "Sovereign Architect"
                else -> "Eternal Legacy"
            }
        }
    }

    fun resolveAppearanceStyle(personalization: UserPersonalizationProfileEntity?): CharacterAppearanceStyle =
        CharacterAppearanceStyle.fromKey(personalization?.characterAppearanceStyle)

    fun unlockedTitlesForStyle(rankIndex: Int, style: CharacterAppearanceStyle): List<String> =
        (0..rankIndex.coerceIn(0, 9)).map { rankDisplayTitle(it, style) }

    /**
     * Remaps a previously equipped style-specific rank title to the matching rank in [targetStyle],
     * preserving custom non-rank titles unchanged.
     */
    fun remapTitleForStyle(currentOverride: String, targetStyle: CharacterAppearanceStyle): String {
        if (currentOverride.isBlank()) return ""
        for (style in CharacterAppearanceStyle.entries) {
            for (rankIdx in 0..9) {
                if (rankDisplayTitle(rankIdx, style).equals(currentOverride, ignoreCase = true)) {
                    return rankDisplayTitle(rankIdx, targetStyle)
                }
            }
        }
        return currentOverride
    }

    /**
     * Builds a short diet- and allergy-safe list of practical household protein staples for missions & tips.
     */
    fun practicalProteinExamples(
        profile: UserProfileEntity? = null,
        personalization: UserPersonalizationProfileEntity? = null
    ): String {
        val diet = profile?.dietaryPreference?.trim()?.lowercase().orEmpty()
        val allergies = personalization?.allergiesCsv?.ifBlank { profile?.allergies.orEmpty() }
            ?.trim()?.lowercase() ?: profile?.allergies?.trim()?.lowercase().orEmpty()
        val allowEggs = ("non" in diet || "egg" in diet) && "egg" !in allergies
        val allowDairy = "vegan" !in diet && "dairy" !in allergies && "lactose" !in allergies && "milk" !in allergies
        val allowSoy = "soy" !in allergies
        val staples = buildList {
            if (allowEggs) add("eggs")
            if (allowSoy) add("soya/tofu")
            add("dal/lentils")
            if (allowDairy) add("curd/paneer")
            add("chana/sprouts")
        }
        return staples.joinToString(", ")
    }

    data class CharacterRankState(
        val totalXp: Int,
        val currentRank: CharacterRankSpec,
        val currentThresholdXp: Int,
        val nextRank: CharacterRankSpec?,
        val nextThresholdXp: Int?,
        val xpIntoRank: Int,
        val xpNeededForNext: Int,
        val progressFraction: Float,
        val thresholds: List<Int>,
        val unlockedThemeIds: Set<String>,
        val unlockedTitles: List<String>
    )

    fun parseRankThresholds(csv: String?): List<Int> {
        val defaults = defaultRankSpecs.map { it.defaultXp }
        if (csv.isNullOrBlank()) return defaults
        val parsed = csv.split(",").mapNotNull { it.trim().toIntOrNull() }
        if (parsed.size != 10) return defaults
        // Enforce non-decreasing thresholds starting at 0
        val sanitized = mutableListOf(0)
        for (i in 1 until 10) {
            sanitized.add(max(sanitized[i - 1] + 50, parsed[i]))
        }
        return sanitized
    }

    fun computeCharacterRank(totalXp: Int, customThresholdsCsv: String? = null): CharacterRankState {
        val safeXp = max(0, totalXp)
        val thresholds = parseRankThresholds(customThresholdsCsv)
        var currentIdx = 0
        for (i in thresholds.indices) {
            if (safeXp >= thresholds[i]) currentIdx = i else break
        }
        val currentSpec = defaultRankSpecs[currentIdx]
        val currentThreshold = thresholds[currentIdx]
        val nextSpec = defaultRankSpecs.getOrNull(currentIdx + 1)
        val nextThreshold = thresholds.getOrNull(currentIdx + 1)
        val xpInto = safeXp - currentThreshold
        val xpSpan = if (nextThreshold != null) max(1, nextThreshold - currentThreshold) else 1
        val progress = if (nextThreshold != null) (xpInto.toFloat() / xpSpan.toFloat()).coerceIn(0f, 1f) else 1f
        val needed = if (nextThreshold != null) max(0, nextThreshold - safeXp) else 0

        val unlockedThemes = mutableSetOf("beast_lime")
        val unlockedTitles = mutableListOf<String>()
        for (i in 0..currentIdx) {
            defaultRankSpecs[i].unlockedThemeId?.let { unlockedThemes.add(it) }
            unlockedTitles.add(defaultRankSpecs[i].unlockedTitle)
        }
        if (currentIdx == 9) {
            unlockedThemes.addAll(
                listOf(
                    "beast_lime", "spartan_gold", "titan_crimson",
                    "olympian_blue", "obsidian_black", "greek_marble", "emerald_ascension"
                )
            )
        }

        return CharacterRankState(
            totalXp = safeXp,
            currentRank = currentSpec,
            currentThresholdXp = currentThreshold,
            nextRank = nextSpec,
            nextThresholdXp = nextThreshold,
            xpIntoRank = xpInto,
            xpNeededForNext = needed,
            progressFraction = progress,
            thresholds = thresholds,
            unlockedThemeIds = unlockedThemes,
            unlockedTitles = unlockedTitles
        )
    }

    // -------------------------------------------------------------------------
    // 2. CHARACTER ATTRIBUTES (6 TRANSPARENT REAL-DATA STATS, NON-MEDICAL)
    // -------------------------------------------------------------------------

    data class CharacterAttribute(
        val key: String,
        val label: String,
        val score: Int, // 0..100
        val basisSummary: String
    )

    fun computeCharacterAttributes(
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        stepLogs: List<StepLogEntity>,
        cardioSessions: List<CardioSessionEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        habitLogs: List<HabitLogEntity>,
        expenses: List<ExpenseEntity>,
        goals: FitnessGoalsEntity,
        profile: UserProfileEntity,
        todayIso: String
    ): List<CharacterAttribute> {
        val last14Days = (0 until 14).map { DateUtils.daysAgoIso(it) }.toSet()
        val last7Days = (0 until 7).map { DateUtils.daysAgoIso(it) }.toSet()
        val monthPrefix = todayIso.take(7)

        // 1. Strength: completed lifting sessions in 14d + total PR momentum
        val lifting14d = sessions.count { it.isCompleted && it.localDate in last14Days }
        val target14d = max(2, goals.weeklyLiftingDaysTarget * 2)
        val prBonus = min(20, prs.size * 4)
        val strengthScore = if (sessions.none { it.isCompleted }) 0
        else min(100, ((lifting14d.toDouble() / target14d) * 80.0).roundToInt() + prBonus)

        // 2. Nutrition: days in last 7d hitting protein floor + calories within ±15%
        val foodByDay = foodLogs.filter { it.localDate in last7Days }.groupBy { it.localDate }
        var nutPoints = 0
        foodByDay.values.forEach { dayLogs ->
            val p = dayLogs.sumOf { it.proteinG }
            val k = dayLogs.sumOf { it.kcal }
            val hitP = p >= goals.proteinMinG
            val inKcal = k in (goals.dailyCalories * 0.75)..(goals.dailyCalories * 1.15)
            nutPoints += when {
                hitP && inKcal -> 14
                hitP || inKcal -> 9
                k > 0 -> 4
                else -> 0
            }
        }
        val nutritionScore = min(100, nutPoints)

        // 3. Discipline: weekly discipline score (reuse proven FitnessCalculators logic)
        val disciplineScore = FitnessCalculators.weeklyDisciplineScore(
            sessionsThisWeek = sessions.count { it.isCompleted && it.localDate in last7Days },
            targetSessions = goals.weeklyLiftingDaysTarget,
            proteinFloorDays = foodByDay.count { (_, l) -> l.sumOf { it.proteinG } >= goals.proteinMinG },
            loggedNutritionDays = foodByDay.size,
            sleepGoodDays = sleepLogs.filter { it.localDate in last7Days }.groupBy { it.localDate }
                .count { (_, l) -> l.maxOf { it.durationHours } >= 7.0 },
            stepsGoodDays = stepLogs.count { it.localDate in last7Days && it.steps >= (goals.stepsTarget * 0.8).toInt() },
            habitCompletionRate = run {
                val logs7 = habitLogs.filter { it.localDate in last7Days }
                if (logs7.isEmpty()) 0.0 else logs7.count { it.isCompleted }.toDouble() / logs7.size
            }
        )

        // 4. Endurance: steps vs target + cardio minutes in last 7d
        val avgSteps = stepLogs.filter { it.localDate in last7Days }.map { it.steps }
            .takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val cardioMin7d = cardioSessions.filter { it.localDate in last7Days }.sumOf { it.durationMin }
        val stepPart = min(75, ((avgSteps / max(1, goals.stepsTarget)) * 75.0).roundToInt())
        val cardioPart = min(25, ((cardioMin7d / 60.0) * 25.0).roundToInt())
        val enduranceScore = if (avgSteps <= 0.0 && cardioMin7d == 0) 0 else min(100, stepPart + cardioPart)

        // 5. Recovery: sleep hours + hydration + readiness check-ins in last 7d
        val avgSleep = sleepLogs.filter { it.localDate in last7Days }.map { it.durationHours }
            .takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val waterByDay = waterLogs.filter { it.localDate in last7Days }.groupBy { it.localDate }
        val avgWater = waterByDay.values.map { list -> list.sumOf { it.amountMl } }
            .takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val checkins7d = recoveryLogs.count { it.localDate in last7Days }
        val sleepPart = min(55, ((avgSleep / max(6.0, goals.sleepHoursTarget)) * 55.0).roundToInt())
        val waterPart = min(30, ((avgWater / max(1500, goals.waterTargetMl)) * 30.0).roundToInt())
        val checkinPart = min(15, checkins7d * 3)
        val recoveryScore = if (avgSleep <= 0.0 && avgWater <= 0.0 && checkins7d == 0) 0
        else min(100, sleepPart + waterPart + checkinPart)

        // 6. Financial Discipline: monthly personal fitness spend vs budget
        val personalSpent = expenses.filter { it.localDate.startsWith(monthPrefix) && it.payerType == "Personal" }
            .sumOf { it.amountInr }
        val budget = profile.monthlyFitnessBudgetInr
        val financeScore = when {
            budget <= 0.0 && personalSpent == 0.0 -> 0
            budget <= 0.0 -> 50
            personalSpent <= budget -> min(100, (70 + (1.0 - (personalSpent / budget)) * 30.0).roundToInt())
            else -> max(15, (70 - ((personalSpent - budget) / budget) * 60.0).roundToInt())
        }

        return listOf(
            CharacterAttribute("strength", "Strength", strengthScore, "$lifting14d sessions (14d) · ${prs.size} PRs"),
            CharacterAttribute("nutrition", "Nutrition", nutritionScore, "${foodByDay.size}/7 logged days vs protein & kcal"),
            CharacterAttribute("discipline", "Discipline", disciplineScore, "7-day weighted consistency score"),
            CharacterAttribute("endurance", "Endurance", enduranceScore, "${avgSteps.roundToInt()} avg steps · ${cardioMin7d}m cardio (7d)"),
            CharacterAttribute("recovery", "Recovery", recoveryScore, "${"%.1f".format(avgSleep)}h sleep · ${(avgWater / 1000.0).let { "%.1f".format(it) }}L water"),
            CharacterAttribute("finance", "Financial Discipline", financeScore, if (budget > 0) "₹${personalSpent.roundToInt()} / ₹${budget.roundToInt()} budget" else "Set monthly budget in Finance")
        )
    }

    // -------------------------------------------------------------------------
    // 3. DYNAMIC MOTIVATIONAL ENGINE (6 STYLES, CONTEXTUAL TITLES & MESSAGES)
    // -------------------------------------------------------------------------

    val motivationStyles = listOf("Spartan", "Stoic", "Calm", "Athletic", "Minimal", "Disabled")

    data class MotivationBanner(
        val title: String,
        val message: String,
        val contextTag: String
    )

    fun buildMotivation(
        style: String,
        hourOfDay: Int,
        todayTemplate: WorkoutTemplateEntity?,
        completedTodayWorkout: Boolean,
        hasRecentPrToday: Boolean,
        streakDays: Int,
        transformationDay: Int,
        comebackActive: Boolean,
        allPrimaryMissionsDone: Boolean,
        isPlannedRest: Boolean
    ): MotivationBanner {
        if (style.equals("Disabled", ignoreCase = true)) {
            return MotivationBanner(
                title = "PROJECT BEAST MODE",
                message = "Day $transformationDay · Local-first training & nutrition workspace.",
                contextTag = "Day $transformationDay"
            )
        }

        val title = when {
            comebackActive -> "THE RETURN BEGINS"
            hasRecentPrToday -> "STRENGTH RECORD BROKEN"
            allPrimaryMissionsDone -> "STANDARD MET"
            isPlannedRest || todayTemplate?.isRestDay == true -> "RECOVER TO GROW"
            completedTodayWorkout -> "IRON LOGGED. PROTECT RECOVERY."
            todayTemplate?.title?.contains("Push", ignoreCase = true) == true -> "FORGE THE UPPER FRAME"
            todayTemplate?.title?.contains("Pull", ignoreCase = true) == true -> "BUILD THE V-TAPER"
            todayTemplate?.title?.contains("Leg", ignoreCase = true) == true -> "OWN THE FOUNDATION"
            todayTemplate?.title?.contains("Upper", ignoreCase = true) == true -> "SCULPT WIDTH AND STRENGTH"
            todayTemplate?.title?.contains("Lower", ignoreCase = true) == true -> "BALANCE POWER AND AESTHETICS"
            hourOfDay < 9 -> "WIN THE MORNING"
            hourOfDay >= 20 -> "PROTECT TOMORROW'S ENERGY"
            streakDays >= 7 -> "DISCIPLINE COMPOUNDS"
            else -> "PRECISION OVER PERFECTION"
        }

        val pool: List<String> = when (style) {
            "Stoic" -> listOf(
                "Focus solely on the next controllable action: one clean set, one honest meal, one full night of sleep.",
                "Consistency outlasts intensity. Execute the plan calmly whether motivation is high or quiet.",
                "Obstacles in a busy workday do not break the standard—Busy Mode and Survival Mode exist for this.",
                "Small daily deposits in strength and protein compound quietly into an unmistakable physique.",
                "Protect your evening wind-down; recovery is where training turns into durable strength."
            )
            "Calm" -> listOf(
                "One steady step today moves your long-term health and strength forward.",
                "Show up with clean technique, nourish yourself with simple home food, and let the process work.",
                "Progress is built on patience. Even a 15-minute session keeps your momentum alive.",
                "Honest tracking without judgment gives you clarity for every adjustment.",
                "Rest days and good sleep are productive training days."
            )
            "Athletic" -> listOf(
                "Controlled reps, full range of motion, and honest 1–2 RIR drive sustainable progressive overload.",
                "Pair morning lifting with household protein and post-lunch steps for clean recomposition.",
                "Hydration, sleep quality, and weekly volume consistency are your strongest performance multipliers.",
                "Track every working set accurately—your previous session is the benchmark to beat cleanly.",
                "Protect joint health and recovery so you can train productively for years."
            )
            "Minimal" -> listOf(
                "Day $transformationDay. Train clean. Hit protein. Sleep well.",
                "Log the work. Trust the 7-day trend.",
                "Show up. Adapt mode if needed. Keep moving.",
                "Simple home meals. Progressive overload. Zero clutter.",
                "Protect recovery tonight for tomorrow's session."
            )
            else -> listOf( // Spartan default (firm, respectful, zero shame/guilt)
                "Real discipline is built in the quiet hours before the workday starts. Execute your standard.",
                "Busy schedule? Drop to 30-minute Busy Mode or 15-minute Survival Mode—never zero out on yourself.",
                "Household protein, disciplined training, and protected sleep build an athletic frame that lasts.",
                "Every logged set and honest meal is a vote for the stronger version of yourself.",
                "Your comeback, your streak, your standards—earned rep by rep on your own terms."
            )
        }

        val message = when {
            comebackActive -> "Welcome back. Your lifetime XP and history are intact. Pick a light return session and rebuild smoothly."
            hasRecentPrToday -> "New Personal Record logged today—clean execution and steady patience are paying off."
            allPrimaryMissionsDone -> "All primary missions complete today. Hydrate, prep tomorrow's meals, and protect your sleep."
            isPlannedRest || todayTemplate?.isRestDay == true -> "Planned recovery day. Muscle growth and fat-loss sustainability happen when you rest and prep well."
            else -> pool[abs((transformationDay + hourOfDay / 4)) % pool.size]
        }

        val tag = when {
            comebackActive -> "Comeback Protocol"
            hasRecentPrToday -> "PR Day"
            streakDays >= 3 -> "${streakDays}d Streak"
            else -> "Day $transformationDay"
        }
        return MotivationBanner(title = title, message = message, contextTag = tag)
    }

    // -------------------------------------------------------------------------
    // 4. DAILY MISSION SYSTEM (AUTO-GENERATED & AUTO-COMPLETED FROM REAL LOGS)
    // -------------------------------------------------------------------------

    data class DailyMission(
        val key: String,
        val category: String, // PRIMARY, SIDE_QUEST, RECOVERY
        val title: String,
        val subtitle: String,
        val xpReward: Int,
        val isCompleted: Boolean,
        val isSkipped: Boolean,
        val isRescheduled: Boolean,
        val actionRoute: String,
        val progressText: String
    )

    fun buildDailyMissions(
        todayIso: String,
        todayTemplate: WorkoutTemplateEntity?,
        sessions: List<WorkoutSessionEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        stepLogs: List<StepLogEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        supplementLogs: List<SupplementLogEntity>,
        supplements: List<SupplementEntity>,
        habitLogs: List<HabitLogEntity>,
        expenses: List<ExpenseEntity>,
        goals: FitnessGoalsEntity,
        overrides: List<DailyMissionOverrideEntity>,
        personalization: UserPersonalizationProfileEntity? = null,
        profile: UserProfileEntity? = null
    ): List<DailyMission> {
        val overrideMap = overrides.filter { it.localDate == todayIso }.associateBy { it.missionKey }

        val todayWorkouts = sessions.filter { it.localDate == todayIso && it.isCompleted }
        val todayFood = foodLogs.filter { it.localDate == todayIso }
        val todayProtein = todayFood.sumOf { it.proteinG }
        val todayKcal = todayFood.sumOf { it.kcal }
        val todayWater = waterLogs.filter { it.localDate == todayIso }.sumOf { it.amountMl }
        val todaySteps = stepLogs.find { it.localDate == todayIso }?.steps ?: 0
        val todaySleep = sleepLogs.filter { it.localDate == todayIso }.maxOfOrNull { it.durationHours } ?: 0.0
        val todayRecovery = recoveryLogs.find { it.localDate == todayIso }
        val todaySuppTaken = supplementLogs.any { it.localDate == todayIso && it.taken }
        val hasActiveCreatine = supplements.any { it.isActive && it.name.contains("Creatine", ignoreCase = true) }
        val prepHabitDone = habitLogs.any { it.localDate == todayIso && it.habitKey == "prep_clothes" && it.isCompleted }
        val todayExpensesLogged = expenses.any { it.localDate == todayIso }

        val isRestDay = todayTemplate?.isRestDay == true || todayRecovery?.isPlannedOrMedicalRest == true
        val safetyFlags = PersonalizationEngine.parseCsvSet(personalization?.safetyFlagsCsv.orEmpty())
        val maternalClearanceMode = PersonalizationEngine.FLAG_PREGNANCY in safetyFlags ||
            PersonalizationEngine.FLAG_POSTPARTUM in safetyFlags ||
            goals.activeProgramId == "clinician_clearance_required"
        val edSupportMode = PersonalizationEngine.FLAG_ED_SUPPORT in safetyFlags

        val rawMissions = mutableListOf<DailyMission>()

        // PRIMARY MISSIONS
        if (maternalClearanceMode) {
            rawMissions.add(
                DailyMission(
                    key = "m_workout",
                    category = "PRIMARY",
                    title = "Clinician-Cleared Movement or Rest",
                    subtitle = "Follow obstetric/postpartum medical guidance — gentle walking or full rest both count.",
                    xpReward = 25,
                    isCompleted = todayWorkouts.isNotEmpty() || todayRecovery != null || todaySteps >= 3500,
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "recovery",
                    progressText = if (todayWorkouts.isNotEmpty() || todayRecovery != null || todaySteps >= 3500) "Honored" else "Optional"
                )
            )
        } else if (!isRestDay) {
            rawMissions.add(
                DailyMission(
                    key = "m_workout",
                    category = "PRIMARY",
                    title = "Complete Today's Workout (${todayTemplate?.title?.substringAfter("— ") ?: "Session"})",
                    subtitle = "Beast, Busy (30m), or Survival (15m) all count.",
                    xpReward = 40,
                    isCompleted = todayWorkouts.isNotEmpty(),
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "workout",
                    progressText = if (todayWorkouts.isNotEmpty()) "Completed" else "Pending"
                )
            )
        } else {
            rawMissions.add(
                DailyMission(
                    key = "m_rest_prep",
                    category = "PRIMARY",
                    title = "Active Recovery & Weekly Prep",
                    subtitle = "Honor recovery day, walk lightly, or log Sunday review.",
                    xpReward = 25,
                    isCompleted = todayRecovery != null || todaySteps >= 4000,
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "recovery",
                    progressText = if (todayRecovery != null || todaySteps >= 4000) "Done" else "Pending"
                )
            )
        }

        val proteinHint = practicalProteinExamples(profile, personalization)
        if (edSupportMode) {
            rawMissions.add(
                DailyMission(
                    key = "m_protein",
                    category = "PRIMARY",
                    title = "Nourish Yourself with Balanced Meals",
                    subtitle = "Focus on regular meals and energy ($proteinHint) — no strict number pressure.",
                    xpReward = 25,
                    isCompleted = todayFood.isNotEmpty() || todayRecovery != null,
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "nutrition",
                    progressText = if (todayFood.isNotEmpty()) "Logged" else "Optional"
                )
            )
        } else {
            rawMissions.add(
                DailyMission(
                    key = "m_protein",
                    category = "PRIMARY",
                    title = "Hit Practical Protein Floor (${goals.proteinMinG}g+)",
                    subtitle = "Target ${goals.proteinTargetG}g using preferred household staples ($proteinHint).",
                    xpReward = 25,
                    isCompleted = todayProtein >= goals.proteinMinG,
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "nutrition",
                    progressText = "${todayProtein.roundToInt()} / ${goals.proteinMinG}g"
                )
            )
        }

        rawMissions.add(
            DailyMission(
                key = "m_hydration",
                category = "PRIMARY",
                title = "Reach Hydration Target (${"%.1f".format(goals.waterTargetMl / 1000.0)}L)",
                subtitle = "Steady fluid intake across training and your daily routine.",
                xpReward = 15,
                isCompleted = todayWater >= goals.waterTargetMl,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "home",
                progressText = "${todayWater} / ${goals.waterTargetMl} ml"
            )
        )

        rawMissions.add(
            DailyMission(
                key = "m_steps",
                category = "PRIMARY",
                title = "Hit Daily Steps Goal (${goals.stepsTarget})",
                subtitle = "Post-lunch 15-min walk + evening stroll makes this effortless.",
                xpReward = 15,
                isCompleted = todaySteps >= goals.stepsTarget,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "recovery",
                progressText = "$todaySteps / ${goals.stepsTarget}"
            )
        )

        // OPTIONAL SIDE QUESTS
        rawMissions.add(
            DailyMission(
                key = "sq_log_meals",
                category = "SIDE_QUEST",
                title = if (edSupportMode) "Mindful Nourishment Check-In" else "Log Honest Full-Day Nutrition",
                subtitle = if (edSupportMode) {
                    "Optional gentle check-in with your energy and meals — zero calorie countdowns."
                } else {
                    "Track at least 2 meals (kcal ${todayKcal.roundToInt()} / ${goals.dailyCalories})."
                },
                xpReward = 15,
                isCompleted = if (edSupportMode) todayFood.isNotEmpty() else todayFood.size >= 2,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "nutrition",
                progressText = "${todayFood.size} entries"
            )
        )

        if (hasActiveCreatine) {
            rawMissions.add(
                DailyMission(
                    key = "sq_creatine",
                    category = "SIDE_QUEST",
                    title = "Daily Creatine Monohydrate (3–5g)",
                    subtitle = "Log your daily supplement consistency.",
                    xpReward = 10,
                    isCompleted = todaySuppTaken,
                    isSkipped = false,
                    isRescheduled = false,
                    actionRoute = "finance",
                    progressText = if (todaySuppTaken) "Taken" else "Pending"
                )
            )
        }

        rawMissions.add(
            DailyMission(
                key = "sq_prep_tomorrow",
                category = "SIDE_QUEST",
                title = "Lay Out Workout Clothes & Prep Tomorrow's Meals",
                subtitle = "Remove decision friction before tomorrow's session and routine.",
                xpReward = 10,
                isCompleted = prepHabitDone,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "habits",
                progressText = if (prepHabitDone) "Ready" else "Pending"
            )
        )

        rawMissions.add(
            DailyMission(
                key = "sq_budget_check",
                category = "SIDE_QUEST",
                title = "Log Any Fitness Expense (or Zero-Spend Day)",
                subtitle = "Keep monthly fitness budget honest and controlled.",
                xpReward = 10,
                isCompleted = todayExpensesLogged,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "finance",
                progressText = if (todayExpensesLogged) "Logged" else "Optional"
            )
        )

        // RECOVERY MISSIONS
        rawMissions.add(
            DailyMission(
                key = "rec_sleep",
                category = "RECOVERY",
                title = "Log Sleep & Protect ${"%.1f".format(goals.sleepHoursTarget)}h Target",
                subtitle = "Quality sleep powers muscle recovery, hormones, and training focus.",
                xpReward = 20,
                isCompleted = todaySleep >= 7.0,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "recovery",
                progressText = if (todaySleep > 0) "${"%.1f".format(todaySleep)}h" else "Not logged"
            )
        )

        rawMissions.add(
            DailyMission(
                key = "rec_readiness",
                category = "RECOVERY",
                title = "Daily Energy, Soreness & Stress Check-In",
                subtitle = "Auto-guides Beast vs Busy vs Survival Mode.",
                xpReward = 10,
                isCompleted = todayRecovery != null,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "recovery",
                progressText = if (todayRecovery != null) "Checked in" else "Pending"
            )
        )

        // Apply user overrides (custom titles, skips, reschedules, manual completion for custom side quests)
        val result = rawMissions.map { m ->
            val ov = overrideMap[m.key]
            if (ov == null) m else m.copy(
                title = ov.customTitle.ifBlank { m.title },
                isCompleted = m.isCompleted || ov.status == "COMPLETED",
                isSkipped = ov.status == "SKIPPED",
                isRescheduled = ov.status == "RESCHEDULED"
            )
        }.toMutableList()

        // Also include any user-created custom missions for today
        overrides.filter { it.localDate == todayIso && it.missionKey.startsWith("custom_") }.forEach { custom ->
            result.add(
                DailyMission(
                    key = custom.missionKey,
                    category = custom.category,
                    title = custom.customTitle.ifBlank { "Custom Mission" },
                    subtitle = "Personal custom mission",
                    xpReward = custom.customXp.coerceIn(5, 30),
                    isCompleted = custom.status == "COMPLETED",
                    isSkipped = custom.status == "SKIPPED",
                    isRescheduled = custom.status == "RESCHEDULED",
                    actionRoute = "briefings",
                    progressText = if (custom.status == "COMPLETED") "Completed" else "Custom"
                )
            )
        }
        return result
    }

    // -------------------------------------------------------------------------
    // 5. ACHIEVEMENTS PROGRESS & UNLOCK EVALUATION (21+ SPECIFIED TROPHIES)
    // -------------------------------------------------------------------------

    data class AchievementProgress(
        val entity: AchievementEntity,
        val currentValue: Int,
        val targetValue: Int,
        val progressFraction: Float,
        val progressLabel: String,
        val meetsUnlockCriteria: Boolean
    )

    fun evaluateAchievements(
        catalog: List<AchievementEntity>,
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        foodLogs: List<FoodLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        weeklyReviews: List<WeeklyReviewEntity>,
        expenses: List<ExpenseEntity>,
        comebackEvents: List<ComebackEventEntity>,
        goals: FitnessGoalsEntity,
        profile: UserProfileEntity,
        streakDays: Int,
        transformationDay: Int,
        todayIso: String
    ): List<AchievementProgress> {
        val completedSessions = sessions.filter { it.isCompleted }
        val totalWorkouts = completedSessions.size
        val workoutsByWeek = completedSessions.groupBy { DateUtils.startOfWeekIso(it.localDate) }
        val maxWorkoutsInAnyWeek = workoutsByWeek.values.maxOfOrNull { it.size } ?: 0
        val proteinDays = foodLogs.groupBy { it.localDate }
            .count { (_, list) -> list.sumOf { it.proteinG } >= goals.proteinMinG }
        val householdMealDays = foodLogs.count { it.isHousehold }
        val sleepGoodNights = sleepLogs.groupBy { it.localDate }
            .count { (_, list) -> list.maxOf { it.durationHours } >= 7.0 }
        val activeTrackingDays = (
            completedSessions.map { it.localDate } +
                foodLogs.map { it.localDate } +
                sleepLogs.map { it.localDate }
            ).toSet().size
        val monthPrefix = todayIso.take(7)
        val personalSpentMonth = expenses.filter { it.localDate.startsWith(monthPrefix) && it.payerType == "Personal" }
            .sumOf { it.amountInr }
        val budgetWarriorMet = profile.monthlyFitnessBudgetInr > 0.0 &&
            expenses.any { it.localDate.startsWith(monthPrefix) } &&
            personalSpentMonth <= profile.monthlyFitnessBudgetInr
        val completedComebacks = comebackEvents.count { it.completedDate.isNotBlank() }

        return catalog.map { ach ->
            val (cur, target, label) = when (ach.key) {
                "ach_first_workout" -> Triple(min(totalWorkouts, 1), 1, "$totalWorkouts / 1 workout")
                "ach_first_week" -> {
                    val met = activeTrackingDays >= 7 && weeklyReviews.isNotEmpty()
                    Triple(if (met) 7 else min(6, activeTrackingDays), 7, "$activeTrackingDays/7 days · ${weeklyReviews.size} reviews")
                }
                "ach_10_workouts" -> Triple(min(totalWorkouts, 10), 10, "$totalWorkouts / 10 workouts")
                "ach_25_workouts" -> Triple(min(totalWorkouts, 25), 25, "$totalWorkouts / 25 workouts")
                "ach_50_workouts" -> Triple(min(totalWorkouts, 50), 50, "$totalWorkouts / 50 workouts")
                "ach_100_workouts" -> Triple(min(totalWorkouts, 100), 100, "$totalWorkouts / 100 workouts")
                "ach_250_workouts" -> Triple(min(totalWorkouts, 250), 250, "$totalWorkouts / 250 workouts")
                "ach_500_workouts" -> Triple(min(totalWorkouts, 500), 500, "$totalWorkouts / 500 workouts")
                "ach_iron_warrior" -> Triple(min(maxWorkoutsInAnyWeek, 5), 5, "$maxWorkoutsInAnyWeek / 5 sessions in 1 week")
                "ach_first_pr" -> Triple(min(prs.size, 1), 1, "${prs.size} / 1 PR")
                "ach_protein_7" -> Triple(min(proteinDays, 7), 7, "$proteinDays / 7 protein-floor days")
                "ach_meal_prep_master" -> Triple(min(householdMealDays, 14), 14, "$householdMealDays / 14 household meals")
                "ach_sleep_7" -> Triple(min(sleepGoodNights, 7), 7, "$sleepGoodNights / 7 nights (7h+)")
                "ach_budget_smart" -> Triple(if (budgetWarriorMet) 1 else 0, 1, if (budgetWarriorMet) "Within budget" else "Track spend within budget")
                "ach_comeback" -> Triple(min(completedComebacks, 1), 1, "$completedComebacks / 1 comeback completed")
                "ach_consistency_champ" -> Triple(min(streakDays, 14), 14, "$streakDays / 14 day streak")
                "ach_30_days" -> Triple(min(if (activeTrackingDays >= 10) transformationDay else activeTrackingDays, 30), 30, "Day $transformationDay / 30")
                "ach_90_days" -> Triple(min(if (activeTrackingDays >= 30) transformationDay else activeTrackingDays, 90), 90, "Day $transformationDay / 90")
                "ach_180_days" -> Triple(min(if (activeTrackingDays >= 60) transformationDay else activeTrackingDays, 180), 180, "Day $transformationDay / 180")
                "ach_365_days" -> Triple(min(if (activeTrackingDays >= 120) transformationDay else activeTrackingDays, 365), 365, "Day $transformationDay / 365")
                "ach_730_days" -> Triple(min(if (activeTrackingDays >= 240) transformationDay else activeTrackingDays, 730), 730, "Day $transformationDay / 730")
                else -> Triple(if (ach.isUnlocked) 1 else 0, 1, if (ach.isUnlocked) "Unlocked" else "In progress")
            }
            val frac = if (ach.isUnlocked) 1f else (cur.toFloat() / max(1, target).toFloat()).coerceIn(0f, 1f)
            val eligible = cur >= target
            AchievementProgress(
                entity = ach,
                currentValue = cur,
                targetValue = target,
                progressFraction = frac,
                progressLabel = label,
                meetsUnlockCriteria = eligible
            )
        }
    }

    // -------------------------------------------------------------------------
    // 6. COMEBACK PROTOCOL (PRESERVES LIFETIME XP, HONORS PLANNED REST)
    // -------------------------------------------------------------------------

    data class ComebackStatus(
        val isTriggered: Boolean,
        val missedDays: Int,
        val lastActiveDate: String?,
        val recommendedProteinFloorG: Int,
        val recommendedSleepHours: Double,
        val supportiveHeadline: String,
        val supportiveBody: String,
        val nextDayChecklist: List<String>
    )

    fun evaluateComebackProtocol(
        sessions: List<WorkoutSessionEntity>,
        foodLogs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        habitLogs: List<HabitLogEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        goals: FitnessGoalsEntity,
        thresholdDays: Int,
        todayIso: String
    ): ComebackStatus {
        val activeDates = (
            sessions.filter { it.isCompleted }.map { it.localDate } +
                foodLogs.map { it.localDate } +
                waterLogs.map { it.localDate } +
                habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()

        val plannedRestDates = recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()

        // If user has never logged anything yet, do not trigger comeback protocol (they're just starting!)
        if (activeDates.isEmpty()) {
            return ComebackStatus(
                isTriggered = false,
                missedDays = 0,
                lastActiveDate = null,
                recommendedProteinFloorG = goals.proteinMinG,
                recommendedSleepHours = goals.sleepHoursTarget,
                supportiveHeadline = "",
                supportiveBody = "",
                nextDayChecklist = emptyList()
            )
        }

        // Count consecutive recent days before today with neither activity nor planned/medical rest
        var missedUnplanned = 0
        for (offset in 1..60) {
            val d = DateUtils.daysAgoIso(offset)
            if (d in activeDates) break
            if (d in plannedRestDates) continue
            missedUnplanned++
        }

        val lastActive = activeDates.maxOrNull()
        val alreadyActiveToday = todayIso in activeDates
        val safeThreshold = thresholdDays.coerceIn(2, 14)
        val triggered = missedUnplanned >= safeThreshold && !alreadyActiveToday

        return ComebackStatus(
            isTriggered = triggered,
            missedDays = missedUnplanned,
            lastActiveDate = lastActive,
            recommendedProteinFloorG = goals.proteinMinG,
            recommendedSleepHours = max(7.5, goals.sleepHoursTarget),
            supportiveHeadline = "Welcome Back — Pick Up Cleanly",
            supportiveBody = "You stepped away for $missedUnplanned unplanned days. Zero lifetime XP or history was erased. Restart with a manageable session so soreness stays low and momentum returns fast.",
            nextDayChecklist = listOf(
                "Lay out morning gym clothes tonight",
                "Hit practical protein floor (${goals.proteinMinG}g+) with simple household foods",
                "Drink 2.5–3.0L water and protect ${"%.1f".format(max(7.5, goals.sleepHoursTarget))}h sleep",
                "Choose Survival (15m), Busy (30m), or Reduced-Volume return workout"
            )
        )
    }

    // -------------------------------------------------------------------------
    // 7. MUSCLE DEVELOPMENT MAP (16 MUSCLES, DIRECT 1.0x vs SECONDARY 0.5x)
    // -------------------------------------------------------------------------

    data class MuscleGroupStat(
        val id: String,
        val displayName: String,
        val side: String, // FRONT, BACK, BOTH
        val isAestheticPriority: Boolean,
        val directSets7d: Int,
        val secondarySets7d: Int,
        val effectiveSets7d: Double,
        val plannedWeeklySets: Double,
        val allTimeWorkingSets: Int,
        val exercisesWorked: List<String>,
        val topSetSummary: String
    )

    val canonicalMuscles: List<Triple<String, String, Boolean>> = listOf(
        // (DisplayName, Side, IsAestheticPriority)
        Triple("Upper Chest", "FRONT", true),
        Triple("Chest", "FRONT", false),
        Triple("Front Delts", "FRONT", false),
        Triple("Lateral Delts", "BOTH", true),
        Triple("Rear Delts", "BACK", true),
        Triple("Lats", "BACK", true),
        Triple("Upper Back", "BACK", false),
        Triple("Traps", "BACK", false),
        Triple("Biceps", "FRONT", true),
        Triple("Triceps", "BACK", true),
        Triple("Forearms", "BOTH", false),
        Triple("Abs", "FRONT", false),
        Triple("Quads", "FRONT", false),
        Triple("Hamstrings", "BACK", false),
        Triple("Glutes", "BACK", false),
        Triple("Calves", "BACK", false)
    )

    fun normalizeMuscleName(raw: String): String? {
        val s = raw.trim().lowercase()
        return when {
            s.contains("upper chest") -> "Upper Chest"
            s == "chest" || s.contains("pec") -> "Chest"
            s.contains("lateral delt") || s.contains("side delt") -> "Lateral Delts"
            s.contains("rear delt") || s.contains("posterior delt") -> "Rear Delts"
            s.contains("front delt") || s == "shoulders" -> "Front Delts"
            s.contains("lat") -> "Lats"
            s.contains("upper back") || s.contains("mid back") || s.contains("rhomboid") || s.contains("lower back") -> "Upper Back"
            s.contains("trap") -> "Traps"
            s.contains("bicep") || s.contains("brachialis") -> "Biceps"
            s.contains("tricep") -> "Triceps"
            s.contains("forearm") -> "Forearms"
            s.contains("abs") || s.contains("core") || s.contains("oblique") -> "Abs"
            s.contains("quad") || s.contains("adductor") -> "Quads"
            s.contains("hamstring") -> "Hamstrings"
            s.contains("glute") -> "Glutes"
            s.contains("calf") || s.contains("calves") || s.contains("soleus") -> "Calves"
            else -> null
        }
    }

    fun computeMuscleMapStats(
        exercises: List<ExerciseEntity>,
        templates: List<WorkoutTemplateEntity>,
        activeProgramId: String,
        sessions: List<WorkoutSessionEntity>,
        allSets: List<WorkoutSetEntity>
    ): List<MuscleGroupStat> {
        val exerciseById = exercises.associateBy { it.id }
        val last7Days = (0 until 7).map { DateUtils.daysAgoIso(it) }.toSet()
        val sessionDateById = sessions.filter { it.isCompleted }.associate { it.id to it.localDate }

        val direct7d = mutableMapOf<String, Int>()
        val secondary7d = mutableMapOf<String, Int>()
        val allTimeCount = mutableMapOf<String, Int>()
        val plannedSets = mutableMapOf<String, Double>()
        val exercisesByMuscle = mutableMapOf<String, MutableSet<String>>()
        val bestSetByMuscle = mutableMapOf<String, WorkoutSetEntity>()

        // Planned weekly volume from active program templates
        templates.filter { it.programId == activeProgramId && !it.isRestDay && !it.isOptionalCardio }.forEach { tpl ->
            runCatching {
                val arr = JSONArray(tpl.exercisesJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val exId = obj.optString("exerciseId")
                    val sets = obj.optInt("sets", 0)
                    val ex = exerciseById[exId] ?: continue
                    normalizeMuscleName(ex.primaryMuscle)?.let { m ->
                        plannedSets[m] = (plannedSets[m] ?: 0.0) + sets
                    }
                    ex.secondaryMuscles.split(",").mapNotNull { normalizeMuscleName(it) }.distinct().forEach { sec ->
                        plannedSets[sec] = (plannedSets[sec] ?: 0.0) + (sets * 0.5)
                    }
                }
            }
        }

        // Actual completed working sets
        allSets.filter { it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) }.forEach { ws ->
            val sessionDate = sessionDateById[ws.sessionId] ?: return@forEach
            val ex = exerciseById[ws.exerciseId]
            val primary = normalizeMuscleName(ex?.primaryMuscle ?: ws.primaryMuscle)
            val secondaries = (ex?.secondaryMuscles ?: "")
                .split(",")
                .mapNotNull { normalizeMuscleName(it) }
                .filter { it != primary }
                .distinct()

            if (primary != null) {
                allTimeCount[primary] = (allTimeCount[primary] ?: 0) + 1
                exercisesByMuscle.getOrPut(primary) { mutableSetOf() }.add(ws.exerciseName)
                val existingBest = bestSetByMuscle[primary]
                val cur1Rm = FitnessCalculators.estimated1RmEpley(ws.weightKg, ws.reps)
                val prev1Rm = existingBest?.let { FitnessCalculators.estimated1RmEpley(it.weightKg, it.reps) } ?: -1.0
                if (ExerciseTrackingTypes.computePrCandidate(ws, ex)?.first == PrMetricKind.ESTIMATED_1RM && cur1Rm > prev1Rm) bestSetByMuscle[primary] = ws
                if (sessionDate in last7Days) {
                    direct7d[primary] = (direct7d[primary] ?: 0) + 1
                }
            }
            secondaries.forEach { sec ->
                if (sessionDate in last7Days) {
                    secondary7d[sec] = (secondary7d[sec] ?: 0) + 1
                }
                exercisesByMuscle.getOrPut(sec) { mutableSetOf() }.add("${ws.exerciseName} (sec)")
            }
        }

        return canonicalMuscles.map { (name, side, priority) ->
            val d = direct7d[name] ?: 0
            val s = secondary7d[name] ?: 0
            val best = bestSetByMuscle[name]
            val bestText = if (best != null) {
                "${best.exerciseName}: ${"%.1f".format(best.weightKg)} kg × ${best.reps}"
            } else {
                "No working sets logged yet"
            }
            MuscleGroupStat(
                id = name.lowercase().replace(" ", "_"),
                displayName = name,
                side = side,
                isAestheticPriority = priority,
                directSets7d = d,
                secondarySets7d = s,
                effectiveSets7d = d + (s * 0.5),
                plannedWeeklySets = plannedSets[name] ?: 0.0,
                allTimeWorkingSets = allTimeCount[name] ?: 0,
                exercisesWorked = exercisesByMuscle[name]?.toList()?.sorted() ?: emptyList(),
                topSetSummary = bestText
            )
        }
    }

    // -------------------------------------------------------------------------
    // 8. MONTHLY / YEARLY / ANNIVERSARY BEAST MODE WRAPPED (100% REAL DATA)
    // -------------------------------------------------------------------------

    data class WrappedRecap(
        val periodLabel: String,
        val periodType: String, // MONTHLY, YEARLY, ANNIVERSARY
        val hasAnyData: Boolean,
        val workoutsCompleted: Int,
        val totalTrainingMinutes: Int,
        val totalWorkingSets: Int,
        val totalVolumeKg: Double,
        val prsCount: Int,
        val weightStartKg: Double?,
        val weightEndKg: Double?,
        val weightDeltaKg: Double?,
        val waistDeltaCm: Double?,
        val proteinFloorDays: Int,
        val loggedNutritionDays: Int,
        val avgProteinG: Double?,
        val avgCalories: Double?,
        val avgSleepHours: Double?,
        val avgSteps: Int?,
        val avgWaterMl: Int?,
        val xpEarned: Int,
        val achievementsUnlocked: Int,
        val fitnessSpentInr: Double,
        val progressPhotosCount: Int,
        val biggestWin: String,
        val nextPriorities: List<String>
    )

    fun buildWrappedRecap(
        periodPrefix: String, // "yyyy-MM" for monthly, "yyyy" for yearly, or "" for full anniversary
        periodLabel: String,
        periodType: String,
        sessions: List<WorkoutSessionEntity>,
        prs: List<PersonalRecordEntity>,
        measurements: List<BodyMeasurementEntity>,
        foodLogs: List<FoodLogEntity>,
        sleepLogs: List<SleepLogEntity>,
        stepLogs: List<StepLogEntity>,
        waterLogs: List<WaterLogEntity>,
        xpTransactions: List<XpTransactionEntity>,
        achievements: List<AchievementEntity>,
        expenses: List<ExpenseEntity>,
        photos: List<ProgressPhotoEntity>,
        goals: FitnessGoalsEntity
    ): WrappedRecap {
        fun inPeriod(date: String): Boolean = periodPrefix.isBlank() || date.startsWith(periodPrefix)

        val pSessions = sessions.filter { it.isCompleted && inPeriod(it.localDate) }
        val pPrs = prs.filter { inPeriod(it.localDate) }
        val pMeas = measurements.filter { inPeriod(it.localDate) }.sortedBy { it.localDate }
        val pFood = foodLogs.filter { inPeriod(it.localDate) }
        val pSleep = sleepLogs.filter { inPeriod(it.localDate) }
        val pSteps = stepLogs.filter { inPeriod(it.localDate) }
        val pWater = waterLogs.filter { inPeriod(it.localDate) }
        val pXp = xpTransactions.filter { inPeriod(it.localDate) }
        val pAch = achievements.filter { it.isUnlocked && inPeriod(it.unlockedDate) }
        val pExp = expenses.filter { inPeriod(it.localDate) && it.payerType == "Personal" }
        val pPhotos = photos.filter { inPeriod(it.localDate) }

        val durationMin = pSessions.sumOf { s ->
            val end = s.finishedAtMs ?: s.startedAtMs
            val activeMs = max(0L, (end - s.startedAtMs) - s.totalPausedMs)
            (activeMs / 60_000L).toInt().coerceIn(0, 240)
        }
        val weights = pMeas.mapNotNull { it.weightKg }
        val wStart = weights.firstOrNull()
        val wEnd = weights.lastOrNull()
        val wDelta = if (wStart != null && wEnd != null && weights.size >= 2) wEnd - wStart else null

        val waists = pMeas.mapNotNull { it.waistCm }
        val waistDelta = if (waists.size >= 2) waists.last() - waists.first() else null

        val foodByDay = pFood.groupBy { it.localDate }
        val proteinFloorDays = foodByDay.count { (_, l) -> l.sumOf { it.proteinG } >= goals.proteinMinG }
        val avgProtein = foodByDay.values.map { l -> l.sumOf { it.proteinG } }.takeIf { it.isNotEmpty() }?.average()
        val avgCalories = foodByDay.values.map { l -> l.sumOf { it.kcal } }.takeIf { it.isNotEmpty() }?.average()
        val avgSleep = pSleep.map { it.durationHours }.takeIf { it.isNotEmpty() }?.average()
        val avgSteps = pSteps.map { it.steps }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val waterByDay = pWater.groupBy { it.localDate }
        val avgWater = waterByDay.values.map { l -> l.sumOf { it.amountMl } }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val xpSum = pXp.sumOf { it.xpAmount }
        val spentSum = pExp.sumOf { it.amountInr }

        val hasAny = pSessions.isNotEmpty() || pFood.isNotEmpty() || pMeas.isNotEmpty() ||
            pSleep.isNotEmpty() || pSteps.isNotEmpty() || pWater.isNotEmpty() || pXp.isNotEmpty()

        val biggestWin = when {
            !hasAny -> "No logs recorded in $periodLabel yet — start logging to populate your real-data recap."
            pPrs.isNotEmpty() -> "Logged ${pPrs.size} strength Personal Record(s) across ${pSessions.size} sessions!"
            wDelta != null && wDelta <= -0.5 -> "Steady fat-loss progress: ${"%.1f".format(abs(wDelta))} kg trend reduction."
            proteinFloorDays >= 10 -> "Hit practical protein floor on $proteinFloorDays days with real household food."
            pSessions.size >= 8 -> "Completed ${pSessions.size} disciplined training sessions (${pSessions.sumOf { it.totalWorkingSets }} working sets)."
            else -> "Built momentum with $xpSum XP earned and ${foodByDay.size} honest nutrition days."
        }

        val priorities = mutableListOf<String>()
        if (avgProtein != null && avgProtein < goals.proteinMinG) {
            priorities.add("Lift average protein from ${avgProtein.roundToInt()}g toward ${goals.proteinTargetG}g via preferred household staples.")
        }
        if (avgSleep != null && avgSleep < 7.0) {
            priorities.add("Protect lights-out earlier to push average sleep (${"%.1f".format(avgSleep)}h) above 7.0h.")
        }
        if (avgSteps != null && avgSteps < goals.stepsTarget) {
            priorities.add("Add a 15-min post-meal walk to climb from $avgSteps toward ${goals.stepsTarget} daily steps.")
        }
        if (pSessions.size < goals.weeklyLiftingDaysTarget * 2 && periodType == "MONTHLY") {
            priorities.add("Use 30-min Busy Mode or 15-min Survival Mode on demanding weeks to keep attendance steady.")
        }
        if (priorities.isEmpty()) {
            priorities.add("Keep progressive overload steady at 1–2 RIR and stay consistent with Sunday weekly reviews.")
            priorities.add("Take consistent monthly progress photos and body measurements.")
        }

        return WrappedRecap(
            periodLabel = periodLabel,
            periodType = periodType,
            hasAnyData = hasAny,
            workoutsCompleted = pSessions.size,
            totalTrainingMinutes = durationMin,
            totalWorkingSets = pSessions.sumOf { it.totalWorkingSets },
            totalVolumeKg = pSessions.sumOf { it.totalVolumeKg },
            prsCount = pPrs.size,
            weightStartKg = wStart,
            weightEndKg = wEnd,
            weightDeltaKg = wDelta,
            waistDeltaCm = waistDelta,
            proteinFloorDays = proteinFloorDays,
            loggedNutritionDays = foodByDay.size,
            avgProteinG = avgProtein,
            avgCalories = avgCalories,
            avgSleepHours = avgSleep,
            avgSteps = avgSteps,
            avgWaterMl = avgWater,
            xpEarned = xpSum,
            achievementsUnlocked = pAch.size,
            fitnessSpentInr = spentSum,
            progressPhotosCount = pPhotos.size,
            biggestWin = biggestWin,
            nextPriorities = priorities
        )
    }

    // -------------------------------------------------------------------------
    // 9. SMART MORNING & EVENING BRIEFINGS (100% DETERMINISTIC OFFLINE)
    // -------------------------------------------------------------------------

    data class MorningBriefing(
        val dateIso: String,
        val transformationDay: Int,
        val motivationalTitle: String,
        val workoutTitle: String,
        val workoutModesSummary: String,
        val sleepRecoveryStatus: String,
        val proteinTargetG: Int,
        val calorieTarget: Int,
        val primaryMissions: List<DailyMission>,
        val officeScheduleSummary: String
    )

    data class EveningBriefing(
        val dateIso: String,
        val missionsDone: Int,
        val missionsTotal: Int,
        val workoutStatus: String,
        val proteinConsumedG: Int,
        val proteinRemainingG: Int,
        val caloriesConsumed: Int,
        val dailySpendInr: Double,
        val sleepWindDownTip: String,
        val tomorrowWorkoutTitle: String,
        val prepChecklist: List<String>
    )

    fun buildMorningBriefing(
        todayIso: String,
        transformationDay: Int,
        motivation: MotivationBanner,
        todayTemplate: WorkoutTemplateEntity?,
        todaySleep: SleepLogEntity?,
        todayRecovery: RecoveryLogEntity?,
        goals: FitnessGoalsEntity,
        profile: UserProfileEntity,
        missions: List<DailyMission>
    ): MorningBriefing {
        val sleepText = when {
            todaySleep != null && todaySleep.durationHours < 6.5 ->
                "Slept ${"%.1f".format(todaySleep.durationHours)}h — consider Busy Mode (30m) or Survival Mode (15m) to protect recovery."
            todaySleep != null ->
                "Slept ${"%.1f".format(todaySleep.durationHours)}h (Quality ${todaySleep.qualityRating}/5) — ready for full execution."
            todayRecovery != null ->
                "Readiness logged (Energy ${todayRecovery.energyRating}/5, Soreness ${todayRecovery.sorenessRating}/5)."
            else -> "Log last night's sleep and morning energy to calibrate today's workout intensity."
        }
        val modesSummary = if (todayTemplate?.isRestDay == true) {
            "Planned Rest & Meal Prep · Optional 6,000+ leisure steps"
        } else {
            "Beast (45–60m) · Busy (30m) · Survival (15m)"
        }
        val scheduleLine = buildString {
            if (profile.officeDepartureTime.isNotBlank() && profile.officeReturnTime.isNotBlank()) {
                append("Work/Day ${profile.officeDepartureTime} – ${profile.officeReturnTime}")
                if (profile.commuteMinutes > 0) append(" · Travel ${profile.commuteMinutes}m")
                append(" · ")
            }
            append("Training ${profile.preferredWorkoutTime.ifBlank { "Flexible" }}")
        }
        return MorningBriefing(
            dateIso = todayIso,
            transformationDay = transformationDay,
            motivationalTitle = motivation.title,
            workoutTitle = todayTemplate?.title ?: "Scheduled Training Session",
            workoutModesSummary = modesSummary,
            sleepRecoveryStatus = sleepText,
            proteinTargetG = goals.proteinTargetG,
            calorieTarget = goals.dailyCalories,
            primaryMissions = missions.filter { it.category == "PRIMARY" && !it.isSkipped },
            officeScheduleSummary = scheduleLine
        )
    }

    fun buildEveningBriefing(
        todayIso: String,
        missions: List<DailyMission>,
        completedTodayWorkout: Boolean,
        todayProteinG: Double,
        todayKcal: Double,
        todaySpendInr: Double,
        goals: FitnessGoalsEntity,
        tomorrowTemplate: WorkoutTemplateEntity?,
        personalization: UserPersonalizationProfileEntity? = null,
        profile: UserProfileEntity? = null
    ): EveningBriefing {
        val activeMissions = missions.filter { !it.isSkipped }
        val doneCount = activeMissions.count { it.isCompleted }
        val remainingProtein = max(0, goals.proteinTargetG - todayProteinG.roundToInt())
        val proteinHint = practicalProteinExamples(profile, personalization)
        return EveningBriefing(
            dateIso = todayIso,
            missionsDone = doneCount,
            missionsTotal = activeMissions.size,
            workoutStatus = if (completedTodayWorkout) "Workout completed today" else "No lifting session logged yet",
            proteinConsumedG = todayProteinG.roundToInt(),
            proteinRemainingG = remainingProtein,
            caloriesConsumed = todayKcal.roundToInt(),
            dailySpendInr = todaySpendInr,
            sleepWindDownTip = "Target ${"%.1f".format(goals.sleepHoursTarget)}h sleep. Dim screens 30 min before bed and avoid heavy late caffeine.",
            tomorrowWorkoutTitle = tomorrowTemplate?.title ?: "Next Scheduled Session",
            prepChecklist = listOf(
                "Lay out tomorrow's workout clothes & shoes",
                "Prep tomorrow's lunch box & high-protein snack",
                "Fill morning water bottle (500 ml+)",
                if (remainingProtein > 20) "Close ${remainingProtein}g protein gap at dinner ($proteinHint)" else "Protein target on track for today"
            )
        )
    }

    fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun tomorrowDayOfWeekIso(): Int {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    /** Computes current transformation phase label from day number and character style. */
    fun transformationPhase(
        dayNumber: Int,
        appearanceStyle: CharacterAppearanceStyle = CharacterAppearanceStyle.GOD_ASCENSION
    ): String = when {
        dayNumber <= 60 -> "Phase 1: Foundation"
        dayNumber <= 180 -> "Phase 2: Athletic Development"
        dayNumber <= 540 -> when (appearanceStyle) {
            CharacterAppearanceStyle.GOD_ASCENSION -> "Phase 3: Greek God Development"
            CharacterAppearanceStyle.GODDESS_ASCENSION -> "Phase 3: Goddess Ascension"
            CharacterAppearanceStyle.NEUTRAL_WARRIOR -> "Phase 3: Sovereign Development"
        }
        else -> "Phase 4: Refinement & Legacy"
    }

    /** Checks if an hour falls inside configured quiet hours (supports overnight wrap e.g. 22 -> 6). */
    fun isWithinQuietHours(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        if (s == e) return false
        return if (s < e) h in s until e else (h >= s || h < e)
    }
}
