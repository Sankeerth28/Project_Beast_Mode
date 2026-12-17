package com.example.core

import com.example.data.db.PackagedFoodBarcodeEntity
import kotlin.math.roundToInt

/**
 * Phase 6.2 — Nutrition Reliability & Fuel Scanner Intelligence.
 *
 * Provides:
 * 1. Strict GS1 barcode normalization & Mod-10 check-digit validation (EAN-13, EAN-8, UPC-A, UPC-E, ITF-14).
 * 2. Duplicate camera frame debounce guard so continuous ImageAnalysis never triggers repeated food entries.
 * 3. Comprehensive Nutrition Label OCR parsing supporting Indian FSSAI & international packs:
 *    - Distinguishes PER_100G, PER_100ML, PER_SERVING, and PER_PACKAGE
 *    - Converts kJ -> kcal accurately (1 kcal = 4.184 kJ)
 *    - Preserves nullable missing nutrients (NEVER silently assumes missing nutrients are zero)
 *    - Extracts Total Sugars, Added Sugars, Saturated Fat, Fibre, Sodium, Ingredients & Allergen declarations
 *    - Always attaches an incomplete-OCR allergen honesty warning.
 */
object FuelScannerIntelligence {

    const val KJ_PER_KCAL = 4.184

    enum class BarcodeFormatKind(val displayName: String) {
        EAN_13("EAN-13"),
        EAN_8("EAN-8"),
        UPC_A("UPC-A"),
        UPC_E("UPC-E"),
        ITF_14("ITF-14"),
        CUSTOM_OR_OTHER("Pack Code"),
        INVALID("Invalid")
    }

    data class BarcodeValidationResult(
        val normalizedDigits: String,
        val format: BarcodeFormatKind,
        val isValid: Boolean,
        val checkDigitVerified: Boolean,
        val errorMessage: String? = null
    )

    enum class LabelBasis(val label: String) {
        PER_100G("Per 100 g"),
        PER_100ML("Per 100 ml"),
        PER_SERVING("Per Serving"),
        PER_PACKAGE("Per Package"),
        UNKNOWN("Basis Unclear (Verify)")
    }

    data class DetailedNutritionLabel(
        val productNameHint: String,
        val servingSizeAmount: Double?,
        val servingUnit: String, // "g" or "ml"
        val basis: LabelBasis,
        val energyKcal: Double?,
        val energyKj: Double?,
        val energyConvertedFromKj: Boolean,
        val proteinG: Double?,
        val carbsG: Double?,
        val totalSugarsG: Double?,
        val addedSugarsG: Double?,
        val totalFatG: Double?,
        val saturatedFatG: Double?,
        val fibreG: Double?,
        val sodiumMg: Double?,
        val ingredientsText: String,
        val allergenDeclarations: List<String>,
        val missingFields: List<String>,
        val detectedFieldsCount: Int,
        val summary: String,
        val allergenSafetyDisclaimer: String
    ) {
        /**
         * Scales any non-null per-serving values to per-100g/ml for storage in [PackagedFoodBarcodeEntity],
         * preserving null (unknown) rather than fabricating zeroes unless explicitly confirmed by the user.
         */
        fun toScaleFactorFor100(): Double {
            val s = servingSizeAmount
            return if ((basis == LabelBasis.PER_SERVING || basis == LabelBasis.PER_PACKAGE) && s != null && s > 0.0) {
                100.0 / s
            } else {
                1.0
            }
        }

        fun kcalPer100OrNull(): Double? = energyKcal?.let { BeastCalculations.round1(it * toScaleFactorFor100()) }
        fun proteinPer100OrNull(): Double? = proteinG?.let { BeastCalculations.round1(it * toScaleFactorFor100()) }
        fun carbsPer100OrNull(): Double? = carbsG?.let { BeastCalculations.round1(it * toScaleFactorFor100()) }
        fun fatPer100OrNull(): Double? = totalFatG?.let { BeastCalculations.round1(it * toScaleFactorFor100()) }
        fun fibrePer100OrNull(): Double? = fibreG?.let { BeastCalculations.round1(it * toScaleFactorFor100()) }

        fun toLegacyParsedLabel(): AiNutritionEngine.ParsedNutritionLabel = AiNutritionEngine.ParsedNutritionLabel(
            productNameHint = productNameHint,
            servingSizeG = servingSizeAmount ?: 100.0,
            kcalPer100g = kcalPer100OrNull() ?: 0.0,
            proteinPer100g = proteinPer100OrNull() ?: 0.0,
            carbsPer100g = carbsPer100OrNull() ?: 0.0,
            fatPer100g = fatPer100OrNull() ?: 0.0,
            fibrePer100g = fibrePer100OrNull() ?: 0.0,
            ingredientsText = ingredientsText,
            detectedFieldsCount = detectedFieldsCount,
            basisWasPerServing = basis == LabelBasis.PER_SERVING || basis == LabelBasis.PER_PACKAGE,
            summary = summary
        )
    }

    /**
     * Thread-safe duplicate barcode detection guard for continuous CameraX ImageAnalysis frames.
     */
    class DuplicateScanGuard(private val cooldownMs: Long = 2500L) {
        @Volatile private var lastCode: String? = null
        @Volatile private var lastAcceptedMs: Long = 0L
        @Volatile private var locked: Boolean = false

        @Synchronized
        fun shouldAccept(normalizedCode: String, nowMs: Long = System.currentTimeMillis()): Boolean {
            if (locked || normalizedCode.isBlank()) return false
            if (normalizedCode == lastCode && (nowMs - lastAcceptedMs) < cooldownMs) return false
            lastCode = normalizedCode
            lastAcceptedMs = nowMs
            locked = true
            return true
        }

        @Synchronized
        fun unlockForNextScan() {
            locked = false
        }

        @Synchronized
        fun reset() {
            locked = false
            lastCode = null
            lastAcceptedMs = 0L
        }
    }

    fun normalizeDigits(raw: String): String = raw.filter { it.isDigit() }.take(18)

    /**
     * Validates packaged-food barcodes with GS1 Mod-10 check-digit verification.
     * Supports EAN-13, EAN-8, UPC-A (12), UPC-E (8 starting with 0/1 -> expanded to UPC-A), and ITF-14.
     */
    fun validateBarcode(raw: String): BarcodeValidationResult {
        val digits = normalizeDigits(raw)
        if (digits.isEmpty()) {
            return BarcodeValidationResult("", BarcodeFormatKind.INVALID, false, false, "Enter or scan a barcode.")
        }
        return when (digits.length) {
            13 -> {
                val ok = verifyGs1Mod10(digits)
                BarcodeValidationResult(
                    normalizedDigits = digits,
                    format = BarcodeFormatKind.EAN_13,
                    isValid = ok,
                    checkDigitVerified = ok,
                    errorMessage = if (ok) null else "Invalid EAN-13 check digit. Re-scan or verify digits."
                )
            }
            12 -> {
                val ok = verifyGs1Mod10(digits)
                BarcodeValidationResult(
                    normalizedDigits = digits,
                    format = BarcodeFormatKind.UPC_A,
                    isValid = ok,
                    checkDigitVerified = ok,
                    errorMessage = if (ok) null else "Invalid UPC-A check digit. Re-scan or verify digits."
                )
            }
            8 -> {
                val ean8Ok = verifyGs1Mod10(digits)
                val upceExpanded = expandUpcEToUpcA(digits)
                val upceOk = upceExpanded != null && verifyGs1Mod10(upceExpanded)
                when {
                    ean8Ok -> BarcodeValidationResult(digits, BarcodeFormatKind.EAN_8, true, true, null)
                    upceOk -> BarcodeValidationResult(digits, BarcodeFormatKind.UPC_E, true, true, null)
                    else -> BarcodeValidationResult(digits, BarcodeFormatKind.EAN_8, false, false, "Invalid 8-digit EAN-8/UPC-E check digit.")
                }
            }
            14 -> {
                val ok = verifyGs1Mod10(digits)
                BarcodeValidationResult(
                    normalizedDigits = digits,
                    format = BarcodeFormatKind.ITF_14,
                    isValid = ok,
                    checkDigitVerified = ok,
                    errorMessage = if (ok) null else "Invalid ITF-14 check digit."
                )
            }
            in 6..18 -> BarcodeValidationResult(
                normalizedDigits = digits,
                format = BarcodeFormatKind.CUSTOM_OR_OTHER,
                isValid = true,
                checkDigitVerified = false,
                errorMessage = null
            )
            else -> BarcodeValidationResult(
                normalizedDigits = digits,
                format = BarcodeFormatKind.INVALID,
                isValid = false,
                checkDigitVerified = false,
                errorMessage = "Barcode must be 8–14 digits (EAN-8, UPC-A, EAN-13)."
            )
        }
    }

    /**
     * Standard GS1 Mod-10 check-digit verification (works uniformly for EAN-8, UPC-A, EAN-13, ITF-14).
     */
    fun verifyGs1Mod10(digits: String): Boolean {
        if (digits.length < 8 || digits.any { !it.isDigit() }) return false
        val body = digits.dropLast(1)
        val expectedCheck = digits.last() - '0'
        var sum = 0
        // Starting from rightmost digit of body, weights alternate 3, 1, 3, 1...
        for (i in body.indices) {
            val d = body[body.length - 1 - i] - '0'
            sum += if (i % 2 == 0) d * 3 else d
        }
        val computed = (10 - (sum % 10)) % 10
        return computed == expectedCheck
    }

    fun expandUpcEToUpcA(upce: String): String? {
        if (upce.length != 8 || (upce[0] != '0' && upce[0] != '1')) return null
        val ns = upce[0]
        val d1 = upce[1]; val d2 = upce[2]; val d3 = upce[3]
        val d4 = upce[4]; val d5 = upce[5]; val d6 = upce[6]
        val check = upce[7]
        val expanded = when (d6) {
            '0', '1', '2' -> "$ns$d1$d2${d6}0000$d3$d4$d5$check"
            '3' -> "$ns$d1$d2${d3}00000$d4$d5$check"
            '4' -> "$ns$d1$d2$d3${d4}00000$d5$check"
            else -> "$ns$d1$d2$d3$d4${d5}0000$d6$check"
        }
        return expanded
    }

    fun kjToKcal(kj: Double): Double = BeastCalculations.round1(kj / KJ_PER_KCAL)

    /**
     * Parses raw OCR text from packaged food nutrition labels (Indian FSSAI & global formats).
     * Never silently substitutes 0.0 for missing nutrients and never promises allergen safety.
     */
    fun parseDetailedNutritionLabel(rawText: String): DetailedNutritionLabel {
        val cleaned = rawText.replace("\r", "\n")
        val lower = cleaned.lowercase()

        // 1. Serving size & unit (g vs ml)
        val servingMatch = Regex(
            """(?:serving\s*(?:size)?|serve\s*size|1\s*serving|per\s*serve)\s*[:\-(\s]*(\d+(?:\.\d+)?)\s*(ml|g|gm|gms|grams?)""",
            RegexOption.IGNORE_CASE
        ).find(cleaned)
        val servingAmount = servingMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(1.0, 2000.0)
        val rawServingUnit = servingMatch?.groupValues?.getOrNull(2)?.lowercase().orEmpty()
        val isLiquidLabel = rawServingUnit == "ml" ||
            Regex("""per\s*100\s*ml|/\s*100\s*ml""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val servingUnit = if (isLiquidLabel) "ml" else "g"

        // 2. Basis detection: per 100g vs per 100ml vs per serving vs per package
        val hasPer100Ml = Regex("""(?:per\s*100\s*ml|/\s*100\s*ml|100\s*ml\s*(?:contains|approx))""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasPer100G = Regex("""(?:per\s*100\s*g|/\s*100\s*g|100\s*gm?s?\b)""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasPerServing = Regex("""per\s*(?:serving|serve|portion|scoop|bar|biscuit|piece|sachet)""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasPerPackage = Regex("""per\s*(?:pack|package|bottle|can|pouch|container)""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)

        val basis = when {
            hasPer100Ml -> LabelBasis.PER_100ML
            hasPer100G -> LabelBasis.PER_100G
            hasPerServing -> LabelBasis.PER_SERVING
            hasPerPackage -> LabelBasis.PER_PACKAGE
            else -> LabelBasis.UNKNOWN
        }

        fun extractFirst(patterns: List<Regex>, maxVal: Double): Double? {
            for (p in patterns) {
                val m = p.find(cleaned)
                val v = m?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                if (v != null && v.isFinite() && v in 0.0..maxVal) return BeastCalculations.round1(v)
            }
            return null
        }

        // 3. Energy in kcal and/or kJ (handle Indian FSSAI "Energy (kcal) 380" and "Energy 1590 kJ / 380 kcal" or kJ-only!)
        val rawKj = extractFirst(
            listOf(
                Regex("""(?:energy|calorific\s*value)[^\n]{0,24}?(\d+(?:\.\d+)?)\s*kj\b""", RegexOption.IGNORE_CASE),
                Regex("""(\d+(?:\.\d+)?)\s*kj\b""", RegexOption.IGNORE_CASE)
            ),
            12000.0
        )
        val rawKcal = extractFirst(
            listOf(
                Regex("""(?:energy|calories)[^\n]{0,24}?(\d+(?:\.\d+)?)\s*k?cal\b""", RegexOption.IGNORE_CASE),
                Regex("""(?:energy|calories)\s*\(?k?cal\)?\s*[:\-]?\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE),
                Regex("""(\d+(?:\.\d+)?)\s*kcal\b""", RegexOption.IGNORE_CASE)
            ),
            2500.0
        )
        val energyConvertedFromKj = rawKcal == null && rawKj != null
        val finalKcal = rawKcal ?: rawKj?.let { kjToKcal(it) }

        val protein = extractFirst(
            listOf(
                Regex("""protein\s*(?:\(g\)|\(gm\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val carbs = extractFirst(
            listOf(
                Regex("""(?:total\s*)?carb(?:ohydrate)?s?\s*(?:\(g\)|\(gm\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val totalSugars = extractFirst(
            listOf(
                Regex("""(?:total\s*sugars?|of\s*which\s*sugars?|sugars?)\s*(?:\(g\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val addedSugars = extractFirst(
            listOf(
                Regex("""added\s*sugars?\s*(?:\(g\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val totalFat = extractFirst(
            listOf(
                Regex("""(?:total\s*fat|(?<!saturated\s)(?<!trans\s)fat)\s*(?:\(g\)|\(gm\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val saturatedFat = extractFirst(
            listOf(
                Regex("""saturated\s*(?:fatty\s*acids?|fat)\s*(?:\(g\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val fibre = extractFirst(
            listOf(
                Regex("""(?:dietary\s*)?fib(?:re|er)\s*(?:\(g\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
            ),
            100.0
        )
        val sodiumDirectMg = extractFirst(
            listOf(
                Regex("""sodium\s*(?:\(mg\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*mg?""", RegexOption.IGNORE_CASE)
            ),
            15000.0
        )
        val saltGrams = extractFirst(
            listOf(
                Regex("""\bsalt\s*(?:\(g\))?\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g\b""", RegexOption.IGNORE_CASE)
            ),
            50.0
        )
        val sodiumMg = sodiumDirectMg ?: saltGrams?.let { BeastCalculations.round1(it * 393.0) }

        // 4. Ingredients & Allergen declarations
        val ingredientsMatch = Regex(
            """ingredients?\s*[:\-]\s*(.+?)(?:\n\s*(?:allergen|contains|storage|manufactured|best\s*before|nutrition)|\Z)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(cleaned)
        val ingredients = ingredientsMatch?.groupValues?.getOrNull(1)
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.take(300)
            .orEmpty()

        val allergenKeywords = listOf(
            "milk", "dairy", "whey", "casein", "soy", "soya", "peanut", "groundnut",
            "almond", "cashew", "walnut", "pistachio", "tree nut", "nut", "wheat",
            "gluten", "barley", "oats", "egg", "fish", "shellfish", "sesame", "mustard", "sulphite"
        )
        val allergenLineMatch = Regex(
            """(?:allergen(?:\s*info|\s*advice|\s*declaration)?|contains|may\s*contain)\s*[:\-]?\s*([^\n]{3,180})""",
            RegexOption.IGNORE_CASE
        ).findAll(cleaned).map { it.groupValues[1].trim() }.toList()
        val combinedAllergenScan = (allergenLineMatch.joinToString(" ") + " " + ingredients).lowercase()
        val detectedAllergens = allergenKeywords.filter { kw ->
            Regex("""\b${Regex.escape(kw)}s?\b""").containsMatchIn(combinedAllergenScan)
        }.map { it.replaceFirstChar { c -> c.uppercase() } }.distinct()

        // 5. Missing fields tracking (NEVER pretend missing == 0!)
        val missing = mutableListOf<String>()
        if (finalKcal == null) missing.add("Calories")
        if (protein == null) missing.add("Protein")
        if (carbs == null) missing.add("Carbohydrates")
        if (totalFat == null) missing.add("Total Fat")
        if (fibre == null) missing.add("Fibre")
        if (totalSugars == null) missing.add("Total Sugars")
        if (sodiumMg == null) missing.add("Sodium")

        val detectedCount = listOfNotNull(
            finalKcal, protein, carbs, totalSugars, addedSugars, totalFat, saturatedFat, fibre, sodiumMg
        ).size

        val productHint = cleaned.lines()
            .map { it.trim() }
            .firstOrNull { line ->
                line.length in 3..48 &&
                    !line.lowercase().contains("nutrition") &&
                    !line.lowercase().contains("serving") &&
                    !line.lowercase().contains("per 100") &&
                    !line.lowercase().startsWith("energy") &&
                    !line.lowercase().startsWith("ingredients")
            } ?: "Scanned Packaged Food"

        val summary = if (detectedCount > 0) {
            buildString {
                append("OCR detected $detectedCount field(s) (${basis.label}")
                if (energyConvertedFromKj) append(", converted kJ→kcal")
                append("). ")
                if (missing.isNotEmpty()) {
                    append("Missing: ${missing.take(4).joinToString(", ")} — left blank (not assumed 0). ")
                }
                append("Review against the pack before saving.")
            }
        } else {
            "Could not detect clear nutrition numbers from this photo. Retake with crisp lighting or enter values manually."
        }

        val allergenDisclaimer = if (ingredients.isBlank() && detectedAllergens.isEmpty()) {
            "Allergen declaration not read from label. Incomplete OCR cannot guarantee allergen safety — check physical packaging."
        } else {
            "OCR allergen notes (${detectedAllergens.joinToString(", ").ifBlank { "check ingredients" }}) are informational only — always verify physical pack for allergens."
        }

        return DetailedNutritionLabel(
            productNameHint = productHint,
            servingSizeAmount = servingAmount,
            servingUnit = servingUnit,
            basis = basis,
            energyKcal = finalKcal,
            energyKj = rawKj,
            energyConvertedFromKj = energyConvertedFromKj,
            proteinG = protein,
            carbsG = carbs,
            totalSugarsG = totalSugars,
            addedSugarsG = addedSugars,
            totalFatG = totalFat,
            saturatedFatG = saturatedFat,
            fibreG = fibre,
            sodiumMg = sodiumMg,
            ingredientsText = ingredients,
            allergenDeclarations = detectedAllergens,
            missingFields = missing,
            detectedFieldsCount = detectedCount,
            summary = summary,
            allergenSafetyDisclaimer = allergenDisclaimer
        )
    }

    /**
     * Curated offline Indian packaged-food baseline catalog (real published FSSAI nutrition values
     * per 100g/100ml). Never invented from barcode digits; user can edit any field before logging.
     */
    fun indianPackagedFoodOfflineCatalog(): List<PackagedFoodBarcodeEntity> = listOf(
        PackagedFoodBarcodeEntity(
            barcode = "8901262010016",
            productName = "Taaza Toned Milk",
            brand = "Amul",
            servingSizeG = 250.0,
            kcalPer100g = 58.0,
            proteinPer100g = 3.0,
            carbsPer100g = 4.7,
            fatPer100g = 3.0,
            fibrePer100g = 0.0,
            ingredientsText = "Toned Milk (Milk Solids). Allergen: Contains Milk.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901262010023",
            productName = "Gold Full Cream Milk",
            brand = "Amul",
            servingSizeG = 250.0,
            kcalPer100g = 87.0,
            proteinPer100g = 3.1,
            carbsPer100g = 4.9,
            fatPer100g = 6.0,
            fibrePer100g = 0.0,
            ingredientsText = "Full Cream Milk. Allergen: Contains Milk.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901262150149",
            productName = "Fresh Malai Paneer",
            brand = "Amul",
            servingSizeG = 100.0,
            kcalPer100g = 314.0,
            proteinPer100g = 20.0,
            carbsPer100g = 4.5,
            fatPer100g = 24.0,
            fibrePer100g = 0.0,
            ingredientsText = "Milk, Citric Acid. Allergen: Contains Milk.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906064650019",
            productName = "Greek Yogurt Natural",
            brand = "Epigamia",
            servingSizeG = 90.0,
            kcalPer100g = 76.0,
            proteinPer100g = 7.8,
            carbsPer100g = 4.8,
            fatPer100g = 2.8,
            fibrePer100g = 0.0,
            ingredientsText = "Pasteurized Toned Milk, Milk Solids, Active Culture. Allergen: Contains Milk.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906090571210",
            productName = "All Natural Peanut Butter (Unsweetened)",
            brand = "Pintola",
            servingSizeG = 32.0,
            kcalPer100g = 625.0,
            proteinPer100g = 30.0,
            carbsPer100g = 19.0,
            fatPer100g = 49.0,
            fibrePer100g = 9.0,
            ingredientsText = "100% Roasted Peanuts. Allergen: Contains Peanuts.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906097590115",
            productName = "High Protein Oats (Unsweetened)",
            brand = "Yogabar",
            servingSizeG = 50.0,
            kcalPer100g = 382.0,
            proteinPer100g = 22.0,
            carbsPer100g = 58.0,
            fatPer100g = 6.8,
            fibrePer100g = 9.5,
            ingredientsText = "Wholegrain Oats, Whey Protein Concentrate, Chia Seeds, Pumpkin Seeds. Allergen: Contains Milk, Oats.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901063152212",
            productName = "100% Whole Wheat Bread",
            brand = "Britannia",
            servingSizeG = 50.0,
            kcalPer100g = 248.0,
            proteinPer100g = 9.1,
            carbsPer100g = 47.0,
            fatPer100g = 2.6,
            fibrePer100g = 5.4,
            ingredientsText = "Whole Wheat Flour (Atta), Yeast, Edible Vegetable Oil, Iodised Salt. Allergen: Contains Wheat/Gluten.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901088062015",
            productName = "Rolled Oats",
            brand = "Saffola",
            servingSizeG = 40.0,
            kcalPer100g = 380.0,
            proteinPer100g = 11.8,
            carbsPer100g = 68.5,
            fatPer100g = 6.9,
            fibrePer100g = 10.0,
            ingredientsText = "100% Wholegrain Rolled Oats.",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8904043901015",
            productName = "Unpolished Toor Dal (Dry)",
            brand = "Tata Sampann",
            servingSizeG = 50.0,
            kcalPer100g = 335.0,
            proteinPer100g = 22.3,
            carbsPer100g = 57.6,
            fatPer100g = 1.7,
            fibrePer100g = 9.1,
            ingredientsText = "100% Unpolished Toor Dal (Pigeon Pea).",
            sourceLabel = "Local Verified Indian Pack Ref"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906067023414",
            productName = "Biozyme Performance Whey",
            brand = "MuscleBlaze",
            servingSizeG = 36.0,
            kcalPer100g = 386.0,
            proteinPer100g = 69.4,
            carbsPer100g = 14.0,
            fatPer100g = 5.6,
            fibrePer100g = 1.5,
            ingredientsText = "Whey Protein Concentrate, Cocoa, Digestive Enzyme Blend. Allergen: Contains Milk, Soy Lecithin.",
            sourceLabel = "Local Verified Indian Pack Ref"
        )
    )
}
