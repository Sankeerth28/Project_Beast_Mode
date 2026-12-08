package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.cult.CultIntegrationsHelper
import com.example.data.db.CultMembershipEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.theme.LocalBeastColors
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CultTab(val label: String) {
    OVERVIEW("Overview"),
    MEMBERSHIP("Membership & ROI"),
    ATTENDANCE("Attendance"),
    CLASSES("Classes & OCR"),
    EQUIPMENT("Equipment & Trainers")
}

@Composable
fun CultCommandCentreScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(CultTab.OVERVIEW) }

    val today = DateUtils.todayIso()
    val metrics = remember(state.cultMembership, state.gymAttendance, today) {
        CultCommandEngine.computeMembershipMetrics(state.cultMembership, state.gymAttendance, today)
    }
    val analytics = remember(state.gymAttendance, state.recoveryLogs, state.cultMembership, today) {
        CultCommandEngine.computeAttendanceAnalytics(
            attendance = state.gymAttendance,
            recoveryLogs = state.recoveryLogs,
            plannedWeeklyVisits = state.cultMembership?.plannedWeeklyVisits ?: state.goals.weeklyLiftingDaysTarget,
            todayIso = today
        )
    }
    val cultInstalled = remember { CultIntegrationsHelper.isCultAppInstalled(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CultTab.entries) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("cult_tab_${tab.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = beast.lime.copy(alpha = 0.2f),
                        selectedLabelColor = beast.lime
                    )
                )
            }
        }

        when (selectedTab) {
            CultTab.OVERVIEW -> CultOverviewTab(
                state = state,
                metrics = metrics,
                analytics = analytics,
                cultInstalled = cultInstalled,
                onOpenCult = {
                    val res = CultIntegrationsHelper.openCultAppOrFallback(context)
                    viewModel.notify(res.message)
                },
                onQuickCheckIn = {
                    viewModel.checkInLocalGym(
                        gymLocation = state.cultMembership?.preferredGymName.orEmpty(),
                        visitType = "STRENGTH"
                    )
                },
                onCheckOut = { entry -> viewModel.checkOutLocalGym(entry) },
                onSwitchTab = { selectedTab = it },
                onNavigate = onNavigate
            )
            CultTab.MEMBERSHIP -> CultMembershipRoiTab(
                state = state,
                metrics = metrics,
                onSaveMembership = { viewModel.saveCultMembership(it) },
                onSyncToFinance = { viewModel.syncCultMembershipToFinance() }
            )
            CultTab.ATTENDANCE -> CultAttendanceAnalyticsTab(
                state = state,
                metrics = metrics,
                analytics = analytics,
                viewModel = viewModel
            )
            CultTab.CLASSES -> CultClassesAndOcrTab(
                state = state,
                viewModel = viewModel,
                onOpenCult = {
                    val res = CultIntegrationsHelper.openCultAppOrFallback(context)
                    viewModel.notify(res.message)
                }
            )
            CultTab.EQUIPMENT -> CultEquipmentAndTrainersTab(
                state = state,
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun CultOverviewTab(
    state: BeastAppState,
    metrics: CultCommandEngine.MembershipMetrics,
    analytics: CultCommandEngine.AttendanceAnalytics,
    cultInstalled: Boolean,
    onOpenCult: () -> Unit,
    onQuickCheckIn: () -> Unit,
    onCheckOut: (com.example.data.db.GymAttendanceEntity) -> Unit,
    onSwitchTab: (CultTab) -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    val beast = LocalBeastColors.current
    val today = DateUtils.todayIso()
    val membership = state.cultMembership
    val dow = DateUtils.dayOfWeekMon1Sun7(today)
    val todayTemplate = state.templates.firstOrNull { it.programId == state.goals.activeProgramId && it.dayOfWeek == dow }
    val openVisitToday = state.gymAttendance.firstOrNull { it.localDate == today && it.checkOutTime.isBlank() }
    val upcomingClasses = state.cultClassPlans.filter { it.localDate >= today && it.attendanceStatus == "UPCOMING" }.take(3)
    val latestGymAchievement = state.achievements
        .filter { it.category == "Gym" && it.isUnlocked }
        .maxByOrNull { it.unlockedDate }
    val hideFinance = state.settings.privacyHideFinance

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "CULT COMMAND CENTRE",
                            style = MaterialTheme.typography.labelMedium,
                            color = beast.lime,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            membership?.membershipType?.ifBlank { "Configure Your Cult Membership" }
                                ?: "Configure Your Cult Membership",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    BeastBadge(
                        text = metrics.status.label.uppercase(),
                        color = when (metrics.status) {
                            CultCommandEngine.MembershipStatus.ACTIVE -> beast.lime
                            CultCommandEngine.MembershipStatus.EXPIRING_SOON -> beast.gold
                            CultCommandEngine.MembershipStatus.EXPIRED -> beast.warning
                            else -> beast.textMuted
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BeastBadge(
                        text = if (cultInstalled) "Cult.fit Installed" else "Cult.fit Not Detected",
                        color = if (cultInstalled) beast.lime else beast.gold
                    )
                    BeastBadge(text = "Local Companion Data", color = beast.gold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Cult.fit does not provide a public API for bookings, check-ins, or membership sync. Beast Mode launches the official Cult.fit app directly and tracks your private companion metrics locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenCult,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_cult_app_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Cult.fit", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(BeastRoute.GYM_PREP) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_gym_prep_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Backpack, contentDescription = null, modifier = Modifier.size(18.dp), tint = beast.gold)
                        Spacer(Modifier.width(6.dp))
                        Text("Gym Prep", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        item {
            BeastCard(onClick = { onSwitchTab(CultTab.MEMBERSHIP) }) {
                BeastSectionHeader(
                    title = "Membership & Value",
                    subtitle = if (metrics.isConfigured) {
                        membership?.preferredGymName?.ifBlank { "Preferred gym not set" } ?: "Preferred gym not set"
                    } else "Tap to enter your actual plan & price",
                    actionLabel = "Edit",
                    onAction = { onSwitchTab(CultTab.MEMBERSHIP) }
                )
                Spacer(Modifier.height(10.dp))
                if (!metrics.isConfigured) {
                    Text(
                        "No membership details saved yet. Beast Mode never assumes your membership type or price — tap Edit to enter your plan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CultKpiChip(
                            label = "Remaining",
                            value = if (metrics.remainingDays >= 0) "${metrics.remainingDays}d" else "Expired ${abs(metrics.remainingDays)}d",
                            accent = if (metrics.remainingDays <= 30) beast.gold else beast.lime,
                            modifier = Modifier.weight(1f)
                        )
                        CultKpiChip(
                            label = "Effective Expiry",
                            value = if (metrics.effectiveExpiryDate.isNotBlank()) DateUtils.shortDate(metrics.effectiveExpiryDate) else "--",
                            accent = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        CultKpiChip(
                            label = "Cost / Visit",
                            value = when {
                                hideFinance -> "Hidden"
                                metrics.actualCostPerVisitInr != null -> "₹${metrics.actualCostPerVisitInr.roundToInt()}"
                                else -> "--"
                            },
                            accent = beast.gold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val alts = membership?.alternateGymsCsv.orEmpty().trim()
                    if (alts.isNotBlank()) {
                        Text("Alternate gyms: $alts", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    }
                    metrics.triggeredReminderMilestone?.let { days ->
                        Spacer(Modifier.height(6.dp))
                        BeastBadge(text = "Renewal Reminder Active (≤ $days days left)", color = beast.gold)
                    }
                }
            }
        }

        item {
            BeastCard {
                BeastSectionHeader(
                    title = "Local Gym Attendance",
                    subtitle = "Beast Mode Local · Separate from Cult app check-in",
                    actionLabel = "Analytics",
                    onAction = { onSwitchTab(CultTab.ATTENDANCE) }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CultKpiChip("Total", "${analytics.totalVisits}", beast.lime, Modifier.weight(1f))
                    CultKpiChip("Month", "${analytics.monthlyVisits}", beast.gold, Modifier.weight(1f))
                    CultKpiChip("Week", "${analytics.weeklyVisits}", MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
                    CultKpiChip("Hours", "${"%.1f".format(analytics.totalGymHours)}h", beast.textMuted, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "30-day consistency: ${analytics.consistencyPct30d}% · Streak: ${analytics.currentStreakDays}d (rest days protected) · Next milestone: ${analytics.nextMilestoneVisits} visits",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
                Spacer(Modifier.height(10.dp))
                if (openVisitToday != null) {
                    Button(
                        onClick = { onCheckOut(openVisitToday) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cult_checkout_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = beast.gold, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check Out Locally (In since ${openVisitToday.checkInTime})", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onQuickCheckIn,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cult_checkin_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp), tint = beast.lime)
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Local Gym Check-In", color = beast.lime, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            BeastCard(onClick = { onNavigate(if (state.activeDraftSession != null) BeastRoute.ACTIVE_WORKOUT else BeastRoute.TRAIN) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TODAY'S BEAST MODE WORKOUT", style = MaterialTheme.typography.labelSmall, color = beast.lime, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(todayTemplate?.title ?: "Scheduled Training Session", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(todayTemplate?.subtitle ?: "Balanced hypertrophy session", style = MaterialTheme.typography.bodySmall, color = beast.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Default.FitnessCenter, contentDescription = "Train", tint = beast.lime)
                }
            }
        }

        item {
            BeastCard {
                BeastSectionHeader(
                    title = "Upcoming Planned Sessions",
                    subtitle = "Local planner & OCR imports",
                    actionLabel = "Plan / OCR",
                    onAction = { onSwitchTab(CultTab.CLASSES) }
                )
                Spacer(Modifier.height(8.dp))
                if (upcomingClasses.isEmpty()) {
                    Text(
                        "No upcoming Cult classes planned. Add a Strength, Boxing, Yoga, or Mobility class or import a booking screenshot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                } else {
                    upcomingClasses.forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${c.className} (${c.activityType})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text("${DateUtils.shortDate(c.localDate)} · ${c.startTime} · ${c.gymLocation.ifBlank { "Cult Center" }}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                            BeastBadge(
                                text = if (c.bookingStatus == "BOOKED_EXTERNALLY") "Booked" else "Planned",
                                color = if (c.bookingStatus == "BOOKED_EXTERNALLY") beast.lime else beast.gold
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = beast.border)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = beast.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Latest Gym Achievement", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        Text(
                            latestGymAchievement?.let { "${it.title} (${it.unlockedDate})" }
                                ?: "Log your first local gym visit to unlock 'First Gym Visit'",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun CultMembershipRoiTab(
    state: BeastAppState,
    metrics: CultCommandEngine.MembershipMetrics,
    onSaveMembership: (CultMembershipEntity) -> Unit,
    onSyncToFinance: () -> Unit
) {
    val beast = LocalBeastColors.current
    val cur = state.cultMembership ?: CultMembershipEntity()

    var membershipType by remember(cur.updatedAt) { mutableStateOf(cur.membershipType) }
    var purchaseDate by remember(cur.updatedAt) { mutableStateOf(cur.purchaseDate) }
    var activationDate by remember(cur.updatedAt) { mutableStateOf(cur.activationDate) }
    var expiryDate by remember(cur.updatedAt) { mutableStateOf(cur.expiryDate) }
    var purchasePrice by remember(cur.updatedAt) { mutableStateOf(if (cur.purchasePriceInr > 0) cur.purchasePriceInr.toInt().toString() else "") }
    var freezeDays by remember(cur.updatedAt) { mutableStateOf(cur.freezeDaysTotal.toString()) }
    var extensionDays by remember(cur.updatedAt) { mutableStateOf(cur.extensionDaysTotal.toString()) }
    var renewalEstimate by remember(cur.updatedAt) { mutableStateOf(if (cur.renewalEstimateInr > 0) cur.renewalEstimateInr.toInt().toString() else "") }
    var plannedWeekly by remember(cur.updatedAt) { mutableStateOf(cur.plannedWeeklyVisits.toString()) }
    var preferredGym by remember(cur.updatedAt) { mutableStateOf(cur.preferredGymName) }
    var alternateGyms by remember(cur.updatedAt) { mutableStateOf(cur.alternateGymsCsv) }
    var notes by remember(cur.updatedAt) { mutableStateOf(cur.notes) }

    val selectedReminders = remember(cur.updatedAt) {
        mutableStateListOf<Int>().apply { addAll(CultCommandEngine.parseReminderDays(cur.renewalRemindersCsv)) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastCard(accentBorder = beast.gold.copy(alpha = 0.45f)) {
                BeastSectionHeader(
                    title = "Membership Value & ROI",
                    subtitle = "Locally Calculated · Transparent real-data formulas"
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CultKpiChip(
                        "Monthly Eq.",
                        if (metrics.monthlyEquivalentCostInr > 0) "₹${metrics.monthlyEquivalentCostInr.roundToInt()}" else "--",
                        beast.gold,
                        Modifier.weight(1f)
                    )
                    CultKpiChip(
                        "Actual / Visit",
                        metrics.actualCostPerVisitInr?.let { "₹${it.roundToInt()}" } ?: "--",
                        beast.lime,
                        Modifier.weight(1f)
                    )
                    CultKpiChip(
                        "Projected / Visit",
                        metrics.projectedCostPerVisitInr?.let { "₹${it.roundToInt()}" } ?: "--",
                        MaterialTheme.colorScheme.onBackground,
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Membership visits: ${metrics.membershipPeriodVisits} completed vs ${metrics.plannedVisitsSoFar} planned so far (${metrics.attendanceVsPlanPct}%) · Plan total target: ${metrics.plannedTotalVisits} visits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
                if (metrics.renewalMonthlySavingsNeededInr > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Renewal Savings Planner: Set aside ~₹${metrics.renewalMonthlySavingsNeededInr.roundToInt()}/month toward ₹${metrics.renewalTargetInr.roundToInt()} renewal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.gold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(metrics.balancedGuidance, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSyncToFinance,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sync_cult_finance_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = beast.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (cur.linkedExpenseId != null) "Update Linked Expense in Fitness Finance" else "Record Cost in Fitness Finance (No Duplicates)",
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        item {
            BeastCard {
                BeastSectionHeader(
                    title = "Edit Membership Details",
                    subtitle = "Manually Entered · Stored privately on-device"
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = membershipType,
                    onValueChange = { membershipType = it },
                    label = { Text("Membership Type (e.g., Cultpass Elite / Pro / Custom)") },
                    modifier = Modifier.fillMaxWidth().testTag("cult_membership_type_input"),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseDate,
                        onValueChange = { purchaseDate = it },
                        label = { Text("Purchase (YYYY-MM-DD)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = activationDate,
                        onValueChange = { activationDate = it },
                        label = { Text("Start (YYYY-MM-DD)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it },
                        label = { Text("Base Expiry (YYYY-MM-DD)") },
                        modifier = Modifier.weight(1f).testTag("cult_expiry_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Purchase Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("cult_price_input"),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freezeDays,
                        onValueChange = { freezeDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Freeze / Pause Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = extensionDays,
                        onValueChange = { extensionDays = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Extension Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renewalEstimate,
                        onValueChange = { renewalEstimate = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Renewal Estimate (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = plannedWeekly,
                        onValueChange = { plannedWeekly = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Planned Visits / Wk") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = preferredGym,
                    onValueChange = { preferredGym = it },
                    label = { Text("Preferred Cult Gym / Centre") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = alternateGyms,
                    onValueChange = { alternateGyms = it },
                    label = { Text("Alternate Gyms (comma-separated)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Text("Renewal Reminder Thresholds (days remaining)", style = MaterialTheme.typography.labelMedium, color = beast.textMuted)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(60, 30, 15, 7, 1).forEach { dayMark ->
                        val active = dayMark in selectedReminders
                        FilterChip(
                            selected = active,
                            onClick = { if (active) selectedReminders.remove(dayMark) else selectedReminders.add(dayMark) },
                            label = { Text("${dayMark}d") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (freeze dates, voucher details, etc.)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveMembership(
                            cur.copy(
                                membershipType = membershipType.trim(),
                                purchaseDate = purchaseDate.trim(),
                                activationDate = activationDate.trim(),
                                expiryDate = expiryDate.trim(),
                                purchasePriceInr = purchasePrice.toDoubleOrNull() ?: 0.0,
                                freezeDaysTotal = freezeDays.toIntOrNull() ?: 0,
                                extensionDaysTotal = extensionDays.toIntOrNull() ?: 0,
                                renewalEstimateInr = renewalEstimate.toDoubleOrNull() ?: 0.0,
                                plannedWeeklyVisits = (plannedWeekly.toIntOrNull() ?: 5).coerceIn(1, 7),
                                preferredGymName = preferredGym.trim(),
                                alternateGymsCsv = alternateGyms.trim(),
                                renewalRemindersCsv = selectedReminders.sortedDescending().joinToString(","),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_cult_membership_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Membership Details", fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
internal fun CultKpiChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    Surface(
        modifier = modifier,
        color = beast.cardElevated,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = beast.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
