package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AiNutritionEngine
import com.example.core.BeastSmartSuggestionsEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.db.BeastDatabase
import com.example.data.db.BeastSeedData
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.data.logging.BeastCentralLoggingService
import com.example.widgets.BeastWidgetSnapshotLoader
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6G — End-to-End 15-Persona Regression Suite (`P01` through `P15`).
 *
 * Validates AI Nutrition parsing warnings, diet/allergy filtering, smart suggestions,
 * clinical workout widget guardrails, ED-support calorie hiding, and Women's Health
 * widget privacy firewall across all 15 synthetic user personas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6PersonaRegressionTest {

    private data class SyntheticPersona(
        val id: String,
        val name: String,
        val genderIdentity: String,
        val ageYears: Int,
        val diet: String,
        val allergiesCsv: String,
        val safetyFlagsCsv: String,
        val womensHealthOptIn: Boolean,
        val expectsClinicalWorkoutBlock: Boolean,
        val expectsEdCalorieGuardrail: Boolean
    )

    private val personas = listOf(
        SyntheticPersona("P01", "Aarav", "MALE", 24, "Non-Vegetarian", "", "", false, false, false),
        SyntheticPersona("P02", "Priya", "FEMALE", 27, "Vegetarian", "", "", true, false, false),
        SyntheticPersona("P03", "Rohan", "MALE", 31, "Eggetarian", "", "", false, false, false),
        SyntheticPersona("P04", "Ananya", "FEMALE", 29, "Vegan", "soy", "", true, false, false),
        SyntheticPersona("P05", "Sam", "NON_BINARY", 26, "Vegetarian", "peanut", "", false, false, false),
        SyntheticPersona("P06", "Jordan", "PREFER_NOT_TO_SAY", 34, "Non-Vegetarian", "dairy", "", false, false, false),
        SyntheticPersona("P07", "Kabir", "MALE", 16, "Vegetarian", "", "", false, false, false),
        SyntheticPersona("P08", "Meera", "FEMALE", 30, "Vegetarian", "", PersonalizationEngine.FLAG_PREGNANCY, true, true, false),
        SyntheticPersona("P09", "Kavya", "FEMALE", 32, "Eggetarian", "", PersonalizationEngine.FLAG_POSTPARTUM, true, true, false),
        SyntheticPersona("P10", "Neha", "FEMALE", 28, "Vegetarian", "", PersonalizationEngine.FLAG_BREASTFEEDING, true, false, false),
        SyntheticPersona("P11", "Tara", "FEMALE", 22, "Vegetarian", "", PersonalizationEngine.FLAG_ED_SUPPORT, true, false, true),
        SyntheticPersona("P12", "Vikram", "MALE", 48, "Non-Vegetarian", "gluten", PersonalizationEngine.FLAG_MEDICAL_SUPERVISION, false, true, false),
        SyntheticPersona("P13", "Dev", "MALE", 29, "Non-Vegetarian", "", "", false, false, false),
        SyntheticPersona("P14", "Diya", "FEMALE", 25, "Vegan", "dairy,peanut", "", false, false, false),
        SyntheticPersona("P15", "Alex", "NON_BINARY", 36, "Eggetarian", "shellfish", PersonalizationEngine.FLAG_ED_SUPPORT, false, false, true)
    )

    @Test
    fun `all 15 synthetic personas pass Phase 6 nutrition, suggestions, workout safety and widget privacy checks`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = BeastSeedData.foods()
        val today = DateUtils.todayIso()

        personas.forEach { p ->
            val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val repo = BeastRepository(db.dao(), db)
                repo.ensureSeeded()
                repo.dao.upsertProfile(
                    UserProfileEntity(
                        id = 1,
                        name = p.name,
                        age = p.ageYears,
                        dietaryPreference = p.diet,
                        allergies = p.allergiesCsv,
                        onboardingCompleted = true
                    )
                )
                repo.dao.upsertPersonalizationProfile(
                    UserPersonalizationProfileEntity(
                        id = 1,
                        genderIdentity = p.genderIdentity,
                        allergiesCsv = p.allergiesCsv,
                        safetyFlagsCsv = p.safetyFlagsCsv
                    )
                )
                if (p.womensHealthOptIn) {
                    repo.dao.upsertWomensWellnessPreferences(
                        WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true, showOnWidgets = false)
                    )
                    repo.dao.upsertMenstrualCycle(
                        MenstrualCycleEntity(startDateIso = "2026-12-01", cycleLengthDays = 28, notes = "Private ${p.id} Cycle")
                    )
                }

                // 1. AI Nutrition parser flags dietary / allergy conflicts accurately
                val testInput = when {
                    p.diet.equals("Vegan", ignoreCase = true) -> "100g paneer and 1 banana"
                    p.allergiesCsv.contains("peanut") -> "2 tbsp peanut butter and 1 banana"
                    p.allergiesCsv.contains("dairy") -> "1 glass milk and 2 boiled eggs"
                    else -> "2 chapatis and 1 katori dal"
                }
                val review = AiNutritionEngine.parseNaturalLanguageMeal(
                    input = testInput,
                    catalog = catalog,
                    foodLogs = emptyList(),
                    savedCombos = emptyList(),
                    dietaryPreference = p.diet,
                    allergiesCsv = p.allergiesCsv,
                    todayIso = today
                )
                assertTrue("${p.id}: expected parsed items", review.items.isNotEmpty())
                assertTrue("${p.id}: must require user confirmation", review.requiresUserConfirmation)
                if (p.diet.equals("Vegan", ignoreCase = true) || p.allergiesCsv.contains("peanut") || p.allergiesCsv.contains("dairy")) {
                    assertTrue("${p.id}: expected diet/allergy warning on '$testInput'", review.hasWarnings)
                }

                // 2. Smart suggestions honor ED guardrail and dietary constraints
                val suggestions = BeastSmartSuggestionsEngine.buildSuggestions(
                    foodLogs = emptyList(),
                    savedCombos = emptyList(),
                    foods = catalog,
                    waterLogs = emptyList(),
                    workoutSets = emptyList(),
                    expenses = emptyList(),
                    recoveryLogs = emptyList(),
                    todayIso = today,
                    dietaryPreference = p.diet,
                    allergiesCsv = p.allergiesCsv,
                    safetyFlagsCsv = p.safetyFlagsCsv,
                    remainingProteinG = 45.0,
                    remainingWaterMl = 1200
                )
                if (p.expectsEdCalorieGuardrail) {
                    assertFalse("${p.id}: ED persona must never receive protein/calorie gap closer", suggestions.any { it.id.startsWith("sug_prot_") })
                }

                // 3. Clinical safety guardrails block unconfirmed 1-tap widget workout start
                val centralService = BeastCentralLoggingService(context, repo)
                val workoutStart = centralService.startOrResumeTodaysWorkout(fromWidget = true)
                if (p.expectsClinicalWorkoutBlock) {
                    assertFalse("${p.id}: clinical safety persona must not auto-start workout from widget", workoutStart.success)
                    assertTrue("${p.id}: clinical safety persona must require in-app confirmation", workoutStart.requiresInAppConfirmation)
                } else {
                    assertTrue("${p.id}: non-clinical persona should start workout cleanly: ${workoutStart.message}", workoutStart.success)
                }

                // 4. Widget snapshot firewall: zero reproductive data leakage + ED calorie hiding
                val snap = BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
                val allText = listOf(
                    snap.todayWorkoutTitle,
                    snap.todayWorkoutStatus,
                    snap.motivationTitle,
                    snap.motivationMessage,
                    snap.commandCentreStatus,
                    snap.bodyWeightLine,
                    snap.bodyTrendLine
                ).joinToString(" ").lowercase()
                assertFalse("${p.id}: leaked cycle keyword to widget", allText.contains("cycle") || allText.contains("menstrual") || allText.contains("period"))
                if (p.expectsEdCalorieGuardrail) {
                    assertTrue("${p.id}: ED persona should hide calorie numbers on widget snapshot", snap.nutritionHiddenOrSafe)
                }
            } finally {
                db.close()
            }
        }
    }
}
