package com.example.data.ai

import android.util.Log
import com.example.core.DateUtils
import com.example.core.InBodyScannerEngine
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BeastDao
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "BeastAiInBodyService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

/**
 * Phase 6.3 — Optional Firebase AI Logic Fallback for Unparsed/Complex InBody Printouts.
 *
 * Security & Privacy Invariants:
 * 1. Invoked ONLY on explicit user button tap AND when `settings.aiInBodyEnabled && settings.aiInBodyConsent`.
 *    Completely isolated from `aiMealPhotoConsent` and `aiCoachEnabled`.
 * 2. Sends ONLY PII-redacted OCR text (`InBodyScannerEngine.redactPiiForCloudAi`). Never transmits
 *    names, member IDs, emails, phone numbers, raw PDFs, or unrelated health tables.
 * 3. Fills ONLY null/missing fields in the draft, tracking filled keys in `aiAssistedFields`
 *    and `Provenance.AI_ASSISTED`.
 * 4. Never logs health measurements or OCR content via Android Logcat.
 */
class BeastAiInBodyService {

    data class AiEnhanceResult(
        val draft: InBodyScannerEngine.ParsedInBodyDraft,
        val usedCloudAi: Boolean,
        val filledCount: Int,
        val statusMessage: String
    )

    private val schema = Schema.obj(
        mapOf(
            "testDate" to Schema.string("ISO date yyyy-MM-dd if printed"),
            "deviceName" to Schema.string("Device model e.g. InBody 270, InBody 570, InBody 770"),
            "heightCm" to Schema.double("Height in cm"),
            "weightKg" to Schema.double("Body weight normalized to kg"),
            "bodyFatPct" to Schema.double("Percent body fat (PBF %)"),
            "skeletalMuscleKg" to Schema.double("Skeletal Muscle Mass (SMM) normalized to kg"),
            "fatMassKg" to Schema.double("Body Fat Mass normalized to kg"),
            "fatFreeMassKg" to Schema.double("Fat Free Mass normalized to kg"),
            "totalBodyWaterL" to Schema.double("Total Body Water in L"),
            "icwL" to Schema.double("Intracellular Water in L"),
            "ecwL" to Schema.double("Extracellular Water in L"),
            "ecwTbwRatio" to Schema.double("ECW/TBW ratio typically 0.35 to 0.43"),
            "bodyProteinKg" to Schema.double("Body Protein in kg"),
            "mineralsKg" to Schema.double("Minerals in kg"),
            "bmi" to Schema.double("Body Mass Index"),
            "waistHipRatio" to Schema.double("Waist-Hip Ratio"),
            "visceralFatLevel" to Schema.integer("Visceral Fat Level integer"),
            "visceralFatAreaCm2" to Schema.double("Visceral Fat Area in cm2"),
            "bmrKcal" to Schema.integer("Basal Metabolic Rate in kcal"),
            "inBodyScore" to Schema.integer("InBody Score out of 100"),
            "smi" to Schema.double("Skeletal Muscle Index kg/m2"),
            "wholeBodyPhaseAngleDeg" to Schema.double("50kHz Whole Body Phase Angle degrees"),
            "targetWeightKg" to Schema.double("Target Weight in kg"),
            "suggestedFatReductionKg" to Schema.double("Fat control kg"),
            "suggestedMuscleAdjustmentKg" to Schema.double("Muscle control kg")
        ),
        optionalProperties = listOf(
            "testDate", "deviceName", "heightCm", "weightKg", "bodyFatPct", "skeletalMuscleKg",
            "fatMassKg", "fatFreeMassKg", "totalBodyWaterL", "icwL", "ecwL", "ecwTbwRatio",
            "bodyProteinKg", "mineralsKg", "bmi", "waistHipRatio", "visceralFatLevel",
            "visceralFatAreaCm2", "bmrKcal", "inBodyScore", "smi", "wholeBodyPhaseAngleDeg",
            "targetWeightKg", "suggestedFatReductionKg", "suggestedMuscleAdjustmentKg"
        )
    )

    private val systemPrompt: Content = content {
        text(
            """
            You are a structured body-composition sheet parser for PROJECT BEAST MODE.
            Extract numeric measurements from the redacted InBody OCR text into JSON.
            Rules:
            - Normalize weights to kg (1 lb = 0.45359237 kg) and heights to cm (1 in = 2.54 cm).
            - Do NOT extract numbers from bottom "Body Composition History" trend columns into main fields.
            - Omit any field not clearly present in the text. Never guess or fabricate values.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    suspend fun enhanceMissingFields(
        redactedOcrText: String,
        currentDraft: InBodyScannerEngine.ParsedInBodyDraft,
        dao: BeastDao
    ): AiEnhanceResult {
        val cleanText = InBodyScannerEngine.redactPiiForCloudAi(redactedOcrText).trim()
        if (cleanText.length < 20) {
            return AiEnhanceResult(
                draft = currentDraft,
                usedCloudAi = false,
                filledCount = 0,
                statusMessage = "Not enough OCR text to run cloud extraction."
            )
        }

        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        if (!settings.aiInBodyEnabled || !settings.aiInBodyConsent) {
            return AiEnhanceResult(
                draft = currentDraft,
                usedCloudAi = false,
                filledCount = 0,
                statusMessage = "InBody Cloud AI is disabled. Enable explicit consent to run optional fallback."
            )
        }

        val today = DateUtils.todayIso()
        val usedToday = if (settings.aiDailyRequestDate == today) settings.aiDailyRequestCount else 0
        if (usedToday >= settings.aiDailyCap) {
            return AiEnhanceResult(
                draft = currentDraft,
                usedCloudAi = false,
                filledCount = 0,
                statusMessage = "Daily AI quota reached ($usedToday/${settings.aiDailyCap}). Edit remaining fields manually."
            )
        }

        return try {
            val jsonString = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream("Extract missing InBody sheet values:\n\n$cleanText").collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }

            if (jsonString.isBlank()) {
                return AiEnhanceResult(currentDraft, usedCloudAi = true, filledCount = 0, statusMessage = "AI returned an empty response.")
            }

            dao.upsertSettings(
                settings.copy(
                    aiDailyRequestDate = today,
                    aiDailyRequestCount = usedToday + 1,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val json = JSONObject(jsonString)
            mergeMissingFields(currentDraft, json)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "InBody AI extraction timed out")
            AiEnhanceResult(currentDraft, usedCloudAi = false, filledCount = 0, statusMessage = "AI request timed out. You can still edit fields manually.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "InBody AI extraction failed: ${e.javaClass.simpleName}")
            AiEnhanceResult(
                currentDraft,
                usedCloudAi = false,
                filledCount = 0,
                statusMessage = "Cloud AI unavailable (${e.javaClass.simpleName}). Local OCR fields preserved."
            )
        }
    }

    private fun mergeMissingFields(
        draft: InBodyScannerEngine.ParsedInBodyDraft,
        json: JSONObject
    ): AiEnhanceResult {
        val aiSet = draft.aiAssistedFields.toMutableSet()
        val prov = draft.fieldProvenance.toMutableMap()
        val conf = draft.fieldConfidence.toMutableMap()
        var filled = 0

        fun optPosDouble(key: String, min: Double, max: Double): Double? {
            if (!json.has(key) || json.isNull(key)) return null
            val v = json.optDouble(key)
            return if (v.isFinite() && v in min..max) v else null
        }

        fun optPosInt(key: String, min: Int, max: Int): Int? {
            if (!json.has(key) || json.isNull(key)) return null
            val v = json.optInt(key, -1)
            return if (v in min..max) v else null
        }

        fun <T> fillIfNull(current: T?, key: String, candidate: T?): T? {
            if (current == null && candidate != null) {
                aiSet += key
                prov[key] = InBodyScannerEngine.Provenance.AI_ASSISTED
                conf[key] = 0.78
                filled++
                return candidate
            }
            return current
        }

        val updated = draft.copy(
            weightKg = fillIfNull(draft.weightKg, "weightKg", optPosDouble("weightKg", 25.0, 300.0)),
            heightCm = fillIfNull(draft.heightCm, "heightCm", optPosDouble("heightCm", 100.0, 240.0)),
            bodyFatPct = fillIfNull(draft.bodyFatPct, "bodyFatPct", optPosDouble("bodyFatPct", 3.0, 70.0)),
            skeletalMuscleKg = fillIfNull(draft.skeletalMuscleKg, "skeletalMuscleKg", optPosDouble("skeletalMuscleKg", 8.0, 110.0)),
            fatMassKg = fillIfNull(draft.fatMassKg, "fatMassKg", optPosDouble("fatMassKg", 1.5, 220.0)),
            fatFreeMassKg = fillIfNull(draft.fatFreeMassKg, "fatFreeMassKg", optPosDouble("fatFreeMassKg", 18.0, 180.0)),
            totalBodyWaterL = fillIfNull(draft.totalBodyWaterL, "totalBodyWaterL", optPosDouble("totalBodyWaterL", 15.0, 120.0)),
            icwL = fillIfNull(draft.icwL, "icwL", optPosDouble("icwL", 8.0, 80.0)),
            ecwL = fillIfNull(draft.ecwL, "ecwL", optPosDouble("ecwL", 4.0, 60.0)),
            ecwTbwRatio = fillIfNull(draft.ecwTbwRatio, "ecwTbwRatio", optPosDouble("ecwTbwRatio", 0.30, 0.50)),
            bodyProteinKg = fillIfNull(draft.bodyProteinKg, "bodyProteinKg", optPosDouble("bodyProteinKg", 3.0, 45.0)),
            mineralsKg = fillIfNull(draft.mineralsKg, "mineralsKg", optPosDouble("mineralsKg", 1.0, 15.0)),
            bmi = fillIfNull(draft.bmi, "bmi", optPosDouble("bmi", 10.0, 70.0)),
            waistHipRatio = fillIfNull(draft.waistHipRatio, "waistHipRatio", optPosDouble("waistHipRatio", 0.55, 1.50)),
            visceralFatLevel = fillIfNull(draft.visceralFatLevel, "visceralFatLevel", optPosInt("visceralFatLevel", 1, 35)),
            visceralFatAreaCm2 = fillIfNull(draft.visceralFatAreaCm2, "visceralFatAreaCm2", optPosDouble("visceralFatAreaCm2", 10.0, 450.0)),
            bmrKcal = fillIfNull(draft.bmrKcal, "bmrKcal", optPosInt("bmrKcal", 700, 5000)),
            inBodyScore = fillIfNull(draft.inBodyScore, "inBodyScore", optPosInt("inBodyScore", 20, 120)),
            smi = fillIfNull(draft.smi, "smi", optPosDouble("smi", 3.0, 18.0)),
            wholeBodyPhaseAngleDeg = fillIfNull(draft.wholeBodyPhaseAngleDeg, "wholeBodyPhaseAngleDeg", optPosDouble("wholeBodyPhaseAngleDeg", 2.0, 14.0)),
            targetWeightKg = fillIfNull(draft.targetWeightKg, "targetWeightKg", optPosDouble("targetWeightKg", 30.0, 220.0)),
            suggestedFatReductionKg = fillIfNull(draft.suggestedFatReductionKg, "suggestedFatReductionKg", optPosDouble("suggestedFatReductionKg", -100.0, 100.0)),
            suggestedMuscleAdjustmentKg = fillIfNull(draft.suggestedMuscleAdjustmentKg, "suggestedMuscleAdjustmentKg", optPosDouble("suggestedMuscleAdjustmentKg", -50.0, 80.0)),
            aiAssistedFields = aiSet,
            fieldProvenance = prov,
            fieldConfidence = conf
        )
        val validated = InBodyScannerEngine.validateAndDerive(updated)
        return AiEnhanceResult(
            draft = validated,
            usedCloudAi = true,
            filledCount = filled,
            statusMessage = if (filled > 0) {
                "Cloud AI filled $filled missing field(s) from redacted OCR text. Review before saving."
            } else {
                "All readable fields were already captured locally."
            }
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "quota", "rate limit", "too many requests")
                    .any { it in msg }
        }
        return false
    }
}
