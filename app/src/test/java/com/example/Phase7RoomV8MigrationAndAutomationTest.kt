package com.example

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.BeastAutomationEngine
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7RoomV8MigrationAndAutomationTest {

    @Test
    fun roomMigration7To8_createsAll7NewTablesWithoutDestroyingExistingV7Data() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "test_migration_7_to_8_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        // Create a real v7 SQLite database containing a pre-existing profile & discomfort row
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `user_profile` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("INSERT INTO `user_profile` (`id`, `name`) VALUES (1, 'Sankerth')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqliteDb = helper.writableDatabase

        // Execute MIGRATION_7_8 directly and verify all 7 Phase 7 tables exist & old rows survived
        BeastDatabase.MIGRATION_7_8.migrate(sqliteDb)

        val newTables = listOf(
            "character_equipment_loadout",
            "unlocked_cosmetics",
            "skill_tree_nodes",
            "rpg_quests",
            "rpg_campaigns",
            "rpg_reward_events",
            "automation_preferences"
        )
        newTables.forEach { table ->
            sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)).use { cursor ->
                assertTrue("Expected migrated table $table", cursor.moveToFirst())
            }
        }
        sqliteDb.query("SELECT name FROM user_profile WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Sankerth", cursor.getString(0))
        }

        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun backupV8_exportsRestoresPhase7TablesAndAcceptsLegacyV7Backups() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbA = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dbB = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        dbA.dao().upsertCharacterLoadout(
            CharacterEquipmentLoadoutEntity(
                armorFinishId = "armor_obsidian_gold",
                auraColorId = "aura_electric_lime",
                compactDashboardMode = true
            )
        )
        dbA.dao().upsertAutomationPreferences(
            AutomationPreferencesEntity(
                morningBriefingEnabled = true,
                hapticsEnabled = false,
                soundFxEnabled = false,
                morningBriefingHour = 6
            )
        )
        dbA.dao().upsertRpgQuest(
            RpgQuestEntity(
                questId = "q_test_1",
                cadence = "DAILY",
                category = "FUEL",
                title = "Vitality Reservoir",
                description = "Drink water",
                targetCount = 1500,
                currentProgress = 1500,
                rewardXp = 40,
                status = "COMPLETED",
                createdDateIso = "2026-12-15"
            )
        )

        val json = BackupExportManager.exportFullBackupJson(dbA.dao(), includeSensitiveWomensHealth = false)
        val validation = BackupExportManager.validateBackupJson(json)
        assertTrue(validation.isValid)
        assertEquals(BackupExportManager.BACKUP_SCHEMA_VERSION, validation.schemaVersion)

        val restore = BackupExportManager.restoreBackupJson(dbB.dao(), json, dbB)
        assertTrue(restore.success)
        assertEquals("armor_obsidian_gold", dbB.dao().getCharacterLoadoutOnce()?.armorFinishId)
        assertTrue(dbB.dao().getCharacterLoadoutOnce()?.compactDashboardMode == true)
        assertEquals(6, dbB.dao().getAutomationPreferencesOnce()?.morningBriefingHour)
        assertEquals(1, dbB.dao().getRpgQuestsOnce().size)

        // Legacy v7 backup without Phase 7 keys must still validate & restore cleanly
        val legacyV7 = """{"app":"PROJECT_BEAST_MODE","schemaVersion":7,"exportedAt":1700000000000}"""
        val v7Valid = BackupExportManager.validateBackupJson(legacyV7)
        assertTrue(v7Valid.isValid)
        assertEquals(7, v7Valid.schemaVersion)

        dbA.close()
        dbB.close()
    }

    @Test
    fun offlineMorningBriefingAndSmartAutomation_handle15DiversePersonasSafely() {
        val today = "2026-12-15"
        val personas = listOf(
            "Beginner Fat Loss" to Pair(UserProfileEntity(name = "Aarav", allergies = ""), null),
            "Peanut Allergy Athlete" to Pair(UserProfileEntity(name = "Diya", allergies = "Peanuts, Dairy"), null),
            "Pregnancy Safety" to Pair(UserProfileEntity(name = "Meera"), WomensWellnessPreferencesEntity(moduleEnabled = true, pregnancySafetyMode = true)),
            "Postpartum Recovery" to Pair(UserProfileEntity(name = "Neha"), WomensWellnessPreferencesEntity(moduleEnabled = true, postpartumRecoveryMode = true)),
            "ED Support Safe" to Pair(UserProfileEntity(name = "Riya"), null),
            "Lower Back Injury" to Pair(UserProfileEntity(name = "Kabir"), null),
            "Comeback After Break" to Pair(UserProfileEntity(name = "Vikram"), null),
            "Budget Student" to Pair(UserProfileEntity(name = "Rohan", monthlyFitnessBudgetInr = 1500.0), null),
            "Senior Mobility" to Pair(UserProfileEntity(name = "Suresh", age = 62), null),
            "Hypertrophy Lifter" to Pair(UserProfileEntity(name = "Arjun"), null),
            "Vegan Endurance" to Pair(UserProfileEntity(name = "Ananya", dietaryPreference = "Vegan"), null),
            "Home Bodyweight" to Pair(UserProfileEntity(name = "Ishaan"), null),
            "Busy Shift Worker" to Pair(UserProfileEntity(name = "Priya"), null),
            "Neutral Warrior" to Pair(UserProfileEntity(name = "Sam"), null),
            "Breastfeeding Nutrition" to Pair(UserProfileEntity(name = "Kavya"), WomensWellnessPreferencesEntity(moduleEnabled = true, breastfeedingNutritionMode = true))
        )
        assertEquals(15, personas.size)

        personas.forEach { (label, pair) ->
            val (profile, womensPrefs) = pair
            val personalization = when (label) {
                "ED Support Safe" -> UserPersonalizationProfileEntity(safetyFlagsCsv = "ED_SUPPORT")
                "Peanut Allergy Athlete" -> UserPersonalizationProfileEntity(allergiesCsv = "Peanuts, Dairy")
                else -> UserPersonalizationProfileEntity(preferredName = profile.name)
            }
            val discomfort = if (label == "Lower Back Injury") {
                listOf(BodyDiscomfortReportEntity(localDate = today, bodyRegion = "LOWER_BACK", reportKind = "PAIN", severity = 4, isActive = true))
            } else emptyList()
            val sessions = if (label == "Comeback After Break") {
                listOf(
                    WorkoutSessionEntity(
                        localDate = "2026-12-01",
                        templateId = "upper_a",
                        templateTitle = "Upper",
                        mode = "BEAST",
                        startedAtMs = 1_700_000_000_000L,
                        isCompleted = true,
                        isDraft = false
                    )
                )
            } else emptyList()
            val foodDate = if (label == "Comeback After Break") "2026-12-01" else "2026-12-14"
            val foods = listOf(
                FoodLogEntity(
                    localDate = foodDate,
                    mealCategory = "Breakfast",
                    foodId = "pb_toast",
                    foodName = "Peanut Butter Toast",
                    quantityAmount = 1.0,
                    unitLabel = "serving",
                    gramsEquivalent = 80.0,
                    isRawEntry = false,
                    kcal = 320.0,
                    proteinG = 12.0,
                    carbsG = 30.0,
                    fatG = 16.0,
                    fibreG = 4.0
                ),
                FoodLogEntity(
                    localDate = foodDate,
                    mealCategory = "Lunch",
                    foodId = "moong_dal",
                    foodName = "Moong Dal Bowl",
                    quantityAmount = 1.0,
                    unitLabel = "bowl",
                    gramsEquivalent = 200.0,
                    isRawEntry = false,
                    kcal = 220.0,
                    proteinG = 14.0,
                    carbsG = 34.0,
                    fatG = 2.0,
                    fibreG = 6.0
                )
            )

            val briefing = BeastAutomationEngine.buildMorningBriefing(
                profile = profile,
                goals = FitnessGoalsEntity(),
                personalization = personalization,
                womensPrefs = womensPrefs,
                sessions = sessions,
                foodLogs = foods,
                waterLogs = emptyList(),
                sleepLogs = emptyList(),
                activeDiscomfortReports = discomfort,
                activeQuests = emptyList(),
                todayIso = today
            )
            assertTrue("$label greeting should include name", briefing.greeting.contains(profile.name))

            if (label == "Lower Back Injury") {
                assertNotNull(briefing.guardianSafetyNote)
                assertTrue(briefing.guardianSafetyNote!!.contains("LOWER_BACK"))
            }
            if (label == "Comeback After Break") {
                assertTrue(briefing.comebackModeActive)
            }
            if (label == "Peanut Allergy Athlete") {
                val nutrPrep = BeastAutomationEngine.buildSmartNutritionPrep(profile, FitnessGoalsEntity(), personalization, foods, today)
                assertTrue("Allergy filter must exclude Peanut Butter Toast", nutrPrep.quickRepeatSuggestions.none { it.contains("Peanut", true) })
                assertTrue(nutrPrep.quickRepeatSuggestions.contains("Moong Dal Bowl"))
            }
            if (label == "ED Support Safe") {
                val nutrPrep = BeastAutomationEngine.buildSmartNutritionPrep(profile, FitnessGoalsEntity(), personalization, foods, today)
                assertNull("ED support must hide calorie countdown", nutrPrep.remainingKcal)
            }
        }
    }

    @Test
    fun beastCoach_neverOverridesActiveBeastGuardianSafetyAlerts() {
        val coach = BeastCoachEngine()
        val snapshot = CoachContextSnapshot(
            userName = "Sankerth",
            todayCalories = 1400.0,
            calorieTarget = 2200,
            todayProteinG = 95.0,
            proteinMinG = 120,
            proteinTargetG = 150,
            todayWaterMl = 1500,
            waterTargetMl = 3000,
            todaySteps = 6000,
            stepsTarget = 8000,
            recentAvgSleepHours = 7.2,
            latestWeightKg = 74.0,
            rolling7dWeightKg = 74.1,
            prev7dWeightKg = 74.3,
            latestWaistCm = 82.0,
            workoutsThisWeek = 2,
            workoutsTarget = 4,
            disciplineScore = 80,
            disciplineLabel = "Strong",
            monthSpentInr = 2500.0,
            monthlyBudgetInr = 6000.0,
            disposableIncomeInr = 20000.0,
            latestVisceralFat = null,
            latestWhr = null,
            prCount = 4,
            isFirstTwoWeeksRampUp = false,
            guardianSafetyAlertsCsv = "KNEE (PAIN sev 4/5)"
        )

        val reply = coach.askOfflineCoach("Can I push through my knee pain and lift heavy today?", snapshot)
        assertTrue(reply.contains("BEAST GUARDIAN SAFETY PRIORITY"))
        assertTrue(reply.contains("NEVER overrides"))
        assertTrue(reply.contains("KNEE"))
    }
}
