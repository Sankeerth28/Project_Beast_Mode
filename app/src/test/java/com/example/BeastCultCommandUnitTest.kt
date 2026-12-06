package com.example

import com.example.core.CultCommandEngine
import com.example.data.db.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeastCultCommandUnitTest {

    @Test
    fun `membership date calculations honor freeze and extension days and renewal reminders`() {
        val membership = CultMembershipEntity(
            membershipType = "Cultpass Elite",
            activationDate = "2026-01-01",
            expiryDate = "2026-12-31",
            purchasePriceInr = 18000.0,
            freezeDaysTotal = 10,
            extensionDaysTotal = 5,
            plannedWeeklyVisits = 5,
            preferredGymName = "Cult Koramangala"
        )
        // Base expiry 2026-12-31 + 15 freeze/extension days = 2027-01-15
        val visits = (1..20).map { idx ->
            GymAttendanceEntity(
                id = idx.toLong(),
                localDate = "2026-02-${(idx.coerceAtMost(28)).toString().padStart(2, '0')}",
                checkInTime = "06:15",
                durationMin = 55,
                gymLocation = "Cult Koramangala"
            )
        }

        val activeMetrics = CultCommandEngine.computeMembershipMetrics(membership, visits, todayIso = "2026-06-01")
        assertTrue(activeMetrics.isConfigured)
        assertEquals(CultCommandEngine.MembershipStatus.ACTIVE, activeMetrics.status)
        assertEquals("2027-01-15", activeMetrics.effectiveExpiryDate)
        assertEquals(20, activeMetrics.membershipPeriodVisits)
        assertNotNull(activeMetrics.actualCostPerVisitInr)
        assertEquals(900.0, activeMetrics.actualCostPerVisitInr!!, 0.5)
        assertTrue(activeMetrics.monthlyEquivalentCostInr > 1300.0)
        assertTrue(activeMetrics.renewalMonthlySavingsNeededInr > 0.0)

        // Expiring soon (7 days left) -> triggers 7-day reminder milestone
        val expiringMetrics = CultCommandEngine.computeMembershipMetrics(membership, visits, todayIso = "2027-01-08")
        assertEquals(CultCommandEngine.MembershipStatus.EXPIRING_SOON, expiringMetrics.status)
        assertEquals(7, expiringMetrics.remainingDays)
        assertEquals(7, expiringMetrics.triggeredReminderMilestone)

        // Expired 5 days after effective expiry
        val expiredMetrics = CultCommandEngine.computeMembershipMetrics(membership, visits, todayIso = "2027-01-20")
        assertEquals(CultCommandEngine.MembershipStatus.EXPIRED, expiredMetrics.status)
        assertEquals(-5, expiredMetrics.remainingDays)

        // Unconfigured membership never fabricates prices or cost per visit
        val unconfigured = CultCommandEngine.computeMembershipMetrics(null, emptyList(), todayIso = "2026-06-01")
        assertFalse(unconfigured.isConfigured)
        assertEquals(CultCommandEngine.MembershipStatus.NOT_CONFIGURED, unconfigured.status)
        assertNull(unconfigured.actualCostPerVisitInr)
    }

    @Test
    fun `duplicate attendance guard blocks overlapping or linked-session duplicates while allowing separate same-day visits`() {
        val existing = listOf(
            GymAttendanceEntity(
                id = 1L,
                localDate = "2026-12-05",
                checkInTime = "06:00",
                durationMin = 60,
                gymLocation = "Cult HSR",
                linkedSessionId = 42L
            )
        )

        // Exact same linked workout session -> BLOCKED
        assertTrue(
            CultCommandEngine.isDuplicateAttendance(
                existing,
                GymAttendanceEntity(localDate = "2026-12-05", checkInTime = "18:00", linkedSessionId = 42L)
            )
        )

        // Within 45 min of existing check-in -> BLOCKED
        assertTrue(
            CultCommandEngine.isDuplicateAttendance(
                existing,
                GymAttendanceEntity(localDate = "2026-12-05", checkInTime = "06:30", gymLocation = "Cult HSR")
            )
        )

        // Legitimate separate evening mobility visit (> 45 min apart) -> ALLOWED
        assertFalse(
            CultCommandEngine.isDuplicateAttendance(
                existing,
                GymAttendanceEntity(localDate = "2026-12-05", checkInTime = "18:30", visitType = "MOBILITY", gymLocation = "Cult HSR")
            )
        )

        // Next day same time -> ALLOWED
        assertFalse(
            CultCommandEngine.isDuplicateAttendance(
                existing,
                GymAttendanceEntity(localDate = "2026-12-06", checkInTime = "06:00", gymLocation = "Cult HSR")
            )
        )
    }

    @Test
    fun `attendance analytics builds weekly monthly 52-week heatmap and rest-protected streak`() {
        val attendance = listOf(
            GymAttendanceEntity(id = 1, localDate = "2026-12-01", checkInTime = "06:00", durationMin = 60, gymLocation = "Cult HSR"),
            GymAttendanceEntity(id = 2, localDate = "2026-12-02", checkInTime = "06:00", durationMin = 50, gymLocation = "Cult HSR"),
            GymAttendanceEntity(id = 3, localDate = "2026-12-04", checkInTime = "06:00", durationMin = 55, gymLocation = "Cult Indiranagar"),
            GymAttendanceEntity(id = 4, localDate = "2026-12-05", checkInTime = "06:00", durationMin = 65, gymLocation = "Cult HSR")
        )
        // Dec 3 was a planned/medical rest day -> streak stays intact across Dec 1..5!
        val recoveryLogs = listOf(
            RecoveryLogEntity(
                localDate = "2026-12-03",
                energyRating = 4,
                sorenessRating = 2,
                stressRating = 2,
                isPlannedOrMedicalRest = true
            )
        )

        val analytics = CultCommandEngine.computeAttendanceAnalytics(
            attendance = attendance,
            recoveryLogs = recoveryLogs,
            plannedWeeklyVisits = 5,
            todayIso = "2026-12-05"
        )
        assertEquals(4, analytics.totalVisits)
        assertEquals(230, analytics.totalGymMinutes)
        assertEquals("Cult HSR", analytics.mostVisitedGym)
        assertEquals(4, analytics.currentStreakDays)
        assertEquals(10, analytics.nextMilestoneVisits)
        assertEquals(6, analytics.visitsToNextMilestone)
        assertEquals(364, analytics.annualHeatmap.size)
        assertTrue(analytics.weeklySeries.isNotEmpty())
        assertTrue(analytics.monthlySeries.isNotEmpty())
    }

    @Test
    fun `cult class recovery conflict engine warns on leg day overlap and late night high intensity`() {
        val templates = listOf(
            WorkoutTemplateEntity(id = "t_wed", programId = "greek_god_5day", dayOfWeek = 3, title = "Wednesday — Legs & Abs", subtitle = "Quads & Hams", exercisesJson = "[]"),
            WorkoutTemplateEntity(id = "t_thu", programId = "greek_god_5day", dayOfWeek = 4, title = "Thursday — Optional Cardio & Mobility", subtitle = "Recovery", isOptionalCardio = true, exercisesJson = "[]")
        )

        // 2026-12-02 is a Wednesday (Legs) -> Boxing creates CONFLICT
        val legBoxing = CultClassPlanEntity(localDate = "2026-12-02", startTime = "18:00", activityType = "Boxing", className = "Cult Boxing")
        val legAssess = CultCommandEngine.assessClassRecovery(legBoxing, templates, "greek_god_5day")
        assertTrue(legAssess.hasConflict)
        assertEquals("CONFLICT", legAssess.severity)

        // Late-night Conditioning at 21:00 -> CONFLICT with 10 PM sleep
        val lateCond = CultClassPlanEntity(localDate = "2026-12-03", startTime = "21:00", activityType = "Conditioning", className = "HRX Burn")
        val lateAssess = CultCommandEngine.assessClassRecovery(lateCond, templates, "greek_god_5day")
        assertTrue(lateAssess.hasConflict)
        assertEquals("CONFLICT", lateAssess.severity)

        // Thursday morning Yoga -> OPTIMAL recovery slot
        val thuYoga = CultClassPlanEntity(localDate = "2026-12-03", startTime = "07:00", activityType = "Yoga", className = "Vinyasa Flow")
        val yogaAssess = CultCommandEngine.assessClassRecovery(thuYoga, templates, "greek_god_5day")
        assertFalse(yogaAssess.hasConflict)
        assertEquals("OPTIMAL", yogaAssess.severity)
    }

    @Test
    fun `on-device OCR booking screenshot parser extracts structured fields and flags missing fields cleanly`() {
        val rawCultScreenshot = """
            Booking Confirmed
            Cult Boxing Blast
            14 Dec 2026
            07:30 AM • 50 min
            Cult Koramangala Centre
            Trainer: Arjun Rao
        """.trimIndent()

        val parsed = CultCommandEngine.parseBookingScreenshotText(rawCultScreenshot, fallbackDate = "2026-12-05")
        assertEquals("Boxing", parsed.activityType)
        assertEquals("2026-12-14", parsed.localDate)
        assertEquals("07:30", parsed.startTime)
        assertEquals(50, parsed.durationMin)
        assertTrue(parsed.gymLocation.contains("Koramangala", ignoreCase = true))
        assertTrue(parsed.instructor.contains("Arjun", ignoreCase = true))
        assertTrue(parsed.extractedFieldCount >= 4)

        // Empty / noisy screenshot returns graceful warning without crashing
        val emptyParsed = CultCommandEngine.parseBookingScreenshotText("   ", fallbackDate = "2026-12-05")
        assertEquals("2026-12-05", emptyParsed.localDate)
        assertTrue(emptyParsed.warnings.isNotEmpty())
    }

    @Test
    fun `equipment profile substitution suggests muscle-preserving alternatives for missing or busy equipment`() {
        assertEquals(18, CultCommandEngine.EQUIPMENT_CATALOG.size)
        val hackSquat = ExerciseEntity(
            id = "hack_squat", name = "Hack Squat", primaryMuscle = "Quads", secondaryMuscles = "Glutes",
            equipment = "Hack Squat", loadType = "MACHINE", isCompound = true, defaultRestSec = 120,
            techniqueCues = "", commonMistakes = "", safetyNotes = "", alternatives = ""
        )
        val legPress = ExerciseEntity(
            id = "leg_press", name = "Leg Press", primaryMuscle = "Quads", secondaryMuscles = "Glutes",
            equipment = "Leg Press", loadType = "MACHINE", isCompound = true, defaultRestSec = 120,
            techniqueCues = "", commonMistakes = "", safetyNotes = "", alternatives = ""
        )
        val gobletSquat = ExerciseEntity(
            id = "db_goblet_squat", name = "Dumbbell Goblet Squat", primaryMuscle = "Quads", secondaryMuscles = "Glutes",
            equipment = "Dumbbells", loadType = "DUMBBELL_PER_HAND", isCompound = true, defaultRestSec = 90,
            techniqueCues = "", commonMistakes = "", safetyNotes = "", alternatives = ""
        )

        val profile = GymEquipmentProfileEntity(
            gymName = "Cult HSR",
            isPreferred = true,
            equipmentCsv = "dumbbells,leg_press,cable_machines", // hack_squat missing!
            busyEquipmentCsv = "leg_press" // leg_press busy!
        )

        val sub = CultCommandEngine.findEquipmentSubstitution(
            exercise = hackSquat,
            profile = profile,
            allExercises = listOf(hackSquat, legPress, gobletSquat)
        )
        assertNotNull(sub)
        assertTrue(sub!!.missingOrBusyEquipment.any { it.contains("Hack Squat", ignoreCase = true) })
        // Leg Press is busy, so Dumbbell Goblet Squat should be recommended!
        assertEquals(1, sub.suggestedAlternatives.size)
        assertEquals("db_goblet_squat", sub.suggestedAlternatives.first().id)
    }

    @Test
    fun `all 13 gym achievements and Health Connect data origin labels behave honestly`() {
        val visits = (1..12).flatMap { month ->
            (1..12).map { day ->
                GymAttendanceEntity(
                    localDate = "2026-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}",
                    checkInTime = "06:00",
                    durationMin = 50,
                    gymLocation = "Cult HSR"
                )
            }
        } // 144 visits across 12 months (12 per month)
        val profiles = listOf(GymEquipmentProfileEntity(gymName = "Cult HSR", equipmentCsv = "dumbbells,barbells"))
        val sets = (1..8).map { i ->
            WorkoutSetEntity(
                sessionId = 1, exerciseId = "ex_$i", exerciseName = "Ex $i", primaryMuscle = "Back",
                loadType = "MACHINE", exerciseOrder = i, setNumber = 1, weightKg = 40.0, reps = 10, isCompleted = true
            )
        }
        val prs = (1..5).map { i ->
            PersonalRecordEntity(
                exerciseId = "ex_$i", exerciseName = "Ex $i", loadType = "MACHINE",
                recordType = "ESTIMATED_1RM", value = 66.7, weightKg = 50.0, reps = 10,
                localDate = "2026-12-05", sessionId = 1L
            )
        }
        val comebacks = listOf(ComebackEventEntity(triggeredDate = "2026-11-01", missedDays = 4, completedDate = "2026-11-02"))

        val keys = CultCommandEngine.evaluateGymAchievementKeys(visits, profiles, sets, prs, comebacks)
        assertTrue("ach_first_gym_visit" in keys)
        assertTrue("ach_gym_10" in keys)
        assertTrue("ach_gym_25" in keys)
        assertTrue("ach_gym_50" in keys)
        assertTrue("ach_gym_100" in keys)
        assertFalse("ach_gym_250" in keys)
        assertTrue("ach_first_month_consistency" in keys)
        assertTrue("ach_six_month_commitment" in keys)
        assertTrue("ach_one_year_commitment" in keys)
        assertTrue("ach_comeback" in keys)
        assertTrue("ach_equipment_mastery" in keys)
        assertTrue("ach_strength_progression" in keys)

        // Health Connect origin honesty
        assertEquals("Cult.fit (fit.cure.android)", CultCommandEngine.formatHealthConnectOriginLabel("fit.cure.android"))
        assertEquals("Samsung Health (com.sec.android.app.shealth)", CultCommandEngine.formatHealthConnectOriginLabel("com.sec.android.app.shealth"))
        assertFalse(CultCommandEngine.formatHealthConnectOriginLabel("com.sec.android.app.shealth").contains("Cult"))
    }
}
