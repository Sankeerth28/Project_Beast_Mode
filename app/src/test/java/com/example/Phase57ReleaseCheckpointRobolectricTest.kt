package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.data.BeastRepository
import com.example.data.db.BeastDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Phase 5.7 — Beta Release Checkpoint, Clean-Install Isolation, Manifest Permission Hygiene,
 * Cloud Auto-Backup Exclusion, and Upgrade Version Compatibility Verification Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase57ReleaseCheckpointRobolectricTest {

    private fun resolveProjectFile(relativeFromApp: String): File {
        val candidates = listOf(File(relativeFromApp), File("app/$relativeFromApp"))
        return candidates.firstOrNull { it.exists() }
            ?: error("Expected project file at $relativeFromApp or app/$relativeFromApp")
    }

    @Test
    fun `release build metadata preserves applicationId and increments versionCode for in-place upgrade`() {
        assertEquals("com.aistudio.beastmode.gkpxqv", BuildConfig.APPLICATION_ID)
        assertTrue("versionCode must exceed prior Phase 5.8G versionCode 15", BuildConfig.VERSION_CODE >= 16)
        assertTrue("versionName must be 2.3.2-beta or newer", BuildConfig.VERSION_NAME.startsWith("2.3.2") || BuildConfig.VERSION_NAME.startsWith("2.4."))
    }

    @Test
    fun `fresh install contains zero inherited health, workout, nutrition, XP, photo, or owner-target records`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            // Zero inherited personal/user records
            assertEquals(0, dao.getSessionsOnce().size)
            assertEquals(0, dao.getFoodLogsOnce().size)
            assertEquals(0, dao.getXpTransactionsOnce().size)
            assertEquals(0, dao.getMeasurementsOnce().size)
            assertEquals(0, dao.getInBodyReportsOnce().size)
            assertEquals(0, dao.getProgressPhotosOnce().size)
            assertEquals(0, dao.getVisionBoardItemsOnce().size)
            assertEquals(0, dao.getJournalEntriesOnce().size)
            assertEquals(0, dao.getMenstrualCyclesOnce().size)
            assertEquals(0, dao.getWellnessSymptomLogsOnce().size)
            assertNull(dao.getPersonalizationProfileOnce())
            assertNull(dao.getWomensWellnessPreferencesOnce())

            // Gemini AI and Women's Health strictly OFF by default
            val settings = dao.getSettingsOnce()
            assertNotNull(settings)
            assertFalse(settings!!.aiCoachEnabled)
            assertFalse(settings.aiConsentGranted)
            assertFalse(settings.aiMealPhotoEnabled)
            assertFalse(settings.biometricLockEnabled)

            // Zero owner-specific baseline targets
            val goals = dao.getGoalsOnce()
            assertNotNull(goals)
            assertEquals(0.0, goals!!.targetWeightKg, 0.001)
            assertEquals("", goals.milestoneWeightsCsv)
            assertNotEquals(2500, goals.dailyCalories)
            assertNotEquals(110, goals.proteinMinG)

            // Full 96-exercise universal catalog seeded cleanly
            assertEquals(96, dao.getExercisesOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `manifest declares zero unnecessary or prohibited broad storage, background location, camera, or mic permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()

        val prohibitedPermissions = setOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )
        prohibitedPermissions.forEach { perm ->
            assertFalse("Unnecessary/prohibited permission must not be declared: $perm", perm in requested)
        }
        assertTrue("Phase 6.2 live CameraX Fuel Scanner requires CAMERA permission", Manifest.permission.CAMERA in requested)
    }

    @Test
    fun `cloud auto-backup XML rules strictly exclude local SQLite database, sharedprefs, and private photos`() {
        val backupRules = resolveProjectFile("src/main/res/xml/backup_rules.xml").readText()
        val dataExtractionRules = resolveProjectFile("src/main/res/xml/data_extraction_rules.xml").readText()

        listOf(backupRules, dataExtractionRules).forEach { xml ->
            assertTrue("Must exclude SQLite database from cloud backup", xml.contains("domain=\"database\""))
            assertTrue("Must exclude sharedpref from cloud backup", xml.contains("domain=\"sharedpref\""))
            assertTrue("Must exclude progress_photos from cloud backup", xml.contains("progress_photos"))
            assertTrue("Must exclude vision_board from cloud backup", xml.contains("vision_board"))
            assertTrue("Must exclude inbody_photos from cloud backup", xml.contains("inbody_photos"))
        }
    }

    @Test
    fun `synthetic independent male and female fresh-install personas produce distinct personalized targets and workout plans`() {
        val maleCalc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 27,
                heightCm = 178.0,
                currentWeightKg = 80.0,
                targetWeightKg = 74.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                genderIdentity = "MALE",
                occupationActivityLevel = "MODERATE",
                trainingDaysPerWeek = 4,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )
        val femaleCalc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 27,
                heightCm = 163.0,
                currentWeightKg = 60.0,
                targetWeightKg = 57.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                genderIdentity = "FEMALE",
                occupationActivityLevel = "LIGHT",
                trainingDaysPerWeek = 4,
                primaryGoal = PersonalizationEngine.GOAL_RECOMP
            )
        )

        assertTrue("Synthetic male and female BMR/TDEE must reflect each user's independent inputs", maleCalc.bmrKcal > femaleCalc.bmrKcal)
        assertTrue(maleCalc.recommendedCalories != femaleCalc.recommendedCalories)
        assertNotEquals(2500, maleCalc.recommendedCalories)
        assertNotEquals(2500, femaleCalc.recommendedCalories)

        val gymPlan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                daysPerWeek = 4,
                trainingLocation = "GYM",
                availableEquipmentCsv = "GYM_FULL",
                transformationPath = PersonalizationEngine.PATH_GREEK_GOD
            )
        )
        val homePlan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                daysPerWeek = 3,
                trainingLocation = "HOME",
                availableEquipmentCsv = "DUMBBELLS,BANDS,BODYWEIGHT",
                transformationPath = PersonalizationEngine.PATH_GODDESS,
                musclePrioritiesCsv = "LOWER_GLUTES"
            )
        )
        assertEquals(4, gymPlan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        assertEquals(3, homePlan.templates.count { !it.isRestDay && !it.isOptionalCardio })
    }
}
