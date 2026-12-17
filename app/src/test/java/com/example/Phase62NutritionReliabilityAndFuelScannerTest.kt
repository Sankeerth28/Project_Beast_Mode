package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.FuelScannerIntelligence
import com.example.data.BeastRepository
import com.example.data.db.BeastDatabase
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.nutrition.BarcodeProductLookupService
import com.example.ui.scanner.FuelImagePipeline
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6.2 — Nutrition Reliability, Live CameraX Fuel Scanner, Barcode Lookup,
 * Indian FSSAI Label OCR, EXIF/Memory Image Pipeline & Nutrition Reconciliation Tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Phase62NutritionReliabilityAndFuelScannerTest {

    private lateinit var context: Context
    private lateinit var db: BeastDatabase
    private lateinit var repository: BeastRepository
    private lateinit var loggingService: BeastCentralLoggingService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BeastRepository(db.dao(), db)
        loggingService = BeastCentralLoggingService(context, repository)
        runBlocking { repository.ensureSeeded() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun barcodeValidation_verifiesGs1Mod10ForEan13Ean8UpcAAndRejectsCorruptCheckDigits() {
        // Valid EAN-13 (Amul Taaza Toned Milk)
        val validEan13 = FuelScannerIntelligence.validateBarcode("8901262010016")
        assertTrue(validEan13.isValid)
        assertTrue(validEan13.checkDigitVerified)
        assertEquals(FuelScannerIntelligence.BarcodeFormatKind.EAN_13, validEan13.format)

        // Corrupt last check digit on EAN-13
        val badEan13 = FuelScannerIntelligence.validateBarcode("8901262010017")
        assertFalse(badEan13.isValid)
        assertFalse(badEan13.checkDigitVerified)
        assertNotNull(badEan13.errorMessage)

        // Valid UPC-A (12 digits: 036000291452)
        val validUpcA = FuelScannerIntelligence.validateBarcode("036000291452")
        assertTrue(validUpcA.isValid)
        assertEquals(FuelScannerIntelligence.BarcodeFormatKind.UPC_A, validUpcA.format)

        // Valid EAN-8 (96385074)
        val validEan8 = FuelScannerIntelligence.validateBarcode("96385074")
        assertTrue(validEan8.isValid)
        assertEquals(FuelScannerIntelligence.BarcodeFormatKind.EAN_8, validEan8.format)

        // Too short
        val tooShort = FuelScannerIntelligence.validateBarcode("1234")
        assertFalse(tooShort.isValid)
        assertEquals(FuelScannerIntelligence.BarcodeFormatKind.INVALID, tooShort.format)
    }

    @Test
    fun duplicateScanGuard_preventsRepeatedFrameTriggersUntilUnlockedOrCooldownPasses() {
        val guard = FuelScannerIntelligence.DuplicateScanGuard(cooldownMs = 2000L)
        assertTrue(guard.shouldAccept("8901262010016", nowMs = 1000L))
        // Locked until unlocked
        assertFalse(guard.shouldAccept("8901262010016", nowMs = 1500L))
        assertFalse(guard.shouldAccept("8901262010023", nowMs = 1600L))
        guard.unlockForNextScan()
        // Same code within cooldown still blocked
        assertFalse(guard.shouldAccept("8901262010016", nowMs = 2500L))
        // Different code immediately accepted
        assertTrue(guard.shouldAccept("8901262010023", nowMs = 2600L))
        guard.unlockForNextScan()
        // Original code accepted once cooldown elapses
        assertTrue(guard.shouldAccept("8901262010016", nowMs = 3500L))
    }

    @Test
    fun offlineIndianCatalog_allSeededBarcodesHaveValidGs1CheckDigits() {
        val catalog = FuelScannerIntelligence.indianPackagedFoodOfflineCatalog()
        assertTrue("Expected at least 10 offline Indian pack entries", catalog.size >= 10)
        catalog.forEach { item ->
            val v = FuelScannerIntelligence.validateBarcode(item.barcode)
            assertTrue("Seeded barcode ${item.barcode} (${item.productName}) must pass GS1 Mod-10", v.isValid && v.checkDigitVerified)
            assertTrue(item.kcalPer100g > 0.0)
        }
    }

    @Test
    fun barcodeLookupPipeline_resolvesOfflineIndianCatalog_cachesLocally_andNeverInventsUnknowns() = runBlocking {
        // 1. Offline Indian pack catalog match (with external OFF disabled)
        val amulLookup = BarcodeProductLookupService.lookupBarcode(
            rawBarcode = "8901262010016",
            dao = db.dao(),
            allowExternalOpenFoodFacts = false
        )
        assertEquals(BarcodeProductLookupService.LookupSource.OFFLINE_INDIAN_CATALOG, amulLookup.source)
        assertNotNull(amulLookup.product)
        assertEquals("Taaza Toned Milk", amulLookup.product?.productName)

        // 2. Subsequent scan hits LOCAL_USER_CACHE directly
        val cachedLookup = BarcodeProductLookupService.lookupBarcode(
            rawBarcode = "8901262010016",
            dao = db.dao(),
            allowExternalOpenFoodFacts = false
        )
        assertEquals(BarcodeProductLookupService.LookupSource.LOCAL_USER_CACHE, cachedLookup.source)

        // 3. Unknown valid EAN-13 (4006381333931) with offline mode -> UNKNOWN, product == null, NEVER invented!
        val unknownLookup = BarcodeProductLookupService.lookupBarcode(
            rawBarcode = "4006381333931",
            dao = db.dao(),
            allowExternalOpenFoodFacts = false
        )
        assertEquals(BarcodeProductLookupService.LookupSource.UNKNOWN, unknownLookup.source)
        assertNull(unknownLookup.product)
        assertTrue(unknownLookup.suggestLabelOcrFallback)
    }

    @Test
    fun barcodeLookupPipeline_parsesOpenFoodFactsV2Json_convertsKjToKcal_andCachesLocally() = runBlocking {
        val fakeOffJson = """
            {
              "status": 1,
              "product": {
                "product_name": "Organic Rolled Oats",
                "brands": "Nature Valley, Extra",
                "serving_size": "40 g",
                "ingredients_text_en": "100% Wholegrain Oats",
                "nutriments": {
                  "energy-kj_100g": 1590,
                  "proteins_100g": 12.5,
                  "carbohydrates_100g": 66.0,
                  "fat_100g": 6.5,
                  "fiber_100g": 10.2
                }
              }
            }
        """.trimIndent()

        val result = BarcodeProductLookupService.lookupBarcode(
            rawBarcode = "4006381333931",
            dao = db.dao(),
            allowExternalOpenFoodFacts = true,
            externalFetcher = { fakeOffJson }
        )
        assertEquals(BarcodeProductLookupService.LookupSource.OPEN_FOOD_FACTS_API, result.source)
        assertNotNull(result.product)
        assertEquals("Organic Rolled Oats", result.product?.productName)
        assertEquals("Nature Valley", result.product?.brand)
        val prod = result.product!!
        assertEquals(40.0, prod.servingSizeG, 0.1)
        // 1590 / 4.184 = 380.0 kcal
        assertEquals(380.0, prod.kcalPer100g, 0.5)
        assertEquals(BarcodeProductLookupService.OFF_ATTRIBUTION, prod.sourceLabel)

        // Cached in Room for future offline scans
        val localAgain = db.dao().getPackagedFoodByBarcode("4006381333931")
        assertNotNull(localAgain)
        assertEquals("Organic Rolled Oats", localAgain?.productName)
    }

    @Test
    fun detailedNutritionLabelOcr_handlesIndianFssaiFormat_kjConversion_nullableMissingFields_andAllergenDisclaimer() {
        // Test A: Indian FSSAI label with kJ-only energy, missing fibre, and allergen notice
        val fssaiLabel = """
            PINTOLA CRUNCHY PEANUT BUTTER
            Nutritional Information (Approximate Values)
            Serving Size: 32 g
            Per 100g
            Energy: 2615 kJ
            Protein: 30.0 g
            Total Carbohydrates: 19.0 g
            Total Sugars: 4.5 g
            Added Sugars: 0.0 g
            Total Fat: 49.0 g
            Saturated Fat: 8.5 g
            Sodium: 120 mg
            Ingredients: 100% Roasted Peanuts.
            Allergen Advice: Contains Peanuts.
        """.trimIndent()

        val parsed = FuelScannerIntelligence.parseDetailedNutritionLabel(fssaiLabel)
        assertEquals(FuelScannerIntelligence.LabelBasis.PER_100G, parsed.basis)
        assertTrue(parsed.energyConvertedFromKj)
        assertEquals(625.0, parsed.energyKcal!!, 0.5)
        assertEquals(30.0, parsed.proteinG!!, 0.1)
        assertEquals(19.0, parsed.carbsG!!, 0.1)
        assertEquals(4.5, parsed.totalSugarsG!!, 0.1)
        assertEquals(0.0, parsed.addedSugarsG!!, 0.1)
        assertEquals(49.0, parsed.totalFatG!!, 0.1)
        assertEquals(8.5, parsed.saturatedFatG!!, 0.1)
        assertEquals(120.0, parsed.sodiumMg!!, 0.1)
        // Fibre was NOT printed on label -> MUST stay null (NOT silently zeroed!)
        assertNull(parsed.fibreG)
        assertTrue(parsed.missingFields.contains("Fibre"))
        assertTrue(parsed.allergenDeclarations.any { it.contains("Peanut", ignoreCase = true) })
        assertTrue(parsed.allergenSafetyDisclaimer.contains("verify physical pack", ignoreCase = true))

        // Test B: Per-serving scaling + per 100ml detection + incomplete OCR warning
        val liquidLabel = """
            High Protein Milkshake
            Serving Size: 200 ml
            Per Serving
            Energy (kcal): 180
            Protein: 20 g
        """.trimIndent()
        val parsedLiquid = FuelScannerIntelligence.parseDetailedNutritionLabel(liquidLabel)
        assertEquals(FuelScannerIntelligence.LabelBasis.PER_SERVING, parsedLiquid.basis)
        assertEquals("ml", parsedLiquid.servingUnit)
        assertEquals(90.0, parsedLiquid.kcalPer100OrNull()!!, 0.1)
        assertEquals(10.0, parsedLiquid.proteinPer100OrNull()!!, 0.1)
        assertNull(parsedLiquid.carbsG)
        assertNull(parsedLiquid.totalFatG)
        assertTrue(parsedLiquid.allergenSafetyDisclaimer.contains("cannot guarantee allergen safety", ignoreCase = true))
    }

    @Test
    fun fuelImagePipeline_computesSafeDownsamplingAndCleansUpTempFiles() {
        assertEquals(1, FuelImagePipeline.computeInSampleSize(800, 600, 1280))
        assertEquals(2, FuelImagePipeline.computeInSampleSize(4000, 3000, 1280))
        assertEquals(4, FuelImagePipeline.computeInSampleSize(8000, 6000, 1280))

        val tempFile = FuelImagePipeline.createTemporaryCaptureFile(context)
        tempFile.writeText("ephemeral_test_capture")
        assertTrue(tempFile.exists())
        FuelImagePipeline.deleteTemporaryCapture(tempFile)
        assertFalse(tempFile.exists())
    }

    @Test
    fun centralLoggingService_reconcilesNutritionTotalsForSelectedDateWithoutFabrication() = runBlocking {
        val targetDate = "2026-12-10"
        val id = db.dao().insertFoodLog(
            FoodLogEntity(
                localDate = targetDate,
                mealCategory = "Lunch",
                foodId = "amul_taaza",
                foodName = "Amul Taaza Toned Milk",
                quantityAmount = 250.0,
                unitLabel = "ml",
                gramsEquivalent = 250.0,
                isRawEntry = false,
                kcal = 145.0,
                proteinG = 7.5,
                carbsG = 11.8,
                fatG = 7.5,
                fibreG = 0.0,
                costInr = 14.0,
                isHousehold = true,
                notes = "Phase 6.2 test"
            )
        )
        assertTrue(id > 0L)
        loggingService.reconcileAndSyncNutritionForDate(targetDate, "Logged milk")
        val logsOnDate = db.dao().getFoodLogsOnce().filter { it.localDate == targetDate }
        assertEquals(1, logsOnDate.size)
        assertEquals(145.0, logsOnDate.sumOf { it.kcal }, 0.1)
    }
}
