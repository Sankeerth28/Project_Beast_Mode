package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AiNutritionEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.widgets.BeastWidgetSnapshotLoader
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6.1 — Actual 15-Persona End-to-End Persistence, Logging, Undo & Widget Snapshot Suite.
 *
 * Unlike pure unit assertions, every persona (P01..P15) runs against a real Room SQLite database
 * via [BeastCentralLoggingService] and verifies persisted rows, Undo consistency, widget snapshots,
 * personalization preference persistence, safety blocks, and 100% offline local operation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase61PersonaEndToEndLoggingTest {

    private data class PersonaSpec(
        val id: String,
        val name: String,
        val age: Int,
        val sex: String,
        val genderIdentity: String,
        val characterStyle: String,
        val diet: String,
        val allergies: String,
        val safetyFlags: String,
        val womensHealthOn: Boolean,
        val mealCommand: String,
        val expectMealWarning: Boolean = false,
        val expectWidgetWorkoutBlocked: Boolean = false,
        val expectSafeNutritionWidget: Boolean = false
    )

    private val personas = listOf(
        PersonaSpec("P01", "Aarav", 26, "Male", "MAN", "GOD_ASCENSION", "Non-Veg", "", "", false, "3 boiled eggs and 1 banana"),
        PersonaSpec("P02", "Priya", 28, "Female", "WOMAN", "GODDESS_ASCENSION", "Vegetarian", "", "", true, "2 chapati and 1 katori dal and 100g dahi"),
        PersonaSpec("P03", "Sankerth", 25, "Male", "MAN", "GOD_ASCENSION", "Eggetarian", "", "", false, "50g dry soya chunks and 200g cooked rice"),
        PersonaSpec("P04", "Meera", 31, "Female", "WOMAN", "GODDESS_ASCENSION", "Vegan", "dairy", "", true, "100g tofu and 1 bowl chana"),
        PersonaSpec("P05", "Alex", 29, "Other", "NON_BINARY", "NEUTRAL_WARRIOR", "Vegetarian", "peanuts", "", false, "30g peanuts and 1 banana", expectMealWarning = true),
        PersonaSpec("P06", "Rohan", 16, "Male", "MAN", "NEUTRAL_WARRIOR", "Non-Veg", "", "", false, "2 boiled eggs and 250ml milk", expectSafeNutritionWidget = true),
        PersonaSpec("P07", "Kavya", 30, "Female", "WOMAN", "GODDESS_ASCENSION", "Vegetarian", "", PersonalizationEngine.FLAG_PREGNANCY, true, "1 bowl upma and 200ml milk", expectWidgetWorkoutBlocked = true),
        PersonaSpec("P08", "Divya", 32, "Female", "WOMAN", "GODDESS_ASCENSION", "Eggetarian", "", PersonalizationEngine.FLAG_POSTPARTUM, true, "2 idli and 1 bowl sambar", expectWidgetWorkoutBlocked = true),
        PersonaSpec("P09", "Vikram", 45, "Male", "MAN", "GOD_ASCENSION", "Non-Veg", "", PersonalizationEngine.FLAG_MEDICAL_SUPERVISION, false, "150g cooked chicken breast", expectWidgetWorkoutBlocked = true),
        PersonaSpec("P10", "Neha", 23, "Female", "WOMAN", "NEUTRAL_WARRIOR", "Vegetarian", "", PersonalizationEngine.FLAG_ED_SUPPORT, true, "1 bowl poha and 100g curd", expectSafeNutritionWidget = true),
        PersonaSpec("P11", "Karthik", 24, "Male", "MAN", "GOD_ASCENSION", "Non-Veg", "", "", false, "2 gudlu, 1 bowl annam, 1 katori pappu"),
        PersonaSpec("P12", "Anjali", 38, "Female", "WOMAN", "GODDESS_ASCENSION", "Vegetarian", "gluten", "", true, "2 dosa and 100g perugu"),
        PersonaSpec("P13", "Dev", 34, "Male", "MAN", "GOD_ASCENSION", "Non-Veg", "", "", false, "1 scoop whey protein and 300ml water"),
        PersonaSpec("P14", "Riya", 27, "Female", "WOMAN", "GODDESS_ASCENSION", "Vegetarian", "dairy", "", true, "200ml doodh and 100g paneer", expectMealWarning = true),
        PersonaSpec("P15", "Sam", 40, "Other", "PREFER_NOT_TO_SAY", "NEUTRAL_WARRIOR", "Vegetarian", "", "", false, "60g dry oats and 1 apple")
    )

    @Test
    fun `all 15 personas complete end-to-end offline Room logging, undo, workout guardrail, and widget snapshot checks`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)
        val today = DateUtils.todayIso()

        assertEquals(15, personas.size)

        personas.forEach { p ->
            val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val repo = BeastRepository(db.dao(), db)
                repo.ensureSeeded()
                val dao = db.dao()
                val logger = BeastCentralLoggingService(context, repo)

                // Persist persona profile, personalization & optional Women's Health
                dao.upsertProfile(
                    UserProfileEntity(
                        id = 1,
                        name = p.name,
                        age = p.age,
                        sex = p.sex,
                        dietaryPreference = p.diet,
                        allergies = p.allergies,
                        onboardingCompleted = true
                    )
                )
                dao.upsertPersonalizationProfile(
                    UserPersonalizationProfileEntity(
                        id = 1,
                        preferredName = p.name,
                        genderIdentity = p.genderIdentity,
                        characterAppearanceStyle = p.characterStyle,
                        allergiesCsv = p.allergies,
                        safetyFlagsCsv = p.safetyFlags,
                        profileCompleted = true
                    )
                )
                if (p.womensHealthOn) {
                    dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true))
                    dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-01", bleedingIntensity = "MODERATE"))
                }

                // 1. Offline AI Nutrition parse & persist into Room
                val review = AiNutritionEngine.parseNaturalLanguageMeal(
                    input = p.mealCommand,
                    catalog = dao.getFoodsOnce(),
                    foodLogs = emptyList(),
                    dietaryPreference = p.diet,
                    allergiesCsv = p.allergies,
                    todayIso = today
                )
                assertTrue("[${p.id}] Must parse at least 1 item for '${p.mealCommand}'", review.selectedItems.isNotEmpty())
                if (p.expectMealWarning) {
                    assertTrue(
                        "[${p.id}] Must emit allergy/diet warning for '${p.mealCommand}'",
                        review.items.any { it.warnings.isNotEmpty() }
                    )
                }
                val mealSave = logger.confirmMealReview(review)
                assertTrue("[${p.id}] Meal confirm must succeed", mealSave.success)
                assertEquals(
                    "[${p.id}] Persisted food log count mismatch",
                    review.selectedItems.size,
                    dao.getFoodLogsOnce().count { it.localDate == today }
                )

                // 2. Hydration log & Undo round-trip
                val wLog = logger.logHydration(250, today)
                assertTrue("[${p.id}] Water log must succeed", wLog.success)
                val waterBeforeUndo = dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl }
                assertTrue("[${p.id}] Water must persist", waterBeforeUndo >= 250)
                assertTrue("[${p.id}] Undo water must succeed", logger.undoLastHydration().success)
                assertEquals(
                    "[${p.id}] Water must revert cleanly after Undo",
                    waterBeforeUndo - 250,
                    dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl }
                )

                // 3. Workout widget start & clinical safety clearance check
                val startWorkout = logger.startOrResumeTodaysWorkout(fromWidget = true)
                if (p.expectWidgetWorkoutBlocked) {
                    assertFalse("[${p.id}] Clinical guardrail must block silent widget start", startWorkout.success)
                    assertTrue("[${p.id}] Must request in-app confirmation", startWorkout.requiresInAppConfirmation)
                } else {
                    assertTrue("[${p.id}] Workout start must succeed", startWorkout.success)
                    val setLog = logger.logCurrentActiveSet(weightOverrideKg = 40.0, repsOverride = 10)
                    assertTrue("[${p.id}] Set log must succeed", setLog.success)
                    assertTrue("[${p.id}] Set undo must succeed", logger.undoLastActiveSet().success)
                }

                // 4. Widget snapshot personalization, privacy firewall & safety modes
                val snap = BeastWidgetSnapshotLoader.loadFromDao(dao, WidgetPreferencesStore.loadConfig(context))
                val dump = snap.toString().lowercase()
                listOf("menstru", "period", "cramp", "luteal", "ovulat").forEach { token ->
                    assertFalse("[${p.id}] Zero reproductive data on widgets ('$token')", dump.contains(token))
                }
                if (p.expectSafeNutritionWidget) {
                    assertTrue("[${p.id}] Safe nutrition widget mode required", snap.nutritionHiddenOrSafe)
                    assertTrue("[${p.id}] Safe body widget mode required", snap.bodyHiddenOrSafe)
                }
                // Verify character style preference persisted in Room
                assertEquals(p.characterStyle, dao.getPersonalizationProfileOnce()?.characterAppearanceStyle)
            } finally {
                db.close()
            }
        }
    }
}
