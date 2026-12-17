package com.example

import com.example.data.db.ExerciseEntity
import com.example.data.db.PersonalRecordEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.data.db.XpTransactionEntity
import com.example.ui.screens.ExerciseCategoryFilter
import com.example.ui.screens.ExerciseLibraryFilter
import com.example.ui.screens.TrainPresenters
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.three_d.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AscensionPhase3UnitTest {

    @Test
    fun assetManifest_mapsInclineDbPressOnlyAndReturnsNullForUnmapped() {
        assertTrue(Exercise3DAssetManifest.hasAsset("incline_db_press"))
        val spec = Exercise3DAssetManifest.specFor("incline_db_press")
        assertNotNull(spec)
        assertEquals("models/incline_dumbbell_press.glb", spec!!.assetPath)
        assertTrue(spec.animationClips.contains("incline_press_cycle"))
        assertTrue(spec.primaryMuscleMaterials.contains("mat_muscle_primary_upper_chest"))
        assertFalse(spec.techniqueValidated)

        assertTrue(Exercise3DAssetManifest.hasAsset("flat_machine_chest_press"))
        assertTrue(Exercise3DAssetManifest.hasAsset("push_up"))
        assertTrue(Exercise3DAssetManifest.hasAsset("goblet_squat"))
        assertFalse(Exercise3DAssetManifest.hasAsset("unknown_exercise"))
        assertNull(Exercise3DAssetManifest.specFor("unknown_exercise"))
    }

    @Test
    fun bundledGlbAsset_existsAndHasValidGltf2BinaryHeaderAndAnimation() {
        val candidates = listOf(
            File("src/main/assets/models/incline_dumbbell_press.glb"),
            File("app/src/main/assets/models/incline_dumbbell_press.glb")
        )
        val file = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected incline_dumbbell_press.glb in app/src/main/assets/models/", file)
        val bytes = file!!.readBytes()
        assertEquals(181964, bytes.size)

        val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
        val magic = header.int
        val version = header.int
        val totalLen = header.int
        val jsonChunkLen = header.int
        val jsonChunkType = header.int

        assertEquals(0x46546C67, magic) // "glTF"
        assertEquals(2, version)
        assertEquals(bytes.size, totalLen)
        assertEquals(0x4E4F534A, jsonChunkType) // "JSON"

        val jsonText = String(bytes, 20, jsonChunkLen, Charsets.UTF_8)
        assertTrue(jsonText.contains("incline_press_cycle"))
        assertTrue(jsonText.contains("mat_muscle_primary_upper_chest"))
        assertTrue(jsonText.contains("mat_muscle_secondary_front_delts"))
        assertTrue(jsonText.contains("mat_muscle_secondary_triceps"))
    }

    @Test
    fun boundedLruCache_evictsEldestAndRespectsMaxBudget() {
        val cache = BoundedByteArrayLruCache(maxBytes = 100)
        cache.put("a", ByteArray(40))
        cache.put("b", ByteArray(40))
        assertEquals(80, cache.totalBytes())
        assertNotNull(cache.get("a"))
        cache.put("c", ByteArray(40))
        assertNull("Expected LRU entry 'b' to be evicted", cache.get("b"))
        assertNotNull(cache.get("a"))
        assertNotNull(cache.get("c"))
        assertEquals(80, cache.totalBytes())

        cache.put("huge", ByteArray(200))
        assertNull(cache.get("huge"))
        assertEquals(2, cache.entryCount())

        cache.clear()
        assertEquals(0, cache.entryCount())
        assertEquals(0, cache.totalBytes())
    }

    @Test
    fun viewerStateResolver_handlesAllQualityAndDeviceStates() {
        val missing = resolveInitialViewerState("unknown_exercise", AscensionGraphicsQuality.ULTRA, true)
        assertTrue(missing is ViewerRenderState.MissingAsset)

        val perf = resolveInitialViewerState("incline_db_press", AscensionGraphicsQuality.PERFORMANCE, true)
        assertTrue(perf is ViewerRenderState.PerformanceStaticMode)

        val unsupported = resolveInitialViewerState("incline_db_press", AscensionGraphicsQuality.BALANCED, false, "No GLES 3")
        assertTrue(unsupported is ViewerRenderState.UnsupportedDevice)
        assertEquals("No GLES 3", (unsupported as ViewerRenderState.UnsupportedDevice).reason)

        val loading = resolveInitialViewerState("incline_db_press", AscensionGraphicsQuality.BALANCED, true)
        assertTrue(loading is ViewerRenderState.Loading)

        assertTrue(frameIntervalNanosForTier(AscensionGraphicsQuality.ULTRA) < frameIntervalNanosForTier(AscensionGraphicsQuality.BALANCED))
    }

    @Test
    fun orbitCamera_clampsPitchAndDistanceAndComputesSpherePosition() {
        val initial = OrbitCameraState()
        val dragged = initial.withDelta(deltaYawDeg = 45f, deltaPitchDeg = 200f, zoomFactor = 10f)
        assertEquals(68f, dragged.pitchDeg, 0.001f)
        assertTrue(dragged.distance in 1.55f..4.2f)
        assertNull(dragged.activePreset)

        val front = dragged.withPreset(CameraPreset.FRONT)
        assertEquals(CameraPreset.FRONT, front.activePreset)
        val eye = computeOrbitCameraPosition(front)
        assertEquals(0.0, eye.x, 0.001)
        assertTrue(eye.y > 0.0)
        assertTrue(eye.z > 2.0)
    }

    @Test
    fun libraryFilter_filtersByQueryMuscleEquipmentAndCategory() {
        val catalog = listOf(
            ExerciseEntity(
                id = "incline_db_press",
                name = "Incline Dumbbell Press",
                primaryMuscle = "Upper Chest",
                secondaryMuscles = "Front Delts, Triceps",
                equipment = "Dumbbells & Bench",
                loadType = "DUMBBELL_PER_HAND",
                isCompound = true,
                defaultRestSec = 150,
                techniqueCues = "",
                commonMistakes = "",
                safetyNotes = "",
                alternatives = ""
            ),
            ExerciseEntity(
                id = "cable_chest_fly",
                name = "Cable Chest Fly",
                primaryMuscle = "Chest",
                secondaryMuscles = "Front Delts",
                equipment = "Cable Crossover",
                loadType = "MACHINE",
                isCompound = false,
                defaultRestSec = 75,
                techniqueCues = "",
                commonMistakes = "",
                safetyNotes = "",
                alternatives = ""
            ),
            ExerciseEntity(
                id = "db_lateral_raise",
                name = "Dumbbell Lateral Raise",
                primaryMuscle = "Lateral Delts",
                secondaryMuscles = "Upper Traps",
                equipment = "Dumbbells",
                loadType = "DUMBBELL_PER_HAND",
                isCompound = false,
                defaultRestSec = 75,
                techniqueCues = "",
                commonMistakes = "",
                safetyNotes = "",
                alternatives = ""
            )
        )

        val onlyCompound = TrainPresenters.filterExercises(
            catalog,
            ExerciseLibraryFilter(category = ExerciseCategoryFilter.COMPOUND)
        )
        assertEquals(listOf("incline_db_press"), onlyCompound.map { it.id })

        val onlyDumbbellIsolation = TrainPresenters.filterExercises(
            catalog,
            ExerciseLibraryFilter(
                equipmentGroup = "Dumbbells",
                category = ExerciseCategoryFilter.ISOLATION
            )
        )
        assertEquals(listOf("db_lateral_raise"), onlyDumbbellIsolation.map { it.id })

        val byQuery = TrainPresenters.filterExercises(catalog, ExerciseLibraryFilter(query = "fly"))
        assertEquals(listOf("cable_chest_fly"), byQuery.map { it.id })
    }

    @Test
    fun weeklyDirectMuscleSets_countsPrimaryCompletedWorkingSetsOnly() {
        val sessions = listOf(
            WorkoutSessionEntity(id = 1L, localDate = "2026-05-05", templateId = "t1", templateTitle = "Upper A", mode = "BEAST", startedAtMs = 1000L, isCompleted = true, isDraft = false),
            WorkoutSessionEntity(id = 2L, localDate = "2026-04-01", templateId = "t1", templateTitle = "Upper A", mode = "BEAST", startedAtMs = 1000L, isCompleted = true, isDraft = false),
            WorkoutSessionEntity(id = 3L, localDate = "2026-05-06", templateId = "t1", templateTitle = "Upper A", mode = "BEAST", startedAtMs = 1000L, isCompleted = false, isDraft = true)
        )
        val sets = listOf(
            WorkoutSetEntity(id = 1, sessionId = 1L, exerciseId = "incline_db_press", exerciseName = "Incline DB Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 1, reps = 10, isWarmup = false, isCompleted = true),
            WorkoutSetEntity(id = 2, sessionId = 1L, exerciseId = "incline_db_press", exerciseName = "Incline DB Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 2, reps = 10, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(id = 3, sessionId = 1L, exerciseId = "incline_db_press", exerciseName = "Incline DB Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 3, reps = 10, isWarmup = false, isCompleted = false),
            WorkoutSetEntity(id = 4, sessionId = 2L, exerciseId = "incline_db_press", exerciseName = "Incline DB Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 1, reps = 10, isWarmup = false, isCompleted = true),
            WorkoutSetEntity(id = 5, sessionId = 3L, exerciseId = "incline_db_press", exerciseName = "Incline DB Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 1, reps = 10, isWarmup = false, isCompleted = true)
        )

        val result = TrainPresenters.computeDirectWeeklyMuscleSets(
            sessions = sessions,
            allSets = sets,
            weekStartIso = "2026-05-01",
            weekEndIso = "2026-05-07"
        )
        val upperChest = result.first { it.muscle == "Upper Chest" }
        val triceps = result.first { it.muscle == "Triceps" }
        assertEquals(1, upperChest.directWorkingSets)
        assertEquals("Secondary muscle must NOT be double-counted", 0, triceps.directWorkingSets)
    }

    @Test
    fun timersAndCompletionPreview_computeTimestampAccurateStatsAndDuplicateSafeXp() {
        val session = WorkoutSessionEntity(
            id = 10L,
            localDate = "2026-05-07",
            templateId = "t1",
            templateTitle = "Upper A",
            mode = "BEAST",
            startedAtMs = 1_000_000L,
            totalPausedMs = 60_000L,
            pausedAtMs = 1_660_000L,
            restTimerEndAtMs = 1_750_000L,
            restTimerDurationSec = 120
        )
        assertEquals(600L, TrainPresenters.computeLiveElapsedSeconds(session, 1_700_000L))
        assertEquals("10:00", TrainPresenters.formatDurationClock(600L))
        assertEquals(50, TrainPresenters.computeRestRemainingSeconds(session, 1_700_000L))

        val sets = listOf(
            WorkoutSetEntity(
                id = 1,
                sessionId = 10L,
                exerciseId = "incline_db_press",
                exerciseName = "Incline Dumbbell Press",
                primaryMuscle = "Upper Chest",
                loadType = "DUMBBELL_PER_HAND",
                exerciseOrder = 0,
                setNumber = 1,
                weightKg = 24.0,
                reps = 10,
                rir = 2,
                isWarmup = false,
                isCompleted = true
            )
        )
        val oldPr = listOf(
            PersonalRecordEntity(
                exerciseId = "incline_db_press",
                exerciseName = "Incline Dumbbell Press",
                loadType = "DUMBBELL_PER_HAND",
                recordType = "ESTIMATED_1RM",
                value = 25.0,
                weightKg = 20.0,
                reps = 8,
                localDate = "2026-05-01",
                sessionId = 1L
            )
        )

        val previewFresh = TrainPresenters.buildSessionCompletionPreview(
            session = session,
            sessionSets = sets,
            existingPrs = oldPr,
            existingXpTransactions = emptyList(),
            nowMs = 1_700_000L
        )
        assertEquals(1, previewFresh.completedWorkingSets)
        assertEquals(1, previewFresh.estimatedNewPrCount)
        assertEquals(50 + 30, previewFresh.totalExpectedXp)

        val previewAlreadyClaimed = TrainPresenters.buildSessionCompletionPreview(
            session = session,
            sessionSets = sets,
            existingPrs = oldPr,
            existingXpTransactions = listOf(
                XpTransactionEntity(
                    eventKey = "xp_workout_2026-05-07",
                    localDate = "2026-05-07",
                    category = "Workout",
                    xpAmount = 50,
                    description = "Completed workout"
                )
            ),
            nowMs = 1_700_000L
        )
        assertTrue(previewAlreadyClaimed.alreadyAwardedTodayWorkoutXp)
        assertEquals(30, previewAlreadyClaimed.totalExpectedXp)
    }
}
