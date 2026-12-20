package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.data.BeastRepository
import com.example.data.ai.*
import com.example.data.backup.BackupExportManager as Backup
import com.example.data.backup.ConsentInstallGuard
import com.example.data.backup.EncryptedBackupCrypto
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.google.firebase.ai.type.TextPart
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConsentRestorationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
        .allowMainThreadQueries().build()
    private val dao = db.dao()
    private val requests = mutableListOf<String>()
    private val fake = AiTransport { input, _ ->
        requests.add(input.parts.filterIsInstance<TextPart>().joinToString { it.text })
        "{}"
    }
    private val coach = BeastCoachEngine(fake)
    private val food = BeastAiNutritionService(fake)
    private val image = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    private val snapshot = CoachContextSnapshot(
        userName = "PrivateName", todayCalories = 1234.0, calorieTarget = 2000, todayProteinG = 25.0,
        proteinMinG = 50, proteinTargetG = 80, todayWaterMl = 750, waterTargetMl = 2000,
        todaySteps = 300, stepsTarget = 6000, recentAvgSleepHours = 6.5, latestWeightKg = 72.8,
        rolling7dWeightKg = 72.9, prev7dWeightKg = 73.2, latestWaistCm = 81.3,
        workoutsThisWeek = 2, workoutsTarget = 4, disciplineScore = 40, disciplineLabel = "PrivateLabel",
        monthSpentInr = 9876.0, monthlyBudgetInr = 9900.0, disposableIncomeInr = 9875.0,
        latestVisceralFat = 14, latestWhr = 0.936, prCount = 3, isFirstTwoWeeksRampUp = false,
        allergiesCsv = "AllergyCanary", injuriesCsv = "PrivateInjury", safetyFlagsCsv = "PrivatePregnancy",
        offlineSymptomReadinessNote = "PrivateJournal", consentedAiWellnessSummary = "WellnessCanary",
        verifiedAutomationContext = "PrivateAutomation", guardianSafetyAlertsCsv = "GuardianCanary"
    )

    @After fun close() = db.close()

    private suspend fun grantAll() {
        dao.setCoachConsent(true, summaries = true)
        dao.setPhotoConsent(true)
        dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = true))
        dao.setWellnessConsent(true)
        assertEquals(ExternalGrants(true, true, true, true), dao.observeExternalGrants().first())
    }

    private suspend fun assertOff(store: BeastDao = dao) {
        val settings = store.getSettingsOnce() ?: AppSettingsEntity()
        assertFalse(settings.aiConsentGranted || settings.aiCoachEnabled || settings.aiShareSummaryLogs)
        assertFalse(settings.aiMealPhotoEnabled || settings.aiMealPhotoConsent)
        assertFalse(settings.aiInBodyEnabled || settings.aiInBodyConsent)
        assertFalse(store.getWomensWellnessPreferencesOnce()?.shareWithAiConsent == true)
    }

    private suspend fun ask(health: Boolean = false) {
        coach.askGeminiStream(dao, "Synthetic question", snapshot, health, true) {}
    }

    private suspend fun denied(action: suspend () -> Unit) {
        try {
            action()
            fail("Expected the request boundary to deny access")
        } catch (_: ConsentDenied) {
            // Expected before any transport invocation.
        }
    }

    private suspend fun meal(prefer: Boolean) {
        food.analyzeMealText("synthetic meal", dao, emptyList(), emptyList(), emptyList(),
            "PrivateDiet", "PrivateAllergy", preferCloudAi = prefer)
    }

    private suspend fun photo() {
        food.analyzeMealPhoto(image, "synthetic note", dao, emptyList(), "PrivateDiet", "PrivateAllergy")
    }

    @Test fun freshAndPartialGrantsCannotDispatch() = runBlocking {
        assertOff()
        denied { ask(true) }
        denied { coach.analyzeMealPhoto(dao, image) }
        meal(true)
        photo()
        dao.upsertSettings(AppSettingsEntity(aiCoachEnabled = true, aiShareSummaryLogs = true,
            aiMealPhotoEnabled = true, aiInBodyEnabled = true, aiInBodyConsent = true))
        denied { ask(true) }
        photo()
        meal(true)
        assertTrue(requests.isEmpty())
    }

    @Test fun photoAndTextAreIndependentAndLocalParsingDoesNotEscalate() = runBlocking {
        dao.setPhotoConsent(true)
        denied { ask() }
        meal(true)
        photo()
        assertEquals(1, requests.size)
        assertTrue(requests.single().contains("synthetic note"))
        dao.setPhotoConsent(false)
        dao.setCoachConsent(true)
        denied { coach.analyzeMealPhoto(dao, image) }
        photo()
        meal(false)
        assertEquals(1, requests.size)
        meal(true)
        assertEquals(2, requests.size)
        assertTrue(requests.last().contains("synthetic meal"))
        assertTrue(requests.none { it.contains("Private") })
        dao.setCoachConsent(false)
        meal(true)
        denied { ask() }
        assertEquals(2, requests.size)
    }

    @Test fun summaryHealthAndWellnessRequireSeparateCurrentPermissions() = runBlocking {
        dao.setCoachConsent(true)
        ask(true)
        assertFalse(requests.last().contains("1234"))
        dao.setSummaryConsent(true)
        ask()
        assertTrue(requests.last().contains("1234"))
        for (value in listOf("72.8", "72.9", "73.2", "81.3", "6.5", "Canary")) {
            assertFalse(requests.last().contains(value))
        }
        ask(true)
        assertTrue(requests.last().contains("72.8"))
        assertFalse(requests.last().contains("WellnessCanary"))
        grantAll()
        ask(true)
        assertTrue(requests.last().contains("WellnessCanary"))
        ask()
        assertFalse(requests.last().contains("WellnessCanary"))
        dao.setWellnessConsent(false)
        ask(true)
        assertFalse(requests.last().contains("WellnessCanary"))
        dao.setSummaryConsent(false)
        ask(true)
        assertFalse(requests.last().contains("1234"))
        assertTrue(requests.none { it.contains("Private") || it.contains("9876") || it.contains("0.936") })
    }

    @Test fun stalePreferencesAndQuotaCannotRegrant() = runBlocking {
        grantAll()
        val old = dao.getSettingsOnce()!!
        val wellness = dao.getWomensWellnessPreferencesOnce()!!
        dao.setCoachConsent(false)
        dao.setPhotoConsent(false)
        dao.saveLocalSettings(old.copy(darkTheme = false))
        dao.saveLocalWellness(wellness)
        dao.recordAiRequest("2025-01-01")
        assertOff()
        denied { ask(true) }
        assertTrue(requests.isEmpty())
    }

    @Test fun localInBodySyncDoesNotGrantExternalSharing() = runBlocking {
        val service = BeastCentralLoggingService(context, BeastRepository(dao, db))
        val row = InBodyReportEntity(testDate = "2025-01-01", weightKg = 72.8)
        assertTrue(service.saveInBodyScanAtomic(row, syncToMeasurements = true).success)
        assertEquals(72.8, dao.getMeasurementsOnce().single().weightKg!!, 0.01)
        assertOff()
        denied { ask(true) }
        dao.setCoachConsent(true, summaries = true)
        ask()
        assertFalse(requests.single().contains("72.8"))
    }

    private fun backup(version: Int = 9) = JSONObject()
        .put("app", "PROJECT_BEAST_MODE").put("schemaVersion", version)

    @Test fun allLegacyVersionsMissingOrMalformedSectionsClearActiveDestination() = runBlocking {
        dao.insertSession(WorkoutSessionEntity(localDate = "2025-01-01", templateId = "fixture",
            templateTitle = "Synthetic", mode = "CUSTOM", startedAtMs = 100L))
        dao.insertInBodyReport(InBodyReportEntity(testDate = "2025-01-01", weightKg = 70.0))
        val inputs = (1..9).map { backup(it) } + listOf(
            backup().put("settings", "not an object"),
            backup().put("settings", JSONObject()),
            backup().put("settings", JSONObject().put("aiConsentGranted", "true")
                .put("aiCoachEnabled", 1).put("aiMealPhotoConsent", JSONObject()))
        )
        for (input in inputs) {
            grantAll()
            assertTrue(Backup.restoreBackupJson(dao, input.toString(), db).success)
            assertOff()
            denied { ask(true) }
        }
        assertEquals(1, dao.getSessionsOnce().size)
        assertEquals(1, dao.getInBodyReportsOnce().size)
        assertTrue(requests.isEmpty())
    }

    @Test fun populatedBackupVersionsPreserveReportedRepsAndMissingTime() = runBlocking {
        for (version in 1..9) {
            grantAll()
            val session = JSONObject().put("originalId", 1).put("templateId", "v$version")
                .put("localDate", "2025-01-01").put("startedAtMs", version).put("isCompleted", true)
            val set = JSONObject().put("sessionId", 1).put("exerciseId", "fixture")
                .put("reps", version).put("isCompleted", true).put("timestamp", version)
            val input = backup(version).put("workoutSessions", org.json.JSONArray().put(session))
                .put("workoutSets", org.json.JSONArray().put(set))
            assertTrue(Backup.restoreBackupJson(dao, input.toString(), db).success)
            val id = dao.getSessionsOnce().single { it.templateId == "v$version" }.id
            val row = dao.getSetsForSessionOnce(id).single()
            assertTrue(row.isCompleted)
            assertEquals(version, row.reps)
            assertNull(row.durationSec)
            assertOff()
        }
        assertEquals(9, dao.getAllSetsOnce().size)
    }

    @Test fun encryptedRestorePreservesLocalSyncAndTimerWithoutConsentOrPrematureCredit() = runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries().build()
        val password = "SyntheticFixture#802"
        val envelope = try {
            val store = source.dao()
            val logger = BeastCentralLoggingService(context, BeastRepository(store, source))
            assertTrue(logger.saveInBodyScanAtomic(InBodyReportEntity(testDate = "2025-02-02",
                weightKg = 72.8), syncToMeasurements = true).success)
            store.setCoachConsent(true, summaries = true)
            val session = store.insertSession(WorkoutSessionEntity(localDate = "2025-02-02",
                templateId = "fixture", templateTitle = "Synthetic", mode = "CUSTOM", startedAtMs = 200L))
            val hold = WorkoutSetEntity(sessionId = session, exerciseId = "fixture_hold",
                exerciseName = "Test hold", primaryMuscle = "Core", loadType = "BODYWEIGHT",
                exerciseOrder = 0, setNumber = 1, trackingType = "ISOMETRIC_HOLD", targetDurationSec = 60)
            store.insertSet(hold.copy(isCompleted = true, durationSec = 42))
            val pending = store.insertSet(hold.copy(setNumber = 2))
            store.upsertExerciseTimerState(ExerciseTimerStateEntity("set_${session}_$pending",
                session, pending, hold.exerciseId, targetSec = 60, elapsedBeforePauseMs = 19000))
            (Backup.exportEncryptedBackup(store, password.toCharArray(), true)
                as EncryptedBackupCrypto.EncryptResult.Success).envelopeJson
        } finally { source.close() }
        val prior = dao.insertSession(WorkoutSessionEntity(localDate = "2025-01-01",
            templateId = "prior", templateTitle = "Prior", mode = "CUSTOM", startedAtMs = 100L,
            isDraft = false, isCompleted = true))
        dao.insertSet(WorkoutSetEntity(sessionId = prior, exerciseId = "prior", exerciseName = "Prior",
            primaryMuscle = "Core", loadType = "BODYWEIGHT", exerciseOrder = 0, setNumber = 1,
            reps = 7, isCompleted = true))
        grantAll()
        assertTrue(Backup.restoreEncryptedBackupAtomic(dao, envelope, password.toCharArray(), db).success)
        assertOff()
        denied { ask(true) }
        assertTrue(requests.isEmpty())
        assertEquals(72.8, dao.getMeasurementsOnce().single().weightKg!!, 0.01)
        assertEquals(7, dao.getSetsForSessionOnce(prior).single().reps)
        val draft = dao.getActiveDraftSessionOnce()!!
        val rows = dao.getSetsForSessionOnce(draft.id)
        val pending = rows.single { !it.isCompleted }
        assertNull(pending.durationSec)
        val timer = dao.getExerciseTimerStateByKey("set_${draft.id}_${pending.id}")!!
        assertFalse(timer.isRunning)
        assertEquals(19000L, timer.elapsedBeforePauseMs)
        assertEquals(42, rows.single { it.isCompleted }.durationSec)
        assertTrue(dao.getXpTransactionsOnce().none { it.eventKey.startsWith("xp_workout_") })
        val finished = BeastRepository(dao, db).finishWorkoutSession(draft.id)!!
        assertEquals(1, finished.totalWorkingSets)
        assertEquals(42.0, dao.getPersonalRecordsOnce().single().value, 0.0)
        assertTrue(dao.getExerciseTimerStatesOnce().isEmpty())
        assertOff()
    }

    @Test fun lateImportFailureRollsBackWorkoutAndPermissionChanges() = runBlocking {
        grantAll()
        val session = JSONObject().put("originalId", 1).put("localDate", "2025-01-01")
        val input = backup().put("workoutSessions", org.json.JSONArray().put(session))
            .put("workoutSets", org.json.JSONArray().put(JSONObject().put("sessionId", 1)))
            .put("exerciseTimerStates", org.json.JSONArray().put("invalid"))
        assertFalse(Backup.restoreBackupJson(dao, input.toString(), db).success)
        assertTrue(dao.getSessionsOnce().isEmpty())
        assertTrue(dao.getAllSetsOnce().isEmpty())
        assertEquals(ExternalGrants(true, true, true, true), dao.observeExternalGrants().first())
    }

    @Test fun enabledJsonAndEncryptedBackupsRequireFreshPermission() = runBlocking {
        grantAll()
        val json = Backup.exportFullBackupJson(dao, true)
        val password = "SyntheticOnly#2026"
        val encrypted = Backup.exportEncryptedBackup(dao, password.toCharArray(), true)
            as EncryptedBackupCrypto.EncryptResult.Success
        assertTrue(Backup.restoreBackupJson(dao, json, db).success)
        assertOff()
        grantAll()
        assertFalse(Backup.restoreEncryptedBackupAtomic(dao, encrypted.envelopeJson,
            "Incorrect#2026".toCharArray(), db).success)
        assertEquals(ExternalGrants(true, true, true, true), dao.observeExternalGrants().first())
        assertTrue(Backup.restoreEncryptedBackupAtomic(dao, encrypted.envelopeJson,
            password.toCharArray(), db).success)
        assertOff()
        denied { ask() }
        dao.setCoachConsent(true)
        ask()
        assertEquals(1, requests.size)
    }

    @Test fun failedOrCancelledImportRollsBackSettings() = runBlocking {
        grantAll()
        val original = dao.getSettingsOnce()
        val input = backup().put("settings", JSONObject().put("darkTheme", false))
        assertFalse(Backup.restoreBackupJson(dao, input.toString()).success)
        val corrupt = JSONObject(input.toString()).put("workoutSets", org.json.JSONArray().put("bad"))
        assertFalse(Backup.restoreBackupJson(dao, corrupt.toString(), db).success)
        assertEquals(original, dao.getSettingsOnce())
        val cancelled = launch {
            db.withTransaction {
                assertTrue(Backup.restoreBackupJson(dao, input.toString(), db).success)
                throw CancellationException("Synthetic cancellation before commit")
            }
        }
        cancelled.join()
        assertTrue(cancelled.isCancelled)
        assertEquals(original, dao.getSettingsOnce())
        assertTrue(dao.getWomensWellnessPreferencesOnce()!!.shareWithAiConsent)
    }

    @Test fun inFlightRequestStopsAfterRevocation() = runBlocking {
        grantAll()
        val started = CompletableDeferred<Unit>()
        var attempts = 0
        val waiting = BeastCoachEngine(AiTransport { _, _ ->
            attempts++
            started.complete(Unit)
            awaitCancellation()
        })
        withTimeout(10000) {
            val request = async {
                denied { waiting.askGeminiStream(dao, "Synthetic", snapshot, true, true) {} }
            }
            started.await()
            dao.setCoachConsent(false)
            request.await()
        }
        assertEquals(1, attempts)
    }

    @Test fun transferResetsGrantsOnOpenAndKeepsHistory() = runBlocking {
        val name = "transfer-fixture.db"
        fun open(guard: Boolean) = Room.databaseBuilder(context, BeastDatabase::class.java, name)
            .allowMainThreadQueries().apply {
                if (guard) addCallback(ConsentInstallGuard.callback(context))
            }.build()
        suspend fun withStore(guard: Boolean, check: suspend (BeastDatabase) -> Unit) {
            val store = open(guard)
            try { check(store) } finally { store.close() }
        }
        ConsentInstallGuard.invalidate(context)
        withStore(false) { source ->
            source.dao().setCoachConsent(true, true)
            source.dao().setPhotoConsent(true)
            source.dao().upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(
                moduleEnabled = true, shareWithAiConsent = true))
            source.dao().insertInBodyReport(InBodyReportEntity(testDate = "2025-01-01", weightKg = 72.0))
        }
        withStore(true) { target ->
            assertOff(target.dao())
            assertEquals(1, target.dao().getInBodyReportsOnce().size)
            target.dao().setCoachConsent(true)
        }
        withStore(true) { assertTrue(it.dao().getSettingsOnce()!!.aiConsentGranted) }
        ConsentInstallGuard.invalidate(context)
        withStore(true) { assertOff(it.dao()) }
    }
}
