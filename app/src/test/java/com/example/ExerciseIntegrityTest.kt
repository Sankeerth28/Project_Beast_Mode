package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.*
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExerciseIntegrityTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun database() = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
        .allowMainThreadQueries().build()
    private val hold = WorkoutSetEntity(sessionId = 1, exerciseId = "test_hold", exerciseName = "Test hold",
        primaryMuscle = "Core", loadType = "BODYWEIGHT", exerciseOrder = 0, setNumber = 1,
        trackingType = "ISOMETRIC_HOLD", targetDurationSec = 60, rir = null)
    private val timer = ExerciseTimerStateEntity("set_1_1", 1, 1, hold.exerciseId, targetSec = 60)
    private val engine = ExerciseTimerEngine
    private val types = ExerciseTrackingTypes

    private fun draft(block: suspend (BeastRepository, WorkoutSetEntity) -> Unit) = runTest {
        val db = database()
        try {
            val repo = BeastRepository(db.dao(), db)
            val session = repo.dao.insertSession(WorkoutSessionEntity(localDate = DateUtils.todayIso(),
                templateId = "test", templateTitle = "Synthetic", mode = "CUSTOM", startedAtMs = 1000))
            assertEquals(1L, session)
            block(repo, hold.copy(id = repo.dao.insertSet(hold)))
        } finally { db.close() }
    }

    @Test fun generatedTargetsAndWarmupCannotFinishWorkout() = runTest {
        val db = database()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val logger = BeastCentralLoggingService(context, repo)
            assertTrue(logger.startOrResumeTodaysWorkout().success)
            val (draft, first) = logger.getCurrentActiveSet()!!
            val rows = repo.dao.getSetsForSessionOnce(draft.id)
            assertTrue(rows.isNotEmpty())
            assertTrue(rows.all { !it.isCompleted && it.reps == 0 && it.weightKg == 0.0 &&
                it.durationSec == null && it.distanceMeters == null && it.rir == null })
            assertFalse(logger.logCurrentActiveSet().success)
            assertFalse(logger.logCardioQuick("Test cardio", 0).success)
            val warmup = first.copy(isWarmup = true, trackingType = "WEIGHTED_STRENGTH",
                reps = 6, weightKg = 20.0)
            assertTrue(repo.saveDraftSet(warmup, true))
            assertNull(repo.finishWorkoutSession(draft.id))
            assertTrue(repo.dao.getPersonalRecordsOnce().isEmpty())
        } finally { db.close() }
    }

    @Test fun countdownPauseResumeAndConfirmation() = draft { repo, row ->
        val dao = repo.dao
        val paused = engine.pause(engine.startOrResume(timer, 1000), 13000)
        dao.upsertExerciseTimerState(paused)
        val recovered = dao.getExerciseTimerStateByKey(timer.timerKey)!!
        assertEquals(12, engine.computeSnapshot(recovered, 50000).elapsedSec)
        val stop = engine.pause(engine.startOrResume(recovered, 50000), 80000)
        dao.upsertExerciseTimerState(stop)
        assertEquals(18, engine.computeSnapshot(stop).remainingSec)
        assertFalse(repo.saveDraftSet(row, true, 90, timer.timerKey, 60))
        assertTrue(repo.saveDraftSet(row, true, 90, timer.timerKey, 42))
        val rest = dao.getActiveDraftSessionOnce()!!.restTimerEndAtMs
        assertNotNull(rest)
        assertFalse(repo.saveDraftSet(row, true, 180, timer.timerKey, 42))
        assertFalse(repo.saveDraftSet(row, true, 180))
        assertEquals(rest, dao.getActiveDraftSessionOnce()!!.restTimerEndAtMs)
        val logged = dao.getAllSetsOnce().single()
        assertEquals(42, logged.durationSec)
        assertEquals(60, logged.targetDurationSec)
        assertTrue(repo.saveDraftSet(logged.copy(durationSec = 41)))
        assertEquals(41, dao.getAllSetsOnce().single().durationSec)
    }

    @Test fun cancelledAndExpiredAreUnconfirmed() = draft { repo, row ->
        val expired = engine.pause(engine.startOrResume(timer, 1000), 66000)
        assertTrue(engine.computeSnapshot(expired).isCompleted)
        assertEquals(65, engine.computeSnapshot(expired).elapsedSec)
        repo.dao.upsertExerciseTimerState(expired)
        assertFalse(repo.dao.getAllSetsOnce().single().isCompleted)
        repo.dao.upsertExerciseTimerState(engine.reset(expired))
        assertFalse(repo.saveDraftSet(row, true, 0, timer.timerKey, 65))
        assertFalse(repo.saveDraftSet(row, true))
        assertNull(repo.finishWorkoutSession(1))
        assertTrue(repo.dao.getXpTransactionsOnce().isEmpty())
    }

    @Test fun independentSidesCountUp() = draft { repo, row ->
        val split = row.copy(side = "BOTH", trackingType = "UNILATERAL_TIMED")
        repo.dao.updateSet(split)
        val left = engine.startOrResume(timer.copy(currentSide = "LEFT", mode = "COUNTUP"), 1000)
        val right = engine.switchLeftToRight(left, true, 18000)
        assertEquals(right, engine.switchLeftToRight(right, true, 21000))
        val paused = engine.pause(right, 41000)
        repo.dao.upsertExerciseTimerState(paused)
        assertFalse(repo.saveDraftSet(split, true, 0, timer.timerKey, 17, 17, null))
        assertTrue(repo.saveDraftSet(split, true, 0, timer.timerKey, 40, 17, 23))
        val saved = repo.dao.getAllSetsOnce().single()
        assertEquals(17, saved.leftDurationSec)
        assertEquals(23, saved.rightDurationSec)
        assertEquals(23.0, types.computePrCandidate(saved)!!.second, 0.0)
    }

    @Test fun duplicationIsPlanningOnly() = draft { repo, row ->
        val old = row.copy(weightKg = 10.0, reps = 8, rir = 3, durationSec = 42,
            distanceMeters = 8.5, targetDistanceMeters = 10.0, paceSecPerKm = 300, speedKmh = 12.0,
            leftReps = 8, rightReps = 7, leftDurationSec = 19, rightDurationSec = 23,
            isCompleted = true, isPr = true, timestamp = 123, rounds = 3, workSec = 15,
            restSecInterval = 30, metricsJson = "test")
        repo.dao.updateSet(old)
        repo.duplicateWorkoutSet(old)
        val copy = repo.dao.getAllSetsOnce().single { it.id != old.id }
        assertEquals(hold.copy(id = copy.id, setNumber = 2, timestamp = copy.timestamp,
            targetDistanceMeters = 10.0, workSec = 15, restSecInterval = 30), copy)
        assertNotEquals(old.timestamp, copy.timestamp)
    }

    @Test fun conditioningIntervalsAreOnlyPlans() = draft { repo, row ->
        val interval = row.copy(trackingType = "CONDITIONING", rounds = 2, workSec = 30, restSecInterval = 60)
        repo.dao.updateSet(interval)
        assertFalse(repo.saveDraftSet(interval, true))
        assertTrue(repo.saveDraftSet(interval.copy(durationSec = 49), true))
        assertEquals(49, repo.dao.getAllSetsOnce().single().durationSec)
        assertFalse(types.formatLoggedSet(interval).contains("30"))
    }

    @Test fun carriesNeedDistanceAndLoadForScore() {
        val carry = hold.copy(trackingType = "LOADED_CARRY", weightKg = 10.0, isCompleted = true,
            targetDistanceMeters = 100.0)
        assertFalse(types.hasLoggedEffort(carry))
        assertNull(types.computePrCandidate(carry.copy(durationSec = 42)))
        assertNull(types.computePrCandidate(carry.copy(weightKg = 0.0, distanceMeters = 25.0)))
        assertEquals(255.0, types.computePrCandidate(carry.copy(distanceMeters = 25.5))!!.second, 0.0)
    }

    @Test fun confirmedRepsWithUnknownLoadCountWithoutTonnageOrLoadPr() {
        val set = hold.copy(trackingType = "INDEPENDENT_WEIGHTS", reps = 10, isCompleted = true)
        assertTrue(types.hasLoggedEffort(set))
        assertEquals(0.0, types.computeSetTonnageKg(set), 0.0)
        assertNull(types.computePrCandidate(set))
        assertTrue(types.formatLoggedSet(set).contains("load unknown"))
    }

    @Test fun modalityAndWarmupExclusions() {
        val lift = hold.copy(trackingType = "INDEPENDENT_WEIGHTS", weightKg = 10.0, reps = 8, isCompleted = true)
        assertEquals(160.0, types.computeSetTonnageKg(lift), 0.0)
        assertEquals(0.0, types.computeSetTonnageKg(lift.copy(isWarmup = true)), 0.0)
        assertNull(types.computePrCandidate(lift.copy(isWarmup = true)))
        assertNull(types.computePrCandidate(lift.copy(isCompleted = false)))
        assertNull(types.computePrCandidate(lift.copy(trackingType = "BODYWEIGHT_REPS", assistanceKg = 5.0)))
        assertEquals(0.0, types.computeSetTonnageKg(lift.copy(trackingType = "RESISTANCE_BAND")), 0.0)
        assertTrue(types.hasLoggedEffort(hold.copy(trackingType = "DYNAMIC_MOBILITY", reps = 6)))
        assertTrue(types.hasLoggedEffort(hold.copy(trackingType = "CARDIO_DURATION_DISTANCE", distanceMeters = 10.0)))
        for (type in listOf("STATIC_STRETCH", "ISOMETRIC_HOLD", "CARDIO_DURATION_DISTANCE",
            "DYNAMIC_MOBILITY", "UNILATERAL_TIMED", "BREATHING_RECOVERY", "CONDITIONING")) {
            val missing = hold.copy(trackingType = type)
            assertFalse(types.hasLoggedEffort(missing))
            assertFalse(types.formatLoggedSet(missing).contains("1:00"))
        }
    }

    @Test fun widgetNotificationQuickLogRetryUndoAndRewards() = draft { repo, row ->
        val logger = BeastCentralLoggingService(context, repo)
        assertFalse(logger.logCurrentActiveSet().success)
        assertTrue(logger.logCurrentActiveSet(durationOverrideSec = 42, clientActionId = "first",
            expectedSetId = row.id, replaceMeasurements = true).success)
        assertTrue(logger.logCurrentActiveSet(clientActionId = "first").deduplicated)
        assertNull(logger.getCurrentActiveSet())
        assertTrue(logger.undoLastActiveSet().success)
        assertNull(repo.dao.getActiveDraftSessionOnce()!!.restTimerEndAtMs)
        assertNull(repo.finishWorkoutSession(1))
        assertTrue(repo.dao.getXpTransactionsOnce().isEmpty())
        assertTrue(logger.logCurrentActiveSet().success)
        assertEquals(1, repo.finishWorkoutSession(1)!!.totalWorkingSets)
        val awards = repo.dao.getXpTransactionsOnce()
        assertTrue(awards.isNotEmpty())
        repo.finishWorkoutSession(1)
        assertEquals(awards.size, repo.dao.getXpTransactionsOnce().size)
        assertFalse(logger.undoLastActiveSet().success)
    }

    @Test fun instantCommandsRequireActualCompatibleLift() = draft { repo, row ->
        fun parse(command: String) = BeastCommandRouter.route(command, emptyList(), emptyList())
        for (bad in listOf("0 reps at 10 kg", "target 8 reps at 10 kg", "8 reps 30 seconds"))
            assertFalse(parse(bad) is BeastCommandRouter.CommandPlan.LogWorkoutSet)
        val plan = parse("Log 8 reps at 10 kg") as BeastCommandRouter.CommandPlan.LogWorkoutSet
        val logger = BeastCentralLoggingService(context, repo)
        suspend fun log() = logger.logCurrentActiveSet(plan.weightKg, plan.reps, expectedSetId = row.id, strengthCommand = true)
        assertFalse(log().success)
        repo.dao.updateSet(row.copy(trackingType = "WEIGHTED_STRENGTH"))
        assertTrue(log().success)
        repo.duplicateWorkoutSet(row)
        assertFalse(log().success)
    }

    @Test fun phaseTimeExcludesUncheckedAndUntimedMovements() {
        val key = engine.createMovementKey(1, "PRIME", "a")
        val timers = mapOf(key to timer.copy(timerKey = key, elapsedBeforePauseMs = 19000))
        assertEquals(19, engine.measuredPhaseSeconds(1, "PRIME", setOf("a", "b"), timers))
        assertEquals(0, engine.measuredPhaseSeconds(1, "PRIME", setOf("b"), timers))
    }

    @Test fun backupRemapsPausedTimerToNewDraft() = draft { repo, row ->
        repo.dao.upsertExerciseTimerState(timer.copy(elapsedBeforePauseMs = 19000,
            isRunning = true, startedAtMs = 1000))
        val json = BackupExportManager.exportFullBackupJson(repo.dao)
        val db = database()
        try {
            val dao = db.dao()
            dao.insertSession(repo.dao.getSessionsOnce().single().copy(startedAtMs = 2000))
            dao.insertSet(row)
            BackupExportManager.restoreBackupJson(dao, json, db)
            val recovered = dao.getExerciseTimerStateByKey(engine.createKey(2, 2))!!
            assertFalse(recovered.isRunning)
            assertNull(recovered.startedAtMs)
            assertEquals(19, engine.computeSnapshot(recovered).elapsedSec)
            assertNull(dao.getExerciseTimerStateByKey(timer.timerKey))
        } finally { db.close() }
    }

    @Test fun backupPreservesMissingZeroActualAndConfirmation() = draft { repo, row ->
        repo.dao.updateSet(row.copy(durationSec = 42, isCompleted = true))
        repo.dao.insertSet(hold.copy(setNumber = 2, durationSec = 0))
        repo.dao.insertSet(hold.copy(setNumber = 3))
        repo.dao.insertSet(hold.copy(setNumber = 4, durationSec = 25, isCompleted = true))
        val json = JSONObject(BackupExportManager.exportFullBackupJson(repo.dao))
        val sets = json.getJSONArray("workoutSets")
        for (i in 0 until sets.length()) {
            val obj = sets.getJSONObject(i)
            if (obj.getInt("setNumber") == 4) obj.remove("isCompleted")
        }
        val target = database()
        try {
            BackupExportManager.restoreBackupJson(target.dao(), json.toString(), target)
            val rows = target.dao().getAllSetsOnce().sortedBy { it.setNumber }
            assertEquals(listOf(42, 0, null, 25), rows.map { it.durationSec })
            assertEquals(listOf(true, false, false, false), rows.map { it.isCompleted })
            assertTrue(rows.all { it.targetDurationSec == 60 })
        } finally { target.close() }
    }
}
