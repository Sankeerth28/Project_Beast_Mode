package com.example

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedNutritionEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.notifications.BeastReminderWorker
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.screens.GroceriesAndPrepScreen
import com.example.ui.screens.InBodyScreen
import com.example.ui.screens.NutritionScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SupplementsScreen
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.AnatomicalFrameTransformMath
import com.example.ui.three_d.AnatomicalModelProfile
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.widgets.BeastWidgetSnapshotLoader
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Phase 5.9.1 — Residual Corrections & Complete Room-Backed User Journey Verification Suite.
 *
 * Strictly separates:
 *  - Authoritative XP threshold boundary tests (0..100,000 across all 3 character styles)
 *  - Recipes, Groceries, Appliances, and Supplements personalization (Engine + Compose UI)
 *  - Non-destructive legacy Room fixture reconciliation & idempotency
 *  - Clinical safety activation guards & unvalidated 0.95 WHR removal
 *  - Zero-shear idempotent 3D anatomical frame math across 1,000 frames
 *  - All 30 character evolution portrait actual Android drawable decoding
 *  - Complete 15-persona Room-backed integration journeys with independent reference math
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase591ResidualCorrectionsAndJourneysTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val authoritativeThresholds = listOf(
        0, 500, 1500, 2500, 5000, 10000, 20000, 35000, 50000, 100000
    )

    private fun openInMemoryDb(context: Context): BeastDatabase =
        Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    // =========================================================================
    // 1. AUTHORITATIVE XP THRESHOLD BOUNDARY SWEEP (ALL 10 RANKS x 3 STYLES)
    // =========================================================================

    @Test
    fun `authoritative XP thresholds 0 to 100000 verify exact t-1, t, t+1 boundaries across all 3 styles and Room widgets`() = runTest {
        assertEquals(authoritativeThresholds, AscensionEngine.defaultRankSpecs.map { it.defaultXp })
        assertEquals(
            "0,500,1500,2500,5000,10000,20000,35000,50000,100000",
            AppSettingsEntity().customRankThresholdsCsv
        )

        val expectedNames = mapOf(
            AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION to listOf(
                "Initiate", "Recruit", "Warrior", "Spartan", "Titan",
                "Olympian", "Ascendant", "Demigod", "Greek God", "Living Legacy"
            ),
            AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION to listOf(
                "Initiate", "Recruit", "Warrior", "Valkyrie", "Titaness",
                "Olympian", "Ascendant", "Demigoddess", "Greek Goddess", "Eternal Legacy"
            ),
            AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR to listOf(
                "Initiate", "Recruit", "Warrior", "Vanguard", "Titan",
                "Olympian", "Ascendant", "Paragon", "Sovereign", "Eternal Legacy"
            )
        )

        for (rankIdx in authoritativeThresholds.indices) {
            val t = authoritativeThresholds[rankIdx]
            if (rankIdx > 0) {
                val below = AscensionEngine.computeCharacterRank(t - 1)
                assertEquals("XP ${t - 1} must be rank ${rankIdx - 1}", rankIdx - 1, below.currentRank.index)
                assertEquals("XP ${t - 1} must need exactly 1 XP for rank $rankIdx", 1, below.xpNeededForNext)
            }
            val exact = AscensionEngine.computeCharacterRank(t)
            assertEquals("XP $t must be rank $rankIdx", rankIdx, exact.currentRank.index)
            val above = AscensionEngine.computeCharacterRank(t + 1)
            assertEquals("XP ${t + 1} must remain rank $rankIdx", rankIdx, above.currentRank.index)

            for ((style, names) in expectedNames) {
                assertEquals(names[rankIdx], AscensionEngine.rankDisplayName(rankIdx, style))
            }
        }

        // Verify RankUpEventCoordinator honors authoritative 2500 (Rank 3) & 5000 (Rank 4) boundaries
        val coordinator = RankUpEventCoordinator()
        val goddessStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
        assertNull(coordinator.evaluate(2499, "", true, goddessStyle))
        val rank3Event = coordinator.evaluate(2500, "", true, goddessStyle)
        assertNotNull(rank3Event)
        assertEquals(3, rank3Event!!.newRank.index)
        assertEquals("Valkyrie", AscensionEngine.rankDisplayName(rank3Event.newRank.index, goddessStyle))

        assertNull(coordinator.evaluate(4999, "", true, goddessStyle))
        val rank4Event = coordinator.evaluate(5000, "", true, goddessStyle)
        assertNotNull(rank4Event)
        assertEquals(4, rank4Event!!.newRank.index)
        assertEquals("Titaness", AscensionEngine.rankDisplayName(rank4Event.newRank.index, goddessStyle))

        // Verify Room-backed BeastWidgetSnapshotLoader agrees at 1500 XP (Rank 2 Warrior, 1000 XP to Vanguard)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openInMemoryDb(context)
        try {
            val dao = db.dao()
            BeastSeedData.seedReferenceDataIfNeeded(dao)
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    id = 1,
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR.key,
                    profileCompleted = true
                )
            )
            dao.insertXpIgnore(
                XpTransactionEntity(
                    eventKey = "p591_boundary_1500",
                    localDate = "2026-12-08",
                    category = "TEST",
                    xpAmount = 1500,
                    description = "Boundary test"
                )
            )
            val snap = BeastWidgetSnapshotLoader.loadFromDao(dao)
            assertEquals(1500, snap.totalXp)
            assertEquals("Warrior", snap.rankName)
            assertEquals(3, snap.rankLevel)
            assertEquals("1000 XP to Vanguard", snap.nextRankLine)
        } finally {
            db.close()
        }
    }

    // =========================================================================
    // 2. RECIPES, GROCERIES, APPLIANCES & SUPPLEMENTS PERSONALIZATION
    // =========================================================================

    @Test
    fun `recipes, groceries, appliances, and supplements filter auto-starters, preserve user items with warnings, and flag unknown metadata`() {
        val starters = BeastSeedData.defaultRecipes()
        assertEquals(3, starters.size)

        val veganStarters = PersonalizedNutritionEngine.partitionRecipesForUser(
            recipes = starters,
            dietaryPreference = "Vegan",
            allergiesCsv = "Soy,Nuts"
        )
        assertEquals(1, veganStarters.size)
        assertEquals("rcp_dal_chana_rice_bowl", veganStarters.first().first.id)
        assertTrue(veganStarters.first().second.isCompatible)
        assertFalse(veganStarters.first().second.hasUnknownIngredients)

        val userDairyRecipe = RecipeEntity(
            id = "user_rcp_paneer_tikka",
            name = "Mom's Paneer Tikka",
            mealCategory = "Dinner",
            servings = 2,
            ingredientsJson = """[{"foodId":"f_paneer","foodName":"Paneer","grams":150}]""",
            totalKcal = 400.0,
            totalProteinG = 28.0
        )
        val userUnknownRecipe = RecipeEntity(
            id = "user_rcp_mystery_curry",
            name = "House Special Bowl",
            mealCategory = "Lunch",
            servings = 1,
            ingredientsJson = "[]",
            totalKcal = 450.0,
            totalProteinG = 20.0
        )
        val partitionedWithUser = PersonalizedNutritionEngine.partitionRecipesForUser(
            recipes = starters + userDairyRecipe + userUnknownRecipe,
            dietaryPreference = "Vegan",
            allergiesCsv = "Dairy,Soy,Nuts"
        )
        val paneerPair = partitionedWithUser.firstOrNull { it.first.id == "user_rcp_paneer_tikka" }
        assertNotNull("User-created conflicting recipe must be preserved", paneerPair)
        assertFalse(paneerPair!!.second.isCompatible)
        assertTrue(paneerPair.second.requiresUserVerification)

        val unknownPair = partitionedWithUser.firstOrNull { it.first.id == "user_rcp_mystery_curry" }
        assertNotNull("User-created recipe with unknown metadata must be preserved", unknownPair)
        assertTrue("Unknown ingredients must be flagged, never claimed allergy-safe", unknownPair!!.second.hasUnknownIngredients)
        assertTrue(unknownPair.second.requiresUserVerification)

        val groceries = BeastSeedData.defaultGroceries()
        val userConflictingGrocery = GroceryItemEntity(
            id = 999L,
            name = "Peanut Butter Jar",
            category = "Snacks",
            quantityText = "500g",
            estimatedCostInr = 250.0,
            availability = "PERSONAL",
            inStock = false,
            onShoppingList = true
        )
        val partitionedGroceries = PersonalizedNutritionEngine.partitionGroceriesForUser(
            groceries = groceries + userConflictingGrocery,
            dietaryPreference = "Vegan",
            allergiesCsv = "Soy,Nuts,Dairy"
        )
        val names = partitionedGroceries.map { it.first.name.lowercase() }
        assertFalse("Milk starter must be hidden for Vegan+Dairy", names.any { "milk" in it })
        assertFalse("Curd starter must be hidden for Vegan+Dairy", names.any { "curd" in it })
        assertFalse("Raw peanuts starter must be hidden for Nut allergy", names.any { "peanuts (raw)" in it })
        val userPb = partitionedGroceries.firstOrNull { it.first.id == 999L }
        assertNotNull("User-saved shopping item must be preserved with conflict warning", userPb)
        assertFalse(userPb!!.second.isCompatible)

        val suggestions = PersonalizedNutritionEngine.generatePersonalizedShoppingSuggestions(
            foods = BeastSeedData.foods(),
            dietaryPreference = "Vegan",
            allergiesCsv = "Soy,Nuts,Dairy,Gluten",
            monthlyFoodBudgetInr = 3500.0
        )
        assertTrue("Should generate vegan allergen-safe shopping suggestions", suggestions.isNotEmpty())
        suggestions.forEach { sug ->
            val compat = PersonalizedNutritionEngine.evaluateGroceryCompatibility(sug, "Vegan", "Soy,Nuts,Dairy,Gluten")
            assertTrue("Suggested grocery '${sug.name}' must be compliant: ${compat.summary}", compat.isCompatible)
        }

        assertFalse(PersonalizedNutritionEngine.isKitchenApplianceRelevant("Egg Boiler", "Vegan", ""))
        assertFalse(PersonalizedNutritionEngine.isKitchenApplianceRelevant("Egg Boiler", "Vegetarian", ""))
        assertFalse(PersonalizedNutritionEngine.isKitchenApplianceRelevant("Egg Boiler", "Non-Veg", "Eggs"))
        assertTrue(PersonalizedNutritionEngine.isKitchenApplianceRelevant("Egg Boiler", "Eggetarian", ""))
        assertFalse(PersonalizedNutritionEngine.evaluateSupplementCompatibility("Whey Protein Concentrate", "milk protein", "Vegan", "").isCompatible)
        assertFalse(PersonalizedNutritionEngine.evaluateSupplementCompatibility("Omega-3 Fish Oil", "fish oil", "Vegetarian", "").isCompatible)
        assertFalse(PersonalizedNutritionEngine.evaluateSupplementCompatibility("Omega-3 Fish Oil", "fish oil", "Non-Veg", "Seafood").isCompatible)
    }

    @Test
    fun `Compose UI on Recipes tab renders warnings for conflicting and unknown user recipes and hides incompatible starters`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BeastViewModel(app)
        val userConflictRecipe = RecipeEntity(
            id = "user_rcp_conflict",
            name = "Saved Paneer Bowl",
            mealCategory = "Lunch",
            servings = 1,
            ingredientsJson = """[{"foodId":"f_paneer","foodName":"Paneer","grams":100}]""",
            totalKcal = 300.0,
            totalProteinG = 18.0
        )
        val userUnknownRecipe = RecipeEntity(
            id = "user_rcp_unknown",
            name = "Custom Mystery Stir Fry",
            mealCategory = "Dinner",
            servings = 1,
            ingredientsJson = "[]",
            totalKcal = 350.0,
            totalProteinG = 15.0
        )
        val veganState = BeastAppState(
            profile = UserProfileEntity(name = "Maya", dietaryPreference = "Vegan"),
            personalizationProfile = UserPersonalizationProfileEntity(
                allergiesCsv = "Soy,Nuts,Dairy"
            ),
            recipes = BeastSeedData.defaultRecipes() + userConflictRecipe + userUnknownRecipe,
            foods = BeastSeedData.foods()
        )

        composeRule.setContent {
            BeastModeTheme {
                NutritionScreen(state = veganState, viewModel = vm)
            }
        }
        composeRule.onNodeWithText("Recipes").performClick()
        composeRule.onNodeWithTag("recipes_filter_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Plant-Power Dal, Chana & Rice Bowl").assertIsDisplayed()
        composeRule.onNodeWithTag("recipes_list").performScrollToNode(hasTestTag("recipe_warning_badge_user_rcp_conflict"))
        composeRule.onNodeWithTag("recipe_warning_badge_user_rcp_conflict").assertIsDisplayed()
        composeRule.onNodeWithTag("recipes_list").performScrollToNode(hasTestTag("recipe_warning_badge_user_rcp_unknown"))
        composeRule.onNodeWithTag("recipe_warning_badge_user_rcp_unknown").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("High-Protein Soya Rice Bowl").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("5-Min Egg Bhurji + 2 Roti").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `Compose UI on Supplements screen swaps whey and fish oil to plant alternatives for Vegan users`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BeastViewModel(app)
        val veganState = BeastAppState(
            profile = UserProfileEntity(name = "Maya", dietaryPreference = "Vegan"),
            personalizationProfile = UserPersonalizationProfileEntity(
                allergiesCsv = "Dairy,Seafood"
            ),
            supplements = listOf(
                SupplementEntity(id = 1L, name = "Whey Protein Concentrate", doseText = "1 scoop", isActive = true),
                SupplementEntity(id = 2L, name = "Omega-3 Fish Oil", doseText = "1 cap", isActive = false)
            )
        )
        composeRule.setContent {
            BeastModeTheme {
                SupplementsScreen(state = veganState, viewModel = vm, onBack = {})
            }
        }
        composeRule.onNodeWithTag("supplement_warning_1").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Omega-3 Fish Oil").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("indoor corporate workers", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `Compose UI on Groceries screen hides incompatible family defaults and shows personalized meal plan suggestions`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BeastViewModel(app)
        val veganState = BeastAppState(
            profile = UserProfileEntity(name = "Maya", dietaryPreference = "Vegan"),
            personalizationProfile = UserPersonalizationProfileEntity(
                allergiesCsv = "Dairy,Nuts"
            ),
            foods = BeastSeedData.foods(),
            groceryItems = BeastSeedData.defaultGroceries().mapIndexed { i, g -> g.copy(id = (i + 1).toLong()) },
            kitchenAppliances = BeastSeedData.appliances()
        )
        composeRule.setContent {
            BeastModeTheme {
                GroceriesAndPrepScreen(state = veganState, viewModel = vm, onBack = {})
            }
        }
        composeRule.onNodeWithTag("groceries_filter_banner").assertIsDisplayed()
        composeRule.onNodeWithText("RECOMMENDED FOR YOUR MEAL PLAN (Vegan)").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Milk (Daily)").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Egg Boiler").fetchSemanticsNodes().isEmpty())
    }

    // =========================================================================
    // 3. NON-DESTRUCTIVE LEGACY ROOM RECONCILIATION & IDEMPOTENCY
    // =========================================================================

    @Test
    fun `legacy Room fixture reconciles unmodified pre-5_9 defaults without overwriting customized rows and is idempotent`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openInMemoryDb(context)
        try {
            val dao = db.dao()

            dao.insertHabitDefinitionsIgnore(
                listOf(
                    HabitDefinitionEntity("protein_floor", "Hit Practical Protein Target (≥110g/150g)", "Nutrition", true, 1),
                    HabitDefinitionEntity("custom_habit", "My Custom Morning Stretch", "Recovery", true, 99)
                )
            )
            dao.insertMealTemplatesIgnore(
                listOf(
                    MealTemplateEntity(
                        id = "tpl_office_soya_rice",
                        name = "Office Box — Soya Chunks + Rice + Salad",
                        mealCategory = "Lunch",
                        dietType = "Veg",
                        prepTimeMin = 15,
                        isHouseholdOnly = true,
                        isNoCook = false,
                        isOfficeFriendly = true,
                        itemsJson = """[{"foodId":"f_soya_chunks","foodName":"Dry Soya Chunks"}]""",
                        totalKcal = 620.0,
                        totalProteinG = 42.0,
                        totalCarbsG = 80.0,
                        totalFatG = 8.0,
                        totalFibreG = 10.0,
                        estExtraCostInr = 25.0,
                        notes = "Carry in leak-proof box; reheat at office microwave."
                    ),
                    MealTemplateEntity(
                        id = "tpl_office_chana_curd",
                        name = "My Custom Edited Chana Bowl",
                        mealCategory = "Lunch",
                        dietType = "Veg",
                        prepTimeMin = 10,
                        isHouseholdOnly = true,
                        isNoCook = false,
                        isOfficeFriendly = true,
                        itemsJson = """[{"foodId":"f_chana","foodName":"Kala Chana"}]""",
                        totalKcal = 500.0,
                        totalProteinG = 24.0,
                        totalCarbsG = 70.0,
                        totalFatG = 7.0,
                        totalFibreG = 12.0,
                        estExtraCostInr = 0.0,
                        notes = "User custom spice note — must never be overwritten"
                    )
                )
            )
            dao.upsertSupplement(
                SupplementEntity(
                    name = "Vitamin D3",
                    doseText = "2000 IU",
                    totalServings = 60,
                    remainingServings = 41,
                    isActive = true,
                    notes = "Test blood levels & follow clinician dosing; common deficiency in indoor corporate workers."
                )
            )
            dao.upsertKitchenAppliance(
                KitchenApplianceEntity(
                    name = "Microwave",
                    isOwned = false,
                    usageTip = "Reheat office meals safely & steam veggies in 3 min."
                )
            )
            dao.upsertAchievement(
                AchievementEntity(
                    key = "ach_protein_7",
                    title = "Protein King",
                    description = "Hit protein floor 7 days",
                    xpReward = 200,
                    isUnlocked = true,
                    unlockedDate = "2026-01-15",
                    rarity = "Rare",
                    category = "Nutrition"
                )
            )

            // First launch reconciliation
            BeastSeedData.seedReferenceDataIfNeeded(dao)

            val habitsAfter1 = dao.getHabitDefinitionsOnce()
            assertEquals("Hit Daily Practical Protein Floor", habitsAfter1.first { it.key == "protein_floor" }.title)
            assertEquals("My Custom Morning Stretch", habitsAfter1.first { it.key == "custom_habit" }.title)

            val templatesAfter1 = dao.getMealTemplatesOnce()
            val soyaTpl = templatesAfter1.first { it.id == "tpl_office_soya_rice" }
            assertEquals("Packed Box — Soya Chunks + Rice + Salad", soyaTpl.name)
            assertFalse(soyaTpl.notes.contains("office", ignoreCase = true))

            val customTpl = templatesAfter1.first { it.id == "tpl_office_chana_curd" }
            assertEquals("My Custom Edited Chana Bowl", customTpl.name)
            assertEquals("User custom spice note — must never be overwritten", customTpl.notes)

            val vitD = dao.getSupplementsOnce().first { it.name == "Vitamin D3" }
            assertEquals(41, vitD.remainingServings)
            assertTrue(vitD.isActive)
            assertFalse(vitD.notes.contains("corporate", ignoreCase = true))

            val micro = dao.getKitchenAppliancesOnce().first { it.name == "Microwave" }
            assertFalse(micro.isOwned)
            assertFalse(micro.usageTip.contains("office", ignoreCase = true))

            val ach = dao.getAchievementsOnce().first { it.key == "ach_protein_7" }
            assertEquals("Protein Champion", ach.title)
            assertTrue(ach.isUnlocked)
            assertEquals("2026-01-15", ach.unlockedDate)

            // Second launch reconciliation MUST be strictly idempotent (0 updates, 0 duplicates)
            val countHabits1 = habitsAfter1.size
            val countTemplates1 = templatesAfter1.size
            val countSupps1 = dao.getSupplementsOnce().size
            val secondReport = LegacyDataReconciler.reconcileLegacyDefaultsIfNeeded(dao)
            assertEquals(0, secondReport.totalUpdated)
            BeastSeedData.seedReferenceDataIfNeeded(dao)
            assertEquals(countHabits1, dao.getHabitDefinitionsOnce().size)
            assertEquals(countTemplates1, dao.getMealTemplatesOnce().size)
            assertEquals(countSupps1, dao.getSupplementsOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `unsafe historical weekly review is flagged in ReportsScreen Compose UI and Accept Plan is disabled`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BeastViewModel(app)
        val legacyUnsafeReview = WeeklyReviewEntity(
            id = 77L,
            weekStartDate = "2026-02-02",
            weekEndDate = "2026-02-08",
            disciplineScore = 64,
            workoutsCompleted = 3,
            workoutsTarget = 5,
            wentWell = "Solid consistency.",
            bottleneck = "Weight plateaued.",
            prioritiesText = "1. Consider trimming 100 kcal for fat loss deficit.\n2. Pack boiled eggs and curd office snack.",
            decisionStatus = "PENDING"
        )
        val pregnantVeganState = BeastAppState(
            profile = UserProfileEntity(name = "Priya", age = 30, dietaryPreference = "Vegan"),
            personalizationProfile = UserPersonalizationProfileEntity(
                safetyFlagsCsv = PersonalizationEngine.FLAG_PREGNANCY
            ),
            weeklyReviews = listOf(legacyUnsafeReview)
        )
        composeRule.setContent {
            BeastModeTheme {
                ReportsScreen(
                    state = pregnantVeganState,
                    viewModel = vm,
                    onBack = {},
                    onExportMonthlyText = {}
                )
            }
        }
        composeRule.onNodeWithTag("weekly_review_outdated_badge_77").assertIsDisplayed()
        composeRule.onNodeWithTag("accept_weekly_review_77").assertIsNotEnabled()
    }

    // =========================================================================
    // 4. CLINICAL SAFETY ACTIVATION BOUNDARIES & REMOVAL OF UNVALIDATED 0.95 WHR
    // =========================================================================

    @Test
    fun `clinical safety boundaries block auto-deficits and prenatal workout activation across goals, missions, widgets, and reminders`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = openInMemoryDb(context)
        try {
            val dao = db.dao()
            BeastSeedData.seedReferenceDataIfNeeded(dao)

            val pregProfile = UserProfileEntity(id = 1, name = "Meera", age = 31, heightCm = 163.0, dietaryPreference = "Vegetarian")
            val pregPers = UserPersonalizationProfileEntity(
                id = 1,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                safetyFlagsCsv = PersonalizationEngine.FLAG_PREGNANCY,
                availableTrainingDays = 4,
                profileCompleted = true
            )
            val calcPreg = PersonalizationEngine.calculateTargetsForProfile(pregProfile, pregPers, 68.0, 58.0, "2026-12-08")
            assertTrue(calcPreg.safety.blocksAutoCaloriePrescription)
            val safePreg = PersonalizationEngine.resolveSafeGoalsForActivation(
                baseGoals = FitnessGoalsEntity(dailyCalories = 1400, targetWeightKg = 58.0, milestoneWeightsCsv = "65,62,58"),
                personalization = pregPers,
                calc = calcPreg,
                currentWeightKg = 68.0,
                requestedTargetWeightKg = 58.0,
                keepManual = false
            )
            assertTrue(safePreg.blockedAutoDeficit)
            assertEquals("SAFETY_INFORMATIONAL_ONLY", safePreg.sourceTag)
            assertEquals(calcPreg.tdeeKcal, safePreg.goals.dailyCalories)
            assertEquals("", safePreg.goals.milestoneWeightsCsv)
            assertEquals(68.0, safePreg.goals.targetWeightKg, 0.01)

            val pregPlan = PersonalizedWorkoutGenerator.generatePlan(
                PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                    transformationPath = PersonalizationEngine.PATH_GODDESS,
                    primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                    experienceLevel = "INTERMEDIATE",
                    daysPerWeek = 4,
                    sessionDurationMin = 45,
                    trainingLocation = "HOME",
                    availableEquipmentCsv = "DUMBBELLS,BANDS",
                    musclePrioritiesCsv = "",
                    injuriesRestrictionsCsv = "",
                    safetyFlagsCsv = PersonalizationEngine.FLAG_PREGNANCY
                ),
                BeastSeedData.exercises()
            )
            assertTrue(pregPlan.requiresClinicianClearance)

            val edPers = UserPersonalizationProfileEntity(
                id = 1,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                safetyFlagsCsv = PersonalizationEngine.FLAG_ED_SUPPORT,
                profileCompleted = true
            )
            dao.upsertProfile(UserProfileEntity(id = 1, name = "Jordan", age = 24, heightCm = 170.0))
            dao.upsertPersonalizationProfile(edPers)
            dao.upsertGoals(FitnessGoalsEntity(id = 1, baselineWeightKg = 65.0, targetWeightKg = 65.0, dailyCalories = 2100))
            dao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-08", weightKg = 65.0))

            val edMissions = AscensionEngine.buildDailyMissions(
                todayIso = "2026-12-08", todayTemplate = null, sessions = emptyList(),
                foodLogs = emptyList(), waterLogs = emptyList(), sleepLogs = emptyList(),
                stepLogs = emptyList(), recoveryLogs = emptyList(), supplementLogs = emptyList(),
                supplements = emptyList(), habitLogs = emptyList(), expenses = emptyList(),
                goals = FitnessGoalsEntity(dailyCalories = 2100), overrides = emptyList(),
                personalization = edPers, profile = UserProfileEntity(name = "Jordan")
            )
            val mealMission = edMissions.first { it.key == "sq_log_meals" }
            assertEquals("Mindful Nourishment Check-In", mealMission.title)
            assertFalse("ED Support mission must not display calorie countdown", mealMission.subtitle.contains("2100"))

            val edSnap = BeastWidgetSnapshotLoader.loadFromDao(dao)
            assertTrue(edSnap.kcalLine.contains("Safety Mode"))
            assertTrue(edSnap.bodyWeightLine.contains("Safety Mode"))
            assertTrue(edSnap.bodyMilestoneLine.contains("Safety Mode"))
            assertEquals(0, edSnap.kcalProgressPct)
            assertEquals(0, edSnap.bodyProgressPct)

            val (safeTitle, safeMsg) = BeastReminderWorker.resolveSafeReminderCopy(
                key = "rem_morning_weight",
                title = "Morning Scale Check-In",
                message = "Weigh yourself fasted to track your deficit",
                edSupportActive = true,
                maternalSafetyActive = false
            )
            assertEquals("Mindful Wellness Check-In", safeTitle)
            assertFalse(safeMsg.contains("deficit", ignoreCase = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun `unvalidated 0_95 WHR cutoff is removed for UNSPECIFIED sex in Coach and InBodyScreen while Female 0_85 and Male 0_90 still work`() {
        val coach = BeastCoachEngine()
        fun snapFor(sexEq: String, whr: Double) = CoachContextSnapshot(
            userName = "Alex", todayCalories = 1800.0, calorieTarget = 2000,
            todayProteinG = 110.0, proteinMinG = 95, proteinTargetG = 120,
            todayWaterMl = 2500, waterTargetMl = 3000, todaySteps = 8000, stepsTarget = 8000,
            recentAvgSleepHours = 7.5, latestWeightKg = 72.0, rolling7dWeightKg = 72.0,
            prev7dWeightKg = 72.0, latestWaistCm = 84.0, workoutsThisWeek = 4, workoutsTarget = 4,
            disciplineScore = 85, disciplineLabel = "Strong", monthSpentInr = 1000.0,
            monthlyBudgetInr = 3000.0, disposableIncomeInr = 15000.0,
            latestVisceralFat = 8, latestWhr = whr, prCount = 2, isFirstTwoWeeksRampUp = false,
            dietaryPreference = "Vegetarian", allergiesCsv = "", safetyFlagsCsv = "",
            physiologicalSexForEquations = sexEq
        )

        val unspecReply = coach.askOfflineCoach("How is my progress?", snapFor(PersonalizationEngine.SEX_EQ_UNSPECIFIED, 0.96))
        assertFalse("UNSPECIFIED WHR 0.96 must NOT trigger unvalidated clinical WHO alert", unspecReply.contains("visceral fat markers are elevated"))

        val femaleReply = coach.askOfflineCoach("How is my progress?", snapFor(PersonalizationEngine.SEX_EQ_FEMALE, 0.86))
        assertTrue(femaleReply.contains("visceral fat markers are elevated"))
        val maleReply = coach.askOfflineCoach("How is my progress?", snapFor(PersonalizationEngine.SEX_EQ_MALE, 0.91))
        assertTrue(maleReply.contains("visceral fat markers are elevated"))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BeastViewModel(app)
        val state = BeastAppState(
            personalizationProfile = UserPersonalizationProfileEntity(
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED
            ),
            inBodyReports = listOf(
                InBodyReportEntity(
                    id = 1L,
                    testDate = "2026-12-08",
                    deviceName = "InBody 260",
                    weightKg = 72.0,
                    visceralFatLevel = 8,
                    waistHipRatio = 0.96
                )
            )
        )
        composeRule.setContent {
            BeastModeTheme {
                InBodyScreen(state = state, viewModel = vm, onBack = {})
            }
        }
        composeRule.onNodeWithTag("inbody_observatory_list")
            .performScrollToNode(hasTestTag("whr_unspecified_neutral_note"))
        composeRule.onNodeWithTag("whr_unspecified_neutral_note").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Preventive note: discuss routine metabolic screening with a doctor")
                .fetchSemanticsNodes().isEmpty()
        )
    }

    // =========================================================================
    // 5. 3D ANATOMICAL FRAME ZERO-SHEAR & 1,000-FRAME IDEMPOTENCY (BUG-591-01/02)
    // =========================================================================

    @Test
    fun `3D anatomical frame math is idempotent across 1000 frames, resets cleanly to NEUTRAL, and eliminates child limb shear`() {
        fun rotZ(deg: Float): FloatArray {
            val rad = Math.toRadians(deg.toDouble())
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            return floatArrayOf(
                c, s, 0f, 0f,
                -s, c, 0f, 0f,
                0f, 0f, 1f, 0f,
                0.2f, 0.1f, 0f, 1f
            )
        }
        fun mul4(a: FloatArray, b: FloatArray): FloatArray {
            val out = FloatArray(16)
            for (col in 0 until 4) {
                for (row in 0 until 4) {
                    out[col * 4 + row] =
                        a[0 * 4 + row] * b[col * 4 + 0] +
                        a[1 * 4 + row] * b[col * 4 + 1] +
                        a[2 * 4 + row] * b[col * 4 + 2] +
                        a[3 * 4 + row] * b[col * 4 + 3]
                }
            }
            return out
        }

        val parentMat = rotZ(35f)
        val childMat = rotZ(90f)

        repeat(1000) {
            AnatomicalFrameTransformMath.applyRuleForJoint(parentMat, "joint_spine_upper", AnatomicalModelProfile.MASCULINE)
            AnatomicalFrameTransformMath.applyRuleForJoint(childMat, "joint_shoulder_l", AnatomicalModelProfile.MASCULINE)
        }
        assertEquals(1.07f, AnatomicalFrameTransformMath.column0Length(parentMat), 1e-5f)
        assertEquals(1.0f / 1.07f, AnatomicalFrameTransformMath.row0Length(childMat), 1e-5f)

        val worldChild = mul4(parentMat, childMat)
        val col0Len = sqrt(worldChild[0] * worldChild[0] + worldChild[1] * worldChild[1] + worldChild[2] * worldChild[2])
        val col1Len = sqrt(worldChild[4] * worldChild[4] + worldChild[5] * worldChild[5] + worldChild[6] * worldChild[6])
        val dot01 = worldChild[0] * worldChild[4] + worldChild[1] * worldChild[5] + worldChild[2] * worldChild[6]
        assertEquals("Child world col0 must be unit length", 1.0f, col0Len, 1e-5f)
        assertEquals("Child world col1 must be unit length", 1.0f, col1Len, 1e-5f)
        assertEquals("Child world col0 and col1 must remain strictly orthogonal (zero shear)", 0.0f, dot01, 1e-5f)

        AnatomicalFrameTransformMath.applyRuleForJoint(parentMat, "joint_spine_upper", AnatomicalModelProfile.FEMININE)
        AnatomicalFrameTransformMath.applyRuleForJoint(childMat, "joint_shoulder_l", AnatomicalModelProfile.FEMININE)
        assertEquals(0.92f, AnatomicalFrameTransformMath.column0Length(parentMat), 1e-5f)

        AnatomicalFrameTransformMath.applyRuleForJoint(parentMat, "joint_spine_upper", AnatomicalModelProfile.NEUTRAL)
        AnatomicalFrameTransformMath.applyRuleForJoint(childMat, "joint_shoulder_l", AnatomicalModelProfile.NEUTRAL)
        assertEquals(1.0f, AnatomicalFrameTransformMath.column0Length(parentMat), 1e-5f)
        assertEquals(1.0f, AnatomicalFrameTransformMath.row0Length(childMat), 1e-5f)

        assertEquals(96, Exercise3DAssetManifest.COMPLETED_ANIMATED_COUNT)
    }

    // =========================================================================
    // 6. ALL 30 CHARACTER PORTRAITS ACTUAL ANDROID RESOURCE DECODE CHECK
    // =========================================================================

    @Test
    fun `all 30 character evolution portraits resolve to distinct valid non-zero Android drawable resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resIds = mutableSetOf<Int>()
        val styles = listOf(
            AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION,
            AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION,
            AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
        )
        for (style in styles) {
            for (rankIdx in 0..9) {
                val spec = CharacterEvolutionAssetManifest.specForRankIndex(rankIdx, style)
                val resId = requireNotNull(spec.dedicatedDrawableRes) { "Missing drawableRes for $style rank $rankIdx" }
                assertTrue("Duplicate drawable resource id for $style rank $rankIdx", resIds.add(resId))
                val resName = context.resources.getResourceEntryName(resId)
                when (style) {
                    AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION -> assertTrue(resName.startsWith("img_warrior_"))
                    AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION -> assertTrue(resName.startsWith("img_goddess_rank_"))
                    AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR -> assertTrue(resName.startsWith("img_neutral_rank_"))
                }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, opts)
                assertTrue("Portrait $resName must decode valid non-zero dimensions", opts.outWidth > 0 && opts.outHeight > 0)
            }
        }
        assertEquals(30, resIds.size)
    }

    // =========================================================================
    // 7. COMPLETE 15-PERSONA ROOM-BACKED INTEGRATION JOURNEYS (INDEPENDENT MATH)
    // =========================================================================

    private data class PersonaSpec(
        val id: String,
        val name: String,
        val age: Int,
        val heightCm: Double,
        val weightKg: Double,
        val targetWeightKg: Double,
        val sexEq: String,
        val genderIdentity: String,
        val path: String,
        val appearance: String,
        val goal: String,
        val occupation: String,
        val daysPerWeek: Int,
        val experience: String,
        val location: String,
        val equipmentCsv: String,
        val diet: String,
        val allergiesCsv: String,
        val injuriesCsv: String,
        val safetyFlagsCsv: String,
        val womensHealthEnabled: Boolean,
        val budgetInr: Double,
        val expectSafetyBlock: Boolean,
        val expectClinicianWorkoutBlock: Boolean
    )

    /** Independent textbook Mifflin-St Jeor reference BMR (NOT calling production PersonalizationEngine!). */
    private fun independentReferenceBmr(weightKg: Double, heightCm: Double, age: Int, sexEq: String): Int {
        val base = (10.0 * weightKg) + (6.25 * heightCm) - (5.0 * age.coerceIn(18, 90))
        return when (sexEq) {
            PersonalizationEngine.SEX_EQ_MALE -> (base + 5.0).roundToInt()
            PersonalizationEngine.SEX_EQ_FEMALE -> (base - 161.0).roundToInt()
            else -> (base - 78.0).roundToInt()
        }
    }

    @Test
    fun `all 15 personas execute complete Room-backed lifecycle journeys with independent reference math and backup round-trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = "2026-12-08"

        val personas = listOf(
            PersonaSpec("P01", "Arjun", 27, 178.0, 96.0, 78.0, "MALE", "MAN", "GOD_ASCENSION", "GOD_ASCENSION", "FAT_LOSS", "SEDENTARY", 5, "INTERMEDIATE", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Eggetarian", "", "", "", false, 4500.0, false, false),
            PersonaSpec("P02", "Ananya", 29, 162.0, 68.0, 58.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "FAT_LOSS", "MODERATE", 4, "INTERMEDIATE", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Vegetarian", "", "", "", true, 4000.0, false, false),
            PersonaSpec("P03", "Rohan", 22, 180.0, 62.0, 74.0, "MALE", "MAN", "GOD_ASCENSION", "GOD_ASCENSION", "MUSCLE_GAIN", "LIGHT", 5, "BEGINNER", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Non-Veg", "", "", "", false, 5000.0, false, false),
            PersonaSpec("P04", "Kavya", 25, 165.0, 56.0, 60.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "MUSCLE_GAIN", "LIGHT", 4, "INTERMEDIATE", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Non-Veg", "", "", "", true, 4500.0, false, false),
            PersonaSpec("P05", "Sam", 30, 172.0, 70.0, 69.0, "UNSPECIFIED", "NON_BINARY", "NEUTRAL_WARRIOR", "NEUTRAL_WARRIOR", "RECOMP", "MODERATE", 4, "INTERMEDIATE", "HYBRID", "DUMBBELLS,BANDS,CABLES", "Vegetarian", "Dairy", "", "", false, 3500.0, false, false),
            PersonaSpec("P06", "Vikram", 34, 175.0, 82.0, 76.0, "MALE", "MAN", "GOD_ASCENSION", "GOD_ASCENSION", "STRENGTH", "ACTIVE", 4, "ADVANCED", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Non-Veg", "", "LOWER_BACK", "", false, 6000.0, false, false),
            PersonaSpec("P07", "Neha", 32, 160.0, 63.0, 60.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "ATHLETIC", "MODERATE", 4, "INTERMEDIATE", "HOME", "DUMBBELLS,BANDS", "Vegan", "Soy,Nuts", "", "", true, 3200.0, false, false),
            PersonaSpec("P08", "Alex", 16, 168.0, 64.0, 56.0, "UNSPECIFIED", "PREFER_NOT_TO_SAY", "NEUTRAL_WARRIOR", "NEUTRAL_WARRIOR", "FAT_LOSS", "ACTIVE", 3, "BEGINNER", "HOME", "BODYWEIGHT,BANDS", "Vegetarian", "", "", "UNDER_18", false, 1500.0, true, false),
            PersonaSpec("P09", "Meera", 31, 163.0, 69.0, 59.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "FAT_LOSS", "LIGHT", 3, "INTERMEDIATE", "HOME", "DUMBBELLS,BANDS", "Vegetarian", "", "", "PREGNANCY", true, 4000.0, true, true),
            PersonaSpec("P10", "Divya", 33, 161.0, 67.0, 58.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "FAT_LOSS", "LIGHT", 3, "BEGINNER", "HOME", "BODYWEIGHT,BANDS", "Eggetarian", "", "", "POSTPARTUM,BREASTFEEDING", true, 3800.0, true, true),
            PersonaSpec("P11", "Jordan", 26, 170.0, 61.0, 54.0, "UNSPECIFIED", "NON_BINARY", "NEUTRAL_WARRIOR", "NEUTRAL_WARRIOR", "FAT_LOSS", "MODERATE", 3, "INTERMEDIATE", "HOME", "DUMBBELLS,BODYWEIGHT", "Vegan", "Gluten", "", "EATING_DISORDER_SUPPORT", false, 3000.0, true, false),
            PersonaSpec("P12", "Rajesh", 58, 171.0, 86.0, 76.0, "MALE", "MAN", "GOD_ASCENSION", "GOD_ASCENSION", "GENERAL_FITNESS", "SEDENTARY", 3, "BEGINNER", "HOME", "DUMBBELLS,BANDS", "Vegetarian", "", "KNEE,SHOULDER", "MEDICAL_SUPERVISION", false, 3000.0, true, false),
            PersonaSpec("P13", "Sana", 28, 166.0, 59.0, 59.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "RECOMP", "MODERATE", 5, "ADVANCED", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Non-Veg", "Seafood,Dairy", "", "", false, 5500.0, false, false),
            PersonaSpec("P14", "Kabir", 24, 174.0, 78.0, 72.0, "MALE", "MAN", "NEUTRAL_WARRIOR", "NEUTRAL_WARRIOR", "FAT_LOSS", "SEDENTARY", 3, "BEGINNER", "HOME", "BODYWEIGHT", "Vegan", "Soy,Nuts,Dairy", "", "", false, 2000.0, false, false),
            PersonaSpec("P15", "Elena", 45, 164.0, 74.0, 66.0, "FEMALE", "WOMAN", "GODDESS_ASCENSION", "GODDESS_ASCENSION", "STRENGTH", "LIGHT", 4, "INTERMEDIATE", "GYM", "BARBELL,DUMBBELLS,CABLES,MACHINES", "Vegetarian", "Nuts", "WRIST", "", true, 4800.0, false, false)
        )
        assertEquals(15, personas.size)

        val coach = BeastCoachEngine()

        for (p in personas) {
            val db = openInMemoryDb(context)
            val restoreDb = openInMemoryDb(context)
            try {
                val dao = db.dao()
                BeastSeedData.seedReferenceDataIfNeeded(dao)

                val profile = UserProfileEntity(
                    id = 1,
                    name = p.name,
                    age = p.age,
                    heightCm = p.heightCm,
                    dietaryPreference = p.diet,
                    monthlyFitnessBudgetInr = p.budgetInr,
                    trainingDaysPerWeek = p.daysPerWeek,
                    onboardingCompleted = true,
                    transformationStartDate = today
                )
                val pers = UserPersonalizationProfileEntity(
                    id = 1,
                    transformationPath = p.path,
                    characterAppearanceStyle = p.appearance,
                    genderIdentity = p.genderIdentity,
                    physiologicalSexForEquations = p.sexEq,
                    primaryGoal = p.goal,
                    occupationActivityLevel = p.occupation,
                    availableTrainingDays = p.daysPerWeek,
                    sessionDurationMin = 45,
                    experienceLevel = p.experience,
                    trainingLocation = p.location,
                    availableEquipmentCsv = p.equipmentCsv,
                    allergiesCsv = p.allergiesCsv,
                    injuriesRestrictionsCsv = p.injuriesCsv,
                    safetyFlagsCsv = p.safetyFlagsCsv,
                    monthlyFoodBudgetInr = p.budgetInr,
                    profileCompleted = true
                )

                val calc = PersonalizationEngine.calculateTargetsForProfile(profile, pers, p.weightKg, p.targetWeightKg, today)
                val refBmr = independentReferenceBmr(p.weightKg, p.heightCm, p.age, p.sexEq)
                assertEquals("${p.id} BMR must match independent Mifflin-St Jeor reference", refBmr, calc.bmrKcal)
                assertEquals("${p.id} safety block mismatch", p.expectSafetyBlock, calc.safety.blocksAutoCaloriePrescription)

                val safeGoals = PersonalizationEngine.resolveSafeGoalsForActivation(
                    baseGoals = FitnessGoalsEntity(id = 1),
                    personalization = pers,
                    calc = calc,
                    currentWeightKg = p.weightKg,
                    requestedTargetWeightKg = p.targetWeightKg,
                    keepManual = false
                )
                val plan = PersonalizedWorkoutGenerator.generatePlan(
                    PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                        transformationPath = p.path,
                        primaryGoal = p.goal,
                        experienceLevel = p.experience,
                        daysPerWeek = p.daysPerWeek,
                        sessionDurationMin = 45,
                        trainingLocation = p.location,
                        availableEquipmentCsv = p.equipmentCsv,
                        musclePrioritiesCsv = "",
                        injuriesRestrictionsCsv = p.injuriesCsv,
                        safetyFlagsCsv = p.safetyFlagsCsv
                    ),
                    dao.getExercisesOnce()
                )
                assertEquals("${p.id} clinician clearance workout block mismatch", p.expectClinicianWorkoutBlock, plan.requiresClinicianClearance)

                dao.upsertProfile(profile)
                dao.upsertPersonalizationProfile(pers)
                dao.upsertProgram(plan.program)
                dao.deleteTemplatesForProgram(plan.program.id)
                dao.upsertTemplates(plan.templates)
                val finalGoals = safeGoals.goals.copy(
                    id = 1,
                    activeProgramId = if (plan.requiresClinicianClearance) "clinician_clearance_required" else plan.program.id
                )
                dao.upsertGoals(finalGoals)
                dao.upsertWomensWellnessPreferences(
                    WomensWellnessPreferencesEntity(
                        id = 1,
                        moduleEnabled = p.womensHealthEnabled,
                        pregnancySafetyMode = PersonalizationEngine.FLAG_PREGNANCY in PersonalizationEngine.parseCsvSet(p.safetyFlagsCsv),
                        postpartumRecoveryMode = PersonalizationEngine.FLAG_POSTPARTUM in PersonalizationEngine.parseCsvSet(p.safetyFlagsCsv),
                        breastfeedingNutritionMode = PersonalizationEngine.FLAG_BREASTFEEDING in PersonalizationEngine.parseCsvSet(p.safetyFlagsCsv),
                        showOnWidgets = false,
                        shareWithAiConsent = false
                    )
                )

                val allowedFoods = PersonalizedNutritionEngine.filterFoods(dao.getFoodsOnce(), p.diet, p.allergiesCsv)
                assertTrue("${p.id} must have allowed foods", allowedFoods.isNotEmpty())
                val firstSafeFood = allowedFoods.first()
                dao.insertFoodLog(
                    FoodLogEntity(
                        localDate = today,
                        mealCategory = "Lunch",
                        foodId = firstSafeFood.id,
                        foodName = firstSafeFood.name,
                        quantityAmount = 100.0,
                        unitLabel = "g",
                        gramsEquivalent = 100.0,
                        isRawEntry = true,
                        kcal = firstSafeFood.kcalPer100g,
                        proteinG = firstSafeFood.proteinPer100g,
                        carbsG = firstSafeFood.carbsPer100g,
                        fatG = firstSafeFood.fatPer100g,
                        fibreG = firstSafeFood.fibrePer100g
                    )
                )
                val safeRecipes = PersonalizedNutritionEngine.partitionRecipesForUser(dao.getRecipesOnce(), p.diet, p.allergiesCsv)
                safeRecipes.forEach { (r, c) ->
                    if (PersonalizedNutritionEngine.isSeededStarterRecipe(r)) {
                        assertTrue("${p.id} starter recipe ${r.name} must be compliant", c.isCompatible)
                    }
                }

                dao.insertMeasurement(BodyMeasurementEntity(localDate = today, weightKg = p.weightKg))
                dao.insertWaterLog(WaterLogEntity(localDate = today, amountMl = 1000))
                if (!p.expectClinicianWorkoutBlock) {
                    dao.insertSession(
                        WorkoutSessionEntity(
                            localDate = today,
                            templateId = plan.templates.firstOrNull()?.id ?: "",
                            templateTitle = plan.templates.firstOrNull()?.title ?: "Session",
                            mode = "BEAST",
                            startedAtMs = 1_765_100_000_000L,
                            finishedAtMs = 1_765_102_700_000L,
                            isCompleted = true,
                            isDraft = false,
                            totalVolumeKg = 1800.0
                        )
                    )
                }
                dao.insertXpIgnore(
                    XpTransactionEntity(
                        eventKey = "${p.id}_xp_journey",
                        localDate = today,
                        category = "JOURNEY",
                        xpAmount = 2500,
                        description = "Rank 3 journey milestone"
                    )
                )

                val persistedGoals = dao.getGoalsOnce()!!
                if (p.expectSafetyBlock) {
                    assertEquals("${p.id} must not activate weight-loss milestones", "", persistedGoals.milestoneWeightsCsv)
                    assertEquals("${p.id} must stay at TDEE reference", calc.tdeeKcal, persistedGoals.dailyCalories)
                }
                if (p.expectClinicianWorkoutBlock) {
                    assertEquals("clinician_clearance_required", persistedGoals.activeProgramId)
                }

                val snap = BeastWidgetSnapshotLoader.loadFromDao(dao)
                assertEquals(2500, snap.totalXp)
                val expectedRank3 = when (p.appearance) {
                    AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION.key -> "Spartan"
                    AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.key -> "Valkyrie"
                    else -> "Vanguard"
                }
                assertEquals("${p.id} widget rank mismatch", expectedRank3, snap.rankName)
                if (p.expectSafetyBlock) {
                    assertTrue("${p.id} widget must reflect clinical safety mode", snap.bodyMilestoneLine.contains("Safety Mode"))
                }

                val coachReply = coach.askOfflineCoach(
                    "What should I eat to close my remaining protein gap?",
                    CoachContextSnapshot(
                        userName = p.name, todayCalories = 800.0, calorieTarget = persistedGoals.dailyCalories,
                        todayProteinG = 35.0, proteinMinG = persistedGoals.proteinMinG, proteinTargetG = persistedGoals.proteinTargetG,
                        todayWaterMl = 1000, waterTargetMl = persistedGoals.waterTargetMl, todaySteps = 5000, stepsTarget = persistedGoals.stepsTarget,
                        recentAvgSleepHours = 7.5, latestWeightKg = p.weightKg, rolling7dWeightKg = p.weightKg,
                        prev7dWeightKg = p.weightKg, latestWaistCm = null, workoutsThisWeek = 1, workoutsTarget = p.daysPerWeek,
                        disciplineScore = 75, disciplineLabel = "Steady", monthSpentInr = 500.0,
                        monthlyBudgetInr = p.budgetInr, disposableIncomeInr = 10000.0,
                        latestVisceralFat = null, latestWhr = null, prCount = 0, isFirstTwoWeeksRampUp = true,
                        dietaryPreference = p.diet, allergiesCsv = p.allergiesCsv,
                        safetyFlagsCsv = p.safetyFlagsCsv, physiologicalSexForEquations = p.sexEq
                    )
                )
                assertTrue("${p.id} coach must return non-empty guidance", coachReply.isNotBlank())
                if (p.diet == "Vegan") {
                    assertFalse("${p.id} vegan coach must never suggest chicken", coachReply.lowercase().contains("chicken"))
                }

                // Backup Export -> Clean Room DB Import Round-Trip Durability Verification
                val backupJson = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = p.womensHealthEnabled)
                BeastSeedData.seedReferenceDataIfNeeded(restoreDb.dao())
                val restoreResult = BackupExportManager.restoreBackupJson(restoreDb.dao(), backupJson, restoreDb)
                assertTrue("${p.id} backup restore must succeed: ${restoreResult.summary}", restoreResult.success)
                val restoredProfile = restoreDb.dao().getProfileOnce()!!
                val restoredPers = restoreDb.dao().getPersonalizationProfileOnce()!!
                val restoredXp = restoreDb.dao().getXpTransactionsOnce().sumOf { it.xpAmount }
                assertEquals(p.name, restoredProfile.name)
                assertEquals(p.appearance, restoredPers.characterAppearanceStyle)
                assertEquals(p.safetyFlagsCsv, restoredPers.safetyFlagsCsv)
                assertEquals(2500, restoredXp)
            } finally {
                db.close()
                restoreDb.close()
            }
        }
    }
}
