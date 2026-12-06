package com.example.core

import com.example.data.db.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure, deterministic, 100% offline companion engine for PROJECT BEAST MODE — CULT COMMAND CENTRE.
 *
 * Official Integration Policy:
 * - Cult.fit (Curefit Healthcare Pvt. Ltd.) does NOT provide a public developer API, OAuth server,
 *   membership API, attendance API, booking API, or Health Connect sync toggle.
 * - The ONLY officially supported Cult.fit Android integration is launching the official consumer
 *   package (`fit.cure.android`) via Android PackageManager Intent with Play Store / web fallback.
 * - All membership records, attendance logs, class plans, equipment profiles, ROI analytics, and
 *   trainer notes are explicitly labeled as local companion data owned by the user.
 */
object CultCommandEngine {

    const val CULT_PACKAGE_ID = "fit.cure.android"
    const val CULT_PLAY_STORE_MARKET_URI = "market://details?id=fit.cure.android"
    const val CULT_PLAY_STORE_WEB_URL = "https://play.google.com/store/apps/details?id=fit.cure.android"
    const val CULT_WEB_URL = "https://www.cult.fit"

    const val SOURCE_OFFICIAL_LAUNCH = "Officially Connected (App Launch)"
    const val SOURCE_HEALTH_CONNECT = "Health Connect Imported"
    const val SOURCE_MANUAL = "Manually Entered"
    const val SOURCE_LOCAL_CALC = "Locally Calculated"
    const val SOURCE_LOCAL_ATTENDANCE = "Beast Mode Local"

    val CLASS_ACTIVITY_TYPES = listOf(
        "Strength",
        "Boxing",
        "Yoga",
        "Dance Fitness",
        "Conditioning",
        "Mobility",
        "Other"
    )

    val VISIT_TYPES = listOf(
        "STRENGTH" to "Strength Lifting",
        "GROUP_CLASS" to "Cult Group Class",
        "CARDIO" to "Cardio / Incline Walk",
        "MOBILITY" to "Mobility / Yoga",
        "MIXED" to "Strength + Cardio"
    )

    val BOOKING_STATUSES = listOf(
        "PLANNED_LOCAL" to "Planned Locally",
        "BOOKED_EXTERNALLY" to "Booked in Cult.fit",
        "WAITLISTED" to "Waitlisted in Cult.fit",
        "CANCELLED" to "Cancelled"
    )

    val ATTENDANCE_STATUSES = listOf(
        "UPCOMING" to "Upcoming",
        "ATTENDED" to "Attended",
        "MISSED" to "Missed",
        "REST_SWAPPED" to "Swapped for Rest"
    )

    data class EquipmentCatalogItem(
        val key: String,
        val label: String,
        val category: String
    )

    /** Complete 18-item Cult Gym Equipment Catalog required by specification. */
    val EQUIPMENT_CATALOG: List<EquipmentCatalogItem> = listOf(
        EquipmentCatalogItem("dumbbells", "Dumbbells", "Free Weights"),
        EquipmentCatalogItem("barbells", "Barbells", "Free Weights"),
        EquipmentCatalogItem("squat_racks", "Squat Racks", "Free Weights"),
        EquipmentCatalogItem("smith_machines", "Smith Machines", "Machines"),
        EquipmentCatalogItem("cable_machines", "Cable Machines", "Cables"),
        EquipmentCatalogItem("lat_pulldown", "Lat Pulldown Machine", "Back"),
        EquipmentCatalogItem("chest_press", "Chest Press Machine", "Chest"),
        EquipmentCatalogItem("incline_benches", "Incline Benches", "Benches"),
        EquipmentCatalogItem("pec_deck", "Pec Deck", "Chest"),
        EquipmentCatalogItem("reverse_pec_deck", "Reverse Pec Deck", "Delts & Back"),
        EquipmentCatalogItem("leg_press", "Leg Press", "Legs"),
        EquipmentCatalogItem("hack_squat", "Hack Squat", "Legs"),
        EquipmentCatalogItem("leg_extension", "Leg Extension", "Legs"),
        EquipmentCatalogItem("leg_curl", "Leg Curl", "Legs"),
        EquipmentCatalogItem("calf_raise", "Calf Raise Machine", "Legs"),
        EquipmentCatalogItem("assisted_pullup", "Assisted Pull-Up Machine", "Back"),
        EquipmentCatalogItem("treadmills", "Treadmills", "Cardio"),
        EquipmentCatalogItem("stationary_bicycles", "Stationary Bicycles", "Cardio")
    )

    fun defaultFullEquipmentCsv(): String = EQUIPMENT_CATALOG.joinToString(",") { it.key }

    enum class MembershipStatus(val label: String) {
        NOT_CONFIGURED("Not Configured"),
        UPCOMING("Starts Soon"),
        ACTIVE("Active"),
        EXPIRING_SOON("Expiring Soon"),
        EXPIRED("Expired")
    }

    data class MembershipMetrics(
        val status: MembershipStatus,
        val isConfigured: Boolean,
        val startDate: String,
        val baseExpiryDate: String,
        val effectiveExpiryDate: String,
        val totalDurationDays: Int,
        val elapsedDays: Int,
        val remainingDays: Int,
        val triggeredReminderMilestone: Int?,
        val nextReminderMilestone: Int?,
        val monthlyEquivalentCostInr: Double,
        val membershipPeriodVisits: Int,
        val plannedTotalVisits: Int,
        val plannedVisitsSoFar: Int,
        val attendanceVsPlanPct: Int,
        val actualCostPerVisitInr: Double?,
        val projectedCostPerVisitInr: Double?,
        val renewalTargetInr: Double,
        val renewalMonthlySavingsNeededInr: Double,
        val balancedGuidance: String
    )

    data class WeeklyVisitPoint(val weekStartIso: String, val label: String, val visits: Int)
    data class MonthlyVisitPoint(val monthKey: String, val label: String, val visits: Int)
    data class HeatmapCell(val localDate: String, val visits: Int, val isRestProtected: Boolean)

    data class AttendanceAnalytics(
        val totalVisits: Int,
        val weeklyVisits: Int,
        val monthlyVisits: Int,
        val averageWeeklyVisits: Double,
        val longestStreakWeeks: Int,
        val currentStreakDays: Int,
        val longestStreakDays: Int,
        val totalGymMinutes: Int,
        val totalGymHours: Double,
        val mostVisitedGym: String,
        val nextMilestoneVisits: Int,
        val visitsToNextMilestone: Int,
        val weeklySeries: List<WeeklyVisitPoint>,
        val monthlySeries: List<MonthlyVisitPoint>,
        val annualHeatmap: List<HeatmapCell>,
        val consistencyPct30d: Int
    )

    data class ClassRecoveryAssessment(
        val hasConflict: Boolean,
        val severity: String, // OPTIMAL, CAUTION, CONFLICT
        val headline: String,
        val detail: String
    )

    data class ParsedBookingOcr(
        val className: String,
        val activityType: String,
        val localDate: String,
        val startTime: String,
        val gymLocation: String,
        val instructor: String,
        val durationMin: Int,
        val extractedFieldCount: Int,
        val warnings: List<String>,
        val rawText: String
    )

    data class EquipmentSubstitution(
        val originalExercise: ExerciseEntity,
        val missingOrBusyEquipment: List<String>,
        val suggestedAlternatives: List<ExerciseEntity>,
        val reason: String
    )

    /** Signed difference in calendar days (end - start). Positive when end > start. */
    fun signedDaysBetween(startIso: String, endIso: String): Int? {
        val s = DateUtils.parseIso(startIso) ?: return null
        val e = DateUtils.parseIso(endIso) ?: return null
        return ((e.time - s.time) / (1000L * 60 * 60 * 24)).toInt()
    }

    /** Parses comma-separated reminder days like "60,30,15,7,1". */
    fun parseReminderDays(csv: String): List<Int> =
        csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .distinct()
            .sortedDescending()

    /**
     * Computes accurate Cult membership status, effective expiry (applying freeze + extension days),
     * remaining days, renewal alerts, ROI, cost per visit, and renewal savings planner.
     */
    fun computeMembershipMetrics(
        membership: CultMembershipEntity?,
        attendance: List<GymAttendanceEntity>,
        todayIso: String = DateUtils.todayIso()
    ): MembershipMetrics {
        if (membership == null || (membership.membershipType.isBlank() && membership.expiryDate.isBlank() && membership.purchasePriceInr <= 0.0)) {
            return MembershipMetrics(
                status = MembershipStatus.NOT_CONFIGURED,
                isConfigured = false,
                startDate = "",
                baseExpiryDate = "",
                effectiveExpiryDate = "",
                totalDurationDays = 0,
                elapsedDays = 0,
                remainingDays = 0,
                triggeredReminderMilestone = null,
                nextReminderMilestone = null,
                monthlyEquivalentCostInr = 0.0,
                membershipPeriodVisits = attendance.size,
                plannedTotalVisits = 0,
                plannedVisitsSoFar = 0,
                attendanceVsPlanPct = 0,
                actualCostPerVisitInr = null,
                projectedCostPerVisitInr = null,
                renewalTargetInr = 0.0,
                renewalMonthlySavingsNeededInr = 0.0,
                balancedGuidance = "Enter your actual Cult membership details manually to track expiry, reminders, and value."
            )
        }

        val startDate = when {
            membership.activationDate.isNotBlank() -> membership.activationDate
            membership.purchaseDate.isNotBlank() -> membership.purchaseDate
            else -> todayIso
        }
        val baseExpiry = membership.expiryDate
        val extraDays = membership.freezeDaysTotal.coerceAtLeast(0) + membership.extensionDaysTotal.coerceAtLeast(0)
        val effectiveExpiry = if (baseExpiry.isNotBlank()) {
            DateUtils.addDays(baseExpiry, extraDays)
        } else ""

        val totalDays = if (effectiveExpiry.isNotBlank()) {
            (signedDaysBetween(startDate, effectiveExpiry) ?: 0).coerceAtLeast(1)
        } else 0

        val remainingDays = if (effectiveExpiry.isNotBlank()) {
            signedDaysBetween(todayIso, effectiveExpiry) ?: 0
        } else 0

        val elapsedRaw = signedDaysBetween(startDate, todayIso) ?: 0
        val elapsedDays = elapsedRaw.coerceIn(0, max(totalDays, 0))

        val status = when {
            effectiveExpiry.isBlank() -> MembershipStatus.ACTIVE
            elapsedRaw < 0 -> MembershipStatus.UPCOMING
            remainingDays < 0 -> MembershipStatus.EXPIRED
            remainingDays <= 30 -> MembershipStatus.EXPIRING_SOON
            else -> MembershipStatus.ACTIVE
        }

        val reminderDays = parseReminderDays(membership.renewalRemindersCsv)
        val triggeredMilestone = if (remainingDays in 0..365 && effectiveExpiry.isNotBlank()) {
            reminderDays.filter { remainingDays <= it }.minOrNull()
        } else null
        val nextMilestone = if (remainingDays > 0 && effectiveExpiry.isNotBlank()) {
            reminderDays.filter { it < remainingDays }.maxOrNull()
        } else null

        val periodVisits = attendance.count { a ->
            val afterStart = startDate.isBlank() || a.localDate >= startDate
            val beforeEnd = effectiveExpiry.isBlank() || a.localDate <= effectiveExpiry
            afterStart && beforeEnd
        }

        val weeklyPlan = membership.plannedWeeklyVisits.coerceIn(1, 7)
        val plannedTotalVisits = if (totalDays > 0) {
            ((totalDays / 7.0) * weeklyPlan).roundToInt().coerceAtLeast(1)
        } else weeklyPlan * 4

        val plannedSoFar = if (elapsedDays > 0) {
            ((elapsedDays / 7.0) * weeklyPlan).roundToInt().coerceAtLeast(1)
        } else 0

        val vsPlanPct = if (plannedSoFar > 0) {
            ((periodVisits.toDouble() / plannedSoFar) * 100.0).roundToInt().coerceIn(0, 150)
        } else if (periodVisits > 0) 100 else 0

        val price = membership.purchasePriceInr.coerceAtLeast(0.0)
        val monthsInPlan = if (totalDays > 0) (totalDays / 30.4375).coerceAtLeast(1.0) else 1.0
        val monthlyEq = if (price > 0.0) price / monthsInPlan else 0.0
        val actualCostPerVisit = if (price > 0.0 && periodVisits > 0) price / periodVisits else null

        // Projected total visits: blend observed pace (once >= 14 days elapsed) with planned pace, capped safely
        val projectedTotalVisits = when {
            totalDays <= 0 -> max(periodVisits, plannedTotalVisits)
            remainingDays <= 0 -> max(periodVisits, 1)
            elapsedDays >= 14 && periodVisits > 0 -> {
                val pacePerDay = periodVisits.toDouble() / elapsedDays.toDouble()
                val remainingProjected = (pacePerDay * remainingDays).roundToInt()
                max(periodVisits + remainingProjected, periodVisits)
            }
            else -> max(plannedTotalVisits, periodVisits)
        }
        val projectedCostPerVisit = if (price > 0.0 && projectedTotalVisits > 0) {
            price / projectedTotalVisits.toDouble()
        } else null

        val renewalTarget = when {
            membership.renewalEstimateInr > 0.0 -> membership.renewalEstimateInr
            price > 0.0 -> price
            else -> 0.0
        }
        val monthsRemaining = if (remainingDays > 0) (remainingDays / 30.4375).coerceAtLeast(1.0) else 1.0
        val monthlyRenewalSavings = if (renewalTarget > 0.0) ceil(renewalTarget / monthsRemaining) else 0.0

        val guidance = when {
            status == MembershipStatus.EXPIRED ->
                "Membership expired. Review your renewal budget before committing to a new plan."
            vsPlanPct >= 90 ->
                "Strong sustainable rhythm! Keep honoring your planned rest days — recovery builds muscle, not extra junk visits."
            vsPlanPct in 65..89 ->
                "Solid consistency. Stick to your planned $weeklyPlan sessions/week; never overtrain just to lower cost per visit."
            periodVisits == 0 ->
                "Log your real local gym sessions as you train. Quality consistency beats chasing visit counts."
            else ->
                "Focus on steady 3–5 planned sessions/week with full sleep and recovery rather than rushing extra visits."
        }

        return MembershipMetrics(
            status = status,
            isConfigured = true,
            startDate = startDate,
            baseExpiryDate = baseExpiry,
            effectiveExpiryDate = effectiveExpiry,
            totalDurationDays = totalDays,
            elapsedDays = elapsedDays,
            remainingDays = remainingDays,
            triggeredReminderMilestone = triggeredMilestone,
            nextReminderMilestone = nextMilestone,
            monthlyEquivalentCostInr = monthlyEq,
            membershipPeriodVisits = periodVisits,
            plannedTotalVisits = plannedTotalVisits,
            plannedVisitsSoFar = plannedSoFar,
            attendanceVsPlanPct = vsPlanPct,
            actualCostPerVisitInr = actualCostPerVisit,
            projectedCostPerVisitInr = projectedCostPerVisit,
            renewalTargetInr = renewalTarget,
            renewalMonthlySavingsNeededInr = monthlyRenewalSavings,
            balancedGuidance = guidance
        )
    }

    /**
     * Prevents duplicate attendance records when a workout finishes and the user also logs manually,
     * while explicitly allowing legitimate separate visits on the same day (e.g., 06:00 lifting + 18:30 mobility).
     */
    fun isDuplicateAttendance(
        existing: List<GymAttendanceEntity>,
        candidate: GymAttendanceEntity
    ): Boolean {
        if (candidate.linkedSessionId != null) {
            if (existing.any { it.id != candidate.id && it.linkedSessionId == candidate.linkedSessionId }) {
                return true
            }
        }
        val candMin = parseTimeToMinutes(candidate.checkInTime)
        return existing.any { item ->
            if (item.id == candidate.id) return@any false
            if (item.localDate != candidate.localDate) return@any false
            val itemMin = parseTimeToMinutes(item.checkInTime)
            if (candMin != null && itemMin != null) {
                abs(candMin - itemMin) <= 45
            } else {
                // If timestamps missing, block identical visitType on same date
                item.visitType == candidate.visitType && item.gymLocation.equals(candidate.gymLocation, ignoreCase = true)
            }
        }
    }

    fun parseTimeToMinutes(hhmm: String): Int? {
        val trimmed = hhmm.trim().uppercase(Locale.US)
        val match = Regex("^(\\d{1,2}):(\\d{2})(?:\\s*(AM|PM))?$").find(trimmed) ?: return null
        var h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val ampm = match.groupValues[3]
        if (ampm == "PM" && h < 12) h += 12
        if (ampm == "AM" && h == 12) h = 0
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun computeDurationMinutes(checkIn: String, checkOut: String): Int {
        val start = parseTimeToMinutes(checkIn) ?: return 0
        val end = parseTimeToMinutes(checkOut) ?: return 0
        return if (end >= start) (end - start) else 0
    }

    fun formatCurrentTime24h(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = DateUtils.timeZone()
        }.format(java.util.Date(nowMs))

    /**
     * Computes real attendance analytics: weekly/monthly charts, 52-week annual heatmap,
     * rest-protected consistency streak, total gym hours, top gym, and next milestone.
     */
    fun computeAttendanceAnalytics(
        attendance: List<GymAttendanceEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        plannedWeeklyVisits: Int = 5,
        todayIso: String = DateUtils.todayIso()
    ): AttendanceAnalytics {
        val total = attendance.size
        val weekStart = DateUtils.weekStartMondayIso(todayIso)
        val monthPrefix = DateUtils.monthKey(todayIso)

        val weeklyVisits = attendance.count { it.localDate >= weekStart && it.localDate <= todayIso }
        val monthlyVisits = attendance.count { it.localDate.startsWith(monthPrefix) }

        val totalMinutes = attendance.sumOf { it.durationMin.coerceAtLeast(0) }
        val totalHours = totalMinutes / 60.0

        val mostVisitedGym = attendance
            .map { it.gymLocation.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: "Not recorded yet"

        // Average weekly visits over actual span since first recorded visit (or last 4 weeks min 1)
        val earliestDate = attendance.minOfOrNull { it.localDate }
        val weeksTracked = if (earliestDate != null) {
            val days = DateUtils.daysBetweenInclusive(earliestDate, todayIso)
            (days / 7.0).coerceAtLeast(1.0)
        } else 1.0
        val avgWeekly = if (total > 0) total / weeksTracked else 0.0

        // Weekly chart: last 8 weeks (Mon-Sun)
        val currentMonday = DateUtils.weekStartMondayIso(todayIso)
        val weeklySeries = (7 downTo 0).map { weeksBack ->
            val mon = DateUtils.addDays(currentMonday, -weeksBack * 7)
            val sun = DateUtils.addDays(mon, 6)
            val count = attendance.count { it.localDate in mon..sun }
            WeeklyVisitPoint(mon, DateUtils.shortDate(mon), count)
        }

        // Monthly chart: last 6 calendar months
        val todayDate = DateUtils.parseIso(todayIso) ?: java.util.Date()
        val cal = Calendar.getInstance(DateUtils.timeZone()).apply { time = todayDate }
        val monthKeys = (5 downTo 0).map { monthsBack ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -monthsBack) }
            val key = String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
            val label = SimpleDateFormat("MMM", Locale.US).apply { timeZone = DateUtils.timeZone() }.format(c.time)
            key to label
        }
        val monthlySeries = monthKeys.map { (mk, label) ->
            MonthlyVisitPoint(mk, label, attendance.count { it.localDate.startsWith(mk) })
        }

        // Rest-day protected consistency streak (planned rest / Sunday / Thursday mobility / medical rest never breaks streak)
        val visitCountByDate = attendance.groupingBy { it.localDate }.eachCount()
        val protectedRestDates = recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()

        fun isDayProtectedOrAttended(iso: String): Boolean {
            if ((visitCountByDate[iso] ?: 0) > 0) return true
            if (iso in protectedRestDates) return true
            val dow = DateUtils.dayOfWeekMon1Sun7(iso)
            // Sunday (7) is planned rest; Thursday (4) is optional cardio/rest in 5-day Greek God blueprint
            return dow == 7 || (plannedWeeklyVisits <= 5 && dow == 4)
        }

        // Current streak (counting consecutive attended/protected days ending today or yesterday, only counting attended days in streak value or protected sequence)
        var currentStreak = 0
        var hasVisitInCurrent = false
        for (offset in 0..365) {
            val d = DateUtils.addDays(todayIso, -offset)
            val visited = (visitCountByDate[d] ?: 0) > 0
            if (visited) {
                currentStreak++
                hasVisitInCurrent = true
            } else if (offset == 0) {
                // Today not logged yet doesn't break yesterday's streak
                continue
            } else if (isDayProtectedOrAttended(d)) {
                // Protected rest day preserves streak without inflating visit count
                continue
            } else {
                break
            }
        }
        if (!hasVisitInCurrent) currentStreak = 0

        // Longest streak across last 365 days (visited days bridged across protected rest days)
        var longestStreak = 0
        var running = 0
        val last364 = DateUtils.lastNDates(364, todayIso)
        for (d in last364) {
            val visited = (visitCountByDate[d] ?: 0) > 0
            if (visited) {
                running++
                if (running > longestStreak) longestStreak = running
            } else if (isDayProtectedOrAttended(d)) {
                // bridge without breaking
            } else {
                running = 0
            }
        }

        // Longest streak in consecutive active weeks (>= 3 visits or >= plannedWeeklyVisits - 1)
        val weekThreshold = max(2, plannedWeeklyVisits - 2)
        var longestWeeks = 0
        var curWeeks = 0
        for (weeksBack in 51 downTo 0) {
            val mon = DateUtils.addDays(currentMonday, -weeksBack * 7)
            val sun = DateUtils.addDays(mon, 6)
            val c = attendance.count { it.localDate in mon..sun }
            if (c >= weekThreshold) {
                curWeeks++
                if (curWeeks > longestWeeks) longestWeeks = curWeeks
            } else {
                curWeeks = 0
            }
        }

        val annualHeatmap = last364.map { d ->
            HeatmapCell(
                localDate = d,
                visits = visitCountByDate[d] ?: 0,
                isRestProtected = d in protectedRestDates || DateUtils.dayOfWeekMon1Sun7(d) == 7
            )
        }

        val last30Visits = attendance.count { it.localDate >= DateUtils.addDays(todayIso, -29) && it.localDate <= todayIso }
        val expected30 = ((30.0 / 7.0) * plannedWeeklyVisits.coerceIn(1, 7)).roundToInt().coerceAtLeast(1)
        val consistency30 = ((last30Visits.toDouble() / expected30) * 100.0).roundToInt().coerceIn(0, 100)

        val milestones = listOf(1, 10, 25, 50, 100, 250, 500, 1000)
        val nextMilestone = milestones.firstOrNull { it > total } ?: (total + 100)

        return AttendanceAnalytics(
            totalVisits = total,
            weeklyVisits = weeklyVisits,
            monthlyVisits = monthlyVisits,
            averageWeeklyVisits = avgWeekly,
            longestStreakWeeks = longestWeeks,
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalGymMinutes = totalMinutes,
            totalGymHours = totalHours,
            mostVisitedGym = mostVisitedGym,
            nextMilestoneVisits = nextMilestone,
            visitsToNextMilestone = (nextMilestone - total).coerceAtLeast(0),
            weeklySeries = weeklySeries,
            monthlySeries = monthlySeries,
            annualHeatmap = annualHeatmap,
            consistencyPct30d = consistency30
        )
    }

    /**
     * Checks a planned Cult group class against the user's Greek God 5-day lifting split
     * so cardio/boxing/conditioning never silently sabotages leg day or sleep recovery.
     */
    fun assessClassRecovery(
        plan: CultClassPlanEntity,
        templates: List<WorkoutTemplateEntity>,
        activeProgramId: String
    ): ClassRecoveryAssessment {
        val dow = DateUtils.dayOfWeekMon1Sun7(plan.localDate)
        val dayTemplate = templates.firstOrNull { it.programId == activeProgramId && it.dayOfWeek == dow }
        val isHighImpact = plan.activityType in setOf("Boxing", "Conditioning", "Strength")
        val isRecoveryFriendly = plan.activityType in setOf("Yoga", "Mobility")
        val startMin = parseTimeToMinutes(plan.startTime)

        if (isRecoveryFriendly && (dayTemplate?.isOptionalCardio == true || dayTemplate?.isRestDay == true || dow == 4 || dow == 7)) {
            return ClassRecoveryAssessment(
                hasConflict = false,
                severity = "OPTIMAL",
                headline = "Recovery-Aligned Slot",
                detail = "${plan.activityType} pairs cleanly with ${dayTemplate?.title ?: DateUtils.dayName(dow)} and supports joint mobility."
            )
        }

        if (startMin != null && startMin >= 20 * 60 + 30 && isHighImpact) {
            return ClassRecoveryAssessment(
                hasConflict = true,
                severity = "CONFLICT",
                headline = "Late Evening Sleep Conflict",
                detail = "High-intensity ${plan.activityType} after 8:30 PM may delay your 10:00 PM lights-out and hurt tomorrow's 6:00 AM lift."
            )
        }

        if (dayTemplate != null && !dayTemplate.isRestDay && !dayTemplate.isOptionalCardio) {
            val isLegDay = dayTemplate.title.contains("Leg", ignoreCase = true) ||
                dayTemplate.title.contains("Lower", ignoreCase = true)
            if (isLegDay && isHighImpact) {
                return ClassRecoveryAssessment(
                    hasConflict = true,
                    severity = "CONFLICT",
                    headline = "Heavy Lower-Body Volume Overlap",
                    detail = "${dayTemplate.title} already taxes quads, hamstrings & CNS. Consider moving ${plan.activityType} to Thursday or swapping to Mobility/Yoga."
                )
            }
            if (plan.activityType == "Strength") {
                return ClassRecoveryAssessment(
                    hasConflict = true,
                    severity = "CAUTION",
                    headline = "Double Strength Volume Warning",
                    detail = "You already have ${dayTemplate.title} scheduled. Reduce accessory sets or replace one session to avoid junk volume."
                )
            }
            if (isHighImpact) {
                return ClassRecoveryAssessment(
                    hasConflict = true,
                    severity = "CAUTION",
                    headline = "Double-Session Fatigue Check",
                    detail = "Stacking ${plan.activityType} with ${dayTemplate.title}: fuel with +30g carbs, extra 500ml water, and watch next-day soreness."
                )
            }
        }

        return ClassRecoveryAssessment(
            hasConflict = false,
            severity = "OPTIMAL",
            headline = "Clean Fit With Blueprint",
            detail = "Compatible with ${dayTemplate?.title ?: DateUtils.dayName(dow)}. Prioritize protein and hydration after class."
        )
    }

    /**
     * Pure deterministic parser for text extracted on-device via ML Kit from a Cult.fit booking screenshot.
     * Always surfaces warnings when fields are ambiguous/missing so the user confirms before saving.
     */
    fun parseBookingScreenshotText(
        rawText: String,
        fallbackDate: String = DateUtils.todayIso()
    ): ParsedBookingOcr {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val joined = lines.joinToString("\n")
        val lower = joined.lowercase(Locale.US)
        val warnings = mutableListOf<String>()
        var foundCount = 0

        // 1. Detect activity type & class name
        val activityKeywords = listOf(
            "Boxing" to listOf("boxing", "boxfit", "kickboxing"),
            "Yoga" to listOf("yoga", "hatha", "vinyasa", "pranayama", "stretch"),
            "Dance Fitness" to listOf("dance", "zumba", "bollywood", "salsa"),
            "Conditioning" to listOf("hrx", "burn", "s&c", "conditioning", "hiit", "metcon", "athletic"),
            "Mobility" to listOf("mobility", "recovery", "foam", "pilates"),
            "Strength" to listOf("strength", "evolve", "weight", "lift", "barbell", "gym", "cult gym")
        )
        val detectedActivity = activityKeywords.firstOrNull { (_, keys) ->
            keys.any { k -> lower.contains(k) }
        }?.first ?: "Other"

        val classLine = lines.firstOrNull { line ->
            val l = line.lowercase(Locale.US)
            l.length in 3..60 &&
                !l.startsWith("booking") &&
                !l.startsWith("confirmed") &&
                !l.contains("cult.fit") &&
                activityKeywords.flatMap { it.second }.any { k -> l.contains(k) }
        } ?: lines.firstOrNull { it.length in 4..45 && !it.all { ch -> ch.isDigit() || ch == ':' || ch == '-' } }
            ?: ""

        if (classLine.isNotBlank()) foundCount++ else warnings.add("Class name could not be reliably detected — please enter it.")

        // 2. Detect date (ISO, DD/MM/YYYY, or DD MMM / MMM DD)
        var detectedDate = ""
        Regex("(\\d{4}-\\d{2}-\\d{2})").find(joined)?.let {
            if (DateUtils.parseIso(it.groupValues[1]) != null) detectedDate = it.groupValues[1]
        }
        if (detectedDate.isBlank()) {
            Regex("(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})").find(joined)?.let { m ->
                val d = m.groupValues[1].padStart(2, '0')
                val mo = m.groupValues[2].padStart(2, '0')
                val y = m.groupValues[3]
                val iso = "$y-$mo-$d"
                if (DateUtils.parseIso(iso) != null) detectedDate = iso
            }
        }
        if (detectedDate.isBlank()) {
            val monthMap = mapOf(
                "jan" to "01", "feb" to "02", "mar" to "03", "apr" to "04",
                "may" to "05", "jun" to "06", "jul" to "07", "aug" to "08",
                "sep" to "09", "oct" to "10", "nov" to "11", "dec" to "12"
            )
            val currentYear = fallbackDate.take(4)
            val dmy = Regex("(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:[ ,]+(\\d{4}))?", RegexOption.IGNORE_CASE)
                .find(joined)
            val mdy = Regex("(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:[ ,]+(\\d{4}))?", RegexOption.IGNORE_CASE)
                .find(joined)
            if (dmy != null) {
                val day = dmy.groupValues[1].padStart(2, '0')
                val mon = monthMap[dmy.groupValues[2].lowercase(Locale.US).take(3)] ?: "01"
                val yr = dmy.groupValues[3].ifBlank { currentYear }
                val iso = "$yr-$mon-$day"
                if (DateUtils.parseIso(iso) != null) detectedDate = iso
            } else if (mdy != null) {
                val mon = monthMap[mdy.groupValues[1].lowercase(Locale.US).take(3)] ?: "01"
                val day = mdy.groupValues[2].padStart(2, '0')
                val yr = mdy.groupValues[3].ifBlank { currentYear }
                val iso = "$yr-$mon-$day"
                if (DateUtils.parseIso(iso) != null) detectedDate = iso
            } else if (lower.contains("tomorrow")) {
                detectedDate = DateUtils.addDays(fallbackDate, 1)
            } else if (lower.contains("today")) {
                detectedDate = fallbackDate
            }
        }
        if (detectedDate.isNotBlank()) foundCount++ else {
            detectedDate = fallbackDate
            warnings.add("Date was not found in screenshot — defaulted to $fallbackDate; please verify.")
        }

        // 3. Detect start time
        var detectedTime = ""
        val timeAmPm = Regex("(\\d{1,2}):(\\d{2})\\s*(AM|PM)", RegexOption.IGNORE_CASE).find(joined)
        val time24 = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(joined)
        if (timeAmPm != null) {
            var hh = timeAmPm.groupValues[1].toIntOrNull() ?: 6
            val mm = timeAmPm.groupValues[2]
            val ampm = timeAmPm.groupValues[3].uppercase(Locale.US)
            if (ampm == "PM" && hh < 12) hh += 12
            if (ampm == "AM" && hh == 12) hh = 0
            detectedTime = String.format(Locale.US, "%02d:%s", hh, mm)
        } else if (time24 != null) {
            val hh = time24.groupValues[1].padStart(2, '0')
            val mm = time24.groupValues[2]
            detectedTime = "$hh:$mm"
        }
        if (detectedTime.isNotBlank()) foundCount++ else {
            detectedTime = "06:00"
            warnings.add("Start time was not detected — defaulted to 06:00; please confirm.")
        }

        // 4. Detect gym / center location (exclude the already-matched class title line)
        val locationLine = lines.firstOrNull { line ->
            if (line == classLine) return@firstOrNull false
            val l = line.lowercase(Locale.US)
            l.contains("cult ") || l.contains("center") || l.contains("centre") ||
                l.contains("gym") || l.contains("studio") || l.contains("koramangala") ||
                l.contains("indiranagar") || l.contains("hsr") || l.contains("whitefield") ||
                l.contains("bellandur") || l.contains("marathahalli") || l.contains("sector") ||
                l.startsWith("location:") || l.startsWith("at ")
        }?.replace(Regex("^(location|center|centre|venue|at)\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "")?.trim() ?: ""
        if (locationLine.isNotBlank()) foundCount++ else warnings.add("Gym/centre location not detected — select or enter manually.")

        // 5. Detect instructor / trainer
        val instructorLine = lines.firstOrNull { line ->
            val l = line.lowercase(Locale.US)
            l.contains("trainer") || l.contains("instructor") || l.contains("coach") || l.startsWith("by ") || l.startsWith("with ")
        }?.replace(Regex("^(trainer|instructor|coach|by|with)\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "")?.trim() ?: ""
        if (instructorLine.isNotBlank()) foundCount++

        // 6. Detect duration if present (e.g., 50 min / 60 mins)
        val durationMin = Regex("(\\d{2,3})\\s*(?:min|mins|minutes)", RegexOption.IGNORE_CASE)
            .find(joined)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(15, 180) ?: 50

        if (rawText.isBlank()) {
            warnings.clear()
            warnings.add("No readable text was detected in the screenshot. Please enter booking details manually.")
        }

        return ParsedBookingOcr(
            className = classLine.ifBlank { if (detectedActivity != "Other") "Cult $detectedActivity Class" else "" },
            activityType = detectedActivity,
            localDate = detectedDate,
            startTime = detectedTime,
            gymLocation = locationLine,
            instructor = instructorLine,
            durationMin = durationMin,
            extractedFieldCount = foundCount,
            warnings = warnings,
            rawText = rawText
        )
    }

    /** Maps an ExerciseEntity to the equipment keys from EQUIPMENT_CATALOG that it relies on. */
    fun requiredEquipmentKeys(exercise: ExerciseEntity): Set<String> {
        val text = "${exercise.id} ${exercise.name} ${exercise.equipment}".lowercase(Locale.US)
        val keys = mutableSetOf<String>()
        if (text.contains("dumbbell") || text.contains("_db_") || text.contains(" db ")) keys.add("dumbbells")
        if (text.contains("barbell") || text.contains("ez-bar") || text.contains("deadlift") || text.contains("hip thrust")) keys.add("barbells")
        if (text.contains("squat rack")) keys.add("squat_racks")
        if (text.contains("smith")) keys.add("smith_machines")
        if (text.contains("cable") || text.contains("pulley") || text.contains("rope")) keys.add("cable_machines")
        if (text.contains("lat pulldown") || text.contains("lat_pulldown")) keys.add("lat_pulldown")
        if (text.contains("chest press") || text.contains("chest_press") || text.contains("incline_machine_press")) keys.add("chest_press")
        if (text.contains("incline") && (text.contains("dumbbell") || text.contains("db") || text.contains("bench"))) keys.add("incline_benches")
        if (text.contains("reverse pec deck") || text.contains("reverse_pec_deck")) keys.add("reverse_pec_deck")
        else if (text.contains("pec deck") || text.contains("pec_deck")) keys.add("pec_deck")
        if (text.contains("leg press") || text.contains("leg_press")) keys.add("leg_press")
        if (text.contains("hack squat") || text.contains("hack_squat")) keys.add("hack_squat")
        if (text.contains("leg extension") || text.contains("leg_extension")) keys.add("leg_extension")
        if (text.contains("leg curl") || text.contains("leg_curl")) keys.add("leg_curl")
        if (text.contains("calf")) keys.add("calf_raise")
        if (text.contains("assisted pull") || text.contains("pull-up") || text.contains("pullup")) keys.add("assisted_pullup")
        if (text.contains("treadmill")) keys.add("treadmills")
        if (text.contains("bicycle") || text.contains("cycling") || text.contains("bike")) keys.add("stationary_bicycles")
        return keys
    }

    /**
     * Evaluates whether an exercise can be performed cleanly at the selected Cult gym profile,
     * and recommends muscle-preserving alternatives if required equipment is missing or busy.
     */
    fun findEquipmentSubstitution(
        exercise: ExerciseEntity,
        profile: GymEquipmentProfileEntity?,
        allExercises: List<ExerciseEntity>
    ): EquipmentSubstitution? {
        if (profile == null) return null
        val available = profile.equipmentCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val busy = profile.busyEquipmentCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (available.isEmpty() && busy.isEmpty()) return null

        val required = requiredEquipmentKeys(exercise)
        if (required.isEmpty()) return null

        val missing = if (available.isNotEmpty()) required.filter { it !in available } else emptyList()
        val occupied = required.filter { it in busy }
        val blockers = (missing + occupied).distinct()
        if (blockers.isEmpty()) return null

        val blockerLabels = blockers.map { key ->
            EQUIPMENT_CATALOG.firstOrNull { it.key == key }?.label ?: key
        }

        // Find alternatives targeting the same primary muscle whose required equipment IS available and NOT busy
        val usableKeys = if (available.isNotEmpty()) available - busy else EQUIPMENT_CATALOG.map { it.key }.toSet() - busy
        val primaryLower = exercise.primaryMuscle.lowercase(Locale.US)
        val alternatives = allExercises
            .filter { cand ->
                cand.id != exercise.id &&
                    (cand.primaryMuscle.lowercase(Locale.US) == primaryLower ||
                        cand.primaryMuscle.lowercase(Locale.US).contains(primaryLower.split(" ").first()))
            }
            .filter { cand ->
                val req = requiredEquipmentKeys(cand)
                req.isEmpty() || req.all { it in usableKeys }
            }
            .take(3)

        val reason = when {
            missing.isNotEmpty() && occupied.isNotEmpty() ->
                "Missing/busy at ${profile.gymName}: ${blockerLabels.joinToString(", ")}"
            missing.isNotEmpty() ->
                "Not listed at ${profile.gymName}: ${blockerLabels.joinToString(", ")}"
            else ->
                "Marked busy at ${profile.gymName}: ${blockerLabels.joinToString(", ")}"
        }

        return EquipmentSubstitution(
            originalExercise = exercise,
            missingOrBusyEquipment = blockerLabels,
            suggestedAlternatives = alternatives,
            reason = reason
        )
    }

    /** Evaluates all 13 Gym-Specific achievements from real recorded data. */
    fun evaluateGymAchievementKeys(
        attendance: List<GymAttendanceEntity>,
        equipmentProfiles: List<GymEquipmentProfileEntity>,
        workoutSets: List<WorkoutSetEntity>,
        prs: List<PersonalRecordEntity>,
        comebackEvents: List<ComebackEventEntity>
    ): Set<String> {
        val unlocked = mutableSetOf<String>()
        val totalVisits = attendance.size
        if (totalVisits >= 1) unlocked.add("ach_first_gym_visit")
        if (totalVisits >= 10) unlocked.add("ach_gym_10")
        if (totalVisits >= 25) unlocked.add("ach_gym_25")
        if (totalVisits >= 50) unlocked.add("ach_gym_50")
        if (totalVisits >= 100) unlocked.add("ach_gym_100")
        if (totalVisits >= 250) unlocked.add("ach_gym_250")
        if (totalVisits >= 500) unlocked.add("ach_gym_500")

        // First Month of Consistency: 12+ visits in any calendar month or rolling 30-day window
        val visitsByMonth = attendance.groupingBy { DateUtils.monthKey(it.localDate) }.eachCount()
        if (visitsByMonth.values.any { it >= 12 }) {
            unlocked.add("ach_first_month_consistency")
        }

        // Six-Month & One-Year Commitment: distinct calendar months with >= 4 visits
        val consistentMonths = visitsByMonth.count { it.value >= 4 }
        if (consistentMonths >= 6) unlocked.add("ach_six_month_commitment")
        if (consistentMonths >= 12) unlocked.add("ach_one_year_commitment")

        // The Comeback
        if (comebackEvents.any { it.completedDate.isNotBlank() }) {
            unlocked.add("ach_comeback")
        }

        // Equipment Mastery: at least 1 configured equipment profile + 8 distinct exercises logged
        val distinctExercises = workoutSets.filter { it.isCompleted }.map { it.exerciseId }.distinct().size
        if (equipmentProfiles.any { it.equipmentCsv.isNotBlank() } && distinctExercises >= 8) {
            unlocked.add("ach_equipment_mastery")
        }

        // Strength Progression: 5+ real PRs
        if (prs.size >= 5) {
            unlocked.add("ach_strength_progression")
        }

        return unlocked
    }

    /** Haversine distance in meters between two WGS-84 coordinates (for optional foreground gym arrival check). */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return r * c
    }

    /** Formats Health Connect package origin cleanly while never mislabeling non-Cult records as Cult.fit. */
    fun formatHealthConnectOriginLabel(packageName: String): String = when (packageName) {
        CULT_PACKAGE_ID -> "Cult.fit ($packageName)"
        "com.google.android.apps.fitness" -> "Google Fit ($packageName)"
        "com.sec.android.app.shealth" -> "Samsung Health ($packageName)"
        "com.fitbit.FitbitMobile" -> "Fitbit ($packageName)"
        "com.garmin.android.apps.connectmobile" -> "Garmin Connect ($packageName)"
        "com.xiaomi.hm.health", "com.mi.health" -> "Mi Fitness ($packageName)"
        "" -> "Unknown Health Connect Source"
        else -> packageName
    }
}
