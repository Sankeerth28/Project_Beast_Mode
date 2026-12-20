package com.example.core

import com.example.data.db.InBodyReportEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Phase 6.3 — Deterministic Offline-First InBody Report Parser, Unit Normalizer,
 * Physiological Validator, PII Redactor & SHA-256 Deduplicator.
 *
 * Zero Android Context or network dependency — 100% unit-testable on JVM.
 * Supports InBody 260, 270, 570, 770, 970 and multi-column / mobile app printouts.
 */
object InBodyScannerEngine {

    enum class DataSource(val key: String, val label: String) {
        CAMERA_OCR("CAMERA_OCR", "Camera OCR"),
        GALLERY_OCR("GALLERY_OCR", "Photo Import OCR"),
        SCREENSHOT_OCR("SCREENSHOT_OCR", "Screenshot OCR"),
        PDF_TEXT_OCR("PDF_TEXT_OCR", "PDF Import"),
        MANUAL("MANUAL", "Manual Entry");

        companion object {
            fun fromKey(raw: String?): DataSource =
                entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: MANUAL
        }
    }

    enum class ReportType(val key: String, val label: String) {
        STANDARD("STANDARD", "Standard Sheet"),
        RESEARCH_DETAILED("RESEARCH_DETAILED", "Research / Cellular BIA"),
        HISTORY_SHEET("HISTORY_SHEET", "History Summary Sheet")
    }

    enum class UnitSystem(val key: String) {
        METRIC("METRIC"),
        IMPERIAL("IMPERIAL")
    }

    enum class Provenance(val key: String) {
        OCR_LOCAL("OCR_LOCAL"),
        DERIVED_CHECK("DERIVED_CHECK"),
        AI_ASSISTED("AI_ASSISTED"),
        USER_EDITED("USER_EDITED")
    }

    enum class SegmentalRegion(val key: String, val displayName: String) {
        LEFT_ARM("LEFT_ARM", "Left Arm"),
        RIGHT_ARM("RIGHT_ARM", "Right Arm"),
        TRUNK("TRUNK", "Trunk"),
        LEFT_LEG("LEFT_LEG", "Left Leg"),
        RIGHT_LEG("RIGHT_LEG", "Right Leg")
    }

    data class SegmentalMetric(
        val kg: Double? = null,
        val pctOfStandard: Double? = null,
        val ecwTbwRatio: Double? = null,
        val phaseAngleDeg: Double? = null,
        val ratingLabel: String? = null
    )

    data class HistoricalPoint(
        val dateLabel: String,
        val weightKg: Double? = null,
        val skeletalMuscleKg: Double? = null,
        val bodyFatPct: Double? = null,
        val ecwTbwRatio: Double? = null
    )

    data class DiscrepancyWarning(
        val code: String,
        val severity: String, // INFO, WARN
        val message: String
    )

    data class ParsedInBodyDraft(
        val testDate: String = DateUtils.todayIso(),
        val testTime: String = "",
        val deviceName: String = "InBody",
        val dataSource: DataSource = DataSource.MANUAL,
        val reportType: ReportType = ReportType.STANDARD,
        val originalUnits: UnitSystem = UnitSystem.METRIC,
        val reportedAge: Int? = null,
        val heightCm: Double? = null,
        val weightKg: Double? = null,
        val bmi: Double? = null,
        val bodyFatPct: Double? = null,
        val fatMassKg: Double? = null,
        val skeletalMuscleKg: Double? = null,
        val fatFreeMassKg: Double? = null,
        val totalBodyWaterL: Double? = null,
        val icwL: Double? = null,
        val ecwL: Double? = null,
        val ecwTbwRatio: Double? = null,
        val bodyProteinKg: Double? = null,
        val mineralsKg: Double? = null,
        val boneMineralContentKg: Double? = null,
        val dryLeanMassKg: Double? = null,
        val softLeanMassKg: Double? = null,
        val bodyCellMassKg: Double? = null,
        val wholeBodyPhaseAngleDeg: Double? = null,
        val bmrKcal: Int? = null,
        val recommendedCalories: Int? = null,
        val inBodyScore: Int? = null,
        val waistHipRatio: Double? = null,
        val visceralFatLevel: Int? = null,
        val visceralFatAreaCm2: Double? = null,
        val waistCircumferenceCm: Double? = null,
        val smi: Double? = null,
        val fmi: Double? = null,
        val ffmi: Double? = null,
        val obesityDegreePct: Int? = null,
        val targetWeightKg: Double? = null,
        val suggestedFatReductionKg: Double? = null,
        val suggestedMuscleAdjustmentKg: Double? = null,
        val segmentalLean: Map<SegmentalRegion, SegmentalMetric> = emptyMap(),
        val segmentalFat: Map<SegmentalRegion, SegmentalMetric> = emptyMap(),
        val historicalSeries: List<HistoricalPoint> = emptyList(),
        val discrepancies: List<DiscrepancyWarning> = emptyList(),
        val fieldConfidence: Map<String, Double> = emptyMap(),
        val fieldProvenance: Map<String, Provenance> = emptyMap(),
        val aiAssistedFields: Set<String> = emptySet(),
        val fingerprintHash: String = "",
        val sanitizedOcrText: String = "",
        val notes: String = ""
    )

    sealed class DuplicateCheckResult {
        data object NoConflict : DuplicateCheckResult()
        data class ExactDuplicate(val existing: InBodyReportEntity) : DuplicateCheckResult()
        data class SameDateConflict(val existingOnDate: List<InBodyReportEntity>) : DuplicateCheckResult()
    }

    private const val LB_TO_KG = 0.45359237
    private const val INCH_TO_CM = 2.54

    private val NUM_REGEX = Regex("""[+-]?\d+(?:[.,]\d+)?""")
    private val DATE_YMD_REGEX = Regex("""\b(20\d{2})[./-](\d{1,2})[./-](\d{1,2})\b""")
    private val DATE_DMY_REGEX = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](20\d{2})\b""")
    private val TIME_REGEX = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?\s*(am|pm)?\b""", RegexOption.IGNORE_CASE)
    private val HEIGHT_FEET_IN_REGEX = Regex("""\b([4-7])\s*(?:ft|')\s*(\d{1,2}(?:\.\d+)?)\s*(?:in|"|'')?\b""", RegexOption.IGNORE_CASE)
    private val MONTH_DATE_REGEX = Regex(
        """\b(\d{1,2})\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    private val identifierLabel = Regex(
        """\b(?:name|patient|member|client|id|mrn|mobile|phone|tel|e-?mail|address|d\.?\s*o\.?\s*b|birth(?:day|date)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val testDateLabel = Regex("""\b(?:test|measurement|exam|scan)\s*date\b""", RegexOption.IGNORE_CASE)
    private val reportField = Regex(
        """\b(?:(?:test|measurement|exam|scan)\s*date|height|age|weight|body fat mass|skeletal muscle mass|inbody)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parseOcrText(
        rawText: String,
        source: DataSource,
        documentBytesHash: String = "",
        fallbackDateIso: String = DateUtils.todayIso()
    ): ParsedInBodyDraft {
        val cleanedRaw = rawText.replace("\r\n", "\n").replace("\r", "\n")
        val lines = cleanedRaw.lines().map { normalizeWhitespace(it) }.filter { it.isNotBlank() }
        // Keep boundaries so a patient number cannot fill an empty metric via next-line lookup.
        val allLines = lines.mapIndexed { index, line ->
            val previous = lines.getOrNull(index - 1)
            val identifier = identifierLabel.find(line)
            when {
                identifier != null -> {
                    // OCR can flatten a patient header and report fields onto the same line.
                    val nextField = reportField.find(line, identifier.range.last + 1)
                    val suffix = nextField?.let { line.substring(it.range.first) }.orEmpty()
                    val prefix = line.substring(0, identifier.range.first)
                    if (identifierLabel.containsMatchIn(suffix)) prefix else prefix + " " + suffix
                }
                previous != null && identifierLabel.containsMatchIn(previous) &&
                    previous.none { it.isDigit() } && line.first().isDigit() -> ""
                else -> line
            }
        }

        // 1. Isolate bottom "Body Composition History" table so trend columns NEVER overwrite main report fields
        val historySplitIdx = allLines.indexOfFirst { line ->
            val lower = line.lowercase(Locale.ROOT)
            lower.contains("body composition history") ||
                lower.contains("inbody history") ||
                lower.contains("measurement history")
        }
        val primaryLines = if (historySplitIdx >= 0) allLines.take(historySplitIdx) else allLines
        val historyLines = if (historySplitIdx >= 0) allLines.drop(historySplitIdx) else emptyList()

        // 2. Detect units (Imperial lb/in vs Metric kg/cm)
        val joinedPrimaryLower = primaryLines.joinToString("\n").lowercase(Locale.ROOT)
        val lbHits = Regex("""\b(?:lbs?|pounds?)\b""").findAll(joinedPrimaryLower).count()
        val kgHits = Regex("""\bkg\b""").findAll(joinedPrimaryLower).count()
        val inchHits = Regex("""\b(?:inches|inch)\b|\d+\s*(?:ft|')\s*\d+""").findAll(joinedPrimaryLower).count()
        val cmHits = Regex("""\bcm\b""").findAll(joinedPrimaryLower).count()
        val usesImperialWeight = lbHits > kgHits && lbHits > 0
        val usesImperialHeight = inchHits > cmHits && inchHits > 0
        val originalUnits = if (usesImperialWeight || usesImperialHeight) UnitSystem.IMPERIAL else UnitSystem.METRIC

        val confidence = mutableMapOf<String, Double>()
        val provenance = mutableMapOf<String, Provenance>()
        fun markLocal(field: String, conf: Double = 0.88) {
            confidence[field] = conf
            provenance[field] = Provenance.OCR_LOCAL
        }

        // 3. Metadata: Device, Date, Time, Age, Height
        val deviceName = detectDeviceName(joinedPrimaryLower)
        // Prefer an explicit test date over an unlabelled date in the patient header.
        val dateLines = primaryLines.take(18).sortedByDescending { testDateLabel.containsMatchIn(it) }
        val (parsedDate, parsedTime) = extractDateTime(dateLines, fallbackDateIso)
        if (parsedDate != fallbackDateIso || primaryLines.any { DATE_YMD_REGEX.containsMatchIn(it) || DATE_DMY_REGEX.containsMatchIn(it) }) {
            markLocal("testDate", 0.90)
        }
        if (parsedTime.isNotBlank()) markLocal("testTime", 0.86)

        val reportedAge = extractReportedAge(primaryLines)?.also { markLocal("reportedAge", 0.85) }
        val heightCm = extractHeightCm(primaryLines, usesImperialHeight)?.also { markLocal("heightCm", 0.90) }

        // 4. Locate segmental block boundary so segmental numbers don't bleed into whole-body lookup
        val segmentalStartIdx = primaryLines.indexOfFirst { line ->
            val l = line.lowercase(Locale.ROOT)
            l.contains("segmental lean") || l.contains("segmental fat") || l.contains("segmental analysis")
        }
        val bodyBlockLines = if (segmentalStartIdx > 0) primaryLines.take(segmentalStartIdx) else primaryLines
        val segBlockLines = if (segmentalStartIdx >= 0) primaryLines.drop(segmentalStartIdx) else emptyList()

        fun findMetricWeight(vararg labels: String, min: Double = 0.2, max: Double = 350.0): Double? {
            val v = extractValueNearLabels(bodyBlockLines, labels.toList(), min = min, max = max, allowUnitSuffix = true)
                ?: extractValueNearLabels(primaryLines, labels.toList(), min = min, max = max, allowUnitSuffix = true)
                ?: return null
            return round2(if (usesImperialWeight) v * LB_TO_KG else v)
        }

        fun findPlainNumber(vararg labels: String, min: Double, max: Double): Double? {
            return extractValueNearLabels(bodyBlockLines, labels.toList(), min = min, max = max, allowUnitSuffix = false)
                ?: extractValueNearLabels(primaryLines, labels.toList(), min = min, max = max, allowUnitSuffix = false)
        }

        // 5. Core Body Composition + Muscle-Fat + Obesity + Research BIA
        val tbw = findMetricWeight("total body water", "tbw", min = 15.0, max = 120.0)?.also { markLocal("totalBodyWaterL", 0.90) }
        val icw = findMetricWeight("intracellular water", "icw", min = 8.0, max = 80.0)?.also { markLocal("icwL", 0.88) }
        val ecw = findMetricWeight("extracellular water", "ecw", min = 4.0, max = 60.0)?.also { markLocal("ecwL", 0.88) }
        val protein = findMetricWeight("body protein", "protein", min = 3.0, max = 45.0)?.also { markLocal("bodyProteinKg", 0.88) }
        val minerals = findMetricWeight("minerals", "mineral", min = 1.0, max = 15.0)?.also { markLocal("mineralsKg", 0.88) }
        val bmc = findMetricWeight("bone mineral content", "osseous mineral", "bmc", min = 0.8, max = 10.0)?.also { markLocal("boneMineralContentKg", 0.85) }
        val fatMass = findMetricWeight("body fat mass", "fat mass", "bfm", min = 1.5, max = 220.0)?.also { markLocal("fatMassKg", 0.92) }
        val smm = findMetricWeight("skeletal muscle mass", "smm", "skeletal muscle", min = 8.0, max = 110.0)?.also { markLocal("skeletalMuscleKg", 0.93) }
        val ffm = findMetricWeight("fat free mass", "fat-free mass", "ffm", min = 18.0, max = 180.0)?.also { markLocal("fatFreeMassKg", 0.90) }
        val softLean = findMetricWeight("soft lean mass", "slm", min = 15.0, max = 160.0)?.also { markLocal("softLeanMassKg", 0.86) }
        val dryLean = findMetricWeight("dry lean mass", "dlm", min = 4.0, max = 60.0)?.also { markLocal("dryLeanMassKg", 0.86) }
        val bcm = findMetricWeight("body cell mass", "bcm", min = 10.0, max = 120.0)?.also { markLocal("bodyCellMassKg", 0.86) }
        var weightKg = extractWeightValue(bodyBlockLines, usesImperialWeight)
            ?: findMetricWeight("weight", "body weight", min = 25.0, max = 320.0)
        if (weightKg != null) markLocal("weightKg", 0.94)

        val bmi = findPlainNumber("body mass index", "bmi", min = 10.0, max = 70.0)?.let(::round1)?.also { markLocal("bmi", 0.92) }
        val bodyFatPct = findPlainNumber("percent body fat", "body fat %", "body fat percentage", "pbf", min = 3.0, max = 70.0)?.let(::round1)?.also { markLocal("bodyFatPct", 0.94) }
        val whr = findPlainNumber("waist-hip ratio", "waist hip ratio", "whr", min = 0.55, max = 1.50)?.let(::round2)?.also { markLocal("waistHipRatio", 0.88) }
        val visceralLevel = findPlainNumber("visceral fat level", "vfl", min = 1.0, max = 35.0)?.roundToInt()?.also { markLocal("visceralFatLevel", 0.88) }
        val visceralArea = findPlainNumber("visceral fat area", "vfa", min = 10.0, max = 450.0)?.let(::round1)?.also { markLocal("visceralFatAreaCm2", 0.85) }
        val waistRaw = findPlainNumber("waist circumference", "waist circ", "abdomen circumference", min = 18.0, max = 200.0)
        val waistCm = waistRaw?.let { round1(if (usesImperialHeight && it < 55.0) it * INCH_TO_CM else it) }?.also { markLocal("waistCircumferenceCm", 0.84) }
        val smi = findPlainNumber("skeletal muscle index", "smi", min = 3.0, max = 18.0)?.let(::round1)?.also { markLocal("smi", 0.86) }
        val fmi = findPlainNumber("fat mass index", "fmi", min = 0.5, max = 35.0)?.let(::round1)?.also { markLocal("fmi", 0.84) }
        val ffmi = findPlainNumber("fat-free mass index", "fat free mass index", "ffmi", min = 8.0, max = 35.0)?.let(::round1)?.also { markLocal("ffmi", 0.84) }
        val obesityDeg = findPlainNumber("obesity degree", min = 50.0, max = 300.0)?.roundToInt()?.also { markLocal("obesityDegreePct", 0.84) }
        val ecwTbw = findPlainNumber("ecw/tbw", "ecw / tbw", "ecw ratio", "extracellular water ratio", min = 0.30, max = 0.50)?.let(::round3)?.also { markLocal("ecwTbwRatio", 0.90) }
        val phaseAngle = findPlainNumber("whole body phase angle", "phase angle", "50khz-wbpa", "wbpa", min = 2.0, max = 14.0)?.let(::round1)?.also { markLocal("wholeBodyPhaseAngleDeg", 0.86) }
        val bmr = findPlainNumber("basal metabolic rate", "bmr", min = 700.0, max = 5000.0)?.roundToInt()?.also { markLocal("bmrKcal", 0.92) }
        val recCal = findPlainNumber("recommended calorie", "calorie intake", min = 900.0, max = 6000.0)?.roundToInt()?.also { markLocal("recommendedCalories", 0.84) }
        val score = extractInBodyScore(primaryLines)?.also { markLocal("inBodyScore", 0.92) }

        // Control targets (Recommendations Only)
        val targetWeight = findMetricWeight("target weight", min = 30.0, max = 220.0)?.also { markLocal("targetWeightKg", 0.85) }
        val fatControl = extractControlDelta(primaryLines, listOf("fat control", "fat mass control"), usesImperialWeight)?.also { markLocal("suggestedFatReductionKg", 0.84) }
        val muscleControl = extractControlDelta(primaryLines, listOf("muscle control", "skeletal muscle control"), usesImperialWeight)?.also { markLocal("suggestedMuscleAdjustmentKg", 0.84) }

        // 6. Segmental Lean, Fat, ECW/TBW, Phase Angle
        val (segLean, segFat) = parseSegmentalSections(
            lines = if (segBlockLines.isNotEmpty()) segBlockLines else primaryLines,
            usesImperialWeight = usesImperialWeight
        )
        if (segLean.isNotEmpty()) markLocal("segmentalLean", 0.85)
        if (segFat.isNotEmpty()) markLocal("segmentalFat", 0.85)

        // 7. Bottom History Table -> Strictly separate historicalSeriesJson
        val historySeries = parseHistoricalSeries(historyLines, usesImperialWeight)
        val detectedReportType = when {
            ecwTbw != null || phaseAngle != null || bcm != null || visceralArea != null -> ReportType.RESEARCH_DETAILED
            historySeries.size >= 2 && weightKg == null -> ReportType.HISTORY_SHEET
            else -> ReportType.STANDARD
        }

        // Cross-fill weight only if missing from Weight line yet FFM + FatMass exist cleanly
        if (weightKg == null && ffm != null && fatMass != null) {
            weightKg = round1(ffm + fatMass)
            confidence["weightKg"] = 0.72
            provenance["weightKg"] = Provenance.DERIVED_CHECK
        }

        val baseDraft = ParsedInBodyDraft(
            testDate = parsedDate,
            testTime = parsedTime,
            deviceName = deviceName,
            dataSource = source,
            reportType = detectedReportType,
            originalUnits = originalUnits,
            reportedAge = reportedAge,
            heightCm = heightCm?.let(::round1),
            weightKg = weightKg?.let(::round1),
            bmi = bmi,
            bodyFatPct = bodyFatPct,
            fatMassKg = fatMass?.let(::round1),
            skeletalMuscleKg = smm?.let(::round1),
            fatFreeMassKg = ffm?.let(::round1),
            totalBodyWaterL = tbw?.let(::round1),
            icwL = icw?.let(::round1),
            ecwL = ecw?.let(::round1),
            ecwTbwRatio = ecwTbw,
            bodyProteinKg = protein?.let(::round1),
            mineralsKg = minerals?.let(::round2),
            boneMineralContentKg = bmc?.let(::round2),
            dryLeanMassKg = dryLean?.let(::round1),
            softLeanMassKg = softLean?.let(::round1),
            bodyCellMassKg = bcm?.let(::round1),
            wholeBodyPhaseAngleDeg = phaseAngle,
            bmrKcal = bmr,
            recommendedCalories = recCal,
            inBodyScore = score,
            waistHipRatio = whr,
            visceralFatLevel = visceralLevel,
            visceralFatAreaCm2 = visceralArea,
            waistCircumferenceCm = waistCm,
            smi = smi,
            fmi = fmi,
            ffmi = ffmi,
            obesityDegreePct = obesityDeg,
            targetWeightKg = targetWeight?.let(::round1),
            suggestedFatReductionKg = fatControl?.let(::round1),
            suggestedMuscleAdjustmentKg = muscleControl?.let(::round1),
            segmentalLean = segLean,
            segmentalFat = segFat,
            historicalSeries = historySeries,
            fieldConfidence = confidence,
            fieldProvenance = provenance,
            // Reconstruct locally from typed fields. Never retain arbitrary OCR lines.
            sanitizedOcrText = if (cleanedRaw.isBlank()) "" else buildString {
                appendLine("[REDACTED_IDENTIFIER]")
                appendLine(deviceName)
                weightKg?.let { appendLine("Weight: " + round1(it) + " kg") }
                heightCm?.let { appendLine("Height: " + round1(it) + " cm") }
            }.trimEnd()
        )
        val validated = validateAndDerive(baseDraft)
        return validated.copy(
            fingerprintHash = computeDocumentFingerprint(validated, documentBytesHash)
        )
    }

    /**
     * Performs physiological range and internal consistency cross-checks on a draft.
     * Never silently alters user-verified metrics without surfacing a clear discrepancy warning;
     * derives missing secondary ratios (like ECW/TBW or BMI) ONLY when primary inputs are present.
     */
    fun validateAndDerive(draft: ParsedInBodyDraft): ParsedInBodyDraft {
        val warnings = mutableListOf<DiscrepancyWarning>()
        val provenance = draft.fieldProvenance.toMutableMap()
        val confidence = draft.fieldConfidence.toMutableMap()

        var bmi = draft.bmi
        var ecwTbw = draft.ecwTbwRatio
        var ffm = draft.fatFreeMassKg
        var bodyFatPct = draft.bodyFatPct
        var tbw = draft.totalBodyWaterL

        if (tbw == null && draft.icwL != null && draft.ecwL != null) {
            tbw = round1(draft.icwL + draft.ecwL)
            provenance.putIfAbsent("totalBodyWaterL", Provenance.DERIVED_CHECK)
            confidence.putIfAbsent("totalBodyWaterL", 0.80)
        }

        if (ecwTbw == null && draft.ecwL != null && tbw != null && tbw > 0.0) {
            ecwTbw = round3(draft.ecwL / tbw)
            provenance.putIfAbsent("ecwTbwRatio", Provenance.DERIVED_CHECK)
            confidence.putIfAbsent("ecwTbwRatio", 0.80)
        } else if (ecwTbw != null && draft.ecwL != null && tbw != null && tbw > 0.0) {
            val calc = draft.ecwL / tbw
            if (abs(calc - ecwTbw) > 0.025) {
                warnings += DiscrepancyWarning(
                    code = "ECW_TBW_MISMATCH",
                    severity = "WARN",
                    message = "ECW/TBW (${round3(ecwTbw)}) differs from ECW÷TBW (${round3(calc)}). Verify hydration row."
                )
            }
        }

        val w = draft.weightKg
        val h = draft.heightCm
        if (w != null && h != null && h > 80.0) {
            val hMeters = h / 100.0
            val calcBmi = round1(w / (hMeters * hMeters))
            if (bmi == null) {
                bmi = calcBmi
                provenance.putIfAbsent("bmi", Provenance.DERIVED_CHECK)
                confidence.putIfAbsent("bmi", 0.82)
            } else if (abs(calcBmi - bmi) > 1.5) {
                warnings += DiscrepancyWarning(
                    code = "BMI_MISMATCH",
                    severity = "WARN",
                    message = "Reported BMI ($bmi) differs from Weight/Height² ($calcBmi). Check height or weight digits."
                )
            }
        }

        if (w != null && draft.fatMassKg != null) {
            if (ffm == null && w > draft.fatMassKg) {
                ffm = round1(w - draft.fatMassKg)
                provenance.putIfAbsent("fatFreeMassKg", Provenance.DERIVED_CHECK)
                confidence.putIfAbsent("fatFreeMassKg", 0.78)
            } else if (ffm != null && abs((ffm + draft.fatMassKg) - w) > 1.8) {
                warnings += DiscrepancyWarning(
                    code = "FFM_FAT_WEIGHT_SUM",
                    severity = "WARN",
                    message = "FFM ($ffm kg) + Fat Mass (${draft.fatMassKg} kg) = ${round1(ffm + draft.fatMassKg)} kg vs Weight $w kg."
                )
            }
            if (bodyFatPct == null && w > 0.0) {
                bodyFatPct = round1((draft.fatMassKg / w) * 100.0)
                provenance.putIfAbsent("bodyFatPct", Provenance.DERIVED_CHECK)
                confidence.putIfAbsent("bodyFatPct", 0.78)
            } else if (bodyFatPct != null && w > 0.0) {
                val expectedFatPct = round1((draft.fatMassKg / w) * 100.0)
                if (abs(expectedFatPct - bodyFatPct) > 2.5) {
                    warnings += DiscrepancyWarning(
                        code = "PBF_MISMATCH",
                        severity = "WARN",
                        message = "Percent Body Fat ($bodyFatPct%) differs from Fat Mass ÷ Weight ($expectedFatPct%)."
                    )
                }
            }
        }

        if (w != null && tbw != null && draft.bodyProteinKg != null && draft.mineralsKg != null && draft.fatMassKg != null) {
            val compSum = round1(tbw + draft.bodyProteinKg + draft.mineralsKg + draft.fatMassKg)
            if (abs(compSum - w) > 2.5) {
                warnings += DiscrepancyWarning(
                    code = "COMPARTMENT_SUM_MISMATCH",
                    severity = "WARN",
                    message = "TBW + Protein + Minerals + Fat ($compSum kg) differs from Weight ($w kg). Review OCR rows."
                )
            }
        }

        if (w != null && (w < 25.0 || w > 280.0)) {
            warnings += DiscrepancyWarning("WEIGHT_RANGE", "WARN", "Weight ($w kg) looks outside typical adult range.")
        }
        if (bodyFatPct != null && (bodyFatPct < 3.0 || bodyFatPct > 65.0)) {
            warnings += DiscrepancyWarning("PBF_RANGE", "WARN", "Body Fat ($bodyFatPct%) looks unusual — verify decimal point.")
        }
        if (draft.skeletalMuscleKg != null && w != null && draft.skeletalMuscleKg >= w) {
            warnings += DiscrepancyWarning("SMM_GT_WEIGHT", "WARN", "Skeletal Muscle (${draft.skeletalMuscleKg} kg) cannot exceed Weight ($w kg).")
        }
        if (ecwTbw != null && (ecwTbw < 0.32 || ecwTbw > 0.46)) {
            warnings += DiscrepancyWarning("ECW_RANGE", "INFO", "ECW/TBW ($ecwTbw) is outside usual 0.360–0.400 reference band — confirm OCR digits.")
        }

        return draft.copy(
            bmi = bmi,
            ecwTbwRatio = ecwTbw,
            fatFreeMassKg = ffm,
            bodyFatPct = bodyFatPct,
            totalBodyWaterL = tbw,
            discrepancies = warnings,
            fieldConfidence = confidence,
            fieldProvenance = provenance
        )
    }

    fun computeDocumentFingerprint(
        draft: ParsedInBodyDraft,
        documentBytesHash: String = ""
    ): String {
        val canonical = buildString {
            append(draft.testDate).append('|')
            append(draft.testTime).append('|')
            append(draft.deviceName.lowercase(Locale.ROOT)).append('|')
            append(draft.weightKg?.let { round1(it) } ?: "x").append('|')
            append(draft.bodyFatPct?.let { round1(it) } ?: "x").append('|')
            append(draft.skeletalMuscleKg?.let { round1(it) } ?: "x").append('|')
            append(draft.fatMassKg?.let { round1(it) } ?: "x").append('|')
            append(draft.bmrKcal ?: "x").append('|')
            append(draft.inBodyScore ?: "x").append('|')
            append(documentBytesHash.take(24))
        }
        return sha256Hex(canonical.toByteArray(Charsets.UTF_8))
    }

    fun sha256Hex(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun detectDuplicateOrConflict(
        candidate: InBodyReportEntity,
        existingReports: List<InBodyReportEntity>,
        ignoreReportId: Long = 0L
    ): DuplicateCheckResult {
        val others = existingReports.filter { it.id != ignoreReportId }
        if (candidate.fingerprintHash.isNotBlank()) {
            val exact = others.firstOrNull {
                it.fingerprintHash.isNotBlank() && it.fingerprintHash == candidate.fingerprintHash
            }
            if (exact != null) {
                return DuplicateCheckResult.ExactDuplicate(exact)
            }
        }
        val metricMatch = others.firstOrNull { existing ->
            existing.testDate == candidate.testDate &&
                abs(existing.weightKg - candidate.weightKg) < 0.05 &&
                existing.bodyFatPct == candidate.bodyFatPct &&
                existing.skeletalMuscleKg == candidate.skeletalMuscleKg
        }
        if (metricMatch != null) {
            return DuplicateCheckResult.ExactDuplicate(metricMatch)
        }
        val sameDate = others.filter { it.testDate == candidate.testDate }
        if (sameDate.isNotEmpty()) {
            return DuplicateCheckResult.SameDateConflict(sameDate)
        }
        return DuplicateCheckResult.NoConflict
    }

    fun serializeSegmentalDetailsJson(
        lean: Map<SegmentalRegion, SegmentalMetric>,
        fat: Map<SegmentalRegion, SegmentalMetric>
    ): String {
        val root = JSONObject()
        val leanObj = JSONObject()
        lean.forEach { (region, m) ->
            leanObj.put(region.key, JSONObject().apply {
                m.kg?.let { put("kg", it) }
                m.pctOfStandard?.let { put("pct", it) }
                m.ecwTbwRatio?.let { put("ecwTbw", it) }
                m.phaseAngleDeg?.let { put("phaseAngleDeg", it) }
                m.ratingLabel?.let { put("rating", it) }
            })
        }
        val fatObj = JSONObject()
        fat.forEach { (region, m) ->
            fatObj.put(region.key, JSONObject().apply {
                m.kg?.let { put("kg", it) }
                m.pctOfStandard?.let { put("pct", it) }
                m.ratingLabel?.let { put("rating", it) }
            })
        }
        root.put("lean", leanObj)
        root.put("fat", fatObj)
        return root.toString()
    }

    fun parseSegmentalDetailsJson(json: String): Pair<Map<SegmentalRegion, SegmentalMetric>, Map<SegmentalRegion, SegmentalMetric>> {
        if (json.isBlank() || json == "{}") return emptyMap<SegmentalRegion, SegmentalMetric>() to emptyMap()
        return runCatching {
            val root = JSONObject(json)
            fun readMap(obj: JSONObject?): Map<SegmentalRegion, SegmentalMetric> {
                if (obj == null) return emptyMap()
                val out = linkedMapOf<SegmentalRegion, SegmentalMetric>()
                SegmentalRegion.entries.forEach { region ->
                    obj.optJSONObject(region.key)?.let { m ->
                        out[region] = SegmentalMetric(
                            kg = m.optDouble("kg").takeIf { !it.isNaN() },
                            pctOfStandard = m.optDouble("pct").takeIf { !it.isNaN() },
                            ecwTbwRatio = m.optDouble("ecwTbw").takeIf { !it.isNaN() },
                            phaseAngleDeg = m.optDouble("phaseAngleDeg").takeIf { !it.isNaN() },
                            ratingLabel = m.optString("rating").takeIf { it.isNotBlank() }
                        )
                    }
                }
                return out
            }
            readMap(root.optJSONObject("lean")) to readMap(root.optJSONObject("fat"))
        }.getOrDefault(emptyMap<SegmentalRegion, SegmentalMetric>() to emptyMap())
    }

    fun serializeHistoricalSeriesJson(points: List<HistoricalPoint>): String {
        val arr = JSONArray()
        points.forEach { p ->
            arr.put(JSONObject().apply {
                put("dateLabel", p.dateLabel)
                p.weightKg?.let { put("weightKg", it) }
                p.skeletalMuscleKg?.let { put("skeletalMuscleKg", it) }
                p.bodyFatPct?.let { put("bodyFatPct", it) }
                p.ecwTbwRatio?.let { put("ecwTbwRatio", it) }
            })
        }
        return arr.toString()
    }

    fun parseHistoricalSeriesJson(json: String): List<HistoricalPoint> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                HistoricalPoint(
                    dateLabel = obj.optString("dateLabel", "Scan ${idx + 1}"),
                    weightKg = obj.optDouble("weightKg").takeIf { !it.isNaN() },
                    skeletalMuscleKg = obj.optDouble("skeletalMuscleKg").takeIf { !it.isNaN() },
                    bodyFatPct = obj.optDouble("bodyFatPct").takeIf { !it.isNaN() },
                    ecwTbwRatio = obj.optDouble("ecwTbwRatio").takeIf { !it.isNaN() }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializeProvenanceJson(map: Map<String, Provenance>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.key) }
        return obj.toString()
    }

    fun draftToEntity(
        draft: ParsedInBodyDraft,
        existingId: Long = 0L,
        isConfirmed: Boolean = true,
        photoPath: String? = null
    ): InBodyReportEntity? {
        val weight = draft.weightKg ?: return null
        if (!weight.isFinite() || weight <= 0.0) return null
        val lean = draft.segmentalLean
        val fat = draft.segmentalFat
        return InBodyReportEntity(
            id = existingId,
            testDate = draft.testDate.ifBlank { DateUtils.todayIso() },
            testTime = draft.testTime,
            deviceName = draft.deviceName.ifBlank { "InBody" },
            isConfirmed = isConfirmed,
            weightKg = round1(weight),
            heightCm = draft.heightCm?.let(::round1),
            bmi = draft.bmi?.let(::round1),
            bodyFatPct = draft.bodyFatPct?.let(::round1),
            fatMassKg = draft.fatMassKg?.let(::round1),
            skeletalMuscleKg = draft.skeletalMuscleKg?.let(::round1),
            fatFreeMassKg = draft.fatFreeMassKg?.let(::round1),
            totalBodyWaterL = draft.totalBodyWaterL?.let(::round1),
            bodyProteinKg = draft.bodyProteinKg?.let(::round1),
            mineralsKg = draft.mineralsKg?.let(::round2),
            bmrKcal = draft.bmrKcal,
            recommendedCalories = draft.recommendedCalories,
            inBodyScore = draft.inBodyScore,
            waistHipRatio = draft.waistHipRatio?.let(::round2),
            visceralFatLevel = draft.visceralFatLevel,
            smi = draft.smi?.let(::round1),
            obesityDegreePct = draft.obesityDegreePct,
            targetWeightKg = draft.targetWeightKg?.let(::round1),
            suggestedFatReductionKg = draft.suggestedFatReductionKg?.let(::round1),
            suggestedMuscleAdjustmentKg = draft.suggestedMuscleAdjustmentKg?.let(::round1),
            segLeanLeftArm = lean[SegmentalRegion.LEFT_ARM]?.kg?.let(::round2),
            segLeanRightArm = lean[SegmentalRegion.RIGHT_ARM]?.kg?.let(::round2),
            segLeanTrunk = lean[SegmentalRegion.TRUNK]?.kg?.let(::round2),
            segLeanLeftLeg = lean[SegmentalRegion.LEFT_LEG]?.kg?.let(::round2),
            segLeanRightLeg = lean[SegmentalRegion.RIGHT_LEG]?.kg?.let(::round2),
            segFatLeftArm = fat[SegmentalRegion.LEFT_ARM]?.kg?.let(::round2),
            segFatRightArm = fat[SegmentalRegion.RIGHT_ARM]?.kg?.let(::round2),
            segFatTrunk = fat[SegmentalRegion.TRUNK]?.kg?.let(::round2),
            segFatLeftLeg = fat[SegmentalRegion.LEFT_LEG]?.kg?.let(::round2),
            segFatRightLeg = fat[SegmentalRegion.RIGHT_LEG]?.kg?.let(::round2),
            photoPath = photoPath,
            notes = draft.notes,
            dataSource = draft.dataSource.key,
            reportType = draft.reportType.key,
            originalUnits = draft.originalUnits.key,
            normalizedUnits = UnitSystem.METRIC.key,
            fingerprintHash = draft.fingerprintHash.ifBlank { computeDocumentFingerprint(draft) },
            reportedAge = draft.reportedAge,
            icwL = draft.icwL?.let(::round1),
            ecwL = draft.ecwL?.let(::round1),
            ecwTbwRatio = draft.ecwTbwRatio?.let(::round3),
            dryLeanMassKg = draft.dryLeanMassKg?.let(::round1),
            softLeanMassKg = draft.softLeanMassKg?.let(::round1),
            bodyCellMassKg = draft.bodyCellMassKg?.let(::round1),
            boneMineralContentKg = draft.boneMineralContentKg?.let(::round2),
            wholeBodyPhaseAngleDeg = draft.wholeBodyPhaseAngleDeg?.let(::round1),
            fmi = draft.fmi?.let(::round1),
            ffmi = draft.ffmi?.let(::round1),
            visceralFatAreaCm2 = draft.visceralFatAreaCm2?.let(::round1),
            waistCircumferenceCm = draft.waistCircumferenceCm?.let(::round1),
            segmentalDetailsJson = serializeSegmentalDetailsJson(lean, fat),
            historicalSeriesJson = serializeHistoricalSeriesJson(draft.historicalSeries),
            provenanceJson = serializeProvenanceJson(draft.fieldProvenance),
            aiAssistedFieldsCsv = draft.aiAssistedFields.sorted().joinToString(",")
        )
    }

    fun entityToDraft(entity: InBodyReportEntity): ParsedInBodyDraft {
        val (leanJson, fatJson) = parseSegmentalDetailsJson(entity.segmentalDetailsJson)
        val mergedLean = leanJson.toMutableMap()
        fun ensureLean(region: SegmentalRegion, kg: Double?) {
            if (kg != null && mergedLean[region] == null) mergedLean[region] = SegmentalMetric(kg = kg)
        }
        ensureLean(SegmentalRegion.LEFT_ARM, entity.segLeanLeftArm)
        ensureLean(SegmentalRegion.RIGHT_ARM, entity.segLeanRightArm)
        ensureLean(SegmentalRegion.TRUNK, entity.segLeanTrunk)
        ensureLean(SegmentalRegion.LEFT_LEG, entity.segLeanLeftLeg)
        ensureLean(SegmentalRegion.RIGHT_LEG, entity.segLeanRightLeg)

        val mergedFat = fatJson.toMutableMap()
        fun ensureFat(region: SegmentalRegion, kg: Double?) {
            if (kg != null && mergedFat[region] == null) mergedFat[region] = SegmentalMetric(kg = kg)
        }
        ensureFat(SegmentalRegion.LEFT_ARM, entity.segFatLeftArm)
        ensureFat(SegmentalRegion.RIGHT_ARM, entity.segFatRightArm)
        ensureFat(SegmentalRegion.TRUNK, entity.segFatTrunk)
        ensureFat(SegmentalRegion.LEFT_LEG, entity.segFatLeftLeg)
        ensureFat(SegmentalRegion.RIGHT_LEG, entity.segFatRightLeg)

        return validateAndDerive(
            ParsedInBodyDraft(
                testDate = entity.testDate,
                testTime = entity.testTime,
                deviceName = entity.deviceName,
                dataSource = DataSource.fromKey(entity.dataSource),
                reportType = ReportType.entries.firstOrNull { it.key == entity.reportType } ?: ReportType.STANDARD,
                originalUnits = if (entity.originalUnits == "IMPERIAL") UnitSystem.IMPERIAL else UnitSystem.METRIC,
                reportedAge = entity.reportedAge,
                heightCm = entity.heightCm,
                weightKg = entity.weightKg,
                bmi = entity.bmi,
                bodyFatPct = entity.bodyFatPct,
                fatMassKg = entity.fatMassKg,
                skeletalMuscleKg = entity.skeletalMuscleKg,
                fatFreeMassKg = entity.fatFreeMassKg,
                totalBodyWaterL = entity.totalBodyWaterL,
                icwL = entity.icwL,
                ecwL = entity.ecwL,
                ecwTbwRatio = entity.ecwTbwRatio,
                bodyProteinKg = entity.bodyProteinKg,
                mineralsKg = entity.mineralsKg,
                boneMineralContentKg = entity.boneMineralContentKg,
                dryLeanMassKg = entity.dryLeanMassKg,
                softLeanMassKg = entity.softLeanMassKg,
                bodyCellMassKg = entity.bodyCellMassKg,
                wholeBodyPhaseAngleDeg = entity.wholeBodyPhaseAngleDeg,
                bmrKcal = entity.bmrKcal,
                recommendedCalories = entity.recommendedCalories,
                inBodyScore = entity.inBodyScore,
                waistHipRatio = entity.waistHipRatio,
                visceralFatLevel = entity.visceralFatLevel,
                visceralFatAreaCm2 = entity.visceralFatAreaCm2,
                waistCircumferenceCm = entity.waistCircumferenceCm,
                smi = entity.smi,
                fmi = entity.fmi,
                ffmi = entity.ffmi,
                obesityDegreePct = entity.obesityDegreePct,
                targetWeightKg = entity.targetWeightKg,
                suggestedFatReductionKg = entity.suggestedFatReductionKg,
                suggestedMuscleAdjustmentKg = entity.suggestedMuscleAdjustmentKg,
                segmentalLean = mergedLean,
                segmentalFat = mergedFat,
                historicalSeries = parseHistoricalSeriesJson(entity.historicalSeriesJson),
                aiAssistedFields = entity.aiAssistedFieldsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet(),
                fingerprintHash = entity.fingerprintHash,
                notes = entity.notes
            )
        )
    }

    // =========================================================================
    // INTERNAL EXTRACTION HELPERS
    // =========================================================================

    private fun normalizeWhitespace(s: String): String =
        s.trim().replace(Regex("\\s+"), " ")

    private fun normalizeNumberToken(token: String): Double? {
        val cleaned = token.replace(',', '.').trim()
        return cleaned.toDoubleOrNull()
    }

    private fun detectDeviceName(lowerText: String): String = when {
        "970" in lowerText -> "InBody 970"
        "770" in lowerText -> "InBody 770"
        "570" in lowerText -> "InBody 570"
        "370s" in lowerText -> "InBody 370S"
        "370" in lowerText -> "InBody 370"
        "270" in lowerText -> "InBody 270"
        "260" in lowerText -> "InBody 260"
        "230" in lowerText -> "InBody 230"
        "bwa" in lowerText -> "InBody BWA"
        "lookin'body" in lowerText || "lookinbody" in lowerText -> "InBody (Lookin'Body)"
        else -> "InBody"
    }

    private fun extractDateTime(lines: List<String>, fallbackDateIso: String): Pair<String, String> {
        var foundDate: String? = null
        var foundTime = ""
        val monthMap = mapOf(
            "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
            "jul" to 7, "aug" to 8, "sep" to 9, "sept" to 9, "oct" to 10, "nov" to 11, "dec" to 12
        )
        for (line in lines.take(18)) {
            if (foundDate == null) {
                DATE_YMD_REGEX.find(line)?.let { m ->
                    val y = m.groupValues[1].toInt()
                    val mo = m.groupValues[2].toInt().coerceIn(1, 12)
                    val d = m.groupValues[3].toInt().coerceIn(1, 31)
                    foundDate = "%04d-%02d-%02d".format(Locale.US, y, mo, d)
                }
            }
            if (foundDate == null) {
                DATE_DMY_REGEX.find(line)?.let { m ->
                    val a = m.groupValues[1].toInt()
                    val b = m.groupValues[2].toInt()
                    val y = m.groupValues[3].toInt()
                    val (d, mo) = if (b > 12) b to a else a to b
                    foundDate = "%04d-%02d-%02d".format(Locale.US, y, mo.coerceIn(1, 12), d.coerceIn(1, 31))
                }
            }
            if (foundDate == null) {
                MONTH_DATE_REGEX.find(line)?.let { m ->
                    val d = m.groupValues[1].toInt().coerceIn(1, 31)
                    val mo = monthMap[m.groupValues[2].lowercase(Locale.ROOT)] ?: 1
                    val y = m.groupValues[3].toInt()
                    foundDate = "%04d-%02d-%02d".format(Locale.US, y, mo, d)
                }
            }
            if (foundTime.isBlank()) {
                TIME_REGEX.find(line)?.let { t ->
                    var hh = t.groupValues[1].toInt()
                    val mm = t.groupValues[2].toInt()
                    val ampm = t.groupValues[3].lowercase(Locale.ROOT)
                    if (ampm == "pm" && hh < 12) hh += 12
                    if (ampm == "am" && hh == 12) hh = 0
                    foundTime = "%02d:%02d".format(Locale.US, hh, mm)
                }
            }
        }
        return (foundDate ?: fallbackDateIso) to foundTime
    }

    private fun extractReportedAge(lines: List<String>): Int? {
        for (line in lines.take(20)) {
            val match = Regex("""\bage\b\s*[:#\-]?\s*(\d{2})\b""", RegexOption.IGNORE_CASE).find(line)
            if (match != null) {
                val age = match.groupValues[1].toIntOrNull()
                if (age != null && age in 10..99) return age
            }
        }
        return null
    }

    private fun extractHeightCm(lines: List<String>, usesImperialHeight: Boolean): Double? {
        for (line in lines.take(25)) {
            val lower = line.lowercase(Locale.ROOT)
            if ("height" in lower || "cm" in lower || "ft" in lower || "'" in line) {
                HEIGHT_FEET_IN_REGEX.find(line)?.let { m ->
                    val ft = m.groupValues[1].toDoubleOrNull() ?: 0.0
                    val inches = m.groupValues[2].toDoubleOrNull() ?: 0.0
                    val cm = ((ft * 12.0) + inches) * INCH_TO_CM
                    if (cm in 100.0..240.0) return cm
                }
                Regex("""(\d{2,3}(?:\.\d+)?)\s*cm\b""", RegexOption.IGNORE_CASE).find(line)?.let { m ->
                    val cm = m.groupValues[1].toDoubleOrNull()
                    if (cm != null && cm in 100.0..240.0) return cm
                }
                if ("height" in lower) {
                    val v = extractFirstNumberInRange(line, if (usesImperialHeight) 40.0..95.0 else 100.0..240.0)
                    if (v != null) return if (usesImperialHeight || v < 95.0) v * INCH_TO_CM else v
                }
            }
        }
        return null
    }

    private fun extractWeightValue(lines: List<String>, usesImperialWeight: Boolean): Double? {
        val minVal = if (usesImperialWeight) 55.0 else 25.0
        val maxVal = if (usesImperialWeight) 700.0 else 320.0
        val excludedPrefixes = listOf("target", "control", "loss", "gain", "standard", "normal")
        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase(Locale.ROOT)
            if (excludedPrefixes.any { "$it weight" in lower }) continue
            if ("weight" in lower && !lower.contains("weight control") && !lower.contains("target weight")) {
                val afterLabel = line.substringAfter("weight", missingDelimiterValue = line)
                val v = extractPlausibleMetricFromSnippet(afterLabel, minVal, maxVal)
                    ?: lines.getOrNull(i + 1)?.let { extractPlausibleMetricFromSnippet(it, minVal, maxVal) }
                if (v != null) return if (usesImperialWeight) v * LB_TO_KG else v
            }
        }
        return null
    }

    private fun extractValueNearLabels(
        lines: List<String>,
        labels: List<String>,
        min: Double,
        max: Double,
        allowUnitSuffix: Boolean
    ): Double? {
        for (label in labels) {
            for (i in lines.indices) {
                val line = lines[i]
                val lower = line.lowercase(Locale.ROOT)
                val idx = lower.indexOf(label)
                if (idx < 0) continue
                // Guard against hitting sub-strings inside unrelated words (e.g. "bmi" vs "submit")
                if (idx > 0 && lower[idx - 1].isLetter()) continue
                // Skip weight control lines when looking for Weight or Fat Mass
                if (label in setOf("fat mass", "weight") && "control" in lower) continue
                val tail = line.substring(idx + label.length)
                val direct = extractPlausibleMetricFromSnippet(tail, min, max, preferFirst = true, allowUnitSuffix = allowUnitSuffix)
                if (direct != null) return direct
                // Check next line if OCR split label and value vertically
                val nextLine = lines.getOrNull(i + 1)
                if (nextLine != null && nextLine.length <= 40) {
                    val onNext = extractPlausibleMetricFromSnippet(nextLine, min, max, preferFirst = true, allowUnitSuffix = allowUnitSuffix)
                    if (onNext != null) return onNext
                }
            }
        }
        return null
    }

    private fun extractPlausibleMetricFromSnippet(
        snippet: String,
        min: Double,
        max: Double,
        preferFirst: Boolean = true,
        allowUnitSuffix: Boolean = true
    ): Double? {
        // Strip parenthetical normal range like (56.8~76.8) or [27.3-33.3] before choosing value!
        val withoutRanges = snippet
            .replace(Regex("""\(\s*\d+(?:[.,]\d+)?\s*[~\-–]\s*\d+(?:[.,]\d+)?\s*\)"""), " ")
            .replace(Regex("""\[\s*\d+(?:[.,]\d+)?\s*[~\-–]\s*\d+(?:[.,]\d+)?\s*]"""), " ")
        val candidates = NUM_REGEX.findAll(withoutRanges)
            .mapNotNull { m ->
                val raw = m.value
                // Ignore pure reference threshold tokens if immediately followed by "~" or "-" range
                val afterIdx = m.range.last + 1
                val nextChar = withoutRanges.getOrNull(afterIdx)
                if (nextChar == '~' || nextChar == '–') return@mapNotNull null
                if (!allowUnitSuffix && nextChar == '/') return@mapNotNull null
                normalizeNumberToken(raw)?.takeIf { it in min..max }
            }
            .toList()
        return if (preferFirst) candidates.firstOrNull() else candidates.lastOrNull()
    }

    private fun extractFirstNumberInRange(line: String, range: ClosedFloatingPointRange<Double>): Double? =
        NUM_REGEX.findAll(line)
            .mapNotNull { normalizeNumberToken(it.value) }
            .firstOrNull { it in range }

    private fun extractInBodyScore(lines: List<String>): Int? {
        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase(Locale.ROOT)
            if ("inbody score" in lower || ("score" in lower && "/100" in lower)) {
                val frac = Regex("""(\d{2,3})\s*/\s*100\b""").find(line)?.groupValues?.get(1)?.toIntOrNull()
                if (frac != null && frac in 20..120) return frac
                val tail = line.substringAfter("score", line)
                val v = extractFirstNumberInRange(tail, 20.0..120.0)?.roundToInt()
                    ?: lines.getOrNull(i + 1)?.let { extractFirstNumberInRange(it, 20.0..120.0)?.roundToInt() }
                if (v != null) return v
            }
        }
        return null
    }

    private fun extractControlDelta(
        lines: List<String>,
        labels: List<String>,
        usesImperialWeight: Boolean
    ): Double? {
        for (label in labels) {
            for (line in lines) {
                val lower = line.lowercase(Locale.ROOT)
                if (label in lower) {
                    val tail = line.substringAfter(label)
                    val v = NUM_REGEX.find(tail)?.value?.let(::normalizeNumberToken)
                    if (v != null && abs(v) <= 150.0) {
                        return if (usesImperialWeight) v * LB_TO_KG else v
                    }
                }
            }
        }
        return null
    }

    private fun parseSegmentalSections(
        lines: List<String>,
        usesImperialWeight: Boolean
    ): Pair<Map<SegmentalRegion, SegmentalMetric>, Map<SegmentalRegion, SegmentalMetric>> {
        val leanMap = linkedMapOf<SegmentalRegion, SegmentalMetric>()
        val fatMap = linkedMapOf<SegmentalRegion, SegmentalMetric>()
        var section = "AUTO" // AUTO, LEAN, FAT, ECW, PHASE

        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase(Locale.ROOT)
            when {
                "segmental lean" in lower -> { section = "LEAN"; continue }
                "segmental fat" in lower -> { section = "FAT"; continue }
                "segmental ecw" in lower || "segmental water" in lower -> { section = "ECW"; continue }
                "segmental phase" in lower -> { section = "PHASE"; continue }
                "research parameters" in lower || "body composition history" in lower -> { section = "OTHER" }
            }

            val region = detectSegmentalRegion(lower) ?: continue
            val nums = extractSegmentalNumbers(line)
            val ecwVal = nums.firstOrNull { it in 0.30..0.50 }
            val phaseVal = if (section == "PHASE") nums.firstOrNull { it in 2.0..14.0 } else null
            val pctVal = Regex("""(\d{2,3}(?:\.\d+)?)\s*%""").find(line)?.groupValues?.get(1)?.toDoubleOrNull()
                ?: nums.firstOrNull { it >= 30.0 && it <= 350.0 && it != ecwVal }
            val kgCandidate = nums.firstOrNull { v ->
                v != pctVal && v != ecwVal && v != phaseVal && v in 0.1..85.0
            }?.let { if (usesImperialWeight) round2(it * LB_TO_KG) else round2(it) }

            val rating = when {
                "over" in lower || "high" in lower -> "Over"
                "under" in lower || "low" in lower -> "Under"
                "normal" in lower || "standard" in lower -> "Normal"
                else -> null
            }

            when (section) {
                "FAT" -> {
                    fatMap[region] = SegmentalMetric(kg = kgCandidate, pctOfStandard = pctVal?.let(::round1), ratingLabel = rating)
                }
                "ECW" -> {
                    val prev = leanMap[region] ?: SegmentalMetric()
                    leanMap[region] = prev.copy(ecwTbwRatio = ecwVal?.let(::round3))
                }
                "PHASE" -> {
                    val prev = leanMap[region] ?: SegmentalMetric()
                    leanMap[region] = prev.copy(phaseAngleDeg = phaseVal?.let(::round1))
                }
                else -> {
                    // AUTO or LEAN
                    if ("fat" in lower && "lean" !in lower) {
                        fatMap[region] = SegmentalMetric(kg = kgCandidate, pctOfStandard = pctVal?.let(::round1), ratingLabel = rating)
                    } else if (!leanMap.containsKey(region)) {
                        leanMap[region] = SegmentalMetric(
                            kg = kgCandidate,
                            pctOfStandard = pctVal?.let(::round1),
                            ecwTbwRatio = ecwVal?.let(::round3),
                            ratingLabel = rating
                        )
                    } else if (!fatMap.containsKey(region)) {
                        fatMap[region] = SegmentalMetric(kg = kgCandidate, pctOfStandard = pctVal?.let(::round1), ratingLabel = rating)
                    }
                }
            }
        }
        return leanMap to fatMap
    }

    private fun detectSegmentalRegion(lower: String): SegmentalRegion? = when {
        "left arm" in lower || Regex("""\bl\.?\s*arm\b|\bla\b""").containsMatchIn(lower) -> SegmentalRegion.LEFT_ARM
        "right arm" in lower || Regex("""\br\.?\s*arm\b|\bra\b""").containsMatchIn(lower) -> SegmentalRegion.RIGHT_ARM
        "trunk" in lower || Regex("""\btr\b""").containsMatchIn(lower) -> SegmentalRegion.TRUNK
        "left leg" in lower || Regex("""\bl\.?\s*leg\b|\bll\b""").containsMatchIn(lower) -> SegmentalRegion.LEFT_LEG
        "right leg" in lower || Regex("""\br\.?\s*leg\b|\brl\b""").containsMatchIn(lower) -> SegmentalRegion.RIGHT_LEG
        else -> null
    }

    private fun extractSegmentalNumbers(line: String): List<Double> =
        NUM_REGEX.findAll(line)
            .mapNotNull { normalizeNumberToken(it.value) }
            .toList()

    private fun parseHistoricalSeries(historyLines: List<String>, usesImperialWeight: Boolean): List<HistoricalPoint> {
        if (historyLines.isEmpty()) return emptyList()
        val dateLabels = mutableListOf<String>()
        var weights = emptyList<Double>()
        var smms = emptyList<Double>()
        var pbfs = emptyList<Double>()
        var ecws = emptyList<Double>()

        for (line in historyLines) {
            val lower = line.lowercase(Locale.ROOT)
            val dateMatches = Regex("""\b(?:\d{2,4}[./-]\d{1,2}[./-]\d{1,4})\b""").findAll(line).map { it.value }.toList()
            if (dateMatches.size >= 2 && dateLabels.isEmpty()) {
                dateLabels += dateMatches
            }
            val nums = NUM_REGEX.findAll(line).mapNotNull { normalizeNumberToken(it.value) }.toList()
            when {
                "weight" in lower && nums.isNotEmpty() -> {
                    weights = nums.filter { it in 25.0..600.0 }.map { if (usesImperialWeight) round1(it * LB_TO_KG) else round1(it) }
                }
                ("smm" in lower || "skeletal muscle" in lower) && nums.isNotEmpty() -> {
                    smms = nums.filter { it in 8.0..200.0 }.map { if (usesImperialWeight) round1(it * LB_TO_KG) else round1(it) }
                }
                ("pbf" in lower || "percent body fat" in lower || "body fat" in lower) && nums.isNotEmpty() -> {
                    pbfs = nums.filter { it in 3.0..70.0 }.map(::round1)
                }
                "ecw" in lower && nums.isNotEmpty() -> {
                    ecws = nums.filter { it in 0.30..0.50 }.map(::round3)
                }
            }
        }

        val count = maxOf(dateLabels.size, weights.size, smms.size, pbfs.size)
        if (count == 0) return emptyList()
        return (0 until count).map { idx ->
            HistoricalPoint(
                dateLabel = dateLabels.getOrNull(idx) ?: "Point ${idx + 1}",
                weightKg = weights.getOrNull(idx),
                skeletalMuscleKg = smms.getOrNull(idx),
                bodyFatPct = pbfs.getOrNull(idx),
                ecwTbwRatio = ecws.getOrNull(idx)
            )
        }
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
    private fun round3(v: Double): Double = (v * 1000.0).roundToInt() / 1000.0
}
