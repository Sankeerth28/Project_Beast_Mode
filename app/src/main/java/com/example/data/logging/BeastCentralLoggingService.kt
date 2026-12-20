package com.example.data.logging

import android.content.Context
import com.example.core.AiNutritionEngine
import com.example.core.BandTensionLevel
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.db.*
import com.example.notifications.BeastNotificationHelper
import com.example.widgets.BeastWidgetSnapshotLoader
import com.example.widgets.BeastWidgetUpdater
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Phase 6E — Central Logging Service (Single Source of Truth).
 *
 * Every home-screen widget button, ongoing workout notification control, Universal Quick Log
 * sheet, voice command, barcode/OCR save, and AI Meal Review confirmation routes through this
 * service so that:
 * - Room writes are atomic (`repository.runInTransaction`).
 * - Repeated rapid taps with the same `clientActionId` are deduplicated idempotently.
 * - Universal Undo reverts exact inserted IDs cleanly without corrupting history.
 * - XP, PRs, achievements, active workout notifications, and all widgets stay 100% synchronized.
 * - Clinical safety guardrails (Pregnancy / Postpartum / ED Support / Medical Supervision) are honored.
 */
class BeastCentralLoggingService(
    private val context: Context,
    private val repository: BeastRepository
) {

    data class LogActionResult(
        val success: Boolean,
        val message: String,
        val deduplicated: Boolean = false,
        val eventId: Long? = null,
        val undoAvailable: Boolean = false,
        val requiresInAppConfirmation: Boolean = false
    )

    companion object {
        const val TYPE_FOOD = "FOOD"
        const val TYPE_HYDRATION = "HYDRATION"
        const val TYPE_WORKOUT_SET = "WORKOUT_SET"
        const val TYPE_SUPPLEMENT = "SUPPLEMENT"
        const val TYPE_HABIT = "HABIT"
        const val TYPE_RECOVERY = "RECOVERY"
        const val TYPE_SLEEP = "SLEEP"
        const val TYPE_BODY = "BODY"
        const val TYPE_INBODY = "INBODY"
        const val TYPE_EXPENSE = "EXPENSE"
        const val TYPE_CARDIO = "CARDIO"
        const val TYPE_JOURNAL = "JOURNAL"
        const val TYPE_SAFETY_STOP = "SAFETY_STOP"
        const val TYPE_DISCOMFORT_RESTRICTION = "DISCOMFORT_RESTRICTION"

        fun newActionId(prefix: String): String =
            "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
    }

    private val dao: BeastDao get() = repository.dao

    // =========================================================================
    // 1. HYDRATION (INSTANT LOG + UNDO)
    // =========================================================================

    suspend fun logHydration(
        amountMl: Int,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("water")
    ): LogActionResult {
        val safeMl = amountMl.coerceIn(50, 3000)
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val rowId = dao.insertWaterLog(WaterLogEntity(localDate = dateIso, amountMl = safeMl))
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_HYDRATION,
                    targetIdsCsv = "$dateIso|$rowId",
                    summary = "+$safeMl ml water"
                )
            )
            val totalToday = dao.getWaterLogsOnce().filter { it.localDate == dateIso }.sumOf { it.amountMl }
            val goalMl = dao.getGoalsOnce()?.waterTargetMl ?: 3000
            if (totalToday >= goalMl) {
                dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "hydration", isCompleted = true))
                repository.awardXpOnce("xp_water_$dateIso", dateIso, "Hydration", 15, "Hit daily hydration target")
            }
            LogActionResult(
                success = true,
                message = "+$safeMl ml logged (${"%.2f".format(totalToday / 1000.0)} L today)",
                eventId = eventId,
                undoAvailable = true
            )
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun undoLastHydration(): LogActionResult {
        val result = repository.runInTransaction {
            val event = dao.getLatestUndoableQuickLogEventByType(TYPE_HYDRATION)
            if (event != null) {
                val (dateIso, idPart) = splitDatePayload(event.targetIdsCsv)
                val ids = parseIds(idPart)
                if (ids.isNotEmpty()) dao.deleteWaterLogsByIds(ids)
                reconcileHydrationDependents(dateIso)
                dao.markQuickLogEventUndone(event.id)
                return@runInTransaction LogActionResult(true, "Undid ${event.summary}")
            }
            // Fallback: undo the most recent water log from today if logged outside QuickLog
            val today = DateUtils.todayIso()
            val latest = dao.getWaterLogsOnce().firstOrNull { it.localDate == today }
                ?: return@runInTransaction LogActionResult(false, "Nothing to undo today")
            dao.deleteWaterLog(latest)
            reconcileHydrationDependents(today)
            LogActionResult(true, "Removed last +${latest.amountMl} ml entry")
        }
        syncSurfaces(result.message)
        return result
    }

    // =========================================================================
    // 2. NUTRITION (CONFIRMED AI REVIEW, REPEAT MEAL, SAVED COMBO, BARCODE, UNDO)
    // =========================================================================

    suspend fun confirmMealReview(
        review: AiNutritionEngine.ParsedMealReview,
        saveAsComboName: String? = null,
        clientActionId: String = newActionId("meal")
    ): LogActionResult {
        val selected = review.selectedItems
        if (selected.isEmpty() && review.sideWaterMl <= 0) {
            return LogActionResult(false, "Select at least one food item to log.")
        }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Meal already logged.", deduplicated = true)
            }
            val insertedIds = mutableListOf<Long>()
            selected.forEach { item ->
                val rowId = dao.insertFoodLog(
                    FoodLogEntity(
                        localDate = review.targetDateIso,
                        mealCategory = item.mealCategory.ifBlank { review.mealCategory },
                        foodId = item.foodId ?: "quick_${item.itemId}",
                        foodName = item.foodName,
                        quantityAmount = item.quantity,
                        unitLabel = item.unit,
                        gramsEquivalent = item.gramsEquivalent,
                        isRawEntry = item.isRaw,
                        kcal = item.kcal,
                        proteinG = item.proteinG,
                        carbsG = item.carbsG,
                        fatG = item.fatG,
                        fibreG = item.fibreG,
                        notes = buildString {
                            append(item.dataSource.label)
                            if (item.preparationNote.isNotBlank()) append(" • ${item.preparationNote}")
                        }
                    )
                )
                insertedIds.add(rowId)
            }

            val sideWaterId = if (review.sideWaterMl > 0) {
                dao.insertWaterLog(WaterLogEntity(localDate = review.targetDateIso, amountMl = review.sideWaterMl))
            } else null

            // Optional saved meal combo persistence
            if (!saveAsComboName.isNullOrBlank() && selected.isNotEmpty()) {
                val cleanName = saveAsComboName.trim().take(60)
                val comboId = "combo_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32)}"
                val existing = dao.getSavedMealCombosOnce().firstOrNull { it.id == comboId }
                dao.upsertSavedMealCombo(
                    SavedMealComboEntity(
                        id = comboId,
                        name = cleanName,
                        mealCategory = review.mealCategory,
                        itemsJson = AiNutritionEngine.serializeItemsToComboJson(selected),
                        totalKcal = review.totalKcal,
                        totalProteinG = review.totalProteinG,
                        totalCarbsG = review.totalCarbsG,
                        totalFatG = review.totalFatG,
                        totalFibreG = review.totalFibreG,
                        useCount = (existing?.useCount ?: 0) + 1,
                        isFavourite = existing?.isFavourite ?: true,
                        lastUsedAt = System.currentTimeMillis(),
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                )
            }

            val eventId = if (insertedIds.isNotEmpty() || sideWaterId != null) {
                dao.insertQuickLogEventIgnore(
                    QuickLogEventEntity(
                        clientActionId = clientActionId,
                        actionType = TYPE_FOOD,
                        targetIdsCsv = "${review.targetDateIso}|${insertedIds.joinToString(",")}|${sideWaterId ?: ""}",
                        summary = buildString {
                            if (selected.isNotEmpty()) append("${selected.size} item(s) • ${review.totalKcal.roundToInt()} kcal")
                            if (review.sideWaterMl > 0) {
                                if (isNotEmpty()) append(" + ")
                                append("${review.sideWaterMl} ml water")
                            }
                        }
                    )
                )
            } else null

            // Sync protein floor & hydration XP + habits for target date
            val goals = dao.getGoalsOnce()
            val dayLogs = dao.getFoodLogsOnce().filter { it.localDate == review.targetDateIso }
            val dayProtein = dayLogs.sumOf { it.proteinG }
            if (dayLogs.isNotEmpty()) {
                dao.upsertHabitLog(HabitLogEntity(localDate = review.targetDateIso, habitKey = "calorie_logging", isCompleted = true))
            }
            if (goals != null && dayProtein >= goals.proteinMinG) {
                dao.upsertHabitLog(HabitLogEntity(localDate = review.targetDateIso, habitKey = "protein_floor", isCompleted = true))
                repository.awardXpOnce("xp_protein_${review.targetDateIso}", review.targetDateIso, "Nutrition", 25, "Hit daily protein floor")
            }
            if (sideWaterId != null) {
                val totalWater = dao.getWaterLogsOnce().filter { it.localDate == review.targetDateIso }.sumOf { it.amountMl }
                val goalMl = goals?.waterTargetMl ?: 3000
                if (totalWater >= goalMl) {
                    dao.upsertHabitLog(HabitLogEntity(localDate = review.targetDateIso, habitKey = "hydration", isCompleted = true))
                    repository.awardXpOnce("xp_water_${review.targetDateIso}", review.targetDateIso, "Hydration", 15, "Hit daily hydration target")
                }
            }

            val msg = buildString {
                if (selected.isNotEmpty()) {
                    append("Logged ${selected.size} item(s) (${review.totalKcal.roundToInt()} kcal, ${review.totalProteinG.roundToInt()}g P)")
                }
                if (review.sideWaterMl > 0) {
                    if (isNotEmpty()) append(" + ")
                    append("${review.sideWaterMl} ml water")
                }
            }
            LogActionResult(true, msg, eventId = eventId, undoAvailable = eventId != null)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun repeatMostRecentMealForToday(
        mealCategory: String = AiNutritionEngine.inferMealCategoryFromClock(),
        clientActionId: String = newActionId("repeat_meal")
    ): LogActionResult {
        val today = DateUtils.todayIso()
        val logs = dao.getFoodLogsOnce()
        val combos = dao.getSavedMealCombosOnce()
        val profile = dao.getProfileOnce()
        val pers = dao.getPersonalizationProfileOnce()
        val diet = profile?.dietaryPreference.orEmpty()
        val allergies = listOf(profile?.allergies.orEmpty(), pers?.allergiesCsv.orEmpty()).filter { it.isNotBlank() }.joinToString(",")

        val shortcuts = AiNutritionEngine.buildSmartMealShortcuts(
            foodLogs = logs,
            savedCombos = combos,
            todayIso = today,
            currentMealCategory = mealCategory,
            dietaryPreference = diet,
            allergiesCsv = allergies,
            limit = 1
        )
        val top = shortcuts.firstOrNull()
            ?: return LogActionResult(false, "No recent meal or saved combo found yet.")

        // Guardrail: never silently repeat an item that triggers an active allergy conflict
        if (top.items.any { it.warnings.isNotEmpty() }) {
            return LogActionResult(
                success = false,
                message = "Review required: '${top.title}' has a dietary/allergy note.",
                requiresInAppConfirmation = true
            )
        }

        val review = AiNutritionEngine.ParsedMealReview(
            originalInput = top.title,
            targetDateIso = today,
            mealCategory = top.mealCategory,
            items = top.items,
            isRepeatIntent = true,
            repeatSourceLabel = top.title,
            overallSource = top.source
        )
        val res = confirmMealReview(review, clientActionId = clientActionId)
        if (res.success && top.comboId != null) {
            combos.firstOrNull { it.id == top.comboId }?.let { combo ->
                dao.upsertSavedMealCombo(combo.copy(useCount = combo.useCount + 1, lastUsedAt = System.currentTimeMillis()))
            }
        }
        return res
    }

    suspend fun undoLastFoodBatch(): LogActionResult {
        val result = repository.runInTransaction {
            val event = dao.getLatestUndoableQuickLogEventByType(TYPE_FOOD)
            if (event != null) {
                val parts = event.targetIdsCsv.split("|")
                val dateIso: String
                val foodIds: List<Long>
                val sideWaterId: Long?
                if (parts.size >= 2 && parts[0].length == 10 && parts[0][4] == '-') {
                    dateIso = parts[0]
                    foodIds = parseIds(parts[1])
                    sideWaterId = parts.getOrNull(2)?.trim()?.toLongOrNull()
                } else {
                    dateIso = DateUtils.todayIso()
                    foodIds = parseIds(event.targetIdsCsv)
                    sideWaterId = null
                }
                if (foodIds.isNotEmpty()) dao.deleteFoodLogsByIds(foodIds)
                if (sideWaterId != null) {
                    dao.deleteWaterLogsByIds(listOf(sideWaterId))
                    reconcileHydrationDependents(dateIso)
                }
                reconcileNutritionDependents(dateIso)
                dao.markQuickLogEventUndone(event.id)
                return@runInTransaction LogActionResult(true, "Undid ${event.summary}")
            }
            val today = DateUtils.todayIso()
            val latest = dao.getFoodLogsOnce().firstOrNull { it.localDate == today }
                ?: return@runInTransaction LogActionResult(false, "No meal log to undo today")
            dao.deleteFoodLog(latest)
            reconcileNutritionDependents(today)
            LogActionResult(true, "Removed ${latest.foodName}")
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun savePackagedFoodBarcode(item: PackagedFoodBarcodeEntity): LogActionResult {
        dao.upsertPackagedFoodBarcode(item.copy(updatedAt = System.currentTimeMillis()))
        return LogActionResult(true, "Saved '${item.productName}' locally for instant barcode lookup.")
    }

    /**
     * Phase 6.2 (BUG-62-06): Synchronizes nutrition habits, daily XP, and all 15 home-screen widgets
     * after any manual food log, recipe log, custom food log, or food deletion.
     */
    suspend fun reconcileAndSyncNutritionForDate(dateIso: String, summary: String) {
        repository.runInTransaction {
            reconcileNutritionDependents(dateIso)
        }
        syncSurfaces(summary)
    }

    // =========================================================================
    // 3. INTERACTIVE WORKOUT (WIDGET, NOTIFICATION & QUICK LOG)
    // =========================================================================

    /**
     * Starts or resumes today's planned workout session.
     * Respects clinical safety guardrails: if pregnancy/postpartum/clinician clearance is active,
     * requires in-app confirmation rather than silently launching from a widget.
     */
    suspend fun startOrResumeTodaysWorkout(
        requestedMode: String? = null,
        fromWidget: Boolean = false
    ): LogActionResult {
        val existingDraft = dao.getActiveDraftSessionOnce()
        if (existingDraft != null) {
            val status = buildWorkoutStatusLine(existingDraft)
            BeastNotificationHelper.postOngoingWorkoutNotification(context, existingDraft.templateTitle, status, existingDraft.pausedAtMs != null)
            BeastWidgetUpdater.refreshAllAsync(context)
            return LogActionResult(true, "Resumed ${existingDraft.templateTitle}")
        }

        val todayIso = DateUtils.todayIso()
        val guardianBlock = activeGuardianBlockForWorkout(todayIso, exerciseId = null, sessionId = null)
        if (guardianBlock != null) {
            return guardianBlock
        }

        val pers = dao.getPersonalizationProfileOnce()
        val safetyFlags = PersonalizationEngine.parseCsvSet(pers?.safetyFlagsCsv.orEmpty())
        val needsClearance = PersonalizationEngine.FLAG_PREGNANCY in safetyFlags ||
            PersonalizationEngine.FLAG_POSTPARTUM in safetyFlags ||
            PersonalizationEngine.FLAG_MEDICAL_SUPERVISION in safetyFlags
        if (fromWidget && needsClearance) {
            return LogActionResult(
                success = false,
                message = "Safety check active — open app to confirm today's clinician-cleared session.",
                requiresInAppConfirmation = true
            )
        }

        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val templates = dao.getTemplatesForProgram(goals.activeProgramId)
            .ifEmpty { dao.getTemplatesForProgram("full_body_3day") }
        val dow = DateUtils.dayOfWeekIso(DateUtils.todayIso())
        val todayTemplate = templates.firstOrNull { it.dayOfWeek == dow && !it.isRestDay }
            ?: templates.firstOrNull { !it.isRestDay }
            ?: return LogActionResult(false, "Today is a Rest Day — tap Recovery or open Train tab.")

        val mode = requestedMode ?: goals.preferredWorkoutMode
        repository.startWorkoutSession(todayTemplate, mode, goals.firstTwoWeeksRampUp)
        WidgetPreferencesStore.setActiveExerciseOrder(context, -1)
        val draft = dao.getActiveDraftSessionOnce()
        if (draft != null) {
            BeastNotificationHelper.postOngoingWorkoutNotification(context, draft.templateTitle, buildWorkoutStatusLine(draft), false)
        }
        syncSurfaces("Started ${todayTemplate.title}")
        return LogActionResult(true, "Started ${todayTemplate.title} ($mode)")
    }

    /** Returns the currently focused incomplete set for the active workout draft. */
    suspend fun getCurrentActiveSet(): Pair<WorkoutSessionEntity, WorkoutSetEntity>? {
        val draft = dao.getActiveDraftSessionOnce() ?: return null
        val sets = dao.getSetsForSessionOnce(draft.id)
        if (sets.isEmpty()) return null
        val preferredOrder = WidgetPreferencesStore.getActiveExerciseOrder(context)
        val preferredSet = if (preferredOrder >= 0) {
            sets.firstOrNull { it.exerciseOrder == preferredOrder && !it.isCompleted }
        } else null
        val targetSet = preferredSet ?: sets.firstOrNull { !it.isCompleted } ?: return null
        return draft to targetSet
    }

    suspend fun adjustActiveSetWeight(deltaSign: Int): LogActionResult {
        val pair = getCurrentActiveSet() ?: return LogActionResult(false, "No active workout")
        val (_, set) = pair
        val cfg = WidgetPreferencesStore.loadConfig(context)
        val ex = dao.getExercisesOnce().firstOrNull { it.id == set.exerciseId }
        val type = ExerciseTrackingTypes.resolveForSet(set, ex)
        val desc = ExerciseTrackingTypes.descriptorFor(type)

        if (type == ExerciseTrackingType.RESISTANCE_BAND) {
            val bands = BandTensionLevel.entries
            val curIdx = bands.indexOfFirst {
                it.key.equals(set.bandColorOrTension, ignoreCase = true) ||
                    it.label.equals(set.bandColorOrTension, ignoreCase = true)
            }.let { if (it >= 0) it else 1 }
            val nextBand = bands[(curIdx + deltaSign).coerceIn(0, bands.lastIndex)]
            val updated = set.copy(
                bandColorOrTension = nextBand.key,
                resistanceLevel = nextBand.label,
                timestamp = System.currentTimeMillis()
            )
            if (!repository.saveDraftSet(updated)) return LogActionResult(false, "Set changed")
            val msg = "${set.exerciseName}: ${BeastWidgetSnapshotLoader.formatSetSummary(updated, cfg.weightUnit, ex)}"
            syncSurfaces(msg)
            return LogActionResult(true, msg)
        }

        if (!desc.usesWeight) {
            return adjustActiveSetReps(deltaSign)
        }

        val stepKg = if (cfg.weightUnit == "LB") BeastCalculations.round1(cfg.weightIncrementKg * 0.453592) else cfg.weightIncrementKg
        val newWeight = BeastCalculations.round1(max(0.0, set.weightKg + (deltaSign * stepKg))).coerceAtMost(500.0)
        val updated = set.copy(weightKg = newWeight, timestamp = System.currentTimeMillis())
        if (!repository.saveDraftSet(updated)) return LogActionResult(false, "Set changed")
        val msg = "${set.exerciseName}: ${BeastWidgetSnapshotLoader.formatSetSummary(updated, cfg.weightUnit, ex)}"
        syncSurfaces(msg)
        return LogActionResult(true, msg)
    }

    suspend fun adjustActiveSetReps(deltaReps: Int): LogActionResult {
        val pair = getCurrentActiveSet() ?: return LogActionResult(false, "No active workout")
        val (_, set) = pair
        val cfg = WidgetPreferencesStore.loadConfig(context)
        val ex = dao.getExercisesOnce().firstOrNull { it.id == set.exerciseId }
        val type = ExerciseTrackingTypes.resolveForSet(set, ex)
        val desc = ExerciseTrackingTypes.descriptorFor(type)

        val updated = when {
            desc.durationIsPrimary ||
                (type == ExerciseTrackingType.DYNAMIC_MOBILITY && set.reps <= 0) -> {
                val baseDur = set.durationSec ?: 0
                val nextDur = (baseDur + deltaReps * 5).coerceIn(0, 1800)
                set.copy(
                    durationSec = nextDur,
                    timestamp = System.currentTimeMillis()
                )
            }
            type == ExerciseTrackingType.CARDIO_DURATION_DISTANCE ||
                type == ExerciseTrackingType.LOADED_CARRY -> {
                val hasDistance = (set.distanceMeters ?: 0.0) > 0.0 || (type == ExerciseTrackingType.LOADED_CARRY && (set.durationSec ?: 0) <= 0)
                if (hasDistance) {
                    val baseDist = set.distanceMeters ?: 0.0
                    val nextDist = (baseDist + deltaReps * 50.0).coerceIn(0.0, 50000.0)
                    set.copy(distanceMeters = BeastCalculations.round1(nextDist), timestamp = System.currentTimeMillis())
                } else {
                    val baseDur = set.durationSec ?: 0
                    val nextDur = (baseDur + deltaReps * 30).coerceIn(0, 7200)
                    set.copy(durationSec = nextDur, timestamp = System.currentTimeMillis())
                }
            }
            else -> {
                val newReps = (set.reps + deltaReps).coerceIn(0, 200)
                set.copy(reps = newReps, timestamp = System.currentTimeMillis())
            }
        }
        if (!repository.saveDraftSet(updated)) return LogActionResult(false, "Set changed")
        val msg = "${set.exerciseName}: ${BeastWidgetSnapshotLoader.formatSetSummary(updated, cfg.weightUnit, ex)}"
        syncSurfaces(msg)
        return LogActionResult(true, msg)
    }

    suspend fun logCurrentActiveSet(
        weightOverrideKg: Double? = null,
        repsOverride: Int? = null,
        rirOverride: Int? = null,
        durationOverrideSec: Int? = null,
        distanceOverrideMeters: Double? = null,
        bandTensionOverride: String? = null,
        leftRepsOverride: Int? = null,
        rightRepsOverride: Int? = null,
        leftDurationOverrideSec: Int? = null,
        rightDurationOverrideSec: Int? = null,
        clientActionId: String = newActionId("wset"),
        expectedSetId: Long? = null,
        replaceMeasurements: Boolean = false,
        strengthCommand: Boolean = false
    ): LogActionResult {
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Set already logged.", deduplicated = true)
            }
            val pair = getCurrentActiveSet()
                ?: return@runInTransaction LogActionResult(false, "Start a workout first to log sets.")
            val (draft, set) = pair
            if (expectedSetId != null && set.id != expectedSetId) {
                return@runInTransaction LogActionResult(false, "Active set changed. Review it before logging.")
            }
            val guardianBlock = activeGuardianBlockForWorkout(
                dateIso = DateUtils.todayIso(),
                exerciseId = set.exerciseId,
                sessionId = draft.id
            )
            if (guardianBlock != null) {
                return@runInTransaction guardianBlock
            }
            val cfg = WidgetPreferencesStore.loadConfig(context)
            val ex = dao.getExercisesOnce().firstOrNull { it.id == set.exerciseId }
            val type = ExerciseTrackingTypes.resolveForSet(set, ex)
            val desc = ExerciseTrackingTypes.descriptorFor(type)

            if (strengthCommand && type != ExerciseTrackingType.WEIGHTED_STRENGTH &&
                type != ExerciseTrackingType.INDEPENDENT_WEIGHTS) {
                return@runInTransaction LogActionResult(false, "Use the exercise-specific set editor.")
            }
            val finalWeight = if (desc.usesWeight) weightOverrideKg ?: set.weightKg else 0.0
            val finalReps = if (desc.usesReps) repsOverride ?: set.reps else 0
            val finalLeftReps = leftRepsOverride ?: set.leftReps.takeUnless { replaceMeasurements }
            val finalRightReps = rightRepsOverride ?: set.rightReps.takeUnless { replaceMeasurements }
            val finalLeftDur = leftDurationOverrideSec ?: set.leftDurationSec.takeUnless { replaceMeasurements }
            val finalRightDur = rightDurationOverrideSec ?: set.rightDurationSec.takeUnless { replaceMeasurements }
            val finalDurationSec = when {
                type == ExerciseTrackingType.UNILATERAL_TIMED -> (finalLeftDur ?: 0) + (finalRightDur ?: 0)
                desc.usesDuration -> durationOverrideSec ?: set.durationSec.takeUnless { replaceMeasurements }
                else -> null
            }
            val finalDistanceMeters = if (desc.usesDistance)
                distanceOverrideMeters ?: set.distanceMeters.takeUnless { replaceMeasurements } else null
            if (finalWeight > 500 || finalReps > 500 || (finalDurationSec ?: 0) > 14400 ||
                (finalDistanceMeters ?: 0.0) > 100000.0) {
                return@runInTransaction LogActionResult(false, "Check actual set measurements.")
            }
            val finalBand = bandTensionOverride ?: set.bandColorOrTension
            val finalRir = rirOverride ?: set.rir

            val restSec = (ex?.defaultRestSec ?: 90).coerceIn(30, 300)

            val updatedSet = set.copy(
                trackingType = type.key,
                weightKg = finalWeight,
                reps = finalReps,
                durationSec = finalDurationSec,
                distanceMeters = finalDistanceMeters,
                bandColorOrTension = finalBand,
                leftReps = finalLeftReps,
                rightReps = finalRightReps,
                leftDurationSec = finalLeftDur,
                rightDurationSec = finalRightDur,
                rir = finalRir,
                isCompleted = true,
                timestamp = System.currentTimeMillis()
            )
            if (!ExerciseTrackingTypes.hasLoggedEffort(updatedSet, ex)) {
                return@runInTransaction LogActionResult(false, "Enter actual performance for this exercise before completing it.")
            }
            dao.updateSet(updatedSet)
            dao.deleteExerciseTimerState(com.example.core.ExerciseTimerEngine.createKey(draft.id, set.id))

            val updatedDraft = draft.copy(
                restTimerEndAtMs = System.currentTimeMillis() + restSec * 1000L,
                restTimerDurationSec = restSec
            )
            dao.updateSession(updatedDraft)

            val formatted = BeastWidgetSnapshotLoader.formatSetSummary(updatedSet, cfg.weightUnit, ex)
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_WORKOUT_SET,
                    targetIdsCsv = set.id.toString(),
                    summary = "${set.exerciseName} Set ${set.setNumber} ($formatted)"
                )
            )

            val remainingInExercise = dao.getSetsForSessionOnce(draft.id)
                .any { it.exerciseOrder == set.exerciseOrder && !it.isCompleted }
            if (!remainingInExercise) {
                WidgetPreferencesStore.setActiveExerciseOrder(context, -1)
            }

            BeastNotificationHelper.postOngoingWorkoutNotification(
                context,
                updatedDraft.templateTitle,
                buildWorkoutStatusLine(updatedDraft),
                updatedDraft.pausedAtMs != null
            )

            LogActionResult(
                success = true,
                message = "Logged ${set.exerciseName} S${set.setNumber}: $formatted (Rest ${restSec}s)",
                eventId = eventId,
                undoAvailable = true
            )
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun undoLastActiveSet(expectedId: Long? = null): LogActionResult {
        val result = repository.runInTransaction {
            val draft = dao.getActiveDraftSessionOnce()
                ?: return@runInTransaction LogActionResult(false, "No active workout")
            val sets = dao.getSetsForSessionOnce(draft.id)
            val lastCompleted = sets.filter { it.isCompleted }.maxByOrNull { it.timestamp }
                ?: return@runInTransaction LogActionResult(false, "No completed set to undo")
            if (expectedId != null && lastCompleted.id != expectedId)
                return@runInTransaction LogActionResult(false, "Workout set changed")
            dao.updateSet(lastCompleted.copy(isCompleted = false, isPr = false))
            val clearedDraft = draft.copy(restTimerEndAtMs = null)
            dao.updateSession(clearedDraft)
            WidgetPreferencesStore.setActiveExerciseOrder(context, lastCompleted.exerciseOrder)
            dao.getLatestUndoableQuickLogEventByType(TYPE_WORKOUT_SET)?.let { ev ->
                if (ev.targetIdsCsv == lastCompleted.id.toString()) dao.markQuickLogEventUndone(ev.id)
            }
            BeastNotificationHelper.postOngoingWorkoutNotification(
                context,
                clearedDraft.templateTitle,
                buildWorkoutStatusLine(clearedDraft),
                clearedDraft.pausedAtMs != null
            )
            LogActionResult(true, "Undid ${lastCompleted.exerciseName} Set ${lastCompleted.setNumber}")
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun moveToNextExercise(): LogActionResult {
        val draft = dao.getActiveDraftSessionOnce() ?: return LogActionResult(false, "No active workout")
        val sets = dao.getSetsForSessionOnce(draft.id)
        val orders = sets.map { it.exerciseOrder }.distinct().sorted()
        if (orders.size <= 1) return LogActionResult(false, "Only one exercise in session")

        val current = getCurrentActiveSet()?.second?.exerciseOrder ?: orders.first()
        val idx = orders.indexOf(current)
        val nextOrder = orders[(idx + 1) % orders.size]
        WidgetPreferencesStore.setActiveExerciseOrder(context, nextOrder)
        val nextName = sets.firstOrNull { it.exerciseOrder == nextOrder }?.exerciseName ?: "Next Exercise"
        BeastNotificationHelper.postOngoingWorkoutNotification(
            context,
            draft.templateTitle,
            buildWorkoutStatusLine(draft),
            draft.pausedAtMs != null
        )
        syncSurfaces("Switched to $nextName")
        return LogActionResult(true, "Next: $nextName")
    }

    suspend fun startOrResetRestTimer(seconds: Int = 90): LogActionResult {
        val draft = dao.getActiveDraftSessionOnce() ?: return LogActionResult(false, "No active workout")
        val safeSec = seconds.coerceIn(15, 300)
        val updated = draft.copy(
            restTimerEndAtMs = System.currentTimeMillis() + safeSec * 1000L,
            restTimerDurationSec = safeSec
        )
        dao.updateSession(updated)
        BeastNotificationHelper.postOngoingWorkoutNotification(
            context,
            updated.templateTitle,
            buildWorkoutStatusLine(updated),
            updated.pausedAtMs != null
        )
        syncSurfaces("Rest timer: ${safeSec}s")
        return LogActionResult(true, "Rest timer set to ${safeSec}s")
    }

    suspend fun togglePauseActiveWorkout(): LogActionResult {
        val draft = dao.getActiveDraftSessionOnce() ?: return LogActionResult(false, "No active workout")
        repository.togglePauseSession(draft)
        val refreshed = dao.getActiveDraftSessionOnce()
        val isPaused = refreshed?.pausedAtMs != null
        if (refreshed != null) {
            BeastNotificationHelper.postOngoingWorkoutNotification(
                context,
                refreshed.templateTitle,
                buildWorkoutStatusLine(refreshed),
                isPaused
            )
        }
        val msg = if (isPaused) "Workout paused" else "Workout resumed"
        syncSurfaces(msg)
        return LogActionResult(true, msg)
    }

    suspend fun skipCurrentExerciseConfirmed(): LogActionResult {
        val pair = getCurrentActiveSet() ?: return LogActionResult(false, "No active workout")
        val (draft, currentSet) = pair
        val sets = dao.getSetsForSessionOnce(draft.id)
        sets.filter { it.exerciseOrder == currentSet.exerciseOrder && !it.isCompleted }.forEach {
            dao.deleteSet(it)
        }
        WidgetPreferencesStore.setActiveExerciseOrder(context, -1)
        val refreshed = dao.getActiveDraftSessionOnce()
        if (refreshed != null) {
            BeastNotificationHelper.postOngoingWorkoutNotification(
                context,
                refreshed.templateTitle,
                buildWorkoutStatusLine(refreshed),
                refreshed.pausedAtMs != null
            )
        }
        syncSurfaces("Skipped ${currentSet.exerciseName}")
        return LogActionResult(true, "Skipped remaining sets of ${currentSet.exerciseName}")
    }

    suspend fun finishActiveWorkoutConfirmed(notes: String = ""): LogActionResult {
        val draft = dao.getActiveDraftSessionOnce() ?: return LogActionResult(false, "No active workout to finish")
        val sets = dao.getSetsForSessionOnce(draft.id)
        val exercisesById = dao.getExercisesOnce().associateBy { it.id }
        val completedCount = sets.count { it.isCompleted && !it.isWarmup && ExerciseTrackingTypes.hasLoggedEffort(it, exercisesById[it.exerciseId]) }
        if (completedCount == 0) {
            return LogActionResult(false, "Log at least 1 working set before finishing (or discard session in app).")
        }
        val finished = repository.finishWorkoutSession(draft.id, notes) ?: return LogActionResult(false, "Review your working sets.")
        WidgetPreferencesStore.setActiveExerciseOrder(context, -1)
        BeastNotificationHelper.cancelOngoingWorkoutNotification(context)
        val volSuffix = if (finished.totalVolumeKg > 0.0) " • ${finished.totalVolumeKg.roundToInt()} kg" else ""
        val msg = "Finished ${finished.templateTitle} • ${finished.totalWorkingSets} sets$volSuffix"
        syncSurfaces(msg)
        return LogActionResult(true, msg)
    }

    // =========================================================================
    // 4. SUPPLEMENTS, HABITS, SLEEP, RECOVERY, CARDIO, BODY, EXPENSE, JOURNAL
    // =========================================================================

    suspend fun markSupplementTaken(
        supplementId: Long? = null,
        queryName: String? = null,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("supp")
    ): LogActionResult {
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already marked.", deduplicated = true)
            }
            val activeSupps = dao.getSupplementsOnce().filter { it.isActive }
            val todayLogs = dao.getSupplementLogsOnce().filter { it.localDate == dateIso }
            val takenIds = todayLogs.map { it.supplementId }.toSet()

            val target = when {
                supplementId != null -> activeSupps.firstOrNull { it.id == supplementId }
                !queryName.isNullOrBlank() -> activeSupps.firstOrNull { it.name.contains(queryName, ignoreCase = true) }
                else -> activeSupps.firstOrNull { it.id !in takenIds }
            } ?: return@runInTransaction LogActionResult(false, "All active supplements already taken (or none enabled).")

            if (target.id in takenIds) {
                return@runInTransaction LogActionResult(true, "${target.name} already marked taken today.", deduplicated = true)
            }

            val logId = dao.insertSupplementLog(
                SupplementLogEntity(
                    localDate = dateIso,
                    supplementId = target.id,
                    supplementName = target.name,
                    taken = true
                )
            )
            val decremented = target.remainingServings > 0
            if (decremented) {
                dao.upsertSupplement(target.copy(remainingServings = target.remainingServings - 1))
            }
            val isCreatine = target.name.contains("creatine", ignoreCase = true)
            if (isCreatine) {
                dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "creatine", isCompleted = true))
            }
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_SUPPLEMENT,
                    targetIdsCsv = "$dateIso|$logId|${target.id}|${if (isCreatine) 1 else 0}|${if (decremented) 1 else 0}",
                    summary = "${target.name} taken"
                )
            )
            LogActionResult(true, "Marked ${target.name} taken", eventId = eventId, undoAvailable = true)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun undoLastSupplement(): LogActionResult {
        val result = repository.runInTransaction {
            val event = dao.getLatestUndoableQuickLogEventByType(TYPE_SUPPLEMENT)
                ?: return@runInTransaction LogActionResult(false, "No supplement log to undo")
            val pipeParts = event.targetIdsCsv.split("|")
            val dateIso: String
            val logId: Long?
            val suppId: Long?
            val wasCreatine: Boolean
            val wasDecremented: Boolean
            if (pipeParts.size >= 3 && pipeParts[0].length == 10 && pipeParts[0][4] == '-') {
                dateIso = pipeParts[0]
                logId = pipeParts[1].toLongOrNull()
                suppId = pipeParts[2].toLongOrNull()
                wasCreatine = pipeParts.getOrNull(3) == "1"
                wasDecremented = pipeParts.getOrNull(4) != "0"
            } else {
                val colonParts = event.targetIdsCsv.split(":")
                dateIso = DateUtils.todayIso()
                logId = colonParts.getOrNull(0)?.toLongOrNull()
                suppId = colonParts.getOrNull(1)?.toLongOrNull()
                wasCreatine = event.summary.contains("creatine", ignoreCase = true)
                wasDecremented = true
            }
            if (logId != null) dao.deleteSupplementLogsByIds(listOf(logId))
            if (suppId != null && wasDecremented) {
                dao.getSupplementsOnce().firstOrNull { it.id == suppId }?.let { s ->
                    dao.upsertSupplement(s.copy(remainingServings = s.remainingServings + 1))
                }
            }
            if (wasCreatine) {
                val stillHasCreatine = dao.getSupplementLogsOnce().any {
                    it.localDate == dateIso && it.taken && it.supplementName.contains("creatine", ignoreCase = true)
                }
                if (!stillHasCreatine) {
                    dao.deleteHabitLog(dateIso, "creatine")
                }
            }
            dao.markQuickLogEventUndone(event.id)
            LogActionResult(true, "Undid ${event.summary}")
        }
        syncSurfaces(result.message)
        return result
    }

    /**
     * Toggles a manual habit check-off (strictly excluding data-driven auto missions like workout/protein).
     * Persists a reversible [QuickLogEventEntity] so Universal Undo can restore the exact prior state.
     */
    suspend fun toggleManualHabit(
        habitKey: String,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("habit")
    ): LogActionResult {
        val allowedManualKeys = setOf("homemade_meals", "meal_prep", "gym_clothes", "budget_discipline", "creatine")
        if (habitKey !in allowedManualKeys) {
            return LogActionResult(false, "This mission completes automatically from real logs.")
        }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already updated.", deduplicated = true)
            }
            val existing = dao.getHabitLogsOnce().firstOrNull { it.localDate == dateIso && it.habitKey == habitKey }
            val existedBefore = existing != null
            val prevCompleted = existing?.isCompleted ?: false
            val nextState = !prevCompleted
            dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = habitKey, isCompleted = nextState))
            val title = dao.getHabitDefinitionsOnce().firstOrNull { it.key == habitKey }?.title ?: habitKey
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_HABIT,
                    targetIdsCsv = "$dateIso|$habitKey|${if (existedBefore) 1 else 0}|${if (prevCompleted) 1 else 0}",
                    summary = if (nextState) "Checked: $title" else "Unchecked: $title"
                )
            )
            LogActionResult(
                success = true,
                message = if (nextState) "Checked: $title" else "Unchecked: $title",
                eventId = eventId,
                undoAvailable = true
            )
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun undoLastHabit(): LogActionResult {
        val result = repository.runInTransaction {
            val event = dao.getLatestUndoableQuickLogEventByType(TYPE_HABIT)
                ?: return@runInTransaction LogActionResult(false, "No habit change to undo")
            val parts = event.targetIdsCsv.split("|")
            val dateIso = parts.getOrNull(0).orEmpty().ifBlank { DateUtils.todayIso() }
            val habitKey = parts.getOrNull(1).orEmpty()
            val existedBefore = parts.getOrNull(2) == "1"
            val prevCompleted = parts.getOrNull(3) == "1"
            if (habitKey.isNotBlank()) {
                if (!existedBefore) {
                    dao.deleteHabitLog(dateIso, habitKey)
                } else {
                    dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = habitKey, isCompleted = prevCompleted))
                }
            }
            dao.markQuickLogEventUndone(event.id)
            LogActionResult(true, "Undid ${event.summary}")
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun logSleepAndRecovery(
        sleepHours: Double? = null,
        sleepQuality: Int = 4,
        soreness: Int? = null,
        fatigue: Int? = null,
        energy: Int? = null,
        stress: Int? = null,
        markRestDay: Boolean = false,
        notes: String = "",
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("rec")
    ): LogActionResult {
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val sleepIds = mutableListOf<Long>()
            if (sleepHours != null && sleepHours in 1.0..18.0) {
                val id = dao.insertSleepLog(
                    SleepLogEntity(
                        localDate = dateIso,
                        bedTime = "23:00",
                        wakeTime = "06:30",
                        durationHours = BeastCalculations.round1(sleepHours),
                        qualityRating = sleepQuality.coerceIn(1, 5),
                        notes = notes
                    )
                )
                sleepIds.add(id)
                if (sleepHours >= 7.0) {
                    dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "sleep_target", isCompleted = true))
                    repository.awardXpOnce("xp_sleep_$dateIso", dateIso, "Recovery", 20, "Logged 7+ hours sleep")
                }
            }
            val hasRecUpdate = soreness != null || fatigue != null || energy != null || stress != null || markRestDay
            val priorRec = if (hasRecUpdate) dao.getRecoveryLogsOnce().firstOrNull { it.localDate == dateIso } else null
            val priorWorkRecHabit = if (markRestDay) {
                dao.getHabitLogsOnce().firstOrNull { it.localDate == dateIso && it.habitKey == "workout_or_recovery" }
            } else null

            if (hasRecUpdate) {
                val effectiveStress = stress ?: fatigue ?: priorRec?.stressRating ?: 2
                dao.upsertRecoveryLog(
                    RecoveryLogEntity(
                        localDate = dateIso,
                        energyRating = (energy ?: priorRec?.energyRating ?: 4).coerceIn(1, 5),
                        sorenessRating = (soreness ?: priorRec?.sorenessRating ?: 2).coerceIn(1, 5),
                        stressRating = effectiveStress.coerceIn(1, 5),
                        readinessNote = notes.ifBlank { priorRec?.readinessNote.orEmpty() },
                        isPlannedOrMedicalRest = markRestDay || (priorRec?.isPlannedOrMedicalRest ?: false)
                    )
                )
                if (markRestDay) {
                    dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "workout_or_recovery", isCompleted = true))
                }
            }
            val recTag = when {
                !hasRecUpdate -> "NONE"
                priorRec == null -> "DELETE"
                else -> "RESTORE:${priorRec.energyRating}:${priorRec.sorenessRating}:${priorRec.stressRating}:${if (priorRec.isPlannedOrMedicalRest) 1 else 0}"
            }
            val habitTag = when {
                !markRestDay -> "NONE"
                priorWorkRecHabit == null -> "DELETE"
                priorWorkRecHabit.isCompleted -> "KEEP"
                else -> "FALSE"
            }

            val msg = buildString {
                if (sleepHours != null) append("Logged ${BeastCalculations.round1(sleepHours)}h sleep")
                if (markRestDay) {
                    if (isNotEmpty()) append(" • ")
                    append("Rest day marked")
                } else if (soreness != null || fatigue != null || energy != null || stress != null) {
                    if (isNotEmpty()) append(" • ")
                    append("Recovery updated")
                }
            }.ifBlank { "Recovery logged" }

            val eventId = if (sleepIds.isNotEmpty() || hasRecUpdate) {
                dao.insertQuickLogEventIgnore(
                    QuickLogEventEntity(
                        clientActionId = clientActionId,
                        actionType = if (hasRecUpdate && sleepIds.isEmpty()) TYPE_RECOVERY else TYPE_SLEEP,
                        targetIdsCsv = "$dateIso|${sleepIds.joinToString(",")}|$recTag|$habitTag",
                        summary = msg
                    )
                )
            } else null

            LogActionResult(true, msg, eventId = eventId, undoAvailable = eventId != null)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun undoLastSleepOrRecovery(specificEvent: QuickLogEventEntity? = null): LogActionResult {
        val result = repository.runInTransaction {
            val event = specificEvent
                ?: dao.getLatestUndoableQuickLogEventByType(TYPE_SLEEP)
                ?: dao.getLatestUndoableQuickLogEventByType(TYPE_RECOVERY)
                ?: return@runInTransaction LogActionResult(false, "No sleep or recovery log to undo")
            val parts = event.targetIdsCsv.split("|")
            if (parts.size >= 4 && parts[0].length == 10 && parts[0][4] == '-') {
                val dateIso = parts[0]
                val sleepIds = parseIds(parts[1])
                val recTag = parts[2]
                val habitTag = parts[3]
                if (sleepIds.isNotEmpty()) {
                    dao.deleteSleepLogsByIds(sleepIds)
                    val stillMeetsSleep = dao.getSleepLogsOnce().any { it.localDate == dateIso && it.durationHours >= 7.0 }
                    if (!stillMeetsSleep) {
                        dao.deleteHabitLog(dateIso, "sleep_target")
                        dao.deleteXpByEventKey("xp_sleep_$dateIso")
                    }
                }
                when {
                    recTag == "DELETE" -> dao.deleteRecoveryLogByDate(dateIso)
                    recTag.startsWith("RESTORE:") -> {
                        val rp = recTag.split(":")
                        val cur = dao.getRecoveryLogsOnce().firstOrNull { it.localDate == dateIso }
                        if (rp.size >= 5) {
                            dao.upsertRecoveryLog(
                                RecoveryLogEntity(
                                    localDate = dateIso,
                                    energyRating = rp[1].toIntOrNull() ?: 4,
                                    sorenessRating = rp[2].toIntOrNull() ?: 2,
                                    stressRating = rp[3].toIntOrNull() ?: 2,
                                    readinessNote = cur?.readinessNote.orEmpty(),
                                    restingHr = cur?.restingHr,
                                    isPlannedOrMedicalRest = rp[4] == "1"
                                )
                            )
                        }
                    }
                }
                val hasCompletedWorkoutToday = dao.getSessionsOnce().any { it.localDate == dateIso && it.isCompleted }
                if (!hasCompletedWorkoutToday) {
                    when (habitTag) {
                        "DELETE" -> dao.deleteHabitLog(dateIso, "workout_or_recovery")
                        "FALSE" -> dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "workout_or_recovery", isCompleted = false))
                    }
                }
            } else {
                val ids = parseIds(event.targetIdsCsv)
                if (ids.isNotEmpty()) dao.deleteSleepLogsByIds(ids)
            }
            dao.markQuickLogEventUndone(event.id)
            LogActionResult(true, "Undid ${event.summary}")
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun logCardioQuick(
        activityType: String,
        durationMin: Int,
        stepsAdded: Int = 0,
        notes: String = "",
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("cardio")
    ): LogActionResult {
        if (durationMin !in 1..360) return LogActionResult(false, "Enter actual cardio minutes (1–360).")
        val safeMins = durationMin
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val id = dao.insertCardioSession(
                CardioSessionEntity(
                    localDate = dateIso,
                    activityType = activityType.ifBlank { "Brisk Walk" },
                    durationMin = safeMins,
                    notes = notes
                )
            )
            if (stepsAdded > 0) {
                val existingSteps = dao.getStepLogsOnce().firstOrNull { it.localDate == dateIso }
                dao.upsertStepLog(StepLogEntity(localDate = dateIso, steps = (existingSteps?.steps ?: 0) + stepsAdded))
            }
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_CARDIO,
                    targetIdsCsv = id.toString(),
                    summary = "$safeMins min $activityType"
                )
            )
            LogActionResult(true, "Logged $safeMins min $activityType", eventId = eventId, undoAvailable = true)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun logBodyMeasurementQuick(
        weightKg: Double?,
        waistCm: Double?,
        notes: String = "",
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("body")
    ): LogActionResult {
        if ((weightKg == null || weightKg !in 25.0..300.0) && (waistCm == null || waistCm !in 40.0..200.0)) {
            return LogActionResult(false, "Enter a valid weight (kg) or waist (cm).")
        }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val id = dao.insertMeasurement(
                BodyMeasurementEntity(
                    localDate = dateIso,
                    weightKg = weightKg?.let { BeastCalculations.round1(it) },
                    waistCm = waistCm?.let { BeastCalculations.round1(it) },
                    notes = notes
                )
            )
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_BODY,
                    targetIdsCsv = id.toString(),
                    summary = listOfNotNull(weightKg?.let { "${BeastCalculations.round1(it)} kg" }, waistCm?.let { "Waist ${BeastCalculations.round1(it)} cm" }).joinToString(" • ")
                )
            )
            LogActionResult(true, "Saved measurement", eventId = eventId, undoAvailable = true)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun saveInBodyScanAtomic(
        report: InBodyReportEntity,
        syncToMeasurements: Boolean = false,
        replaceExistingId: Long? = null,
        clientActionId: String = newActionId("inbody")
    ): LogActionResult {
        if (!report.weightKg.isFinite() || report.weightKg <= 0.0 || report.weightKg > 350.0) {
            return LogActionResult(false, "Enter a valid positive weight (kg).")
        }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already saved.", deduplicated = true)
            }
            val targetReport = if (replaceExistingId != null) {
                report.copy(id = replaceExistingId)
            } else {
                report
            }
            val inbodyId = dao.upsertInBodyReport(targetReport)
            val measId = if (syncToMeasurements) {
                dao.insertMeasurement(
                    BodyMeasurementEntity(
                        localDate = targetReport.testDate,
                        weightKg = BeastCalculations.round1(targetReport.weightKg),
                        bodyFatPct = targetReport.bodyFatPct?.let { BeastCalculations.round1(it) },
                        skeletalMuscleKg = targetReport.skeletalMuscleKg?.let { BeastCalculations.round1(it) },
                        fatMassKg = targetReport.fatMassKg?.let { BeastCalculations.round1(it) },
                        fatFreeMassKg = targetReport.fatFreeMassKg?.let { BeastCalculations.round1(it) },
                        waistCm = targetReport.waistCircumferenceCm?.let { BeastCalculations.round1(it) },
                        visceralFatLevel = targetReport.visceralFatLevel,
                        notes = "Synced from ${targetReport.deviceName}"
                    )
                )
            } else null

            val eventId = if (replaceExistingId == null) {
                val idsCsv = if (measId != null) "$inbodyId,$measId" else "$inbodyId"
                dao.insertQuickLogEventIgnore(
                    QuickLogEventEntity(
                        clientActionId = clientActionId,
                        actionType = TYPE_INBODY,
                        targetIdsCsv = idsCsv,
                        summary = "${targetReport.deviceName} (${targetReport.testDate}) • ${targetReport.weightKg} kg"
                    )
                )
            } else null

            val actionLabel = if (replaceExistingId != null) "Replaced" else "Saved"
            val syncSuffix = if (syncToMeasurements) " + synced Body Measurement" else ""
            LogActionResult(
                success = true,
                message = "$actionLabel ${targetReport.deviceName} (${targetReport.testDate})$syncSuffix",
                eventId = eventId,
                undoAvailable = replaceExistingId == null
            )
        }
        // The home-screen widget must not repeat the report date or editable device label.
        syncSurfaces("InBody entry saved")
        return result
    }

    suspend fun logExpenseQuick(
        amountInr: Double,
        category: String,
        notes: String,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("exp")
    ): LogActionResult {
        if (!amountInr.isFinite() || amountInr <= 0.0 || amountInr > 500_000.0) {
            return LogActionResult(false, "Enter a valid positive amount.")
        }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val id = dao.insertExpense(
                ExpenseEntity(
                    localDate = dateIso,
                    item = notes.trim().ifBlank { category.ifBlank { "Fitness Expense" } },
                    category = category.ifBlank { "Food & Groceries" },
                    amountInr = BeastCalculations.round1(amountInr),
                    notes = notes.trim()
                )
            )
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_EXPENSE,
                    targetIdsCsv = id.toString(),
                    summary = "₹${amountInr.roundToInt()} ($category)"
                )
            )
            LogActionResult(true, "Logged ₹${amountInr.roundToInt()} ($category)", eventId = eventId, undoAvailable = true)
        }
        syncSurfaces(result.message)
        return result
    }

    suspend fun logJournalQuick(
        note: String,
        mood: Int = 4,
        energy: Int = 4,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("jrn")
    ): LogActionResult {
        val clean = note.trim()
        if (clean.isBlank()) return LogActionResult(false, "Write a short reflection first.")
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Already logged.", deduplicated = true)
            }
            val id = dao.upsertJournalEntry(
                JournalEntryEntity(
                    localDate = dateIso,
                    entryType = "DAILY",
                    freeNotes = clean,
                    mood = mood.coerceIn(1, 5),
                    energy = energy.coerceIn(1, 5)
                )
            )
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_JOURNAL,
                    targetIdsCsv = id.toString(),
                    summary = "Journal entry saved"
                )
            )
            LogActionResult(true, "Journal note saved", eventId = eventId, undoAvailable = true)
        }
        syncSurfaces(result.message)
        return result
    }

    /**
     * Checks active Beast Guardian readiness states, same-day safety stops, and reported
     * pain/clinician restrictions so widgets, notifications, and Quick Log commands can NEVER
     * silently bypass safety rules. Returned messages are strictly privacy-sanitized.
     */
    private suspend fun activeGuardianBlockForWorkout(
        dateIso: String,
        exerciseId: String?,
        sessionId: Long?
    ): LogActionResult? {
        val latestReadiness = dao.getLatestReadinessForDate(dateIso)
        val decision = latestReadiness?.guardianDecisionState.orEmpty()
        if (decision == com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.EMERGENCY_GUIDANCE.name ||
            decision == com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT.name
        ) {
            return LogActionResult(
                success = false,
                message = "Session paused — open Beast Guardian Safety Centre in-app before training.",
                requiresInAppConfirmation = true
            )
        }
        val todayLogs = dao.getWorkoutLifecycleLogsOnce().filter { it.localDate == dateIso && it.status == "STOPPED_SAFETY" }
        val hasSafetyStop = if (sessionId != null) {
            todayLogs.any { it.sessionId == null || it.sessionId == sessionId }
        } else {
            todayLogs.isNotEmpty()
        }
        if (hasSafetyStop) {
            return LogActionResult(
                success = false,
                message = "Safety stop active today — open the app to review readiness before resuming.",
                requiresInAppConfirmation = true
            )
        }
        if (!exerciseId.isNullOrBlank()) {
            val activePainReports = dao.getActiveBodyDiscomfortReportsOnce().filter {
                it.isActive && (it.reportKind == "PAIN" || it.reportKind == "CLINICIAN_RESTRICTION" || it.isClinicianRestriction)
            }
            if (activePainReports.isNotEmpty()) {
                val ex = dao.getExercisesOnce().firstOrNull { it.id == exerciseId }
                if (ex != null) {
                    val hitsRestricted = activePainReports.any { r ->
                        val region = com.example.core.BeastGuardianSafetyEngine.BodyMapRegion.fromKey(r.bodyRegion)
                        region != null && com.example.core.BeastGuardianSafetyEngine.exerciseLoadsRegion(ex, region)
                    }
                    if (hitsRestricted) {
                        return LogActionResult(
                            success = false,
                            message = "Safety check active for this exercise — open app to swap or skip safely.",
                            requiresInAppConfirmation = true
                        )
                    }
                }
            }
        }
        return null
    }

    /**
     * Records a conservative Guardian safety stop (streak-protected, zero penalty, NEVER bypassable via Undo).
     * Automatically pauses any active draft workout and cancels the ongoing workout notification.
     */
    suspend fun recordSafetyStop(
        sessionId: Long?,
        reason: String,
        dateIso: String = DateUtils.todayIso(),
        clientActionId: String = newActionId("safety_stop")
    ): LogActionResult {
        val cleanReason = reason.trim().ifBlank { "Stopped early due to discomfort or safety concern" }
        val result = repository.runInTransaction {
            if (dao.getQuickLogEventByClientActionId(clientActionId) != null) {
                return@runInTransaction LogActionResult(true, "Safety stop already recorded.", deduplicated = true)
            }
            val now = System.currentTimeMillis()
            val activeDraft = dao.getActiveDraftSessionOnce()
            if (activeDraft != null && (sessionId == null || activeDraft.id == sessionId)) {
                dao.updateSession(
                    activeDraft.copy(
                        pausedAtMs = activeDraft.pausedAtMs ?: now,
                        restTimerEndAtMs = null
                    )
                )
            }
            val logId = dao.insertWorkoutLifecycleLog(
                WorkoutLifecycleLogEntity(
                    sessionId = sessionId ?: activeDraft?.id,
                    localDate = dateIso,
                    phase = "TRAIN",
                    status = "STOPPED_SAFETY",
                    stopReason = cleanReason,
                    xpAwarded = 0
                )
            )
            // Protect daily streak / recovery habit without awarding pain-override XP
            val existingRecovery = dao.getRecoveryLogsOnce().firstOrNull { it.localDate == dateIso }
            dao.upsertRecoveryLog(
                (existingRecovery ?: RecoveryLogEntity(localDate = dateIso, energyRating = 3, sorenessRating = 3, stressRating = 3))
                    .copy(
                        isPlannedOrMedicalRest = true,
                        readinessNote = "Safety-protected stop logged ($dateIso)",
                        updatedAt = now
                    )
            )
            val eventId = dao.insertQuickLogEventIgnore(
                QuickLogEventEntity(
                    clientActionId = clientActionId,
                    actionType = TYPE_SAFETY_STOP,
                    targetIdsCsv = logId.toString(),
                    summary = "Safety stop recorded (streak protected)"
                )
            )
            LogActionResult(
                success = true,
                message = "Workout paused safely — streak & missions protected.",
                eventId = eventId,
                undoAvailable = false
            )
        }
        BeastNotificationHelper.cancelOngoingWorkoutNotification(context)
        syncSurfaces("Session paused safely")
        return result
    }

    /** Universal undo for the most recent undoable Quick Log event of any supported type. */
    suspend fun undoLatestQuickLog(): LogActionResult {
        val latest = dao.getLatestUndoableQuickLogEvent()
            ?: return LogActionResult(false, "Nothing recent to undo")
        // Phase 5.8F Safety Guard: Undo MUST NEVER bypass active safety stops or discomfort restrictions.
        if (latest.actionType == TYPE_SAFETY_STOP || latest.actionType == TYPE_DISCOMFORT_RESTRICTION) {
            return LogActionResult(
                success = false,
                message = "Safety stops and active discomfort restrictions cannot be cleared via Undo. Review them explicitly in Guardian Safety Centre.",
                undoAvailable = false
            )
        }
        return when (latest.actionType) {
            TYPE_HYDRATION -> undoLastHydration()
            TYPE_FOOD -> undoLastFoodBatch()
            TYPE_WORKOUT_SET -> undoLastActiveSet(latest.targetIdsCsv.toLongOrNull() ?: -1L)
            TYPE_SUPPLEMENT -> undoLastSupplement()
            TYPE_HABIT -> undoLastHabit()
            TYPE_SLEEP, TYPE_RECOVERY -> undoLastSleepOrRecovery(latest)
            else -> {
                val result = repository.runInTransaction {
                    val ids = parseIds(latest.targetIdsCsv)
                    when (latest.actionType) {
                        TYPE_EXPENSE -> if (ids.isNotEmpty()) dao.deleteExpensesByIds(ids)
                        TYPE_CARDIO -> if (ids.isNotEmpty()) dao.deleteCardioSessionsByIds(ids)
                        TYPE_BODY -> if (ids.isNotEmpty()) dao.deleteBodyMeasurementsByIds(ids)
                        TYPE_INBODY -> {
                            val inbodyId = ids.getOrNull(0)
                            if (inbodyId != null) {
                                dao.getInBodyReportById(inbodyId)?.photoPath?.let { path ->
                                    runCatching { java.io.File(path).delete() }
                                }
                                dao.deleteInBodyReportsByIds(listOf(inbodyId))
                            }
                            val syncedMeasId = ids.getOrNull(1)
                            if (syncedMeasId != null) {
                                dao.deleteBodyMeasurementsByIds(listOf(syncedMeasId))
                            }
                        }
                        TYPE_JOURNAL -> if (ids.isNotEmpty()) dao.deleteJournalEntriesByIds(ids)
                    }
                    dao.markQuickLogEventUndone(latest.id)
                    LogActionResult(true, "Undid ${latest.summary}")
                }
                syncSurfaces(result.message)
                result
            }
        }
    }

    // =========================================================================
    // INTERNAL SYNC & DEPENDENT STATE RECONCILIATION HELPERS
    // =========================================================================

    private suspend fun reconcileHydrationDependents(dateIso: String) {
        val totalMl = dao.getWaterLogsOnce().filter { it.localDate == dateIso }.sumOf { it.amountMl }
        val goalMl = dao.getGoalsOnce()?.waterTargetMl ?: 3000
        if (totalMl < goalMl) {
            dao.deleteHabitLog(dateIso, "hydration")
            dao.deleteXpByEventKey("xp_water_$dateIso")
        }
    }

    private suspend fun reconcileNutritionDependents(dateIso: String) {
        val remaining = dao.getFoodLogsOnce().filter { it.localDate == dateIso }
        if (remaining.isEmpty()) {
            dao.deleteHabitLog(dateIso, "calorie_logging")
        }
        val goals = dao.getGoalsOnce()
        val remainingProtein = remaining.sumOf { it.proteinG }
        if (goals != null && remainingProtein < goals.proteinMinG) {
            dao.deleteHabitLog(dateIso, "protein_floor")
            dao.deleteXpByEventKey("xp_protein_$dateIso")
        }
    }

    private fun splitDatePayload(raw: String): Pair<String, String> {
        val idx = raw.indexOf('|')
        return if (idx == 10 && raw[4] == '-') {
            raw.substring(0, 10) to raw.substring(11)
        } else {
            DateUtils.todayIso() to raw
        }
    }

    private suspend fun buildWorkoutStatusLine(draft: WorkoutSessionEntity): String {
        val sets = dao.getSetsForSessionOnce(draft.id)
        val completed = sets.count { it.isCompleted }
        val current = getCurrentActiveSet()?.second
        val cfg = WidgetPreferencesStore.loadConfig(context)
        val ex = current?.let { c -> dao.getExercisesOnce().firstOrNull { it.id == c.exerciseId } }
        val restRemaining = draft.restTimerEndAtMs?.let { ((it - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L) } ?: 0L
        return buildString {
            if (draft.pausedAtMs != null) append("PAUSED · ")
            if (current != null) {
                val formatted = BeastWidgetSnapshotLoader.formatSetSummary(current, cfg.weightUnit, ex)
                append("${current.exerciseName} S${current.setNumber} ($formatted)")
            } else {
                append("All sets complete ($completed/${sets.size})")
            }
            if (restRemaining > 0L) append(" · Rest ${restRemaining}s")
        }
    }

    private fun syncSurfaces(feedback: String) {
        WidgetPreferencesStore.setLastFeedback(context, feedback)
        BeastWidgetUpdater.refreshAllAsync(context)
    }

    private fun parseIds(csv: String): List<Long> =
        csv.split(",").mapNotNull { it.trim().toLongOrNull() }
}
