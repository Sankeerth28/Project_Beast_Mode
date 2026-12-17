package com.example.data.nutrition

import android.util.Log
import com.example.core.BeastCalculations
import com.example.core.FuelScannerIntelligence
import com.example.data.db.BeastDao
import com.example.data.db.PackagedFoodBarcodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Phase 6.2 — Reliable Packaged Food Product Identification Pipeline.
 *
 * Strict lookup order:
 * 1. Barcode Validation (GS1 Mod-10 check digit via [FuelScannerIntelligence.validateBarcode])
 * 2. Local Room Product Database & Previously Verified Cache (`packaged_food_barcodes`)
 * 3. Bundled Offline Indian Packaged-Food Seed Reference
 * 4. Optional Open Food Facts API v2 lookup (free, Open Database License ODbL v1.0,
 *    strictly privacy-preserving: sends ONLY the barcode digits + polite User-Agent,
 *    zero user PII, 4s timeout, caches valid result locally for offline reuse)
 * 5. Unknown Product state -> prompts Nutrition Label Camera OCR or Manual Product Creation.
 *
 * NEVER invents a product or nutritional values from barcode digits.
 */
object BarcodeProductLookupService {

    private const val TAG = "BarcodeProductLookup"
    private const val OFF_USER_AGENT = "ProjectBeastMode-Android/2.3.2-beta (offline-first fitness app; contact: github.com/Sankeerth28)"
    const val OFF_ATTRIBUTION = "Open Food Facts (ODbL v1.0)"

    enum class LookupSource {
        LOCAL_USER_CACHE,
        OFFLINE_INDIAN_CATALOG,
        OPEN_FOOD_FACTS_API,
        UNKNOWN,
        INVALID_BARCODE
    }

    data class ProductLookupResult(
        val normalizedBarcode: String,
        val validation: FuelScannerIntelligence.BarcodeValidationResult,
        val source: LookupSource,
        val product: PackagedFoodBarcodeEntity?,
        val message: String,
        val suggestLabelOcrFallback: Boolean
    )

    /**
     * Executes the full barcode lookup pipeline.
     *
     * @param allowExternalOpenFoodFacts Optional network fallback to Open Food Facts API v2.
     *        Disabled cleanly when offline or when caller prefers strictly local lookup.
     */
    suspend fun lookupBarcode(
        rawBarcode: String,
        dao: BeastDao,
        allowExternalOpenFoodFacts: Boolean = true,
        externalFetcher: (suspend (String) -> String?)? = null
    ): ProductLookupResult = withContext(Dispatchers.IO) {
        val validation = FuelScannerIntelligence.validateBarcode(rawBarcode)
        val code = validation.normalizedDigits

        if (!validation.isValid) {
            return@withContext ProductLookupResult(
                normalizedBarcode = code,
                validation = validation,
                source = LookupSource.INVALID_BARCODE,
                product = null,
                message = validation.errorMessage ?: "Invalid barcode format.",
                suggestLabelOcrFallback = false
            )
        }

        // Step 1: Local Room database & previously verified user cache
        val cached = dao.getPackagedFoodByBarcode(code)
        if (cached != null) {
            return@withContext ProductLookupResult(
                normalizedBarcode = code,
                validation = validation,
                source = LookupSource.LOCAL_USER_CACHE,
                product = cached,
                message = "Matched locally cached product: ${cached.brand.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""}${cached.productName}.",
                suggestLabelOcrFallback = false
            )
        }

        // Step 2: Bundled offline Indian packaged-food reference catalog
        val offlineRef = FuelScannerIntelligence.indianPackagedFoodOfflineCatalog()
            .firstOrNull { it.barcode == code }
        if (offlineRef != null) {
            dao.upsertPackagedFoodBarcode(offlineRef.copy(updatedAt = System.currentTimeMillis()))
            return@withContext ProductLookupResult(
                normalizedBarcode = code,
                validation = validation,
                source = LookupSource.OFFLINE_INDIAN_CATALOG,
                product = offlineRef,
                message = "Matched offline Indian pack catalog: ${offlineRef.brand} ${offlineRef.productName}. Verify against pack.",
                suggestLabelOcrFallback = false
            )
        }

        // Step 3: Optional Open Food Facts API v2 (free, ODbL v1.0, zero PII)
        if (allowExternalOpenFoodFacts) {
            val rawJson = runCatching {
                if (externalFetcher != null) externalFetcher(code) else fetchOpenFoodFactsJson(code)
            }.onFailure { e ->
                Log.w(TAG, "Open Food Facts lookup skipped/failed for $code: ${e.localizedMessage}")
            }.getOrNull()

            if (!rawJson.isNullOrBlank()) {
                val parsed = parseOpenFoodFactsProductJson(code, rawJson)
                if (parsed != null) {
                    dao.upsertPackagedFoodBarcode(parsed)
                    return@withContext ProductLookupResult(
                        normalizedBarcode = code,
                        validation = validation,
                        source = LookupSource.OPEN_FOOD_FACTS_API,
                        product = parsed,
                        message = "Found via $OFF_ATTRIBUTION and cached offline. Verify serving & macros against pack.",
                        suggestLabelOcrFallback = false
                    )
                }
            }
        }

        // Step 4: Unknown product — NEVER invent nutrition values from barcode digits!
        ProductLookupResult(
            normalizedBarcode = code,
            validation = validation,
            source = LookupSource.UNKNOWN,
            product = null,
            message = "Product barcode $code (${validation.format.displayName}) is not in local or external databases. Scan its nutrition label with the camera or enter values manually to save it for future scans.",
            suggestLabelOcrFallback = true
        )
    }

    /**
     * Parses an Open Food Facts API v2 JSON response cleanly.
     * Returns null if status != 1 or product lacks a real name and usable nutrition facts.
     */
    fun parseOpenFoodFactsProductJson(barcode: String, rawJson: String): PackagedFoodBarcodeEntity? {
        return runCatching {
            val root = JSONObject(rawJson)
            if (root.optInt("status", 0) != 1) return null
            val product = root.optJSONObject("product") ?: return null
            val name = product.optString("product_name").trim()
                .ifBlank { product.optString("product_name_en").trim() }
                .ifBlank { product.optString("generic_name").trim() }
            if (name.isBlank()) return null

            val brand = product.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
            val nutriments = product.optJSONObject("nutriments") ?: return null

            val kcal = when {
                nutriments.has("energy-kcal_100g") && !nutriments.isNull("energy-kcal_100g") ->
                    nutriments.optDouble("energy-kcal_100g", Double.NaN)
                nutriments.has("energy-kj_100g") && !nutriments.isNull("energy-kj_100g") ->
                    FuelScannerIntelligence.kjToKcal(nutriments.optDouble("energy-kj_100g", Double.NaN))
                else -> Double.NaN
            }
            if (!kcal.isFinite() || kcal < 0.0 || kcal > 1200.0) return null

            val protein = nutriments.optDouble("proteins_100g", 0.0).takeIf { it.isFinite() && it in 0.0..100.0 } ?: 0.0
            val carbs = nutriments.optDouble("carbohydrates_100g", 0.0).takeIf { it.isFinite() && it in 0.0..100.0 } ?: 0.0
            val fat = nutriments.optDouble("fat_100g", 0.0).takeIf { it.isFinite() && it in 0.0..100.0 } ?: 0.0
            val fibre = nutriments.optDouble("fiber_100g", 0.0).takeIf { it.isFinite() && it in 0.0..100.0 } ?: 0.0

            val servingQuantity = product.optDouble("serving_quantity", Double.NaN)
                .takeIf { it.isFinite() && it in 5.0..1000.0 }
                ?: parseServingGramsFromString(product.optString("serving_size"))
                ?: 100.0

            val ingredients = product.optString("ingredients_text_en").trim()
                .ifBlank { product.optString("ingredients_text").trim() }
                .take(300)

            PackagedFoodBarcodeEntity(
                barcode = barcode,
                productName = name.take(100),
                brand = brand.take(60),
                servingSizeG = BeastCalculations.round1(servingQuantity),
                kcalPer100g = BeastCalculations.round1(kcal),
                proteinPer100g = BeastCalculations.round1(protein),
                carbsPer100g = BeastCalculations.round1(carbs),
                fatPer100g = BeastCalculations.round1(fat),
                fibrePer100g = BeastCalculations.round1(fibre),
                ingredientsText = ingredients,
                sourceLabel = OFF_ATTRIBUTION,
                updatedAt = System.currentTimeMillis()
            )
        }.getOrNull()
    }

    private fun parseServingGramsFromString(raw: String): Double? {
        if (raw.isBlank()) return null
        val m = Regex("""(\d+(?:\.\d+)?)\s*(?:g|gm|ml)\b""", RegexOption.IGNORE_CASE).find(raw)
        return m?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.takeIf { it in 5.0..1000.0 }
    }

    private fun fetchOpenFoodFactsJson(barcode: String): String? {
        val url = URL(
            "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                "?fields=product_name,product_name_en,generic_name,brands,nutriments,serving_size,serving_quantity,ingredients_text,ingredients_text_en"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("User-Agent", OFF_USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}
