package com.example.data.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.data.db.BeastDao
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.CardioSessionEntity
import com.example.data.db.SleepLogEntity
import com.example.data.db.StepLogEntity
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * Optional, read-only, permission-gated Android Health Connect integration.
 * Strictly optional: manual entry always works independently on every Android API 24+ device.
 * Never duplicates records or overwrites higher manual entries.
 */
object BeastHealthConnectManager {

    enum class AvailabilityStatus(val label: String) {
        AVAILABLE("Available"),
        UPDATE_REQUIRED("Health Connect Update Required"),
        UNAVAILABLE("Unavailable on this device / OS")
    }

    data class SyncSummary(
        val success: Boolean,
        val message: String,
        val stepsUpdated: Int = 0,
        val sleepImported: Int = 0,
        val weightsImported: Int = 0,
        val exercisesImported: Int = 0,
        val detectedOrigins: Set<String> = emptySet(),
        val cultRecordsDetected: Boolean = false
    )

    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    )

    fun checkAvailability(context: Context): AvailabilityStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return AvailabilityStatus.UNAVAILABLE
        }
        return runCatching {
            when (HealthConnectClient.getSdkStatus(context)) {
                HealthConnectClient.SDK_AVAILABLE -> AvailabilityStatus.AVAILABLE
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> AvailabilityStatus.UPDATE_REQUIRED
                else -> AvailabilityStatus.UNAVAILABLE
            }
        }.getOrDefault(AvailabilityStatus.UNAVAILABLE)
    }

    suspend fun hasAllReadPermissions(context: Context): Boolean {
        if (checkAvailability(context) != AvailabilityStatus.AVAILABLE) return false
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(readPermissions)
        }.getOrDefault(false)
    }

    /**
     * Reads last 7 days of Steps (aggregated to prevent double-counting), Sleep, Weight,
     * and Exercise sessions from Health Connect, captures real `metadata.dataOrigin.packageName`
     * (never mislabeling generic Health Connect records as Cult.fit), and merges non-duplicate entries.
     */
    suspend fun syncLast7Days(context: Context, dao: BeastDao): SyncSummary {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return SyncSummary(false, "Health Connect requires Android 8.0 (API 26)+. Manual logging works normally.")
        }
        if (checkAvailability(context) != AvailabilityStatus.AVAILABLE) {
            return SyncSummary(false, "Health Connect is not installed/available on this device. Manual logging remains active.")
        }

        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.any { it in readPermissions }) {
                return SyncSummary(false, "Grant Health Connect read permission first to sync.")
            }

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val start7Days = today.minusDays(6).atStartOfDay(zone).toInstant()
            val nowInstant = Instant.now()

            var stepsUpdated = 0
            var sleepImported = 0
            var weightsImported = 0
            var exercisesImported = 0
            val detectedOrigins = linkedSetOf<String>()

            // 1. Steps (daily aggregated to prevent multi-source double counting + origin inspection)
            if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
                val existingSteps = dao.getStepLogsOnce().associateBy { it.localDate }
                val stepOriginByDate = mutableMapOf<String, MutableSet<String>>()
                runCatching {
                    val rawSteps = client.readRecords(
                        ReadRecordsRequest(
                            StepsRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(start7Days, nowInstant)
                        )
                    )
                    rawSteps.records.forEach { rec ->
                        val pkg = rec.metadata.dataOrigin.packageName
                        if (pkg.isNotBlank()) {
                            detectedOrigins.add(pkg)
                            val iso = rec.endTime.atZone(zone).toLocalDate().toString()
                            stepOriginByDate.getOrPut(iso) { linkedSetOf() }.add(pkg)
                        }
                    }
                }
                for (offset in 0L..6L) {
                    val d = today.minusDays(offset)
                    val dayStart = d.atStartOfDay(zone).toInstant()
                    val dayEnd = if (offset == 0L) nowInstant else d.plusDays(1).atStartOfDay(zone).toInstant()
                    val agg = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = TimeRangeFilter.between(dayStart, dayEnd)
                        )
                    )
                    val hcSteps = (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                    val iso = d.toString()
                    val existing = existingSteps[iso]
                    if (hcSteps > 0 && (existing == null || hcSteps > existing.steps)) {
                        val originLabel = stepOriginByDate[iso]?.joinToString(", ") {
                            com.example.core.CultCommandEngine.formatHealthConnectOriginLabel(it)
                        }?.ifBlank { "Health Connect" } ?: "Health Connect"
                        dao.upsertStepLog(
                            StepLogEntity(
                                localDate = iso,
                                steps = hcSteps,
                                notes = existing?.notes?.ifBlank { "Health Connect ($originLabel)" } ?: "Health Connect ($originLabel)"
                            )
                        )
                        stepsUpdated++
                    }
                }
            }

            // 2. Sleep sessions (duplicate-safe by date + rounded duration, tagged with true origin)
            if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                val existingSleep = dao.getSleepLogsOnce().map { "${it.localDate}_${BeastCalculations.round1(it.durationHours)}" }.toMutableSet()
                val resp = client.readRecords(
                    ReadRecordsRequest(
                        SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(start7Days, nowInstant)
                    )
                )
                val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
                resp.records.forEach { rec ->
                    val originPkg = rec.metadata.dataOrigin.packageName
                    if (originPkg.isNotBlank()) detectedOrigins.add(originPkg)
                    val hours = BeastCalculations.round1((rec.endTime.toEpochMilli() - rec.startTime.toEpochMilli()) / 3_600_000.0)
                    if (hours >= 1.0) {
                        val iso = rec.endTime.atZone(zone).toLocalDate().toString()
                        val sig = "${iso}_$hours"
                        if (sig !in existingSleep) {
                            val originLabel = com.example.core.CultCommandEngine.formatHealthConnectOriginLabel(originPkg)
                            dao.insertSleepLog(
                                SleepLogEntity(
                                    localDate = iso,
                                    bedTime = timeFmt.format(Date(rec.startTime.toEpochMilli())),
                                    wakeTime = timeFmt.format(Date(rec.endTime.toEpochMilli())),
                                    durationHours = hours,
                                    qualityRating = if (hours >= 7.5) 4 else 3,
                                    notes = "Health Connect ($originLabel)"
                                )
                            )
                            existingSleep.add(sig)
                            sleepImported++
                        }
                    }
                }
            }

            // 3. Body Weight (duplicate-safe by date + rounded kg, tagged with true origin)
            if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
                val existingWeights = dao.getMeasurementsOnce().mapNotNull { m ->
                    m.weightKg?.let { "${m.localDate}_${BeastCalculations.round1(it)}" }
                }.toMutableSet()
                val resp = client.readRecords(
                    ReadRecordsRequest(
                        WeightRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(start7Days, nowInstant)
                    )
                )
                resp.records.forEach { rec ->
                    val originPkg = rec.metadata.dataOrigin.packageName
                    if (originPkg.isNotBlank()) detectedOrigins.add(originPkg)
                    val kg = BeastCalculations.round1(rec.weight.inKilograms)
                    val iso = rec.time.atZone(zone).toLocalDate().toString()
                    val sig = "${iso}_$kg"
                    if (kg > 20.0 && sig !in existingWeights) {
                        val originLabel = com.example.core.CultCommandEngine.formatHealthConnectOriginLabel(originPkg)
                        dao.insertMeasurement(
                            BodyMeasurementEntity(
                                localDate = iso,
                                weightKg = kg,
                                notes = "Health Connect ($originLabel)"
                            )
                        )
                        existingWeights.add(sig)
                        weightsImported++
                    }
                }
            }

            // 4. Exercise / Cardio sessions (duplicate-safe against BOTH CardioSession & completed WorkoutSession)
            if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
                val existingCardio = dao.getCardioSessionsOnce().map { "${it.localDate}_${it.durationMin}" }.toMutableSet()
                val existingWorkoutDates = dao.getSessionsOnce()
                    .filter { it.isCompleted }
                    .map {
                        val durMin = (((it.finishedAtMs ?: it.startedAtMs) - it.startedAtMs) / 60_000L).toInt().coerceAtLeast(1)
                        it.localDate to durMin
                    }
                val resp = client.readRecords(
                    ReadRecordsRequest(
                        ExerciseSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(start7Days, nowInstant)
                    )
                )
                resp.records.forEach { rec ->
                    val originPkg = rec.metadata.dataOrigin.packageName
                    if (originPkg.isNotBlank()) detectedOrigins.add(originPkg)
                    val mins = ((rec.endTime.toEpochMilli() - rec.startTime.toEpochMilli()) / 60_000L).toInt()
                    if (mins >= 5) {
                        val iso = rec.startTime.atZone(zone).toLocalDate().toString()
                        val sig = "${iso}_$mins"
                        val overlapsLoggedWorkout = existingWorkoutDates.any { (wDate, wMin) ->
                            wDate == iso && kotlin.math.abs(wMin - mins) <= 15
                        }
                        if (sig !in existingCardio && !overlapsLoggedWorkout) {
                            val originLabel = com.example.core.CultCommandEngine.formatHealthConnectOriginLabel(originPkg)
                            dao.insertCardioSession(
                                CardioSessionEntity(
                                    localDate = iso,
                                    activityType = rec.title?.takeIf { it.isNotBlank() } ?: "Health Connect Exercise",
                                    durationMin = mins,
                                    intensity = "Moderate",
                                    notes = "Health Connect ($originLabel · ${DateUtils.shortDate(iso)})"
                                )
                            )
                            existingCardio.add(sig)
                            exercisesImported++
                        }
                    }
                }
            }

            val cultDetected = com.example.core.CultCommandEngine.CULT_PACKAGE_ID in detectedOrigins
            val originsCsv = detectedOrigins.joinToString(",")
            val curSettings = dao.getSettingsOnce()
            if (curSettings != null) {
                dao.saveLocalSettings(
                    curSettings.copy(
                        lastHealthConnectSyncMs = System.currentTimeMillis(),
                        lastHealthConnectOriginsCsv = originsCsv,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            val total = stepsUpdated + sleepImported + weightsImported + exercisesImported
            val originSummary = if (detectedOrigins.isEmpty()) {
                "No source packages reported records in last 7 days."
            } else {
                val cultNote = if (cultDetected) "Cult.fit records detected." else "No Cult.fit (fit.cure.android) records found."
                "Sources: ${detectedOrigins.joinToString(", ")}. $cultNote"
            }
            SyncSummary(
                success = true,
                message = if (total > 0) {
                    "Synced $stepsUpdated steps, $sleepImported sleep, $weightsImported weights, $exercisesImported exercises. $originSummary"
                } else {
                    "Health Connect up to date. $originSummary"
                },
                stepsUpdated = stepsUpdated,
                sleepImported = sleepImported,
                weightsImported = weightsImported,
                exercisesImported = exercisesImported,
                detectedOrigins = detectedOrigins,
                cultRecordsDetected = cultDetected
            )
        }.getOrElse { err ->
            SyncSummary(false, "Health Connect sync error: ${err.localizedMessage ?: "Permission or provider error"}")
        }
    }
}
