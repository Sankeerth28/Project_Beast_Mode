package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import com.example.core.AiNutritionEngine
import com.example.core.DateUtils
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BeastDao
import com.example.data.db.FoodItemEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.SavedMealComboEntity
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
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

private const val TAG = "BeastAiNutritionService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

/**
 * Phase 6A & 6F — Optional Firebase AI Logic Nutrition & Meal-Photo Service.
 *
 * Security & Privacy Invariants:
 * 1. Offline-first: deterministic local parser always runs first; Gemini is invoked ONLY when
 *    explicit opt-in consent is granted and daily cap has remaining quota.
 * 2. Separate consents:
 *    - Text AI: requires `aiCoachEnabled && aiConsentGranted`
 *    - Photo AI: requires `aiMealPhotoEnabled && aiMealPhotoConsent`
 * 3. Minimal payload: NEVER transmits menstrual/reproductive logs, progress photos, journal entries,
 *    medical records, or financial data.
 * 4. Structured JSON validation: all AI outputs pass through [AiNutritionEngine.validateAndBuildStructuredAiMeal].
 * 5. Ephemeral photos: meal bitmaps are scaled in memory and never persisted to disk unless user requests it.
 */
class BeastAiNutritionService {

    data class AiMealAnalysisResult(
        val review: AiNutritionEngine.ParsedMealReview,
        val usedCloudAi: Boolean,
        val statusMessage: String,
        val remainingDailyQuota: Int
    )

    private val localQueryCache = ConcurrentHashMap<String, List<AiNutritionEngine.RawAiFoodCandidate>>()

    private val mealSchema = Schema.obj(
        mapOf(
            "mealCategory" to Schema.string("Meal category: Breakfast, Lunch, Evening Snack, Dinner, Pre-Workout, or Post-Workout"),
            "items" to Schema.array(
                Schema.obj(
                    mapOf(
                        "name" to Schema.string("Clear food item name"),
                        "quantity" to Schema.double("Numeric quantity > 0"),
                        "unit" to Schema.string("Unit such as g, ml, piece, katori, bowl, cup, glass, tbsp, tsp, scoop, plate"),
                        "estimatedGrams" to Schema.double("Estimated total weight in grams or ml"),
                        "isRaw" to Schema.boolean("True only if explicitly raw/dry/uncooked"),
                        "kcal" to Schema.double("Estimated calories for total portion"),
                        "proteinG" to Schema.double("Estimated protein grams"),
                        "carbsG" to Schema.double("Estimated carbs grams"),
                        "fatG" to Schema.double("Estimated fat grams"),
                        "fibreG" to Schema.double("Estimated fibre grams"),
                        "confidence" to Schema.double("Confidence 0.1 to 0.95"),
                        "preparationNote" to Schema.string("Short prep note e.g. boiled, grilled, restaurant gravy"),
                        "ambiguityNote" to Schema.string("Optional brief note if oil/sugar/portion is uncertain")
                    ),
                    optionalProperties = listOf("preparationNote", "ambiguityNote")
                )
            )
        ),
        optionalProperties = listOf("mealCategory")
    )

    private val systemPrompt: Content = content {
        text(
            """
            You are a nutrition extraction engine for PROJECT BEAST MODE (Indian & global foods).
            Convert natural-language meal descriptions or meal photos into structured JSON food items.
            Rules:
            - Recognize English, Hindi, Telugu, and regional Indian dishes and household measures (katori ~150g, bowl ~200g, cup ~200ml, glass ~250ml, roti ~35g, idli ~45g, dosa ~80g).
            - Never invent extra items that were not mentioned or visible.
            - For photos, conservatively flag hidden oils, gravies, or unclear portion depth in ambiguityNote and lower confidence accordingly.
            - Keep estimates realistic, evidence-based (IFCT / USDA), and strictly non-negative.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = mealSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy { createModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    /**
     * Analyzes a natural-language meal description.
     * Uses deterministic local parser first; optionally enhances via Gemini AI only if requested,
     * consented, and within daily quota.
     */
    suspend fun analyzeMealText(
        input: String,
        dao: BeastDao,
        catalog: List<FoodItemEntity>,
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity>,
        dietaryPreference: String,
        allergiesCsv: String,
        preferCloudAi: Boolean = false,
        defaultMealCategory: String? = null,
        recipes: List<RecipeEntity> = emptyList(),
        packagedFoods: List<PackagedFoodBarcodeEntity> = emptyList()
    ): AiMealAnalysisResult {
        val today = DateUtils.todayIso()
        val offlineReview = AiNutritionEngine.parseNaturalLanguageMeal(
            input = input,
            catalog = catalog,
            foodLogs = foodLogs,
            savedCombos = savedCombos,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            todayIso = today,
            defaultMealCategory = defaultMealCategory,
            recipes = recipes,
            packagedFoods = packagedFoods
        )

        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        val remaining = remainingQuota(settings, today)

        // Skip cloud call whenever offline parser already resolved everything cleanly and user did not force AI
        val needsAiHelp = preferCloudAi || offlineReview.items.isEmpty() || offlineReview.unresolvedTokens.isNotEmpty()
        if (!needsAiHelp) {
            return AiMealAnalysisResult(
                review = offlineReview,
                usedCloudAi = false,
                statusMessage = "Matched locally with verified nutrition catalog (offline).",
                remainingDailyQuota = remaining
            )
        }

        if (!settings.aiCoachEnabled || !settings.aiConsentGranted) {
            return AiMealAnalysisResult(
                review = offlineReview,
                usedCloudAi = false,
                statusMessage = "Offline parser active. Enable optional AI Nutrition in Settings for cloud food estimation.",
                remainingDailyQuota = remaining
            )
        }

        // Check local verified cache first (saves cost & latency)
        val cacheKey = input.trim().lowercase()
        localQueryCache[cacheKey]?.let { cached ->
            val validated = AiNutritionEngine.validateAndBuildStructuredAiMeal(
                originalInput = input,
                candidates = cached,
                catalog = catalog,
                isPhotoSource = false,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv,
                targetDateIso = offlineReview.targetDateIso,
                defaultMealCategory = defaultMealCategory ?: offlineReview.mealCategory
            )
            return AiMealAnalysisResult(
                review = validated,
                usedCloudAi = false,
                statusMessage = "Loaded from local verified AI cache (0 quota used).",
                remainingDailyQuota = remaining
            )
        }

        if (remaining <= 0) {
            return AiMealAnalysisResult(
                review = offlineReview,
                usedCloudAi = false,
                statusMessage = "Daily AI request limit reached (${settings.aiDailyCap}/day). Showing offline estimate.",
                remainingDailyQuota = 0
            )
        }

        // Minimal, privacy-scrubbed payload: ONLY the food description & meal slot (zero health/journal/finance data)
        val promptText = buildString {
            append("Parse this meal description into structured food items with estimated grams and macros.\n")
            if (!defaultMealCategory.isNullOrBlank()) append("Meal slot hint: $defaultMealCategory\n")
            append("Meal text: ${input.trim().take(400)}")
        }

        return try {
            val jsonText = runStreamWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            incrementDailyQuota(dao, settings, today)
            val candidates = parseAiJsonCandidates(jsonText)
            if (candidates.isNotEmpty()) {
                localQueryCache[cacheKey] = candidates
                val validated = AiNutritionEngine.validateAndBuildStructuredAiMeal(
                    originalInput = input,
                    candidates = candidates,
                    catalog = catalog,
                    isPhotoSource = false,
                    dietaryPreference = dietaryPreference,
                    allergiesCsv = allergiesCsv,
                    targetDateIso = offlineReview.targetDateIso,
                    defaultMealCategory = defaultMealCategory ?: offlineReview.mealCategory
                )
                AiMealAnalysisResult(
                    review = validated,
                    usedCloudAi = true,
                    statusMessage = "AI nutrition preview ready — review quantities and edit before saving.",
                    remainingDailyQuota = max(0, remaining - 1)
                )
            } else {
                AiMealAnalysisResult(
                    review = offlineReview,
                    usedCloudAi = false,
                    statusMessage = "AI returned no valid food items; showing offline estimate instead.",
                    remainingDailyQuota = max(0, remaining - 1)
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "AI meal text analysis failed, falling back offline", e)
            AiMealAnalysisResult(
                review = offlineReview,
                usedCloudAi = false,
                statusMessage = "Offline fallback active (${e.localizedMessage?.take(60) ?: "network unavailable"}). Your text is preserved.",
                remainingDailyQuota = remaining
            )
        }
    }

    /**
     * Analyzes an ephemeral meal photo bitmap using optional Firebase AI Logic.
     * Strictly requires `aiMealPhotoEnabled && aiMealPhotoConsent`. NEVER stores photo to disk.
     */
    suspend fun analyzeMealPhoto(
        bitmap: Bitmap,
        optionalNote: String,
        dao: BeastDao,
        catalog: List<FoodItemEntity>,
        dietaryPreference: String,
        allergiesCsv: String,
        defaultMealCategory: String = AiNutritionEngine.inferMealCategoryFromClock()
    ): AiMealAnalysisResult {
        val today = DateUtils.todayIso()
        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        val remaining = remainingQuota(settings, today)

        if (!settings.aiMealPhotoEnabled || !settings.aiMealPhotoConsent) {
            return AiMealAnalysisResult(
                review = AiNutritionEngine.ParsedMealReview(
                    originalInput = optionalNote.ifBlank { "Meal Photo" },
                    targetDateIso = today,
                    mealCategory = defaultMealCategory,
                    items = emptyList(),
                    overallSource = AiNutritionEngine.NutritionDataSource.AI_PHOTO_ESTIMATE,
                    notes = listOf("Enable optional AI Meal Photo Analysis and grant consent in Settings first.")
                ),
                usedCloudAi = false,
                statusMessage = "AI Meal Photo analysis is OFF. Enable opt-in photo consent in Settings to analyze meal photos.",
                remainingDailyQuota = remaining
            )
        }

        if (remaining <= 0) {
            return AiMealAnalysisResult(
                review = AiNutritionEngine.ParsedMealReview(
                    originalInput = optionalNote.ifBlank { "Meal Photo" },
                    targetDateIso = today,
                    mealCategory = defaultMealCategory,
                    items = emptyList(),
                    overallSource = AiNutritionEngine.NutritionDataSource.AI_PHOTO_ESTIMATE,
                    notes = listOf("Daily AI cap (${settings.aiDailyCap}/day) reached. Log items manually or via text.")
                ),
                usedCloudAi = false,
                statusMessage = "Daily AI request limit reached (${settings.aiDailyCap}/day).",
                remainingDailyQuota = 0
            )
        }

        // Resize transiently in memory to minimize bandwidth & latency; never saved to storage
        val scaledBitmap = downscaleForVision(bitmap, maxDim = 768)
        val multimodalPrompt = content {
            image(scaledBitmap)
            text(
                buildString {
                    append("Identify visible food items on this plate/table and estimate realistic portions in grams and macros for $defaultMealCategory.")
                    append(" Note uncertainty for hidden cooking oil, ghee, sauces, or bowl depth.")
                    if (optionalNote.isNotBlank()) append(" User note: ${optionalNote.trim().take(200)}")
                }
            )
        }

        return try {
            val jsonText = runStreamWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(multimodalPrompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
            incrementDailyQuota(dao, settings, today)
            val candidates = parseAiJsonCandidates(jsonText)
            val validated = AiNutritionEngine.validateAndBuildStructuredAiMeal(
                originalInput = optionalNote.ifBlank { "Meal Photo ($defaultMealCategory)" },
                candidates = candidates,
                catalog = catalog,
                isPhotoSource = true,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv,
                targetDateIso = today,
                defaultMealCategory = defaultMealCategory
            )
            AiMealAnalysisResult(
                review = validated,
                usedCloudAi = true,
                statusMessage = if (validated.items.isNotEmpty()) {
                    "Detected ${validated.items.size} food item(s) — photo macros are estimates. Review & edit before saving."
                } else {
                    "Could not clearly identify foods in this photo. Try better lighting or type items below."
                },
                remainingDailyQuota = max(0, remaining - 1)
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "AI meal photo analysis failed", e)
            AiMealAnalysisResult(
                review = AiNutritionEngine.ParsedMealReview(
                    originalInput = optionalNote.ifBlank { "Meal Photo" },
                    targetDateIso = today,
                    mealCategory = defaultMealCategory,
                    items = emptyList(),
                    overallSource = AiNutritionEngine.NutritionDataSource.AI_PHOTO_ESTIMATE,
                    notes = listOf("Photo analysis unavailable offline or timed out. Type or speak your meal below instead.")
                ),
                usedCloudAi = false,
                statusMessage = "Photo analysis unavailable (${e.localizedMessage?.take(60) ?: "offline"}). Enter items manually.",
                remainingDailyQuota = remaining
            )
        }
    }

    /** Pure JSON parser exposed internally for unit tests. */
    internal fun parseAiJsonCandidates(rawJson: String): List<AiNutritionEngine.RawAiFoodCandidate> {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) return emptyList()
        val list = mutableListOf<AiNutritionEngine.RawAiFoodCandidate>()
        runCatching {
            val root = JSONObject(cleaned)
            val defaultCat = root.optString("mealCategory", "")
            val arr = root.optJSONArray("items") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                if (name.isBlank()) continue
                list.add(
                    AiNutritionEngine.RawAiFoodCandidate(
                        name = name,
                        quantity = o.optDouble("quantity", 1.0),
                        unit = o.optString("unit", "serving"),
                        estimatedGrams = o.optDouble("estimatedGrams", 100.0),
                        isRaw = o.optBoolean("isRaw", false),
                        mealCategory = o.optString("mealCategory", defaultCat),
                        kcal = if (o.has("kcal") && !o.isNull("kcal")) o.optDouble("kcal") else null,
                        proteinG = if (o.has("proteinG") && !o.isNull("proteinG")) o.optDouble("proteinG") else null,
                        carbsG = if (o.has("carbsG") && !o.isNull("carbsG")) o.optDouble("carbsG") else null,
                        fatG = if (o.has("fatG") && !o.isNull("fatG")) o.optDouble("fatG") else null,
                        fibreG = if (o.has("fibreG") && !o.isNull("fibreG")) o.optDouble("fibreG") else null,
                        confidence = o.optDouble("confidence", 0.65).toFloat(),
                        preparationNote = o.optString("preparationNote", ""),
                        ambiguityNote = o.optString("ambiguityNote", "")
                    )
                )
            }
        }
        return list
    }

    private fun remainingQuota(settings: AppSettingsEntity, todayIso: String): Int {
        val used = if (settings.aiDailyRequestDate == todayIso) settings.aiDailyRequestCount else 0
        return max(0, settings.aiDailyCap - used)
    }

    private suspend fun incrementDailyQuota(dao: BeastDao, settings: AppSettingsEntity, todayIso: String) {
        val newCount = if (settings.aiDailyRequestDate == todayIso) settings.aiDailyRequestCount + 1 else 1
        dao.upsertSettings(
            settings.copy(
                aiDailyRequestDate = todayIso,
                aiDailyRequestCount = newCount
            )
        )
    }

    private fun downscaleForVision(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / max(w, h).toFloat()
        return src.scale((w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || "400" in msg || "401" in msg || "403" in msg) return false
            return Regex("""\b(429|500|502|503|504)\b""").containsMatchIn(msg) ||
                listOf("overloaded", "unavailable", "resource_exhausted", "rate limit", "try again", "high demand", "timeout").any { it in msg }
        }
        return false
    }

    private suspend fun <T> runStreamWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI nutrition model timed out, failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary AI nutrition model hit transient failure, failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
