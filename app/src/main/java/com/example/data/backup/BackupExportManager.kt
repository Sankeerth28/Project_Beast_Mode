package com.example.data.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import androidx.room.withTransaction
import com.example.core.DateUtils
import com.example.data.db.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min

/**
 * Local-first complete JSON backup/restore (all user tables + duplicate prevention + corruption checks),
 * complete ZIP archive export (JSON + CSVs + ICS + private progress photos),
 * Storage Access Framework (SAF) stream writing, CSV/ICS export, and private compressed photo storage.
 */
object BackupExportManager {

    const val BACKUP_SCHEMA_VERSION = 9

    data class ValidationResult(val isValid: Boolean, val schemaVersion: Int, val errorMessage: String? = null)
    data class RestoreResult(val success: Boolean, val summary: String, val importedCount: Int = 0, val skippedDuplicates: Int = 0)

    suspend fun containsSensitiveWomensHealthData(dao: BeastDao): Boolean {
        val prefs = dao.getWomensWellnessPreferencesOnce()
        return (prefs?.moduleEnabled == true) ||
            dao.getMenstrualCyclesOnce().isNotEmpty() ||
            dao.getWellnessSymptomLogsOnce().isNotEmpty()
    }

    /** Pure validation helper (also directly unit-testable on JVM). */
    fun validateBackupJson(jsonText: String): ValidationResult {
        if (jsonText.isBlank()) {
            return ValidationResult(false, -1, "Backup file is empty.")
        }
        return try {
            val root = JSONObject(jsonText)
            if (root.optString("app") != "PROJECT_BEAST_MODE") {
                return ValidationResult(false, -1, "Invalid backup file: missing PROJECT_BEAST_MODE signature.")
            }
            val version = root.optInt("schemaVersion", -1)
            if (version <= 0 || version > BACKUP_SCHEMA_VERSION) {
                return ValidationResult(false, version, "Unsupported backup schema version ($version). Supported: 1..$BACKUP_SCHEMA_VERSION.")
            }
            ValidationResult(true, version)
        } catch (e: Exception) {
            ValidationResult(false, -1, "Corrupted JSON backup: ${e.localizedMessage ?: "Parse error"}")
        }
    }

    /** Exports user tables cleanly to a self-contained versioned JSON backup (excludes sensitive women's health by default). */
    suspend fun exportFullBackupJson(
        dao: BeastDao,
        includeSensitiveWomensHealth: Boolean = false
    ): String {
        val root = JSONObject()
        root.put("app", "PROJECT_BEAST_MODE")
        root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("exportedLocalDate", DateUtils.todayIso())
        root.put("includesSensitiveWomensHealth", includeSensitiveWomensHealth)

        dao.getProfileOnce()?.let { p ->
            root.put("profile", JSONObject().apply {
                put("name", p.name); put("age", p.age); put("sex", p.sex)
                put("heightCm", p.heightCm); put("city", p.city); put("country", p.country)
                put("currency", p.currency); put("timezone", p.timezone)
                put("experienceMonths", p.experienceMonths)
                put("trainingDaysPerWeek", p.trainingDaysPerWeek)
                put("preferredWorkoutTime", p.preferredWorkoutTime)
                put("officeDepartureTime", p.officeDepartureTime)
                put("officeReturnTime", p.officeReturnTime)
                put("commuteMinutes", p.commuteMinutes); put("gymTravelMinutes", p.gymTravelMinutes)
                put("livesWithFamily", p.livesWithFamily); put("dietaryPreference", p.dietaryPreference)
                put("medicalConditions", p.medicalConditions); put("injuries", p.injuries); put("allergies", p.allergies)
                put("totalAvailableMonthlyInr", p.totalAvailableMonthlyInr)
                put("essentialExpensesMonthlyInr", p.essentialExpensesMonthlyInr)
                put("monthlyFitnessBudgetInr", p.monthlyFitnessBudgetInr)
                put("onboardingCompleted", p.onboardingCompleted)
                put("transformationStartDate", p.transformationStartDate)
            })
        }

        dao.getGoalsOnce()?.let { g ->
            root.put("goals", JSONObject().apply {
                put("baselineWeightKg", g.baselineWeightKg); put("targetWeightKg", g.targetWeightKg)
                put("targetBodyFatPct", g.targetBodyFatPct); put("milestoneWeightsCsv", g.milestoneWeightsCsv)
                put("dailyCalories", g.dailyCalories); put("proteinMinG", g.proteinMinG)
                put("proteinTargetG", g.proteinTargetG); put("proteinHighG", g.proteinHighG)
                put("carbsG", g.carbsG); put("fatG", g.fatG); put("fibreG", g.fibreG)
                put("waterTargetMl", g.waterTargetMl); put("stepsTarget", g.stepsTarget)
                put("sleepHoursTarget", g.sleepHoursTarget); put("weeklyLossTargetKg", g.weeklyLossTargetKg)
                put("weeklyLiftingDaysTarget", g.weeklyLiftingDaysTarget)
                put("activeProgramId", g.activeProgramId); put("preferredWorkoutMode", g.preferredWorkoutMode)
                put("firstTwoWeeksRampUp", g.firstTwoWeeksRampUp)
            })
        }

        dao.getSettingsOnce()?.let { st ->
            root.put("settings", JSONObject().apply {
                put("darkTheme", st.darkTheme)
                put("aiCoachEnabled", st.aiCoachEnabled)
                put("aiConsentGranted", st.aiConsentGranted)
                put("aiShareSummaryLogs", st.aiShareSummaryLogs)
                put("gamificationEnabled", st.gamificationEnabled)
                put("hiddenDashboardCardsCsv", st.hiddenDashboardCardsCsv)
                put("dashboardCardOrderCsv", st.dashboardCardOrderCsv)
                put("remindersEnabled", st.remindersEnabled)
                put("aiDailyCap", st.aiDailyCap)
                put("healthConnectEnabled", st.healthConnectEnabled)
                put("selectedThemeId", st.selectedThemeId)
                put("motivationStyle", st.motivationStyle)
                put("dailySplashEnabled", st.dailySplashEnabled)
                put("reducedMotion", st.reducedMotion)
                put("rankUpSoundEnabled", st.rankUpSoundEnabled)
                put("rankUpHapticsEnabled", st.rankUpHapticsEnabled)
                put("biometricLockEnabled", st.biometricLockEnabled)
                put("privacyHideWeight", st.privacyHideWeight)
                put("privacyHideNutrition", st.privacyHideNutrition)
                put("privacyHideFinance", st.privacyHideFinance)
                put("privacyHidePhotos", st.privacyHidePhotos)
                put("privacyHideJournal", st.privacyHideJournal)
                put("widgetPrivacyHideWeight", st.widgetPrivacyHideWeight)
                put("widgetPrivacyHideNutrition", st.widgetPrivacyHideNutrition)
                put("widgetPrivacyHideFinance", st.widgetPrivacyHideFinance)
                put("quietHoursStartHour", st.quietHoursStartHour)
                put("quietHoursEndHour", st.quietHoursEndHour)
                put("maxDailyNotifications", st.maxDailyNotifications)
                put("notificationSoundEnabled", st.notificationSoundEnabled)
                put("notificationVibrateEnabled", st.notificationVibrateEnabled)
                put("comebackThresholdDays", st.comebackThresholdDays)
                put("aiMealPhotoEnabled", st.aiMealPhotoEnabled)
                put("aiMealPhotoConsent", st.aiMealPhotoConsent)
                put("customRankThresholdsCsv", st.customRankThresholdsCsv)
                put("selectedEmblemStyle", st.selectedEmblemStyle)
                put("selectedTitleOverride", st.selectedTitleOverride)
                put("widgetThemeId", st.widgetThemeId)
                put("cultLocationReminderEnabled", st.cultLocationReminderEnabled)
                put("cultLocationRadiusMeters", st.cultLocationRadiusMeters)
                put("widgetPrivacyHideCultValue", st.widgetPrivacyHideCultValue)
                put("lastHealthConnectOriginsCsv", st.lastHealthConnectOriginsCsv)
                put("aiInBodyEnabled", st.aiInBodyEnabled)
                put("aiInBodyConsent", st.aiInBodyConsent)
            })
        }

        root.put("measurements", JSONArray().apply {
            dao.getMeasurementsOnce().forEach { m ->
                put(JSONObject().apply {
                    put("localDate", m.localDate); put("weightKg", m.weightKg); put("bodyFatPct", m.bodyFatPct)
                    put("skeletalMuscleKg", m.skeletalMuscleKg); put("fatMassKg", m.fatMassKg)
                    put("fatFreeMassKg", m.fatFreeMassKg); put("waistCm", m.waistCm); put("hipCm", m.hipCm)
                    put("chestCm", m.chestCm); put("shouldersCm", m.shouldersCm); put("upperArmCm", m.upperArmCm)
                    put("forearmCm", m.forearmCm); put("thighCm", m.thighCm); put("calfCm", m.calfCm)
                    put("visceralFatLevel", m.visceralFatLevel); put("restingHr", m.restingHr)
                    put("systolicBp", m.systolicBp); put("diastolicBp", m.diastolicBp); put("notes", m.notes)
                })
            }
        })

        root.put("inbodyReports", JSONArray().apply {
            dao.getInBodyReportsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("testDate", r.testDate); put("testTime", r.testTime); put("deviceName", r.deviceName)
                    put("isConfirmed", r.isConfirmed); put("weightKg", r.weightKg); put("heightCm", r.heightCm)
                    put("bmi", r.bmi); put("bodyFatPct", r.bodyFatPct); put("fatMassKg", r.fatMassKg)
                    put("skeletalMuscleKg", r.skeletalMuscleKg); put("fatFreeMassKg", r.fatFreeMassKg)
                    put("totalBodyWaterL", r.totalBodyWaterL); put("bodyProteinKg", r.bodyProteinKg)
                    put("mineralsKg", r.mineralsKg); put("bmrKcal", r.bmrKcal)
                    put("recommendedCalories", r.recommendedCalories); put("inBodyScore", r.inBodyScore)
                    put("waistHipRatio", r.waistHipRatio); put("visceralFatLevel", r.visceralFatLevel)
                    put("smi", r.smi); put("obesityDegreePct", r.obesityDegreePct)
                    put("targetWeightKg", r.targetWeightKg); put("suggestedFatReductionKg", r.suggestedFatReductionKg)
                    put("suggestedMuscleAdjustmentKg", r.suggestedMuscleAdjustmentKg)
                    put("segLeanLeftArm", r.segLeanLeftArm); put("segLeanRightArm", r.segLeanRightArm)
                    put("segLeanTrunk", r.segLeanTrunk); put("segLeanLeftLeg", r.segLeanLeftLeg); put("segLeanRightLeg", r.segLeanRightLeg)
                    put("segFatLeftArm", r.segFatLeftArm); put("segFatRightArm", r.segFatRightArm)
                    put("segFatTrunk", r.segFatTrunk); put("segFatLeftLeg", r.segFatLeftLeg); put("segFatRightLeg", r.segFatRightLeg)
                    put("photoPath", r.photoPath)
                    put("notes", r.notes)
                    put("dataSource", r.dataSource)
                    put("reportType", r.reportType)
                    put("originalUnits", r.originalUnits)
                    put("normalizedUnits", r.normalizedUnits)
                    put("fingerprintHash", r.fingerprintHash)
                    put("reportedAge", r.reportedAge)
                    put("icwL", r.icwL)
                    put("ecwL", r.ecwL)
                    put("ecwTbwRatio", r.ecwTbwRatio)
                    put("dryLeanMassKg", r.dryLeanMassKg)
                    put("softLeanMassKg", r.softLeanMassKg)
                    put("bodyCellMassKg", r.bodyCellMassKg)
                    put("boneMineralContentKg", r.boneMineralContentKg)
                    put("wholeBodyPhaseAngleDeg", r.wholeBodyPhaseAngleDeg)
                    put("fmi", r.fmi)
                    put("ffmi", r.ffmi)
                    put("visceralFatAreaCm2", r.visceralFatAreaCm2)
                    put("waistCircumferenceCm", r.waistCircumferenceCm)
                    put("segmentalDetailsJson", r.segmentalDetailsJson)
                    put("historicalSeriesJson", r.historicalSeriesJson)
                    put("provenanceJson", r.provenanceJson)
                    put("aiAssistedFieldsCsv", r.aiAssistedFieldsCsv)
                })
            }
        })

        root.put("progressPhotos", JSONArray().apply {
            dao.getProgressPhotosOnce().forEach { ph ->
                put(JSONObject().apply {
                    put("localDate", ph.localDate); put("pose", ph.pose); put("filePath", ph.filePath)
                    put("weightKg", ph.weightKg); put("waistCm", ph.waistCm); put("notes", ph.notes)
                })
            }
        })

        root.put("customExercises", JSONArray().apply {
            dao.getExercisesOnce().filter { it.isCustom }.forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id); put("name", ex.name); put("primaryMuscle", ex.primaryMuscle)
                    put("secondaryMuscles", ex.secondaryMuscles); put("equipment", ex.equipment)
                    put("loadType", ex.loadType); put("isCompound", ex.isCompound); put("defaultRestSec", ex.defaultRestSec)
                    put("techniqueCues", ex.techniqueCues); put("commonMistakes", ex.commonMistakes)
                    put("safetyNotes", ex.safetyNotes); put("alternatives", ex.alternatives)
                    put("trackingType", ex.trackingType)
                    put("defaultDurationSec", ex.defaultDurationSec)
                    put("isUnilateral", ex.isUnilateral)
                    put("defaultUnitPreference", ex.defaultUnitPreference)
                })
            }
        })

        root.put("foods", JSONArray().apply {
            dao.getFoodsOnce().forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("name", f.name); put("category", f.category)
                    put("isHouseholdStaple", f.isHouseholdStaple); put("availabilityStatus", f.availabilityStatus)
                    put("defaultUnit", f.defaultUnit); put("gramsPerUnit", f.gramsPerUnit)
                    put("isRawRef", f.isRawRef); put("cookedYieldFactor", f.cookedYieldFactor)
                    put("kcalPer100g", f.kcalPer100g); put("proteinPer100g", f.proteinPer100g)
                    put("carbsPer100g", f.carbsPer100g); put("fatPer100g", f.fatPer100g)
                    put("fibrePer100g", f.fibrePer100g); put("pricePerKgInr", f.pricePerKgInr)
                    put("sourceLabel", f.sourceLabel); put("isFavourite", f.isFavourite); put("isCustom", f.isCustom)
                })
            }
        })

        root.put("recipes", JSONArray().apply {
            dao.getRecipesOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("name", r.name); put("servings", r.servings)
                    put("mealCategory", r.mealCategory); put("ingredientsJson", r.ingredientsJson)
                    put("totalKcal", r.totalKcal); put("totalProteinG", r.totalProteinG)
                    put("totalCarbsG", r.totalCarbsG); put("totalFatG", r.totalFatG)
                    put("totalFibreG", r.totalFibreG); put("totalCostInr", r.totalCostInr); put("notes", r.notes)
                })
            }
        })

        root.put("mealTemplates", JSONArray().apply {
            dao.getMealTemplatesOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("name", t.name); put("mealCategory", t.mealCategory)
                    put("dietType", t.dietType); put("prepTimeMin", t.prepTimeMin)
                    put("isHouseholdOnly", t.isHouseholdOnly); put("isNoCook", t.isNoCook)
                    put("isOfficeFriendly", t.isOfficeFriendly); put("itemsJson", t.itemsJson)
                    put("totalKcal", t.totalKcal); put("totalProteinG", t.totalProteinG)
                    put("totalCarbsG", t.totalCarbsG); put("totalFatG", t.totalFatG)
                    put("totalFibreG", t.totalFibreG); put("estExtraCostInr", t.estExtraCostInr); put("notes", t.notes)
                })
            }
        })

        root.put("workoutSessions", JSONArray().apply {
            dao.getSessionsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("originalId", s.id)
                    put("localDate", s.localDate); put("templateId", s.templateId); put("templateTitle", s.templateTitle)
                    put("mode", s.mode); put("startedAtMs", s.startedAtMs); put("finishedAtMs", s.finishedAtMs)
                    put("isCompleted", s.isCompleted); put("isDraft", s.isDraft)
                    put("totalWorkingSets", s.totalWorkingSets); put("totalReps", s.totalReps)
                    put("totalVolumeKg", s.totalVolumeKg); put("notes", s.notes)
                    put("totalPausedMs", s.totalPausedMs)
                })
            }
        })

        root.put("workoutSets", JSONArray().apply {
            dao.getAllSetsOnce().forEach { ws ->
                put(JSONObject().apply {
                    put("originalId", ws.id)
                    put("sessionId", ws.sessionId); put("exerciseId", ws.exerciseId)
                    put("exerciseName", ws.exerciseName); put("primaryMuscle", ws.primaryMuscle)
                    put("loadType", ws.loadType); put("exerciseOrder", ws.exerciseOrder)
                    put("setNumber", ws.setNumber); put("isWarmup", ws.isWarmup)
                    put("targetRepMin", ws.targetRepMin); put("targetRepMax", ws.targetRepMax)
                    put("weightKg", ws.weightKg); put("reps", ws.reps); put("rir", ws.rir)
                    put("isCompleted", ws.isCompleted); put("isPr", ws.isPr); put("notes", ws.notes)
                    put("timestamp", ws.timestamp)
                    put("trackingType", ws.trackingType)
                    put("durationSec", ws.durationSec)
                    put("targetDurationSec", ws.targetDurationSec)
                    put("targetDistanceMeters", ws.targetDistanceMeters)
                    put("side", ws.side)
                    put("leftReps", ws.leftReps)
                    put("rightReps", ws.rightReps)
                    put("leftDurationSec", ws.leftDurationSec)
                    put("rightDurationSec", ws.rightDurationSec)
                    put("distanceMeters", ws.distanceMeters)
                    put("speedKmh", ws.speedKmh)
                    put("inclinePct", ws.inclinePct)
                    put("paceSecPerKm", ws.paceSecPerKm)
                    put("resistanceLevel", ws.resistanceLevel)
                    put("bandColorOrTension", ws.bandColorOrTension)
                    put("assistanceKg", ws.assistanceKg)
                    put("rounds", ws.rounds)
                    put("workSec", ws.workSec)
                    put("restSecInterval", ws.restSecInterval)
                    put("breathingCycles", ws.breathingCycles)
                    put("metricsJson", ws.metricsJson)
                })
            }
        })

        root.put("personalRecords", JSONArray().apply {
            dao.getPersonalRecordsOnce().forEach { pr ->
                put(JSONObject().apply {
                    put("exerciseId", pr.exerciseId); put("exerciseName", pr.exerciseName)
                    put("loadType", pr.loadType); put("recordType", pr.recordType)
                    put("value", pr.value); put("weightKg", pr.weightKg); put("reps", pr.reps)
                    put("localDate", pr.localDate); put("sessionId", pr.sessionId)
                    put("unit", pr.unit)
                    put("secondaryValue", pr.secondaryValue)
                    put("summaryLabel", pr.summaryLabel)
                })
            }
        })

        root.put("cardioSessions", JSONArray().apply {
            dao.getCardioSessionsOnce().forEach { c ->
                put(JSONObject().apply {
                    put("localDate", c.localDate); put("activityType", c.activityType)
                    put("durationMin", c.durationMin); put("distanceKm", c.distanceKm)
                    put("intensity", c.intensity); put("avgHr", c.avgHr); put("notes", c.notes)
                })
            }
        })

        root.put("foodLogs", JSONArray().apply {
            dao.getFoodLogsOnce().forEach { f ->
                put(JSONObject().apply {
                    put("localDate", f.localDate); put("mealCategory", f.mealCategory); put("foodId", f.foodId)
                    put("foodName", f.foodName); put("quantityAmount", f.quantityAmount); put("unitLabel", f.unitLabel)
                    put("gramsEquivalent", f.gramsEquivalent); put("isRawEntry", f.isRawEntry)
                    put("kcal", f.kcal); put("proteinG", f.proteinG); put("carbsG", f.carbsG)
                    put("fatG", f.fatG); put("fibreG", f.fibreG); put("costInr", f.costInr)
                    put("isHousehold", f.isHousehold); put("notes", f.notes); put("timestamp", f.timestamp)
                })
            }
        })

        root.put("waterLogs", JSONArray().apply {
            dao.getWaterLogsOnce().forEach { w ->
                put(JSONObject().apply {
                    put("localDate", w.localDate); put("amountMl", w.amountMl); put("timestamp", w.timestamp)
                })
            }
        })

        root.put("sleepLogs", JSONArray().apply {
            dao.getSleepLogsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("localDate", s.localDate); put("bedTime", s.bedTime); put("wakeTime", s.wakeTime)
                    put("durationHours", s.durationHours); put("qualityRating", s.qualityRating); put("notes", s.notes)
                })
            }
        })

        root.put("stepLogs", JSONArray().apply {
            dao.getStepLogsOnce().forEach { s ->
                put(JSONObject().apply { put("localDate", s.localDate); put("steps", s.steps); put("notes", s.notes) })
            }
        })

        root.put("recoveryLogs", JSONArray().apply {
            dao.getRecoveryLogsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("localDate", r.localDate); put("energyRating", r.energyRating)
                    put("sorenessRating", r.sorenessRating); put("stressRating", r.stressRating)
                    put("readinessNote", r.readinessNote); put("restingHr", r.restingHr)
                    put("isPlannedOrMedicalRest", r.isPlannedOrMedicalRest)
                })
            }
        })

        root.put("habitLogs", JSONArray().apply {
            dao.getHabitLogsOnce().forEach { h ->
                put(JSONObject().apply {
                    put("localDate", h.localDate); put("habitKey", h.habitKey)
                    put("isCompleted", h.isCompleted); put("reflection", h.reflection)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            dao.getExpensesOnce().forEach { e ->
                put(JSONObject().apply {
                    put("localDate", e.localDate); put("item", e.item); put("category", e.category)
                    put("quantity", e.quantity); put("amountInr", e.amountInr)
                    put("isRecurring", e.isRecurring); put("payerType", e.payerType)
                    put("notes", e.notes); put("timestamp", e.timestamp)
                })
            }
        })

        root.put("budgets", JSONArray().apply {
            dao.getBudgetsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("monthKey", b.monthKey); put("monthlyFitnessBudgetInr", b.monthlyFitnessBudgetInr)
                    put("totalAvailableInr", b.totalAvailableInr); put("essentialExpensesInr", b.essentialExpensesInr)
                    put("notes", b.notes)
                })
            }
        })

        root.put("groceryItems", JSONArray().apply {
            dao.getGroceryItemsOnce().forEach { g ->
                put(JSONObject().apply {
                    put("name", g.name); put("category", g.category); put("quantityText", g.quantityText)
                    put("estimatedCostInr", g.estimatedCostInr); put("availability", g.availability)
                    put("inStock", g.inStock); put("onShoppingList", g.onShoppingList)
                })
            }
        })

        root.put("kitchenAppliances", JSONArray().apply {
            dao.getKitchenAppliancesOnce().forEach { k ->
                put(JSONObject().apply { put("name", k.name); put("isOwned", k.isOwned); put("usageTip", k.usageTip) })
            }
        })

        root.put("supplements", JSONArray().apply {
            dao.getSupplementsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("name", s.name); put("doseText", s.doseText); put("purchaseDate", s.purchaseDate)
                    put("priceInr", s.priceInr); put("totalServings", s.totalServings)
                    put("remainingServings", s.remainingServings); put("evidenceTier", s.evidenceTier)
                    put("isActive", s.isActive); put("notes", s.notes)
                })
            }
        })

        root.put("supplementLogs", JSONArray().apply {
            dao.getSupplementLogsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("localDate", s.localDate); put("supplementId", s.supplementId)
                    put("supplementName", s.supplementName); put("taken", s.taken); put("timestamp", s.timestamp)
                })
            }
        })

        root.put("challenges", JSONArray().apply {
            dao.getChallengesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("key", c.key); put("title", c.title); put("description", c.description)
                    put("durationDays", c.durationDays); put("startDate", c.startDate)
                    put("completedDays", c.completedDays); put("isActive", c.isActive); put("isCompleted", c.isCompleted)
                })
            }
        })

        root.put("achievements", JSONArray().apply {
            dao.getAchievementsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("key", a.key); put("title", a.title); put("description", a.description)
                    put("xpReward", a.xpReward); put("isUnlocked", a.isUnlocked); put("unlockedDate", a.unlockedDate)
                    put("rarity", a.rarity); put("category", a.category)
                })
            }
        })

        root.put("xpTransactions", JSONArray().apply {
            dao.getXpTransactionsOnce().forEach { x ->
                put(JSONObject().apply {
                    put("eventKey", x.eventKey); put("localDate", x.localDate)
                    put("category", x.category); put("xpAmount", x.xpAmount); put("description", x.description)
                })
            }
        })

        root.put("weeklyReviews", JSONArray().apply {
            dao.getWeeklyReviewsOnce().forEach { w ->
                put(JSONObject().apply {
                    put("weekStartDate", w.weekStartDate); put("weekEndDate", w.weekEndDate)
                    put("avgWeightKg", w.avgWeightKg); put("prevAvgWeightKg", w.prevAvgWeightKg)
                    put("workoutsCompleted", w.workoutsCompleted); put("workoutsTarget", w.workoutsTarget)
                    put("avgCalories", w.avgCalories); put("avgProteinG", w.avgProteinG)
                    put("avgSleepHours", w.avgSleepHours); put("avgSteps", w.avgSteps)
                    put("disciplineScore", w.disciplineScore); put("totalSpentInr", w.totalSpentInr)
                    put("wentWell", w.wentWell); put("bottleneck", w.bottleneck)
                    put("prioritiesText", w.prioritiesText); put("suggestionsJson", w.suggestionsJson)
                    put("decisionStatus", w.decisionStatus)
                })
            }
        })

        root.put("scheduleBlocks", JSONArray().apply {
            dao.getScheduleBlocksOnce().forEach { b ->
                put(JSONObject().apply {
                    put("timeLabel", b.timeLabel); put("title", b.title); put("category", b.category)
                    put("durationMin", b.durationMin); put("reminderEnabled", b.reminderEnabled)
                    put("notes", b.notes); put("sortOrder", b.sortOrder)
                })
            }
        })

        root.put("reminderConfigs", JSONArray().apply {
            dao.getReminderConfigsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("key", r.key); put("title", r.title); put("message", r.message)
                    put("hourOfDay", r.hourOfDay); put("minute", r.minute); put("frequency", r.frequency)
                    put("dayOfWeekOrMonth", r.dayOfWeekOrMonth); put("enabled", r.enabled)
                })
            }
        })

        root.put("actionPlanTasks", JSONArray().apply {
            dao.getActionPlanTasksOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("phaseKey", t.phaseKey); put("title", t.title)
                    put("detail", t.detail); put("isCompleted", t.isCompleted); put("sortOrder", t.sortOrder)
                })
            }
        })

        root.put("roadmapMilestones", JSONArray().apply {
            dao.getRoadmapMilestonesOnce().forEach { m ->
                put(JSONObject().apply {
                    put("key", m.key); put("timeframeLabel", m.timeframeLabel); put("phaseName", m.phaseName)
                    put("title", m.title); put("targetWeightKg", m.targetWeightKg); put("focusSummary", m.focusSummary)
                    put("isCompleted", m.isCompleted); put("completedDate", m.completedDate); put("sortOrder", m.sortOrder)
                })
            }
        })

        root.put("dailyMissionOverrides", JSONArray().apply {
            dao.getMissionOverridesOnce().forEach { m ->
                put(JSONObject().apply {
                    put("localDate", m.localDate); put("missionKey", m.missionKey); put("category", m.category)
                    put("status", m.status); put("customTitle", m.customTitle); put("customXp", m.customXp)
                    put("rescheduledToDate", m.rescheduledToDate)
                })
            }
        })

        root.put("visionBoardItems", JSONArray().apply {
            dao.getVisionBoardItemsOnce().forEach { v ->
                put(JSONObject().apply {
                    put("itemType", v.itemType); put("title", v.title); put("body", v.body)
                    put("imagePath", v.imagePath); put("targetUnlockDay", v.targetUnlockDay)
                    put("isPinned", v.isPinned); put("createdAt", v.createdAt)
                })
            }
        })

        root.put("journalEntries", JSONArray().apply {
            dao.getJournalEntriesOnce().forEach { j ->
                put(JSONObject().apply {
                    put("localDate", j.localDate); put("entryType", j.entryType)
                    put("wentWell", j.wentWell); put("challengedMe", j.challengedMe)
                    put("learned", j.learned); put("improveTomorrow", j.improveTomorrow)
                    put("mood", j.mood); put("energy", j.energy); put("motivation", j.motivation)
                    put("stress", j.stress); put("freeNotes", j.freeNotes); put("createdAt", j.createdAt)
                })
            }
        })

        root.put("comebackEvents", JSONArray().apply {
            dao.getComebackEventsOnce().forEach { c ->
                put(JSONObject().apply {
                    put("triggeredDate", c.triggeredDate); put("missedDays", c.missedDays)
                    put("chosenMode", c.chosenMode); put("completedDate", c.completedDate)
                    put("xpAwarded", c.xpAwarded); put("notes", c.notes)
                })
            }
        })

        dao.getCultMembershipOnce()?.let { cm ->
            root.put("cultMembership", JSONObject().apply {
                put("membershipType", cm.membershipType)
                put("purchaseDate", cm.purchaseDate)
                put("activationDate", cm.activationDate)
                put("expiryDate", cm.expiryDate)
                put("purchasePriceInr", cm.purchasePriceInr)
                put("freezeDaysTotal", cm.freezeDaysTotal)
                put("extensionDaysTotal", cm.extensionDaysTotal)
                put("freezePeriodsJson", cm.freezePeriodsJson)
                put("extensionPeriodsJson", cm.extensionPeriodsJson)
                put("renewalEstimateInr", cm.renewalEstimateInr)
                put("plannedWeeklyVisits", cm.plannedWeeklyVisits)
                put("preferredGymName", cm.preferredGymName)
                put("preferredGymAddress", cm.preferredGymAddress)
                put("preferredGymLat", cm.preferredGymLat)
                put("preferredGymLng", cm.preferredGymLng)
                put("alternateGymsCsv", cm.alternateGymsCsv)
                put("renewalRemindersCsv", cm.renewalRemindersCsv)
                put("linkedExpenseId", cm.linkedExpenseId)
                put("notes", cm.notes)
            })
        }

        root.put("gymAttendance", JSONArray().apply {
            dao.getGymAttendanceOnce().forEach { a ->
                put(JSONObject().apply {
                    put("localDate", a.localDate); put("checkInTime", a.checkInTime)
                    put("checkOutTime", a.checkOutTime); put("durationMin", a.durationMin)
                    put("gymLocation", a.gymLocation); put("visitType", a.visitType)
                    put("linkedSessionId", a.linkedSessionId); put("sourceLabel", a.sourceLabel)
                    put("notes", a.notes); put("createdAt", a.createdAt)
                })
            }
        })

        root.put("cultClassPlans", JSONArray().apply {
            dao.getCultClassPlansOnce().forEach { cl ->
                put(JSONObject().apply {
                    put("localDate", cl.localDate); put("startTime", cl.startTime)
                    put("durationMin", cl.durationMin); put("activityType", cl.activityType)
                    put("className", cl.className); put("gymLocation", cl.gymLocation)
                    put("instructor", cl.instructor); put("bookingStatus", cl.bookingStatus)
                    put("attendanceStatus", cl.attendanceStatus); put("recoveryNote", cl.recoveryNote)
                    put("reminderEnabled", cl.reminderEnabled); put("sourceLabel", cl.sourceLabel)
                    put("createdAt", cl.createdAt)
                })
            }
        })

        root.put("gymEquipmentProfiles", JSONArray().apply {
            dao.getGymEquipmentProfilesOnce().forEach { eq ->
                put(JSONObject().apply {
                    put("gymName", eq.gymName); put("isPreferred", eq.isPreferred)
                    put("equipmentCsv", eq.equipmentCsv); put("busyEquipmentCsv", eq.busyEquipmentCsv)
                    put("notes", eq.notes)
                })
            }
        })

        root.put("gymBagItems", JSONArray().apply {
            dao.getGymBagItemsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("label", b.label); put("isChecked", b.isChecked)
                    put("isDefault", b.isDefault); put("sortOrder", b.sortOrder)
                })
            }
        })

        root.put("trainerFeedback", JSONArray().apply {
            dao.getTrainerFeedbackOnce().forEach { tf ->
                put(JSONObject().apply {
                    put("localDate", tf.localDate); put("trainerName", tf.trainerName)
                    put("exerciseId", tf.exerciseId); put("exerciseName", tf.exerciseName)
                    put("sessionId", tf.sessionId); put("feedbackSummary", tf.feedbackSummary)
                    put("formCorrections", tf.formCorrections); put("techniqueReminders", tf.techniqueReminders)
                    put("suggestedAlternative", tf.suggestedAlternative); put("personalNotes", tf.personalNotes)
                    put("createdAt", tf.createdAt)
                })
            }
        })

        // Phase 5.5 — Universal Personalization & Target History
        dao.getPersonalizationProfileOnce()?.let { pp ->
            root.put("personalizationProfile", JSONObject().apply {
                put("preferredName", pp.preferredName)
                put("dateOfBirthIso", pp.dateOfBirthIso)
                put("genderIdentity", pp.genderIdentity)
                put("physiologicalSexForEquations", pp.physiologicalSexForEquations)
                put("unitSystem", pp.unitSystem)
                put("primaryGoal", pp.primaryGoal)
                put("secondaryGoalsCsv", pp.secondaryGoalsCsv)
                put("experienceLevel", pp.experienceLevel)
                put("availableTrainingDays", pp.availableTrainingDays)
                put("sessionDurationMin", pp.sessionDurationMin)
                put("trainingLocation", pp.trainingLocation)
                put("availableEquipmentCsv", pp.availableEquipmentCsv)
                put("preferredExercisesCsv", pp.preferredExercisesCsv)
                put("musclePrioritiesCsv", pp.musclePrioritiesCsv)
                put("injuriesRestrictionsCsv", pp.injuriesRestrictionsCsv)
                put("occupationActivityLevel", pp.occupationActivityLevel)
                put("mealPrepMinutes", pp.mealPrepMinutes)
                put("allergiesCsv", pp.allergiesCsv)
                put("householdFoodsCsv", pp.householdFoodsCsv)
                put("mealFrequency", pp.mealFrequency)
                put("regionalCuisine", pp.regionalCuisine)
                put("monthlyFoodBudgetInr", pp.monthlyFoodBudgetInr)
                put("monthlySupplementBudgetInr", pp.monthlySupplementBudgetInr)
                put("transformationPath", pp.transformationPath)
                put("characterAppearanceStyle", pp.characterAppearanceStyle)
                put("usesManualMacroOverrides", pp.usesManualMacroOverrides)
                put("safetyFlagsCsv", pp.safetyFlagsCsv)
                put("profileCompleted", pp.profileCompleted)
            })
        }

        root.put("nutritionTargetHistory", JSONArray().apply {
            dao.getNutritionTargetHistoryOnce().forEach { h ->
                put(JSONObject().apply {
                    put("effectiveDateIso", h.effectiveDateIso)
                    put("calories", h.calories)
                    put("proteinMinG", h.proteinMinG)
                    put("proteinTargetG", h.proteinTargetG)
                    put("proteinHighG", h.proteinHighG)
                    put("carbsG", h.carbsG)
                    put("fatG", h.fatG)
                    put("fibreG", h.fibreG)
                    put("waterMl", h.waterMl)
                    put("source", h.source)
                    put("methodologySummary", h.methodologySummary)
                    put("createdAt", h.createdAt)
                })
            }
        })

        // Phase 6 tables (saved meal combos & locally scanned packaged food barcodes;
        // transient quick_log_events undo ledger is intentionally excluded from portable backups).
        root.put("savedMealCombos", JSONArray().apply {
            dao.getSavedMealCombosOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("mealCategory", c.mealCategory)
                    put("itemsJson", c.itemsJson)
                    put("totalKcal", c.totalKcal)
                    put("totalProteinG", c.totalProteinG)
                    put("totalCarbsG", c.totalCarbsG)
                    put("totalFatG", c.totalFatG)
                    put("totalFibreG", c.totalFibreG)
                    put("useCount", c.useCount)
                    put("isFavourite", c.isFavourite)
                    put("lastUsedAt", c.lastUsedAt)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("packagedFoodBarcodes", JSONArray().apply {
            dao.getPackagedFoodBarcodesOnce().forEach { b ->
                put(JSONObject().apply {
                    put("barcode", b.barcode)
                    put("productName", b.productName)
                    put("brand", b.brand)
                    put("servingSizeG", b.servingSizeG)
                    put("kcalPer100g", b.kcalPer100g)
                    put("proteinPer100g", b.proteinPer100g)
                    put("carbsPer100g", b.carbsPer100g)
                    put("fatPer100g", b.fatPer100g)
                    put("fibrePer100g", b.fibrePer100g)
                    put("ingredientsText", b.ingredientsText)
                    put("sourceLabel", b.sourceLabel)
                    put("updatedAt", b.updatedAt)
                })
            }
        })

        // Phase 5.8F tables (Room v7 — Body Discomfort Reports, Readiness Check-ins, Workout Lifecycle Logs)
        root.put("bodyDiscomfortReports", JSONArray().apply {
            dao.getBodyDiscomfortReportsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("localDate", r.localDate)
                    put("bodyRegion", r.bodyRegion)
                    put("side", r.side)
                    put("reportKind", r.reportKind)
                    put("severity", r.severity)
                    put("onset", r.onset)
                    put("durationLabel", r.durationLabel)
                    put("triggeringMovement", r.triggeringMovement)
                    put("hasSwelling", r.hasSwelling)
                    put("notes", r.notes)
                    put("isClinicianRestriction", r.isClinicianRestriction)
                    put("isActive", r.isActive)
                    put("timestamp", r.timestamp)
                })
            }
        })

        root.put("workoutReadinessCheckins", JSONArray().apply {
            dao.getWorkoutReadinessCheckinsOnce().forEach { c ->
                put(JSONObject().apply {
                    put("sessionId", c.sessionId)
                    put("localDate", c.localDate)
                    put("sleepHours", c.sleepHours)
                    put("sleepDataSource", c.sleepDataSource)
                    put("energyRating", c.energyRating)
                    put("sorenessRating", c.sorenessRating)
                    put("fatigueRating", c.fatigueRating)
                    put("jointDiscomfortPresent", c.jointDiscomfortPresent)
                    put("availableMinutes", c.availableMinutes)
                    put("redFlagsCsv", c.redFlagsCsv)
                    put("affectedRegionsCsv", c.affectedRegionsCsv)
                    put("guardianDecisionState", c.guardianDecisionState)
                    put("notes", c.notes)
                    put("timestamp", c.timestamp)
                })
            }
        })

        root.put("workoutLifecycleLogs", JSONArray().apply {
            dao.getWorkoutLifecycleLogsOnce().forEach { l ->
                put(JSONObject().apply {
                    put("sessionId", l.sessionId)
                    put("localDate", l.localDate)
                    put("phase", l.phase)
                    put("status", l.status)
                    put("durationSec", l.durationSec)
                    put("completedItemsCsv", l.completedItemsCsv)
                    put("stopReason", l.stopReason)
                    put("xpAwarded", l.xpAwarded)
                    put("timestamp", l.timestamp)
                })
            }
        })

        // Phase 7 — Ascension 4.0 Living 3D Character Loadout, Cosmetics, Skill Tree, Quests, Campaigns & Automation (Schema v8)
        dao.getCharacterLoadoutOnce()?.let { c ->
            root.put("characterEquipmentLoadout", JSONObject().apply {
                put("armorFinishId", c.armorFinishId)
                put("crownStyleId", c.crownStyleId)
                put("capeStyleId", c.capeStyleId)
                put("auraColorId", c.auraColorId)
                put("pedestalStyleId", c.pedestalStyleId)
                put("idlePoseId", c.idlePoseId)
                put("renderModePreference", c.renderModePreference)
                put("hideVirtualAttributes", c.hideVirtualAttributes)
                put("compactDashboardMode", c.compactDashboardMode)
                put("updatedAt", c.updatedAt)
            })
        }

        root.put("unlockedCosmetics", JSONArray().apply {
            dao.getUnlockedCosmeticsOnce().forEach { u ->
                put(JSONObject().apply {
                    put("cosmeticId", u.cosmeticId)
                    put("slotType", u.slotType)
                    put("displayName", u.displayName)
                    put("unlockSource", u.unlockSource)
                    put("unlockedAt", u.unlockedAt)
                })
            }
        })

        root.put("skillTreeNodes", JSONArray().apply {
            dao.getSkillTreeNodesOnce().forEach { n ->
                put(JSONObject().apply {
                    put("nodeId", n.nodeId)
                    put("branch", n.branch)
                    put("title", n.title)
                    put("description", n.description)
                    put("unlocked", n.unlocked)
                    put("unlockedAt", n.unlockedAt)
                    put("requiredXp", n.requiredXp)
                    put("requiredCondition", n.requiredCondition)
                })
            }
        })

        root.put("rpgQuests", JSONArray().apply {
            dao.getRpgQuestsOnce().forEach { q ->
                put(JSONObject().apply {
                    put("questId", q.questId)
                    put("cadence", q.cadence)
                    put("category", q.category)
                    put("title", q.title)
                    put("description", q.description)
                    put("targetCount", q.targetCount)
                    put("currentProgress", q.currentProgress)
                    put("rewardXp", q.rewardXp)
                    put("rewardCosmeticId", q.rewardCosmeticId)
                    put("status", q.status)
                    put("createdDateIso", q.createdDateIso)
                    put("expiresDateIso", q.expiresDateIso)
                    put("completedAt", q.completedAt)
                })
            }
        })

        root.put("rpgCampaigns", JSONArray().apply {
            dao.getRpgCampaignsOnce().forEach { cp ->
                put(JSONObject().apply {
                    put("campaignId", cp.campaignId)
                    put("title", cp.title)
                    put("bossTitle", cp.bossTitle)
                    put("themeBranch", cp.themeBranch)
                    put("totalMilestones", cp.totalMilestones)
                    put("completedMilestones", cp.completedMilestones)
                    put("status", cp.status)
                    put("isPaused", cp.isPaused)
                    put("startedDateIso", cp.startedDateIso)
                    put("completedAt", cp.completedAt)
                })
            }
        })

        root.put("rpgRewardEvents", JSONArray().apply {
            dao.getRpgRewardEventsOnce().forEach { ev ->
                put(JSONObject().apply {
                    put("eventId", ev.eventId)
                    put("sourceType", ev.sourceType)
                    put("sourceRefId", ev.sourceRefId)
                    put("xpAwarded", ev.xpAwarded)
                    put("cosmeticAwardedId", ev.cosmeticAwardedId)
                    put("reactionClip", ev.reactionClip)
                    put("createdAt", ev.createdAt)
                    put("undone", ev.undone)
                })
            }
        })

        dao.getAutomationPreferencesOnce()?.let { ap ->
            root.put("automationPreferences", JSONObject().apply {
                put("morningBriefingEnabled", ap.morningBriefingEnabled)
                put("smartTrainingPrepEnabled", ap.smartTrainingPrepEnabled)
                put("smartNutritionPrepEnabled", ap.smartNutritionPrepEnabled)
                put("autoSummariesEnabled", ap.autoSummariesEnabled)
                put("coachContextEnabled", ap.coachContextEnabled)
                put("rpgMicroMotionEnabled", ap.rpgMicroMotionEnabled)
                put("hapticsEnabled", ap.hapticsEnabled)
                put("soundFxEnabled", ap.soundFxEnabled)
                put("morningBriefingHour", ap.morningBriefingHour)
                put("updatedAt", ap.updatedAt)
            })
        }

        root.put("exerciseTimerStates", JSONArray().apply {
            dao.getExerciseTimerStatesOnce().forEach { ts ->
                put(JSONObject().apply {
                    put("timerKey", ts.timerKey)
                    put("sessionId", ts.sessionId)
                    put("setId", ts.setId)
                    put("exerciseId", ts.exerciseId)
                    put("mode", ts.mode)
                    put("targetSec", ts.targetSec)
                    put("elapsedBeforePauseMs", ts.elapsedBeforePauseMs)
                    put("startedAtMs", ts.startedAtMs)
                    put("isRunning", ts.isRunning)
                    put("currentSide", ts.currentSide)
                    put("leftElapsedSec", ts.leftElapsedSec)
                    put("rightElapsedSec", ts.rightElapsedSec)
                    put("autoSwitchSide", ts.autoSwitchSide)
                    put("soundEnabled", ts.soundEnabled)
                    put("hapticEnabled", ts.hapticEnabled)
                    put("updatedAt", ts.updatedAt)
                })
            }
        })

        // Sensitive Women's Health records — only included if user explicitly confirmed
        if (includeSensitiveWomensHealth) {
            dao.getWomensWellnessPreferencesOnce()?.let { wp ->
                root.put("womensWellnessPreferences", JSONObject().apply {
                    put("moduleEnabled", wp.moduleEnabled)
                    put("irregularCycleMode", wp.irregularCycleMode)
                    put("privateCycleRemindersEnabled", wp.privateCycleRemindersEnabled)
                    put("showOnWidgets", wp.showOnWidgets)
                    put("shareWithAiConsent", wp.shareWithAiConsent)
                    put("trackPcos", wp.trackPcos)
                    put("trackEndometriosis", wp.trackEndometriosis)
                    put("trackPerimenopause", wp.trackPerimenopause)
                    put("trackMenopause", wp.trackMenopause)
                    put("pregnancySafetyMode", wp.pregnancySafetyMode)
                    put("postpartumRecoveryMode", wp.postpartumRecoveryMode)
                    put("breastfeedingNutritionMode", wp.breastfeedingNutritionMode)
                    put("adaptiveTrainingSuggestionsEnabled", wp.adaptiveTrainingSuggestionsEnabled)
                })
            }

            root.put("menstrualCycles", JSONArray().apply {
                dao.getMenstrualCyclesOnce().forEach { mc ->
                    put(JSONObject().apply {
                        put("startDateIso", mc.startDateIso)
                        put("endDateIso", mc.endDateIso)
                        put("cycleLengthDays", mc.cycleLengthDays)
                        put("bleedingIntensity", mc.bleedingIntensity)
                        put("isIrregularFlag", mc.isIrregularFlag)
                        put("notes", mc.notes)
                        put("createdAt", mc.createdAt)
                    })
                }
            })

            root.put("wellnessSymptomLogs", JSONArray().apply {
                dao.getWellnessSymptomLogsOnce().forEach { ws ->
                    put(JSONObject().apply {
                        put("localDate", ws.localDate)
                        put("cramps", ws.cramps)
                        put("headache", ws.headache)
                        put("fatigue", ws.fatigue)
                        put("bloating", ws.bloating)
                        put("moodScore", ws.moodScore)
                        put("cravings", ws.cravings)
                        put("appetite", ws.appetite)
                        put("sleepQuality", ws.sleepQuality)
                        put("energyLevel", ws.energyLevel)
                        put("stressLevel", ws.stressLevel)
                        put("bleedingIntensity", ws.bleedingIntensity)
                        put("customSymptomsCsv", ws.customSymptomsCsv)
                        put("notes", ws.notes)
                        put("createdAt", ws.createdAt)
                    })
                }
            })
        }

        return root.toString(2)
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key) else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    /**
     * Atomically validates schema compatibility and merges ALL backup tables with strict duplicate prevention.
     * Supports both schema v1 and v2 JSON backups cleanly without wiping existing catalogs.
     */
    suspend fun restoreBackupJson(dao: BeastDao, jsonText: String, db: BeastDatabase? = null): RestoreResult {
        val validation = validateBackupJson(jsonText)
        if (!validation.isValid) {
            return RestoreResult(false, validation.errorMessage ?: "Invalid backup JSON.")
        }

        val runner: suspend () -> RestoreResult = {
            val root = JSONObject(jsonText)
            var imported = 0
            var skipped = 0

            root.optJSONObject("profile")?.let { p ->
                val cur = dao.getProfileOnce() ?: UserProfileEntity()
                dao.upsertProfile(
                    cur.copy(
                        name = p.optString("name", cur.name),
                        age = p.optIntOrNull("age") ?: cur.age,
                        sex = p.optString("sex", cur.sex),
                        heightCm = p.optDoubleOrNull("heightCm") ?: cur.heightCm,
                        city = p.optString("city", cur.city),
                        country = p.optString("country", cur.country),
                        currency = p.optString("currency", cur.currency),
                        timezone = p.optString("timezone", cur.timezone),
                        experienceMonths = p.optIntOrNull("experienceMonths") ?: cur.experienceMonths,
                        trainingDaysPerWeek = p.optInt("trainingDaysPerWeek", cur.trainingDaysPerWeek),
                        preferredWorkoutTime = p.optString("preferredWorkoutTime", cur.preferredWorkoutTime),
                        officeDepartureTime = p.optString("officeDepartureTime", cur.officeDepartureTime),
                        officeReturnTime = p.optString("officeReturnTime", cur.officeReturnTime),
                        commuteMinutes = p.optInt("commuteMinutes", cur.commuteMinutes),
                        gymTravelMinutes = p.optInt("gymTravelMinutes", cur.gymTravelMinutes),
                        livesWithFamily = p.optBoolean("livesWithFamily", cur.livesWithFamily),
                        dietaryPreference = p.optString("dietaryPreference", cur.dietaryPreference),
                        medicalConditions = p.optString("medicalConditions", cur.medicalConditions),
                        injuries = p.optString("injuries", cur.injuries),
                        allergies = p.optString("allergies", cur.allergies),
                        totalAvailableMonthlyInr = p.optDouble("totalAvailableMonthlyInr", cur.totalAvailableMonthlyInr),
                        essentialExpensesMonthlyInr = p.optDouble("essentialExpensesMonthlyInr", cur.essentialExpensesMonthlyInr),
                        monthlyFitnessBudgetInr = p.optDouble("monthlyFitnessBudgetInr", cur.monthlyFitnessBudgetInr),
                        onboardingCompleted = p.optBoolean("onboardingCompleted", cur.onboardingCompleted),
                        transformationStartDate = p.optString("transformationStartDate", cur.transformationStartDate),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONObject("goals")?.let { g ->
                val cur = dao.getGoalsOnce() ?: FitnessGoalsEntity()
                dao.upsertGoals(
                    cur.copy(
                        baselineWeightKg = g.optDoubleOrNull("baselineWeightKg") ?: cur.baselineWeightKg,
                        targetWeightKg = g.optDouble("targetWeightKg", cur.targetWeightKg),
                        targetBodyFatPct = g.optDouble("targetBodyFatPct", cur.targetBodyFatPct),
                        milestoneWeightsCsv = g.optString("milestoneWeightsCsv", cur.milestoneWeightsCsv),
                        dailyCalories = g.optInt("dailyCalories", cur.dailyCalories),
                        proteinMinG = g.optInt("proteinMinG", cur.proteinMinG),
                        proteinTargetG = g.optInt("proteinTargetG", cur.proteinTargetG),
                        proteinHighG = g.optInt("proteinHighG", cur.proteinHighG),
                        carbsG = g.optInt("carbsG", cur.carbsG),
                        fatG = g.optInt("fatG", cur.fatG),
                        fibreG = g.optInt("fibreG", cur.fibreG),
                        waterTargetMl = g.optInt("waterTargetMl", cur.waterTargetMl),
                        stepsTarget = g.optInt("stepsTarget", cur.stepsTarget),
                        sleepHoursTarget = g.optDouble("sleepHoursTarget", cur.sleepHoursTarget),
                        weeklyLossTargetKg = g.optDouble("weeklyLossTargetKg", cur.weeklyLossTargetKg),
                        weeklyLiftingDaysTarget = g.optInt("weeklyLiftingDaysTarget", cur.weeklyLiftingDaysTarget),
                        activeProgramId = g.optString("activeProgramId", cur.activeProgramId),
                        preferredWorkoutMode = g.optString("preferredWorkoutMode", cur.preferredWorkoutMode),
                        firstTwoWeeksRampUp = g.optBoolean("firstTwoWeeksRampUp", cur.firstTwoWeeksRampUp),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONObject("settings")?.let { st ->
                val cur = dao.getSettingsOnce() ?: AppSettingsEntity()
                dao.upsertSettings(
                    cur.copy(
                        darkTheme = st.optBoolean("darkTheme", cur.darkTheme),
                        aiCoachEnabled = false,
                        aiConsentGranted = false,
                        aiShareSummaryLogs = false,
                        gamificationEnabled = st.optBoolean("gamificationEnabled", cur.gamificationEnabled),
                        hiddenDashboardCardsCsv = st.optString("hiddenDashboardCardsCsv", cur.hiddenDashboardCardsCsv),
                        dashboardCardOrderCsv = st.optString("dashboardCardOrderCsv", cur.dashboardCardOrderCsv),
                        remindersEnabled = st.optBoolean("remindersEnabled", cur.remindersEnabled),
                        aiDailyCap = st.optInt("aiDailyCap", cur.aiDailyCap),
                        healthConnectEnabled = st.optBoolean("healthConnectEnabled", cur.healthConnectEnabled),
                        selectedThemeId = st.optString("selectedThemeId", cur.selectedThemeId),
                        motivationStyle = st.optString("motivationStyle", cur.motivationStyle),
                        dailySplashEnabled = st.optBoolean("dailySplashEnabled", cur.dailySplashEnabled),
                        reducedMotion = st.optBoolean("reducedMotion", cur.reducedMotion),
                        rankUpSoundEnabled = st.optBoolean("rankUpSoundEnabled", cur.rankUpSoundEnabled),
                        rankUpHapticsEnabled = st.optBoolean("rankUpHapticsEnabled", cur.rankUpHapticsEnabled),
                        biometricLockEnabled = st.optBoolean("biometricLockEnabled", cur.biometricLockEnabled),
                        privacyHideWeight = st.optBoolean("privacyHideWeight", cur.privacyHideWeight),
                        privacyHideNutrition = st.optBoolean("privacyHideNutrition", cur.privacyHideNutrition),
                        privacyHideFinance = st.optBoolean("privacyHideFinance", cur.privacyHideFinance),
                        privacyHidePhotos = st.optBoolean("privacyHidePhotos", cur.privacyHidePhotos),
                        privacyHideJournal = st.optBoolean("privacyHideJournal", cur.privacyHideJournal),
                        widgetPrivacyHideWeight = st.optBoolean("widgetPrivacyHideWeight", cur.widgetPrivacyHideWeight),
                        widgetPrivacyHideNutrition = st.optBoolean("widgetPrivacyHideNutrition", cur.widgetPrivacyHideNutrition),
                        widgetPrivacyHideFinance = st.optBoolean("widgetPrivacyHideFinance", cur.widgetPrivacyHideFinance),
                        quietHoursStartHour = st.optInt("quietHoursStartHour", cur.quietHoursStartHour),
                        quietHoursEndHour = st.optInt("quietHoursEndHour", cur.quietHoursEndHour),
                        maxDailyNotifications = st.optInt("maxDailyNotifications", cur.maxDailyNotifications),
                        notificationSoundEnabled = st.optBoolean("notificationSoundEnabled", cur.notificationSoundEnabled),
                        notificationVibrateEnabled = st.optBoolean("notificationVibrateEnabled", cur.notificationVibrateEnabled),
                        comebackThresholdDays = st.optInt("comebackThresholdDays", cur.comebackThresholdDays),
                        aiMealPhotoEnabled = false,
                        aiMealPhotoConsent = false,
                        customRankThresholdsCsv = st.optString("customRankThresholdsCsv", cur.customRankThresholdsCsv),
                        selectedEmblemStyle = st.optString("selectedEmblemStyle", cur.selectedEmblemStyle),
                        selectedTitleOverride = st.optString("selectedTitleOverride", cur.selectedTitleOverride),
                        widgetThemeId = st.optString("widgetThemeId", cur.widgetThemeId),
                        cultLocationReminderEnabled = st.optBoolean("cultLocationReminderEnabled", cur.cultLocationReminderEnabled),
                        cultLocationRadiusMeters = st.optInt("cultLocationRadiusMeters", cur.cultLocationRadiusMeters),
                        widgetPrivacyHideCultValue = st.optBoolean("widgetPrivacyHideCultValue", cur.widgetPrivacyHideCultValue),
                        lastHealthConnectOriginsCsv = st.optString("lastHealthConnectOriginsCsv", cur.lastHealthConnectOriginsCsv),
                        aiInBodyEnabled = false,
                        aiInBodyConsent = false,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONArray("measurements")?.let { arr ->
                val existing = dao.getMeasurementsOnce().map { "${it.localDate}_${it.weightKg}_${it.waistCm}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val date = m.optString("localDate")
                    val weight = m.optDoubleOrNull("weightKg")
                    val waist = m.optDoubleOrNull("waistCm")
                    val sig = "${date}_${weight}_${waist}"
                    if (date.isNotBlank() && sig !in existing) {
                        dao.insertMeasurement(
                            BodyMeasurementEntity(
                                localDate = date, weightKg = weight,
                                bodyFatPct = m.optDoubleOrNull("bodyFatPct"),
                                skeletalMuscleKg = m.optDoubleOrNull("skeletalMuscleKg"),
                                fatMassKg = m.optDoubleOrNull("fatMassKg"),
                                fatFreeMassKg = m.optDoubleOrNull("fatFreeMassKg"),
                                waistCm = waist, hipCm = m.optDoubleOrNull("hipCm"),
                                chestCm = m.optDoubleOrNull("chestCm"), shouldersCm = m.optDoubleOrNull("shouldersCm"),
                                upperArmCm = m.optDoubleOrNull("upperArmCm"), forearmCm = m.optDoubleOrNull("forearmCm"),
                                thighCm = m.optDoubleOrNull("thighCm"), calfCm = m.optDoubleOrNull("calfCm"),
                                visceralFatLevel = m.optIntOrNull("visceralFatLevel"),
                                restingHr = m.optIntOrNull("restingHr"),
                                systolicBp = m.optIntOrNull("systolicBp"),
                                diastolicBp = m.optIntOrNull("diastolicBp"),
                                notes = m.optString("notes", "")
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("inbodyReports")?.let { arr ->
                val allExisting = dao.getInBodyReportsOnce()
                val existing = allExisting.map { "${it.testDate}_${it.weightKg}_${it.bodyFatPct}" }.toMutableSet()
                val existingHashes = allExisting.mapNotNull { it.fingerprintHash.takeIf(String::isNotBlank) }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val date = r.optString("testDate")
                    val weight = r.optDouble("weightKg", 0.0)
                    val bf = r.optDoubleOrNull("bodyFatPct")
                    val fpHash = r.optString("fingerprintHash", "")
                    val sig = "${date}_${weight}_${bf}"
                    val hashDuplicate = fpHash.isNotBlank() && fpHash in existingHashes
                    if (date.isNotBlank() && weight > 0 && sig !in existing && !hashDuplicate) {
                        dao.insertInBodyReport(
                            InBodyReportEntity(
                                testDate = date, testTime = r.optString("testTime", ""),
                                deviceName = r.optString("deviceName", "InBody"),
                                isConfirmed = r.optBoolean("isConfirmed", true),
                                weightKg = weight, heightCm = r.optDoubleOrNull("heightCm"),
                                bmi = r.optDoubleOrNull("bmi"), bodyFatPct = bf,
                                fatMassKg = r.optDoubleOrNull("fatMassKg"),
                                skeletalMuscleKg = r.optDoubleOrNull("skeletalMuscleKg"),
                                fatFreeMassKg = r.optDoubleOrNull("fatFreeMassKg"),
                                totalBodyWaterL = r.optDoubleOrNull("totalBodyWaterL"),
                                bodyProteinKg = r.optDoubleOrNull("bodyProteinKg"),
                                mineralsKg = r.optDoubleOrNull("mineralsKg"),
                                bmrKcal = r.optIntOrNull("bmrKcal"),
                                recommendedCalories = r.optIntOrNull("recommendedCalories"),
                                inBodyScore = r.optIntOrNull("inBodyScore"),
                                waistHipRatio = r.optDoubleOrNull("waistHipRatio"),
                                visceralFatLevel = r.optIntOrNull("visceralFatLevel"),
                                smi = r.optDoubleOrNull("smi"),
                                obesityDegreePct = r.optIntOrNull("obesityDegreePct"),
                                targetWeightKg = r.optDoubleOrNull("targetWeightKg"),
                                suggestedFatReductionKg = r.optDoubleOrNull("suggestedFatReductionKg"),
                                suggestedMuscleAdjustmentKg = r.optDoubleOrNull("suggestedMuscleAdjustmentKg"),
                                segLeanLeftArm = r.optDoubleOrNull("segLeanLeftArm"),
                                segLeanRightArm = r.optDoubleOrNull("segLeanRightArm"),
                                segLeanTrunk = r.optDoubleOrNull("segLeanTrunk"),
                                segLeanLeftLeg = r.optDoubleOrNull("segLeanLeftLeg"),
                                segLeanRightLeg = r.optDoubleOrNull("segLeanRightLeg"),
                                segFatLeftArm = r.optDoubleOrNull("segFatLeftArm"),
                                segFatRightArm = r.optDoubleOrNull("segFatRightArm"),
                                segFatTrunk = r.optDoubleOrNull("segFatTrunk"),
                                segFatLeftLeg = r.optDoubleOrNull("segFatLeftLeg"),
                                segFatRightLeg = r.optDoubleOrNull("segFatRightLeg"),
                                photoPath = if (r.has("photoPath") && !r.isNull("photoPath")) r.optString("photoPath") else null,
                                notes = r.optString("notes", ""),
                                dataSource = r.optString("dataSource", "MANUAL"),
                                reportType = r.optString("reportType", "STANDARD"),
                                originalUnits = r.optString("originalUnits", "METRIC"),
                                normalizedUnits = r.optString("normalizedUnits", "METRIC"),
                                fingerprintHash = fpHash,
                                reportedAge = r.optIntOrNull("reportedAge"),
                                icwL = r.optDoubleOrNull("icwL"),
                                ecwL = r.optDoubleOrNull("ecwL"),
                                ecwTbwRatio = r.optDoubleOrNull("ecwTbwRatio"),
                                dryLeanMassKg = r.optDoubleOrNull("dryLeanMassKg"),
                                softLeanMassKg = r.optDoubleOrNull("softLeanMassKg"),
                                bodyCellMassKg = r.optDoubleOrNull("bodyCellMassKg"),
                                boneMineralContentKg = r.optDoubleOrNull("boneMineralContentKg"),
                                wholeBodyPhaseAngleDeg = r.optDoubleOrNull("wholeBodyPhaseAngleDeg"),
                                fmi = r.optDoubleOrNull("fmi"),
                                ffmi = r.optDoubleOrNull("ffmi"),
                                visceralFatAreaCm2 = r.optDoubleOrNull("visceralFatAreaCm2"),
                                waistCircumferenceCm = r.optDoubleOrNull("waistCircumferenceCm"),
                                segmentalDetailsJson = r.optString("segmentalDetailsJson", "{}"),
                                historicalSeriesJson = r.optString("historicalSeriesJson", "[]"),
                                provenanceJson = r.optString("provenanceJson", "{}"),
                                aiAssistedFieldsCsv = r.optString("aiAssistedFieldsCsv", "")
                            )
                        )
                        existing.add(sig)
                        if (fpHash.isNotBlank()) existingHashes.add(fpHash)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("customExercises")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val ex = arr.getJSONObject(i)
                    val id = ex.optString("id")
                    if (id.isNotBlank()) {
                        dao.upsertExercise(
                            ExerciseEntity(
                                id = id, name = ex.optString("name"), primaryMuscle = ex.optString("primaryMuscle"),
                                secondaryMuscles = ex.optString("secondaryMuscles", ""), equipment = ex.optString("equipment", ""),
                                loadType = ex.optString("loadType", "MACHINE"), isCompound = ex.optBoolean("isCompound", false),
                                defaultRestSec = ex.optInt("defaultRestSec", 90), techniqueCues = ex.optString("techniqueCues", ""),
                                commonMistakes = ex.optString("commonMistakes", ""), safetyNotes = ex.optString("safetyNotes", ""),
                                alternatives = ex.optString("alternatives", ""), isCustom = true,
                                trackingType = ex.optString("trackingType", ""),
                                defaultDurationSec = ex.optIntOrNull("defaultDurationSec"),
                                isUnilateral = ex.optBoolean("isUnilateral", false),
                                defaultUnitPreference = ex.optString("defaultUnitPreference", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("foods")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val f = arr.getJSONObject(i)
                    val id = f.optString("id")
                    if (id.isNotBlank()) {
                        dao.upsertFood(
                            FoodItemEntity(
                                id = id, name = f.optString("name"), category = f.optString("category", "Other"),
                                isHouseholdStaple = f.optBoolean("isHouseholdStaple", false),
                                availabilityStatus = f.optString("availabilityStatus", "FAMILY"),
                                defaultUnit = f.optString("defaultUnit", "g"),
                                gramsPerUnit = f.optDouble("gramsPerUnit", 1.0),
                                isRawRef = f.optBoolean("isRawRef", false),
                                cookedYieldFactor = f.optDouble("cookedYieldFactor", 1.0),
                                kcalPer100g = f.optDouble("kcalPer100g", 0.0),
                                proteinPer100g = f.optDouble("proteinPer100g", 0.0),
                                carbsPer100g = f.optDouble("carbsPer100g", 0.0),
                                fatPer100g = f.optDouble("fatPer100g", 0.0),
                                fibrePer100g = f.optDouble("fibrePer100g", 0.0),
                                pricePerKgInr = f.optDouble("pricePerKgInr", 0.0),
                                sourceLabel = f.optString("sourceLabel", "Restored"),
                                isFavourite = f.optBoolean("isFavourite", false),
                                isCustom = f.optBoolean("isCustom", false)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("recipes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val id = r.optString("id")
                    if (id.isNotBlank()) {
                        dao.upsertRecipe(
                            RecipeEntity(
                                id = id, name = r.optString("name"), servings = r.optInt("servings", 1),
                                mealCategory = r.optString("mealCategory", "Lunch"),
                                ingredientsJson = r.optString("ingredientsJson", "[]"),
                                totalKcal = r.optDouble("totalKcal", 0.0), totalProteinG = r.optDouble("totalProteinG", 0.0),
                                totalCarbsG = r.optDouble("totalCarbsG", 0.0), totalFatG = r.optDouble("totalFatG", 0.0),
                                totalFibreG = r.optDouble("totalFibreG", 0.0), totalCostInr = r.optDouble("totalCostInr", 0.0),
                                notes = r.optString("notes", "")
                            )
                        )
                        imported++
                    }
                }
            }

            // Restore workoutSessions and map old sessionId -> new sessionId for workoutSets & personalRecords
            val sessionIdMap = mutableMapOf<Long, Long>()
            root.optJSONArray("workoutSessions")?.let { arr ->
                val existingSessions = dao.getSessionsOnce()
                val existingBySig = existingSessions.associateBy { "${it.localDate}_${it.templateId}_${it.startedAtMs}" }.toMutableMap()
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val oldId = s.optLong("originalId", -1L)
                    val date = s.optString("localDate")
                    val tplId = s.optString("templateId")
                    val startedAt = s.optLong("startedAtMs", 0L)
                    val sig = "${date}_${tplId}_${startedAt}"
                    val existing = existingBySig[sig]
                    if (existing != null) {
                        if (oldId > 0) sessionIdMap[oldId] = existing.id
                        skipped++
                    } else if (date.isNotBlank()) {
                        val newId = dao.insertSession(
                            WorkoutSessionEntity(
                                localDate = date, templateId = tplId,
                                templateTitle = s.optString("templateTitle", "Workout"),
                                mode = s.optString("mode", "BEAST"), startedAtMs = startedAt,
                                finishedAtMs = s.optLongOrNull("finishedAtMs"),
                                isCompleted = s.optBoolean("isCompleted", false),
                                isDraft = s.optBoolean("isDraft", false),
                                totalWorkingSets = s.optInt("totalWorkingSets", 0),
                                totalReps = s.optInt("totalReps", 0),
                                totalVolumeKg = s.optDouble("totalVolumeKg", 0.0),
                                notes = s.optString("notes", ""),
                                totalPausedMs = s.optLong("totalPausedMs", 0L)
                            )
                        )
                        if (oldId > 0) sessionIdMap[oldId] = newId
                        imported++
                    }
                }
            }

            val restoredDraftSets = mutableMapOf<Long, Long>()
            root.optJSONArray("workoutSets")?.let { arr ->
                val existingSets = dao.getAllSetsOnce().map {
                    "${it.sessionId}_${it.exerciseId}_${it.setNumber}_${it.weightKg}_${it.reps}_${it.timestamp}"
                }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val ws = arr.getJSONObject(i)
                    val mappedSessionId = sessionIdMap[ws.optLong("sessionId", -1L)] ?: continue
                    val exId = ws.optString("exerciseId")
                    val setNum = ws.optInt("setNumber", 1)
                    val wt = ws.optDouble("weightKg", 0.0)
                    val reps = ws.optInt("reps", 0)
                    val ts = ws.optLong("timestamp", 0L)
                    val sig = "${mappedSessionId}_${exId}_${setNum}_${wt}_${reps}_${ts}"
                    if (sig !in existingSets) {
                        val insertedId = dao.insertSet(
                            WorkoutSetEntity(
                                sessionId = mappedSessionId, exerciseId = exId,
                                exerciseName = ws.optString("exerciseName"),
                                primaryMuscle = ws.optString("primaryMuscle"),
                                loadType = ws.optString("loadType", "MACHINE"),
                                exerciseOrder = ws.optInt("exerciseOrder", 0),
                                setNumber = setNum, isWarmup = ws.optBoolean("isWarmup", false),
                                targetRepMin = ws.optInt("targetRepMin", 8),
                                targetRepMax = ws.optInt("targetRepMax", 12),
                                weightKg = wt, reps = reps, rir = ws.optIntOrNull("rir"),
                                isCompleted = ws.optBoolean("isCompleted", false),
                                isPr = ws.optBoolean("isCompleted", false) && ws.optBoolean("isPr", false), notes = ws.optString("notes", ""),
                                timestamp = if (ts > 0) ts else System.currentTimeMillis(),
                                trackingType = ws.optString("trackingType", ""),
                                durationSec = ws.optIntOrNull("durationSec"),
                                targetDurationSec = ws.optIntOrNull("targetDurationSec"),
                                targetDistanceMeters = ws.optDoubleOrNull("targetDistanceMeters"),
                                side = ws.optString("side", "NONE"),
                                leftReps = ws.optIntOrNull("leftReps"),
                                rightReps = ws.optIntOrNull("rightReps"),
                                leftDurationSec = ws.optIntOrNull("leftDurationSec"),
                                rightDurationSec = ws.optIntOrNull("rightDurationSec"),
                                distanceMeters = ws.optDoubleOrNull("distanceMeters"),
                                speedKmh = ws.optDoubleOrNull("speedKmh"),
                                inclinePct = ws.optDoubleOrNull("inclinePct"),
                                paceSecPerKm = ws.optIntOrNull("paceSecPerKm"),
                                resistanceLevel = if (ws.has("resistanceLevel") && !ws.isNull("resistanceLevel")) ws.optString("resistanceLevel") else null,
                                bandColorOrTension = if (ws.has("bandColorOrTension") && !ws.isNull("bandColorOrTension")) ws.optString("bandColorOrTension") else null,
                                assistanceKg = ws.optDoubleOrNull("assistanceKg"),
                                rounds = ws.optIntOrNull("rounds"),
                                workSec = ws.optIntOrNull("workSec"),
                                restSecInterval = ws.optIntOrNull("restSecInterval"),
                                breathingCycles = ws.optIntOrNull("breathingCycles"),
                                metricsJson = ws.optString("metricsJson", "")
                            )
                        )
                        val originalId = ws.optLong("originalId", 0)
                        if (originalId > 0 && !ws.optBoolean("isCompleted", false))
                            restoredDraftSets[originalId] = insertedId
                        existingSets.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("personalRecords")?.let { arr ->
                val existingPrs = dao.getPersonalRecordsOnce().map {
                    "${it.exerciseId}_${it.recordType}_${it.value}_${it.localDate}"
                }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val pr = arr.getJSONObject(i)
                    val sig = "${pr.optString("exerciseId")}_${pr.optString("recordType")}_${pr.optDouble("value")}_${pr.optString("localDate")}"
                    if (sig !in existingPrs) {
                        dao.insertPersonalRecord(
                            PersonalRecordEntity(
                                exerciseId = pr.optString("exerciseId"),
                                exerciseName = pr.optString("exerciseName"),
                                loadType = pr.optString("loadType", "MACHINE"),
                                recordType = pr.optString("recordType", "ESTIMATED_1RM"),
                                value = pr.optDouble("value", 0.0),
                                weightKg = pr.optDouble("weightKg", 0.0),
                                reps = pr.optInt("reps", 0),
                                localDate = pr.optString("localDate"),
                                sessionId = sessionIdMap[pr.optLong("sessionId", -1L)] ?: 0L,
                                unit = pr.optString("unit", "kg"),
                                secondaryValue = pr.optDoubleOrNull("secondaryValue"),
                                summaryLabel = pr.optString("summaryLabel", "")
                            )
                        )
                        existingPrs.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("cardioSessions")?.let { arr ->
                val existing = dao.getCardioSessionsOnce().map { "${it.localDate}_${it.activityType}_${it.durationMin}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val sig = "${c.optString("localDate")}_${c.optString("activityType")}_${c.optInt("durationMin")}"
                    if (c.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.insertCardioSession(
                            CardioSessionEntity(
                                localDate = c.optString("localDate"),
                                activityType = c.optString("activityType"),
                                durationMin = c.optInt("durationMin", 0),
                                distanceKm = c.optDoubleOrNull("distanceKm"),
                                intensity = c.optString("intensity", "Moderate"),
                                avgHr = c.optIntOrNull("avgHr"),
                                notes = c.optString("notes", "")
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("foodLogs")?.let { arr ->
                val existing = dao.getFoodLogsOnce().map {
                    "${it.localDate}_${it.mealCategory}_${it.foodId}_${it.quantityAmount}_${it.kcal}_${it.timestamp}"
                }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val f = arr.getJSONObject(i)
                    val ts = f.optLong("timestamp", 0L)
                    val sig = "${f.optString("localDate")}_${f.optString("mealCategory")}_${f.optString("foodId")}_${f.optDouble("quantityAmount")}_${f.optDouble("kcal")}_$ts"
                    if (f.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.insertFoodLog(
                            FoodLogEntity(
                                localDate = f.optString("localDate"),
                                mealCategory = f.optString("mealCategory", "Other"),
                                foodId = f.optString("foodId", "custom"),
                                foodName = f.optString("foodName"),
                                quantityAmount = f.optDouble("quantityAmount", 100.0),
                                unitLabel = f.optString("unitLabel", "g"),
                                gramsEquivalent = f.optDouble("gramsEquivalent", 100.0),
                                isRawEntry = f.optBoolean("isRawEntry", false),
                                kcal = f.optDouble("kcal", 0.0),
                                proteinG = f.optDouble("proteinG", 0.0),
                                carbsG = f.optDouble("carbsG", 0.0),
                                fatG = f.optDouble("fatG", 0.0),
                                fibreG = f.optDouble("fibreG", 0.0),
                                costInr = f.optDouble("costInr", 0.0),
                                isHousehold = f.optBoolean("isHousehold", true),
                                notes = f.optString("notes", ""),
                                timestamp = if (ts > 0) ts else System.currentTimeMillis()
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("waterLogs")?.let { arr ->
                val existing = dao.getWaterLogsOnce().map { "${it.localDate}_${it.amountMl}_${it.timestamp}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    val ts = w.optLong("timestamp", 0L)
                    val sig = "${w.optString("localDate")}_${w.optInt("amountMl")}_$ts"
                    if (w.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.insertWaterLog(
                            WaterLogEntity(
                                localDate = w.optString("localDate"),
                                amountMl = w.optInt("amountMl", 250),
                                timestamp = if (ts > 0) ts else System.currentTimeMillis()
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("sleepLogs")?.let { arr ->
                val existing = dao.getSleepLogsOnce().map { "${it.localDate}_${it.durationHours}_${it.bedTime}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val sig = "${s.optString("localDate")}_${s.optDouble("durationHours")}_${s.optString("bedTime")}"
                    if (s.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.insertSleepLog(
                            SleepLogEntity(
                                localDate = s.optString("localDate"),
                                bedTime = s.optString("bedTime", "22:00"),
                                wakeTime = s.optString("wakeTime", "05:30"),
                                durationHours = s.optDouble("durationHours", 7.5),
                                qualityRating = s.optInt("qualityRating", 4),
                                notes = s.optString("notes", "")
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("stepLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val date = s.optString("localDate")
                    if (date.isNotBlank()) {
                        dao.upsertStepLog(StepLogEntity(localDate = date, steps = s.optInt("steps", 0), notes = s.optString("notes", "")))
                        imported++
                    }
                }
            }

            root.optJSONArray("recoveryLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val date = r.optString("localDate")
                    if (date.isNotBlank()) {
                        dao.upsertRecoveryLog(
                            RecoveryLogEntity(
                                localDate = date,
                                energyRating = r.optInt("energyRating", 3),
                                sorenessRating = r.optInt("sorenessRating", 2),
                                stressRating = r.optInt("stressRating", 3),
                                readinessNote = r.optString("readinessNote", ""),
                                restingHr = r.optIntOrNull("restingHr"),
                                isPlannedOrMedicalRest = r.optBoolean("isPlannedOrMedicalRest", false)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("habitLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val h = arr.getJSONObject(i)
                    val date = h.optString("localDate")
                    val key = h.optString("habitKey")
                    if (date.isNotBlank() && key.isNotBlank()) {
                        dao.upsertHabitLog(
                            HabitLogEntity(
                                localDate = date, habitKey = key,
                                isCompleted = h.optBoolean("isCompleted", false),
                                reflection = h.optString("reflection", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("expenses")?.let { arr ->
                val existing = dao.getExpensesOnce().map {
                    "${it.localDate}_${it.item}_${it.amountInr}_${it.timestamp}"
                }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val e = arr.getJSONObject(i)
                    val ts = e.optLong("timestamp", 0L)
                    val sig = "${e.optString("localDate")}_${e.optString("item")}_${e.optDouble("amountInr")}_$ts"
                    if (e.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.insertExpense(
                            ExpenseEntity(
                                localDate = e.optString("localDate"),
                                item = e.optString("item"),
                                category = e.optString("category", "Other"),
                                quantity = e.optString("quantity", ""),
                                amountInr = e.optDouble("amountInr", 0.0),
                                isRecurring = e.optBoolean("isRecurring", false),
                                payerType = e.optString("payerType", "Personal"),
                                notes = e.optString("notes", ""),
                                timestamp = if (ts > 0) ts else System.currentTimeMillis()
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    val key = b.optString("monthKey")
                    if (key.isNotBlank()) {
                        dao.upsertBudget(
                            BudgetEntity(
                                monthKey = key,
                                monthlyFitnessBudgetInr = b.optDouble("monthlyFitnessBudgetInr", 0.0),
                                totalAvailableInr = b.optDouble("totalAvailableInr", 0.0),
                                essentialExpensesInr = b.optDouble("essentialExpensesInr", 0.0),
                                notes = b.optString("notes", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("supplements")?.let { arr ->
                val existing = dao.getSupplementsOnce().map { it.name.lowercase() }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val name = s.optString("name")
                    if (name.isNotBlank() && name.lowercase() !in existing) {
                        dao.upsertSupplement(
                            SupplementEntity(
                                name = name, doseText = s.optString("doseText", ""),
                                purchaseDate = s.optString("purchaseDate", ""),
                                priceInr = s.optDouble("priceInr", 0.0),
                                totalServings = s.optInt("totalServings", 60),
                                remainingServings = s.optInt("remainingServings", 60),
                                evidenceTier = s.optString("evidenceTier", "Conditional"),
                                isActive = s.optBoolean("isActive", false),
                                notes = s.optString("notes", "")
                            )
                        )
                        existing.add(name.lowercase())
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("xpTransactions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val x = arr.getJSONObject(i)
                    val res = dao.insertXpIgnore(
                        XpTransactionEntity(
                            eventKey = x.optString("eventKey"),
                            localDate = x.optString("localDate"),
                            category = x.optString("category"),
                            xpAmount = x.optInt("xpAmount", 0),
                            description = x.optString("description", "")
                        )
                    )
                    if (res > 0) imported++ else skipped++
                }
            }

            root.optJSONArray("weeklyReviews")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val w = arr.getJSONObject(i)
                    val start = w.optString("weekStartDate")
                    if (start.isNotBlank()) {
                        dao.upsertWeeklyReview(
                            WeeklyReviewEntity(
                                weekStartDate = start, weekEndDate = w.optString("weekEndDate"),
                                avgWeightKg = w.optDoubleOrNull("avgWeightKg"),
                                prevAvgWeightKg = w.optDoubleOrNull("prevAvgWeightKg"),
                                workoutsCompleted = w.optInt("workoutsCompleted", 0),
                                workoutsTarget = w.optInt("workoutsTarget", 5),
                                avgCalories = w.optDoubleOrNull("avgCalories"),
                                avgProteinG = w.optDoubleOrNull("avgProteinG"),
                                avgSleepHours = w.optDoubleOrNull("avgSleepHours"),
                                avgSteps = w.optIntOrNull("avgSteps"),
                                disciplineScore = w.optInt("disciplineScore", 0),
                                totalSpentInr = w.optDouble("totalSpentInr", 0.0),
                                wentWell = w.optString("wentWell", ""), bottleneck = w.optString("bottleneck", ""),
                                prioritiesText = w.optString("prioritiesText", ""),
                                suggestionsJson = w.optString("suggestionsJson", "[]"),
                                decisionStatus = w.optString("decisionStatus", "PENDING")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("challenges")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val key = c.optString("key")
                    if (key.isNotBlank()) {
                        dao.upsertChallenge(
                            ChallengeEntity(
                                key = key, title = c.optString("title"), description = c.optString("description"),
                                durationDays = c.optInt("durationDays", 7), startDate = c.optString("startDate", ""),
                                completedDays = c.optInt("completedDays", 0), isActive = c.optBoolean("isActive", false),
                                isCompleted = c.optBoolean("isCompleted", false)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("achievements")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONObject(i)
                    val key = a.optString("key")
                    if (key.isNotBlank()) {
                        dao.upsertAchievement(
                            AchievementEntity(
                                key = key, title = a.optString("title"), description = a.optString("description"),
                                xpReward = a.optInt("xpReward", 50), isUnlocked = a.optBoolean("isUnlocked", false),
                                unlockedDate = a.optString("unlockedDate", ""),
                                rarity = a.optString("rarity", "Common"),
                                category = a.optString("category", "Training")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("reminderConfigs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val key = r.optString("key")
                    if (key.isNotBlank()) {
                        dao.upsertReminderConfig(
                            ReminderConfigEntity(
                                key = key, title = r.optString("title"), message = r.optString("message"),
                                hourOfDay = r.optInt("hourOfDay", 7), minute = r.optInt("minute", 0),
                                frequency = r.optString("frequency", "DAILY"),
                                dayOfWeekOrMonth = r.optInt("dayOfWeekOrMonth", 0),
                                enabled = r.optBoolean("enabled", false)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("actionPlanTasks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = arr.getJSONObject(i)
                    val id = t.optString("id")
                    if (id.isNotBlank()) {
                        dao.upsertActionPlanTask(
                            ActionPlanTaskEntity(
                                id = id, phaseKey = t.optString("phaseKey"), title = t.optString("title"),
                                detail = t.optString("detail"), isCompleted = t.optBoolean("isCompleted", false),
                                sortOrder = t.optInt("sortOrder", 0)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("roadmapMilestones")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val key = m.optString("key")
                    if (key.isNotBlank()) {
                        dao.upsertRoadmapMilestone(
                            RoadmapMilestoneEntity(
                                key = key, timeframeLabel = m.optString("timeframeLabel"),
                                phaseName = m.optString("phaseName"), title = m.optString("title"),
                                targetWeightKg = m.optDoubleOrNull("targetWeightKg"),
                                focusSummary = m.optString("focusSummary"),
                                isCompleted = m.optBoolean("isCompleted", false),
                                completedDate = m.optString("completedDate", ""),
                                sortOrder = m.optInt("sortOrder", 0)
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("dailyMissionOverrides")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val date = m.optString("localDate")
                    val key = m.optString("missionKey")
                    if (date.isNotBlank() && key.isNotBlank()) {
                        dao.upsertMissionOverride(
                            DailyMissionOverrideEntity(
                                localDate = date, missionKey = key,
                                category = m.optString("category", "PRIMARY"),
                                status = m.optString("status", "ACTIVE"),
                                customTitle = m.optString("customTitle", ""),
                                customXp = m.optInt("customXp", 0),
                                rescheduledToDate = m.optString("rescheduledToDate", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("visionBoardItems")?.let { arr ->
                val existing = dao.getVisionBoardItemsOnce().map { "${it.itemType}_${it.title}_${it.createdAt}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val v = arr.getJSONObject(i)
                    val ts = v.optLong("createdAt", 0L)
                    val sig = "${v.optString("itemType")}_${v.optString("title")}_$ts"
                    if (v.optString("title").isNotBlank() && sig !in existing) {
                        dao.upsertVisionBoardItem(
                            VisionBoardItemEntity(
                                itemType = v.optString("itemType", "GOAL"),
                                title = v.optString("title"),
                                body = v.optString("body", ""),
                                imagePath = if (v.has("imagePath") && !v.isNull("imagePath")) v.optString("imagePath") else null,
                                targetUnlockDay = v.optInt("targetUnlockDay", 0),
                                isPinned = v.optBoolean("isPinned", false),
                                createdAt = if (ts > 0L) ts else System.currentTimeMillis()
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("journalEntries")?.let { arr ->
                val existing = dao.getJournalEntriesOnce().map { "${it.localDate}_${it.entryType}_${it.createdAt}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val j = arr.getJSONObject(i)
                    val ts = j.optLong("createdAt", 0L)
                    val sig = "${j.optString("localDate")}_${j.optString("entryType")}_$ts"
                    if (j.optString("localDate").isNotBlank() && sig !in existing) {
                        dao.upsertJournalEntry(
                            JournalEntryEntity(
                                localDate = j.optString("localDate"),
                                entryType = j.optString("entryType", "DAILY"),
                                wentWell = j.optString("wentWell", ""),
                                challengedMe = j.optString("challengedMe", ""),
                                learned = j.optString("learned", ""),
                                improveTomorrow = j.optString("improveTomorrow", ""),
                                mood = j.optInt("mood", 3),
                                energy = j.optInt("energy", 3),
                                motivation = j.optInt("motivation", 3),
                                stress = j.optInt("stress", 3),
                                freeNotes = j.optString("freeNotes", ""),
                                createdAt = if (ts > 0L) ts else System.currentTimeMillis()
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("comebackEvents")?.let { arr ->
                val existing = dao.getComebackEventsOnce().map { "${it.triggeredDate}_${it.missedDays}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val sig = "${c.optString("triggeredDate")}_${c.optInt("missedDays")}"
                    if (c.optString("triggeredDate").isNotBlank() && sig !in existing) {
                        dao.upsertComebackEvent(
                            ComebackEventEntity(
                                triggeredDate = c.optString("triggeredDate"),
                                missedDays = c.optInt("missedDays", 4),
                                chosenMode = c.optString("chosenMode", "SURVIVAL"),
                                completedDate = c.optString("completedDate", ""),
                                xpAwarded = c.optInt("xpAwarded", 0),
                                notes = c.optString("notes", "")
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONObject("cultMembership")?.let { cm ->
                val cur = dao.getCultMembershipOnce() ?: CultMembershipEntity()
                dao.upsertCultMembership(
                    cur.copy(
                        membershipType = cm.optString("membershipType", cur.membershipType),
                        purchaseDate = cm.optString("purchaseDate", cur.purchaseDate),
                        activationDate = cm.optString("activationDate", cur.activationDate),
                        expiryDate = cm.optString("expiryDate", cur.expiryDate),
                        purchasePriceInr = cm.optDouble("purchasePriceInr", cur.purchasePriceInr),
                        freezeDaysTotal = cm.optInt("freezeDaysTotal", cur.freezeDaysTotal),
                        extensionDaysTotal = cm.optInt("extensionDaysTotal", cur.extensionDaysTotal),
                        freezePeriodsJson = cm.optString("freezePeriodsJson", cur.freezePeriodsJson),
                        extensionPeriodsJson = cm.optString("extensionPeriodsJson", cur.extensionPeriodsJson),
                        renewalEstimateInr = cm.optDouble("renewalEstimateInr", cur.renewalEstimateInr),
                        plannedWeeklyVisits = cm.optInt("plannedWeeklyVisits", cur.plannedWeeklyVisits),
                        preferredGymName = cm.optString("preferredGymName", cur.preferredGymName),
                        preferredGymAddress = cm.optString("preferredGymAddress", cur.preferredGymAddress),
                        preferredGymLat = cm.optDoubleOrNull("preferredGymLat") ?: cur.preferredGymLat,
                        preferredGymLng = cm.optDoubleOrNull("preferredGymLng") ?: cur.preferredGymLng,
                        alternateGymsCsv = cm.optString("alternateGymsCsv", cur.alternateGymsCsv),
                        renewalRemindersCsv = cm.optString("renewalRemindersCsv", cur.renewalRemindersCsv),
                        linkedExpenseId = cm.optLongOrNull("linkedExpenseId") ?: cur.linkedExpenseId,
                        notes = cm.optString("notes", cur.notes),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONArray("gymAttendance")?.let { arr ->
                val existing = dao.getGymAttendanceOnce().map { "${it.localDate}_${it.checkInTime}_${it.gymLocation}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val a = arr.getJSONObject(i)
                    val date = a.optString("localDate")
                    val checkIn = a.optString("checkInTime")
                    val gym = a.optString("gymLocation")
                    val sig = "${date}_${checkIn}_$gym"
                    if (date.isNotBlank() && sig !in existing) {
                        dao.upsertGymAttendance(
                            GymAttendanceEntity(
                                localDate = date,
                                checkInTime = checkIn,
                                checkOutTime = a.optString("checkOutTime", ""),
                                durationMin = a.optInt("durationMin", 0),
                                gymLocation = gym,
                                visitType = a.optString("visitType", "STRENGTH"),
                                linkedSessionId = a.optLongOrNull("linkedSessionId"),
                                sourceLabel = a.optString("sourceLabel", "Beast Mode Local"),
                                notes = a.optString("notes", ""),
                                createdAt = a.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("cultClassPlans")?.let { arr ->
                val existing = dao.getCultClassPlansOnce().map { "${it.localDate}_${it.startTime}_${it.className}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val cl = arr.getJSONObject(i)
                    val date = cl.optString("localDate")
                    val start = cl.optString("startTime")
                    val name = cl.optString("className")
                    val sig = "${date}_${start}_$name"
                    if (date.isNotBlank() && name.isNotBlank() && sig !in existing) {
                        dao.upsertCultClassPlan(
                            CultClassPlanEntity(
                                localDate = date,
                                startTime = start,
                                durationMin = cl.optInt("durationMin", 50),
                                activityType = cl.optString("activityType", "Strength"),
                                className = name,
                                gymLocation = cl.optString("gymLocation", ""),
                                instructor = cl.optString("instructor", ""),
                                bookingStatus = cl.optString("bookingStatus", "PLANNED_LOCAL"),
                                attendanceStatus = cl.optString("attendanceStatus", "UPCOMING"),
                                recoveryNote = cl.optString("recoveryNote", ""),
                                reminderEnabled = cl.optBoolean("reminderEnabled", true),
                                sourceLabel = cl.optString("sourceLabel", "Manually Entered"),
                                createdAt = cl.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("gymEquipmentProfiles")?.let { arr ->
                val existing = dao.getGymEquipmentProfilesOnce().associateBy { it.gymName.lowercase() }.toMutableMap()
                for (i in 0 until arr.length()) {
                    val eq = arr.getJSONObject(i)
                    val gym = eq.optString("gymName")
                    if (gym.isNotBlank()) {
                        val cur = existing[gym.lowercase()]
                        dao.upsertGymEquipmentProfile(
                            GymEquipmentProfileEntity(
                                id = cur?.id ?: 0L,
                                gymName = gym,
                                isPreferred = eq.optBoolean("isPreferred", false),
                                equipmentCsv = eq.optString("equipmentCsv", ""),
                                busyEquipmentCsv = eq.optString("busyEquipmentCsv", ""),
                                notes = eq.optString("notes", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("gymBagItems")?.let { arr ->
                val existing = dao.getGymBagItemsOnce().map { it.label.lowercase() }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    val label = b.optString("label")
                    if (label.isNotBlank() && label.lowercase() !in existing) {
                        dao.upsertGymBagItem(
                            GymBagItemEntity(
                                label = label,
                                isChecked = b.optBoolean("isChecked", false),
                                isDefault = b.optBoolean("isDefault", false),
                                sortOrder = b.optInt("sortOrder", 20)
                            )
                        )
                        existing.add(label.lowercase())
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("trainerFeedback")?.let { arr ->
                val existing = dao.getTrainerFeedbackOnce().map { "${it.localDate}_${it.trainerName}_${it.feedbackSummary}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val tf = arr.getJSONObject(i)
                    val date = tf.optString("localDate")
                    val trainer = tf.optString("trainerName")
                    val summary = tf.optString("feedbackSummary")
                    val sig = "${date}_${trainer}_$summary"
                    if (summary.isNotBlank() && sig !in existing) {
                        dao.upsertTrainerFeedback(
                            TrainerFeedbackEntity(
                                localDate = date,
                                trainerName = trainer,
                                exerciseId = tf.optString("exerciseId", ""),
                                exerciseName = tf.optString("exerciseName", ""),
                                sessionId = tf.optLongOrNull("sessionId"),
                                feedbackSummary = summary,
                                formCorrections = tf.optString("formCorrections", ""),
                                techniqueReminders = tf.optString("techniqueReminders", ""),
                                suggestedAlternative = tf.optString("suggestedAlternative", ""),
                                personalNotes = tf.optString("personalNotes", ""),
                                createdAt = tf.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            // Phase 5.5 restore (fully optional so v1-v4 backups restore cleanly)
            root.optJSONObject("personalizationProfile")?.let { pp ->
                dao.upsertPersonalizationProfile(
                    UserPersonalizationProfileEntity(
                        id = 1,
                        preferredName = pp.optString("preferredName", ""),
                        dateOfBirthIso = pp.optString("dateOfBirthIso", ""),
                        genderIdentity = pp.optString("genderIdentity", "PREFER_NOT_TO_SAY"),
                        physiologicalSexForEquations = pp.optString("physiologicalSexForEquations", "UNSPECIFIED"),
                        unitSystem = pp.optString("unitSystem", "METRIC"),
                        primaryGoal = pp.optString("primaryGoal", "GENERAL_FITNESS"),
                        secondaryGoalsCsv = pp.optString("secondaryGoalsCsv", ""),
                        experienceLevel = pp.optString("experienceLevel", "BEGINNER"),
                        availableTrainingDays = pp.optInt("availableTrainingDays", 4),
                        sessionDurationMin = pp.optInt("sessionDurationMin", 45),
                        trainingLocation = pp.optString("trainingLocation", "GYM"),
                        availableEquipmentCsv = pp.optString("availableEquipmentCsv", "GYM_FULL"),
                        preferredExercisesCsv = pp.optString("preferredExercisesCsv", ""),
                        musclePrioritiesCsv = pp.optString("musclePrioritiesCsv", "BALANCED"),
                        injuriesRestrictionsCsv = pp.optString("injuriesRestrictionsCsv", ""),
                        occupationActivityLevel = pp.optString("occupationActivityLevel", "MODERATE"),
                        mealPrepMinutes = pp.optInt("mealPrepMinutes", 30),
                        allergiesCsv = pp.optString("allergiesCsv", ""),
                        householdFoodsCsv = pp.optString("householdFoodsCsv", ""),
                        mealFrequency = pp.optInt("mealFrequency", 3),
                        regionalCuisine = pp.optString("regionalCuisine", "Indian"),
                        monthlyFoodBudgetInr = pp.optDouble("monthlyFoodBudgetInr", 0.0),
                        monthlySupplementBudgetInr = pp.optDouble("monthlySupplementBudgetInr", 0.0),
                        transformationPath = pp.optString("transformationPath", "FOUNDATION"),
                        characterAppearanceStyle = pp.optString("characterAppearanceStyle", "NEUTRAL_WARRIOR"),
                        usesManualMacroOverrides = pp.optBoolean("usesManualMacroOverrides", false),
                        safetyFlagsCsv = pp.optString("safetyFlagsCsv", ""),
                        profileCompleted = pp.optBoolean("profileCompleted", true),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONArray("nutritionTargetHistory")?.let { arr ->
                val existing = dao.getNutritionTargetHistoryOnce().map { "${it.effectiveDateIso}_${it.calories}_${it.source}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val h = arr.getJSONObject(i)
                    val date = h.optString("effectiveDateIso")
                    val cal = h.optInt("calories", 2000)
                    val src = h.optString("source", "CALCULATED")
                    val sig = "${date}_${cal}_$src"
                    if (date.isNotBlank() && sig !in existing) {
                        dao.insertNutritionTargetHistory(
                            NutritionTargetHistoryEntity(
                                effectiveDateIso = date,
                                calories = cal,
                                proteinMinG = h.optInt("proteinMinG", 80),
                                proteinTargetG = h.optInt("proteinTargetG", 110),
                                proteinHighG = h.optInt("proteinHighG", 130),
                                carbsG = h.optInt("carbsG", 220),
                                fatG = h.optInt("fatG", 60),
                                fibreG = h.optInt("fibreG", 28),
                                waterMl = h.optInt("waterMl", 2500),
                                source = src,
                                methodologySummary = h.optString("methodologySummary", ""),
                                createdAt = h.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONObject("womensWellnessPreferences")?.let { wp ->
                dao.upsertWomensWellnessPreferences(
                    WomensWellnessPreferencesEntity(
                        id = 1,
                        moduleEnabled = wp.optBoolean("moduleEnabled", false),
                        irregularCycleMode = wp.optBoolean("irregularCycleMode", false),
                        privateCycleRemindersEnabled = wp.optBoolean("privateCycleRemindersEnabled", false),
                        showOnWidgets = false, // Always enforce widget exclusion on restore
                        shareWithAiConsent = false,
                        trackPcos = wp.optBoolean("trackPcos", false),
                        trackEndometriosis = wp.optBoolean("trackEndometriosis", false),
                        trackPerimenopause = wp.optBoolean("trackPerimenopause", false),
                        trackMenopause = wp.optBoolean("trackMenopause", false),
                        pregnancySafetyMode = wp.optBoolean("pregnancySafetyMode", false),
                        postpartumRecoveryMode = wp.optBoolean("postpartumRecoveryMode", false),
                        breastfeedingNutritionMode = wp.optBoolean("breastfeedingNutritionMode", false),
                        adaptiveTrainingSuggestionsEnabled = wp.optBoolean("adaptiveTrainingSuggestionsEnabled", true),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                imported++
            }

            root.optJSONArray("menstrualCycles")?.let { arr ->
                val existing = dao.getMenstrualCyclesOnce().map { "${it.startDateIso}_${it.endDateIso.orEmpty()}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val mc = arr.getJSONObject(i)
                    val start = mc.optString("startDateIso")
                    val end = if (mc.has("endDateIso") && !mc.isNull("endDateIso")) mc.optString("endDateIso") else null
                    val sig = "${start}_${end.orEmpty()}"
                    if (start.isNotBlank() && sig !in existing) {
                        dao.upsertMenstrualCycle(
                            MenstrualCycleEntity(
                                startDateIso = start,
                                endDateIso = end,
                                cycleLengthDays = mc.optIntOrNull("cycleLengthDays"),
                                bleedingIntensity = mc.optString("bleedingIntensity", "MODERATE"),
                                isIrregularFlag = mc.optBoolean("isIrregularFlag", false),
                                notes = mc.optString("notes", ""),
                                createdAt = mc.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("wellnessSymptomLogs")?.let { arr ->
                val existing = dao.getWellnessSymptomLogsOnce().map { "${it.localDate}_${it.createdAt}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val ws = arr.getJSONObject(i)
                    val date = ws.optString("localDate")
                    val ts = ws.optLong("createdAt", System.currentTimeMillis())
                    val sig = "${date}_$ts"
                    if (date.isNotBlank() && sig !in existing) {
                        dao.upsertWellnessSymptomLog(
                            WellnessSymptomLogEntity(
                                localDate = date,
                                cramps = ws.optInt("cramps", 0),
                                headache = ws.optInt("headache", 0),
                                fatigue = ws.optInt("fatigue", 0),
                                bloating = ws.optInt("bloating", 0),
                                moodScore = ws.optInt("moodScore", 3),
                                cravings = ws.optInt("cravings", 0),
                                appetite = ws.optString("appetite", "NORMAL"),
                                sleepQuality = ws.optInt("sleepQuality", 3),
                                energyLevel = ws.optInt("energyLevel", 3),
                                stressLevel = ws.optInt("stressLevel", 3),
                                bleedingIntensity = ws.optString("bleedingIntensity", "NONE"),
                                customSymptomsCsv = ws.optString("customSymptomsCsv", ""),
                                notes = ws.optString("notes", ""),
                                createdAt = ts
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            // Phase 6 restore (optional so v1-v5 backups remain 100% backward-compatible)
            root.optJSONArray("savedMealCombos")?.let { arr ->
                val existingIds = dao.getSavedMealCombosOnce().map { it.id }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val id = c.optString("id")
                    val name = c.optString("name")
                    if (id.isNotBlank() && name.isNotBlank() && id !in existingIds) {
                        dao.upsertSavedMealCombo(
                            SavedMealComboEntity(
                                id = id,
                                name = name,
                                mealCategory = c.optString("mealCategory", "Lunch"),
                                itemsJson = c.optString("itemsJson", "[]"),
                                totalKcal = c.optDouble("totalKcal", 0.0),
                                totalProteinG = c.optDouble("totalProteinG", 0.0),
                                totalCarbsG = c.optDouble("totalCarbsG", 0.0),
                                totalFatG = c.optDouble("totalFatG", 0.0),
                                totalFibreG = c.optDouble("totalFibreG", 0.0),
                                useCount = c.optInt("useCount", 1),
                                isFavourite = c.optBoolean("isFavourite", false),
                                lastUsedAt = c.optLong("lastUsedAt", System.currentTimeMillis()),
                                createdAt = c.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        existingIds.add(id)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("packagedFoodBarcodes")?.let { arr ->
                val existingBarcodes = dao.getPackagedFoodBarcodesOnce().map { it.barcode }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    val barcode = b.optString("barcode")
                    val productName = b.optString("productName")
                    if (barcode.isNotBlank() && productName.isNotBlank() && barcode !in existingBarcodes) {
                        dao.upsertPackagedFoodBarcode(
                            PackagedFoodBarcodeEntity(
                                barcode = barcode,
                                productName = productName,
                                brand = b.optString("brand", ""),
                                servingSizeG = b.optDouble("servingSizeG", 100.0),
                                kcalPer100g = b.optDouble("kcalPer100g", 0.0),
                                proteinPer100g = b.optDouble("proteinPer100g", 0.0),
                                carbsPer100g = b.optDouble("carbsPer100g", 0.0),
                                fatPer100g = b.optDouble("fatPer100g", 0.0),
                                fibrePer100g = b.optDouble("fibrePer100g", 0.0),
                                ingredientsText = b.optString("ingredientsText", ""),
                                sourceLabel = b.optString("sourceLabel", "Restored"),
                                updatedAt = b.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        existingBarcodes.add(barcode)
                        imported++
                    } else skipped++
                }
            }

            // Phase 5.8F restore (optional so v1–v6 backups remain 100% backward-compatible)
            root.optJSONArray("bodyDiscomfortReports")?.let { arr ->
                val existing = dao.getBodyDiscomfortReportsOnce()
                    .map { "${it.localDate}_${it.bodyRegion}_${it.side}_${it.timestamp}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val r = arr.getJSONObject(i)
                    val date = r.optString("localDate")
                    val region = r.optString("bodyRegion")
                    val side = r.optString("side", "BILATERAL")
                    val ts = r.optLong("timestamp", System.currentTimeMillis())
                    val sig = "${date}_${region}_${side}_$ts"
                    if (date.isNotBlank() && region.isNotBlank() && sig !in existing) {
                        dao.upsertBodyDiscomfortReport(
                            BodyDiscomfortReportEntity(
                                localDate = date,
                                bodyRegion = region,
                                side = side,
                                reportKind = r.optString("reportKind", "SORENESS"),
                                severity = r.optInt("severity", 2).coerceIn(1, 5),
                                onset = r.optString("onset", "GRADUAL"),
                                durationLabel = r.optString("durationLabel", ""),
                                triggeringMovement = r.optString("triggeringMovement", ""),
                                hasSwelling = r.optBoolean("hasSwelling", false),
                                notes = r.optString("notes", ""),
                                isClinicianRestriction = r.optBoolean("isClinicianRestriction", false),
                                isActive = r.optBoolean("isActive", true),
                                timestamp = ts
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("workoutReadinessCheckins")?.let { arr ->
                val existing = dao.getWorkoutReadinessCheckinsOnce()
                    .map { "${it.localDate}_${it.timestamp}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val date = c.optString("localDate")
                    val ts = c.optLong("timestamp", System.currentTimeMillis())
                    val sig = "${date}_$ts"
                    if (date.isNotBlank() && sig !in existing) {
                        dao.insertWorkoutReadinessCheckin(
                            WorkoutReadinessCheckinEntity(
                                sessionId = c.optLongOrNull("sessionId"),
                                localDate = date,
                                sleepHours = c.optDoubleOrNull("sleepHours"),
                                sleepDataSource = c.optString("sleepDataSource", "MISSING"),
                                energyRating = c.optInt("energyRating", 3).coerceIn(1, 5),
                                sorenessRating = c.optInt("sorenessRating", 2).coerceIn(1, 5),
                                fatigueRating = c.optInt("fatigueRating", 2).coerceIn(1, 5),
                                jointDiscomfortPresent = c.optBoolean("jointDiscomfortPresent", false),
                                availableMinutes = c.optInt("availableMinutes", 45),
                                redFlagsCsv = c.optString("redFlagsCsv", ""),
                                affectedRegionsCsv = c.optString("affectedRegionsCsv", ""),
                                guardianDecisionState = c.optString("guardianDecisionState", "NO_REPORTED_CONCERN"),
                                notes = c.optString("notes", ""),
                                timestamp = ts
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            root.optJSONArray("workoutLifecycleLogs")?.let { arr ->
                val existing = dao.getWorkoutLifecycleLogsOnce()
                    .map { "${it.localDate}_${it.phase}_${it.timestamp}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    val date = l.optString("localDate")
                    val phase = l.optString("phase")
                    val ts = l.optLong("timestamp", System.currentTimeMillis())
                    val sig = "${date}_${phase}_$ts"
                    if (date.isNotBlank() && phase.isNotBlank() && sig !in existing) {
                        dao.insertWorkoutLifecycleLog(
                            WorkoutLifecycleLogEntity(
                                sessionId = l.optLongOrNull("sessionId"),
                                localDate = date,
                                phase = phase,
                                status = l.optString("status", "COMPLETED"),
                                durationSec = l.optInt("durationSec", 0),
                                completedItemsCsv = l.optString("completedItemsCsv", ""),
                                stopReason = l.optString("stopReason", ""),
                                xpAwarded = l.optInt("xpAwarded", 0),
                                timestamp = ts
                            )
                        )
                        existing.add(sig)
                        imported++
                    } else skipped++
                }
            }

            // Phase 7 — Schema v8 optional restore (v1-v7 backups simply omit these keys safely)
            root.optJSONObject("characterEquipmentLoadout")?.let { c ->
                dao.upsertCharacterLoadout(
                    CharacterEquipmentLoadoutEntity(
                        id = 1,
                        armorFinishId = c.optString("armorFinishId", "default_rank"),
                        crownStyleId = c.optString("crownStyleId", "default_rank"),
                        capeStyleId = c.optString("capeStyleId", "default_rank"),
                        auraColorId = c.optString("auraColorId", "default_rank"),
                        pedestalStyleId = c.optString("pedestalStyleId", "default_rank"),
                        idlePoseId = c.optString("idlePoseId", "idle_breathing"),
                        renderModePreference = c.optString("renderModePreference", "live_3d"),
                        hideVirtualAttributes = c.optBoolean("hideVirtualAttributes", false),
                        compactDashboardMode = c.optBoolean("compactDashboardMode", false),
                        updatedAt = c.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                imported++
            }

            root.optJSONArray("unlockedCosmetics")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val u = arr.getJSONObject(i)
                    val cid = u.optString("cosmeticId")
                    if (cid.isNotBlank()) {
                        val rowId = dao.insertUnlockedCosmetic(
                            UnlockedCosmeticEntity(
                                cosmeticId = cid,
                                slotType = u.optString("slotType", "ARMOR_FINISH"),
                                displayName = u.optString("displayName", cid),
                                unlockSource = u.optString("unlockSource", "Restored Backup"),
                                unlockedAt = u.optLong("unlockedAt", System.currentTimeMillis())
                            )
                        )
                        if (rowId != -1L) imported++ else skipped++
                    }
                }
            }

            root.optJSONArray("skillTreeNodes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val n = arr.getJSONObject(i)
                    val nid = n.optString("nodeId")
                    if (nid.isNotBlank()) {
                        dao.upsertSkillTreeNode(
                            SkillTreeNodeEntity(
                                nodeId = nid,
                                branch = n.optString("branch", "STRENGTH"),
                                title = n.optString("title", nid),
                                description = n.optString("description", ""),
                                unlocked = n.optBoolean("unlocked", false),
                                unlockedAt = n.optLongOrNull("unlockedAt"),
                                requiredXp = n.optInt("requiredXp", 0),
                                requiredCondition = n.optString("requiredCondition", "")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("rpgQuests")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val q = arr.getJSONObject(i)
                    val qid = q.optString("questId")
                    if (qid.isNotBlank()) {
                        dao.upsertRpgQuest(
                            RpgQuestEntity(
                                questId = qid,
                                cadence = q.optString("cadence", "DAILY"),
                                category = q.optString("category", "TRAINING"),
                                title = q.optString("title", qid),
                                description = q.optString("description", ""),
                                targetCount = q.optInt("targetCount", 1),
                                currentProgress = q.optInt("currentProgress", 0),
                                rewardXp = q.optInt("rewardXp", 50),
                                rewardCosmeticId = q.optString("rewardCosmeticId", "").takeIf { it.isNotBlank() },
                                status = q.optString("status", "ACTIVE"),
                                createdDateIso = q.optString("createdDateIso", ""),
                                expiresDateIso = q.optString("expiresDateIso", ""),
                                completedAt = q.optLongOrNull("completedAt")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("rpgCampaigns")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val cp = arr.getJSONObject(i)
                    val cpid = cp.optString("campaignId")
                    if (cpid.isNotBlank()) {
                        dao.upsertRpgCampaign(
                            RpgCampaignEntity(
                                campaignId = cpid,
                                title = cp.optString("title", cpid),
                                bossTitle = cp.optString("bossTitle", ""),
                                themeBranch = cp.optString("themeBranch", "CONSISTENCY"),
                                totalMilestones = cp.optInt("totalMilestones", 5),
                                completedMilestones = cp.optInt("completedMilestones", 0),
                                status = cp.optString("status", "NOT_STARTED"),
                                isPaused = cp.optBoolean("isPaused", false),
                                startedDateIso = cp.optString("startedDateIso", ""),
                                completedAt = cp.optLongOrNull("completedAt")
                            )
                        )
                        imported++
                    }
                }
            }

            root.optJSONArray("rpgRewardEvents")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val ev = arr.getJSONObject(i)
                    val eid = ev.optString("eventId")
                    if (eid.isNotBlank()) {
                        val inserted = dao.insertRpgRewardEvent(
                            RpgRewardEventEntity(
                                eventId = eid,
                                sourceType = ev.optString("sourceType", "QUEST"),
                                sourceRefId = ev.optString("sourceRefId", ""),
                                xpAwarded = ev.optInt("xpAwarded", 0),
                                cosmeticAwardedId = ev.optString("cosmeticAwardedId", "").takeIf { it.isNotBlank() },
                                reactionClip = ev.optString("reactionClip", ""),
                                createdAt = ev.optLong("createdAt", System.currentTimeMillis()),
                                undone = ev.optBoolean("undone", false)
                            )
                        )
                        if (inserted != -1L) imported++ else skipped++
                    }
                }
            }

            root.optJSONObject("automationPreferences")?.let { ap ->
                dao.upsertAutomationPreferences(
                    AutomationPreferencesEntity(
                        id = 1,
                        morningBriefingEnabled = ap.optBoolean("morningBriefingEnabled", true),
                        smartTrainingPrepEnabled = ap.optBoolean("smartTrainingPrepEnabled", true),
                        smartNutritionPrepEnabled = ap.optBoolean("smartNutritionPrepEnabled", true),
                        autoSummariesEnabled = ap.optBoolean("autoSummariesEnabled", true),
                        coachContextEnabled = ap.optBoolean("coachContextEnabled", true),
                        rpgMicroMotionEnabled = ap.optBoolean("rpgMicroMotionEnabled", true),
                        hapticsEnabled = ap.optBoolean("hapticsEnabled", false),
                        soundFxEnabled = ap.optBoolean("soundFxEnabled", false),
                        morningBriefingHour = ap.optInt("morningBriefingHour", 7),
                        updatedAt = ap.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                imported++
            }

            // Phase 6.3 — Schema v9 optional restore (v1-v8 backups simply omit exerciseTimerStates)
            root.optJSONArray("exerciseTimerStates")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val ts = arr.getJSONObject(i)
                    val oldSession = ts.optLong("sessionId", -1L)
                    val mappedSessionId = sessionIdMap[oldSession] ?: continue
                    val oldSet = ts.optLong("setId", 0L)
                    val mappedSet = if (oldSet == 0L) 0L else restoredDraftSets[oldSet] ?: continue
                    val key = if (mappedSet > 0) {
                        com.example.core.ExerciseTimerEngine.createKey(mappedSessionId, mappedSet)
                    } else {
                        val prefix = "phase_" + oldSession + "_"
                        val original = ts.optString("timerKey")
                        if (!original.startsWith(prefix)) continue
                        "phase_" + mappedSessionId + "_" + original.removePrefix(prefix)
                    }
                    if (dao.getExerciseTimerStateByKey(key) == null) {
                        dao.upsertExerciseTimerState(
                            ExerciseTimerStateEntity(
                                timerKey = key,
                                sessionId = mappedSessionId,
                                setId = mappedSet,
                                exerciseId = ts.optString("exerciseId", ""),
                                mode = ts.optString("mode", "COUNTDOWN"),
                                targetSec = ts.optInt("targetSec", 45),
                                elapsedBeforePauseMs = ts.optLong("elapsedBeforePauseMs", 0L),
                                startedAtMs = null,
                                isRunning = false, // Restored timers never auto-resume blindly in background
                                currentSide = ts.optString("currentSide", "NONE"),
                                leftElapsedSec = ts.optInt("leftElapsedSec", 0),
                                rightElapsedSec = ts.optInt("rightElapsedSec", 0),
                                autoSwitchSide = ts.optBoolean("autoSwitchSide", false),
                                soundEnabled = ts.optBoolean("soundEnabled", false),
                                hapticEnabled = ts.optBoolean("hapticEnabled", true),
                                updatedAt = ts.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        imported++
                    }
                }
            }

            // Merge imports may omit either section. Reset destination permissions in the same transaction.
            dao.clearAiConsent()
            dao.clearWellnessConsent()
            RestoreResult(
                success = true,
                summary = "Backup v${validation.schemaVersion} restored safely ($imported merged, $skipped duplicates skipped). AI permissions are off.",
                importedCount = imported,
                skippedDuplicates = skipped
            )
        }

        return try {
            if (db == null || db.dao() !== dao) return RestoreResult(false, "Restore requires the matching Room database.")
            db.withTransaction { runner() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            RestoreResult(false, "Backup restore failed safely (rolled back): ${e.localizedMessage ?: "Malformed JSON"}")
        }
    }

    /**
     * Writes a complete ZIP archive containing JSON backup + all CSV exports + schedule ICS + local private photos
     * directly to an OutputStream (works cleanly with Storage Access Framework CreateDocument Uri!).
     */
    suspend fun exportCompleteZipArchive(
        context: Context,
        dao: BeastDao,
        outStream: OutputStream,
        includeSensitiveWomensHealth: Boolean = false
    ): Int {
        var entryCount = 0
        ZipOutputStream(outStream).use { zos ->
            fun addTextEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                entryCount++
            }

            addTextEntry("beast_mode_full_backup.json", exportFullBackupJson(dao, includeSensitiveWomensHealth))
            addTextEntry("csv/measurements.csv", exportMeasurementsCsv(dao))
            addTextEntry("csv/nutrition.csv", exportNutritionCsv(dao))
            addTextEntry("csv/workouts.csv", exportWorkoutsCsv(dao))
            addTextEntry("csv/expenses.csv", exportExpensesCsv(dao))
            addTextEntry("csv/gym_attendance.csv", exportAttendanceCsv(dao))
            addTextEntry("csv/cult_classes.csv", exportCultClassesCsv(dao))
            addTextEntry("csv/trainer_feedback.csv", exportTrainerFeedbackCsv(dao))
            addTextEntry("schedule/beast_schedule.ics", exportScheduleIcs(dao.getScheduleBlocksOnce()))
            val cultClasses = dao.getCultClassPlansOnce()
            if (cultClasses.isNotEmpty()) {
                addTextEntry("schedule/cult_planned_classes.ics", exportCultClassesIcs(cultClasses))
            }

            // Bundle private progress photos & InBody scan photos if present on disk
            val photoFiles = mutableSetOf<File>()
            dao.getProgressPhotosOnce().forEach { ph ->
                val f = File(ph.filePath)
                if (f.exists() && f.isFile) photoFiles.add(f)
            }
            dao.getInBodyReportsOnce().forEach { ib ->
                ib.photoPath?.let { path ->
                    val f = File(path)
                    if (f.exists() && f.isFile) photoFiles.add(f)
                }
            }
            dao.getVisionBoardItemsOnce().forEach { vb ->
                vb.imagePath?.let { path ->
                    val f = File(path)
                    if (f.exists() && f.isFile) photoFiles.add(f)
                }
            }
            photoFiles.forEach { file ->
                runCatching {
                    zos.putNextEntry(ZipEntry("photos/${file.name}"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                    entryCount++
                }
            }
        }
        return entryCount
    }

    suspend fun exportMeasurementsCsv(dao: BeastDao): String = buildString {
        appendLine("date,weight_kg,body_fat_pct,skeletal_muscle_kg,waist_cm,hip_cm,chest_cm,shoulders_cm,notes")
        dao.getMeasurementsOnce().forEach { m ->
            appendLine("${m.localDate},${m.weightKg ?: ""},${m.bodyFatPct ?: ""},${m.skeletalMuscleKg ?: ""},${m.waistCm ?: ""},${m.hipCm ?: ""},${m.chestCm ?: ""},${m.shouldersCm ?: ""},\"${m.notes.replace("\"", "'")}\"")
        }
    }

    suspend fun exportNutritionCsv(dao: BeastDao): String = buildString {
        appendLine("date,meal_category,food_name,quantity,unit,kcal,protein_g,carbs_g,fat_g,fibre_g,cost_inr,household")
        dao.getFoodLogsOnce().forEach { f ->
            appendLine("${f.localDate},${f.mealCategory},\"${f.foodName.replace("\"", "'")}\",${f.quantityAmount},${f.unitLabel},${f.kcal},${f.proteinG},${f.carbsG},${f.fatG},${f.fibreG},${f.costInr},${f.isHousehold}")
        }
    }

    suspend fun exportWorkoutsCsv(dao: BeastDao): String = buildString {
        appendLine("date,workout_title,mode,working_sets,total_reps,volume_kg,notes")
        dao.getSessionsOnce().filter { it.isCompleted }.forEach { s ->
            appendLine("${s.localDate},\"${s.templateTitle.replace("\"", "'")}\",${s.mode},${s.totalWorkingSets},${s.totalReps},${s.totalVolumeKg},\"${s.notes.replace("\"", "'")}\"")
        }
    }

    suspend fun exportExpensesCsv(dao: BeastDao): String = buildString {
        appendLine("date,item,category,quantity,amount_inr,recurring,payer,notes")
        dao.getExpensesOnce().forEach { e ->
            appendLine("${e.localDate},\"${e.item.replace("\"", "'")}\",${e.category},\"${e.quantity}\",${e.amountInr},${e.isRecurring},${e.payerType},\"${e.notes.replace("\"", "'")}\"")
        }
    }

    suspend fun exportAttendanceCsv(dao: BeastDao): String = buildString {
        appendLine("date,check_in,check_out,duration_min,gym_location,visit_type,source_label,linked_session_id,notes")
        dao.getGymAttendanceOnce().forEach { a ->
            appendLine("${a.localDate},${a.checkInTime},${a.checkOutTime},${a.durationMin},\"${a.gymLocation.replace("\"", "'")}\",${a.visitType},\"${a.sourceLabel}\",${a.linkedSessionId ?: ""},\"${a.notes.replace("\"", "'")}\"")
        }
    }

    suspend fun exportCultClassesCsv(dao: BeastDao): String = buildString {
        appendLine("date,start_time,duration_min,activity_type,class_name,gym_location,instructor,booking_status,attendance_status,source,recovery_note")
        dao.getCultClassPlansOnce().forEach { c ->
            appendLine("${c.localDate},${c.startTime},${c.durationMin},${c.activityType},\"${c.className.replace("\"", "'")}\",\"${c.gymLocation.replace("\"", "'")}\",\"${c.instructor.replace("\"", "'")}\",${c.bookingStatus},${c.attendanceStatus},\"${c.sourceLabel}\",\"${c.recoveryNote.replace("\"", "'")}\"")
        }
    }

    suspend fun exportTrainerFeedbackCsv(dao: BeastDao): String = buildString {
        appendLine("date,trainer_name,exercise_name,feedback_summary,form_corrections,technique_reminders,suggested_alternative,personal_notes")
        dao.getTrainerFeedbackOnce().forEach { tf ->
            appendLine("${tf.localDate},\"${tf.trainerName.replace("\"", "'")}\",\"${tf.exerciseName.replace("\"", "'")}\",\"${tf.feedbackSummary.replace("\"", "'")}\",\"${tf.formCorrections.replace("\"", "'")}\",\"${tf.techniqueReminders.replace("\"", "'")}\",\"${tf.suggestedAlternative.replace("\"", "'")}\",\"${tf.personalNotes.replace("\"", "'")}\"")
        }
    }

    fun exportCultClassesIcs(classes: List<CultClassPlanEntity>): String = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Project Beast Mode//Cult Command Centre//EN")
        classes.forEachIndexed { idx, c ->
            val dateStamp = c.localDate.replace("-", "")
            val timeParts = c.startTime.split(":")
            val hh = timeParts.getOrNull(0)?.padStart(2, '0') ?: "06"
            val mm = timeParts.getOrNull(1)?.padStart(2, '0') ?: "00"
            val startMinTotal = (hh.toIntOrNull() ?: 6) * 60 + (mm.toIntOrNull() ?: 0)
            val endMinTotal = (startMinTotal + c.durationMin.coerceAtLeast(15)).coerceAtMost(23 * 60 + 59)
            val endHh = (endMinTotal / 60).toString().padStart(2, '0')
            val endMm = (endMinTotal % 60).toString().padStart(2, '0')
            appendLine("BEGIN:VEVENT")
            appendLine("UID:beast-cult-class-${c.id}-$idx-$dateStamp@beastmode.local")
            appendLine("SUMMARY:Cult Class (${c.bookingStatus}): ${c.className} [${c.activityType}]")
            if (c.gymLocation.isNotBlank()) appendLine("LOCATION:${c.gymLocation}")
            appendLine("DESCRIPTION:Instructor: ${c.instructor.ifBlank { "TBD" }} | Status: ${c.bookingStatus} | ${c.recoveryNote}")
            appendLine("DTSTART:${dateStamp}T${hh}${mm}00")
            appendLine("DTEND:${dateStamp}T${endHh}${endMm}00")
            appendLine("END:VEVENT")
        }
        appendLine("END:VCALENDAR")
    }

    fun exportScheduleIcs(blocks: List<ScheduleBlockEntity>): String = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Project Beast Mode//Personal Fitness OS//EN")
        val todayStamp = DateUtils.todayIso().replace("-", "")
        blocks.forEachIndexed { idx, b ->
            appendLine("BEGIN:VEVENT")
            appendLine("UID:beast-schedule-$idx-$todayStamp@beastmode.local")
            appendLine("SUMMARY:Beast Mode — ${b.title} (${b.timeLabel})")
            appendLine("DESCRIPTION:${b.category}: ${b.notes}")
            appendLine("DTSTART;VALUE=DATE:$todayStamp")
            appendLine("RRULE:FREQ=DAILY")
            appendLine("END:VEVENT")
        }
        appendLine("END:VCALENDAR")
    }

    /**
     * Generates a password-protected authenticated encrypted backup (AES-256-GCM + PBKDF2-HMAC-SHA256)
     * strictly in memory with zero plaintext temporary files.
     */
    suspend fun exportEncryptedBackup(
        dao: BeastDao,
        password: CharArray,
        includeSensitiveWomensHealth: Boolean = false
    ): EncryptedBackupCrypto.EncryptResult {
        val rawJson = exportFullBackupJson(dao, includeSensitiveWomensHealth)
        return EncryptedBackupCrypto.encryptJsonPayload(rawJson, password)
    }

    /**
     * Decrypts and authenticates an encrypted backup in memory FIRST, validates JSON structure,
     * and only then restores atomically inside Room transaction — leaving existing data 100%
     * untouched on wrong password, header tampering, or corrupted payload.
     */
    suspend fun restoreEncryptedBackupAtomic(
        dao: BeastDao,
        encryptedEnvelope: String,
        password: CharArray,
        db: BeastDatabase? = null
    ): RestoreResult {
        return when (val dec = EncryptedBackupCrypto.decryptJsonPayload(encryptedEnvelope, password)) {
            is EncryptedBackupCrypto.DecryptResult.Success -> {
                restoreBackupJson(dao, dec.plaintextJson, db)
            }
            is EncryptedBackupCrypto.DecryptResult.WrongPasswordOrCorrupted -> {
                RestoreResult(false, dec.reason)
            }
            is EncryptedBackupCrypto.DecryptResult.CorruptedFormat -> {
                RestoreResult(false, dec.reason)
            }
            is EncryptedBackupCrypto.DecryptResult.UnsupportedVersion -> {
                RestoreResult(false, "Unsupported encrypted backup version (v${dec.foundVersion}).")
            }
        }
    }

    fun writeExportFile(context: Context, fileName: String, content: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, fileName).apply { writeText(content) }
    }

    /** Compresses and saves a picked photo privately into app-internal filesDir (never public gallery). */
    fun saveCompressedPrivatePhoto(context: Context, sourceUri: Uri, folder: String = "progress_photos"): String? {
        return runCatching {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return null
            val original = BitmapFactory.decodeStream(input)
            input.close()
            if (original == null) return null

            val maxDim = 1280f
            val scale = min(1f, min(maxDim / original.width, maxDim / original.height))
            val resized = if (scale < 1f) {
                original.scale(
                    width = (original.width * scale).toInt().coerceAtLeast(1),
                    height = (original.height * scale).toInt().coerceAtLeast(1),
                    filter = true
                )
            } else original

            val dir = File(context.filesDir, folder).apply { mkdirs() }
            val outFile = File(dir, "beast_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                resized.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (resized !== original) resized.recycle()
            original.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    /** Compresses and saves an in-memory Bitmap privately into app-internal filesDir (never public gallery). */
    fun saveCompressedPrivateBitmap(context: Context, bitmap: Bitmap, folder: String = "inbody_scans"): String? {
        return runCatching {
            val maxDim = 1440f
            val scale = min(1f, min(maxDim / bitmap.width.coerceAtLeast(1), maxDim / bitmap.height.coerceAtLeast(1)))
            val resized = if (scale < 1f) {
                bitmap.scale(
                    width = (bitmap.width * scale).toInt().coerceAtLeast(1),
                    height = (bitmap.height * scale).toInt().coerceAtLeast(1),
                    filter = true
                )
            } else bitmap

            val dir = File(context.filesDir, folder).apply { mkdirs() }
            val outFile = File(dir, "inbody_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                resized.compress(Bitmap.CompressFormat.JPEG, 84, fos)
            }
            if (resized !== bitmap) resized.recycle()
            outFile.absolutePath
        }.getOrNull()
    }
}
