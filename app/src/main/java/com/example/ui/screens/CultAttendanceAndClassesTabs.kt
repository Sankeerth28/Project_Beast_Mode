package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.cult.CultIntegrationsHelper
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.theme.LocalBeastColors
import kotlinx.coroutines.launch
import kotlin.math.max

// =========================================================================
// TAB 3: LOCAL GYM ATTENDANCE & ANALYTICS (WEEKLY, MONTHLY, ANNUAL HEATMAP)
// =========================================================================

@Composable
internal fun CultAttendanceAnalyticsTab(
    state: BeastAppState,
    metrics: CultCommandEngine.MembershipMetrics,
    analytics: CultCommandEngine.AttendanceAnalytics,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    var editingEntry by remember { mutableStateOf<GymAttendanceEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                BeastSectionHeader(
                    title = "Attendance Analytics",
                    subtitle = "Beast Mode Local · Real recorded visits only",
                    actionLabel = "+ Log Visit",
                    onAction = { showAddDialog = true }
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CultKpiChip("Total Visits", "${analytics.totalVisits}", beast.lime, Modifier.weight(1f))
                    CultKpiChip("Avg / Wk", "${"%.1f".format(analytics.averageWeeklyVisits)}", beast.gold, Modifier.weight(1f))
                    CultKpiChip("Best Streak", "${analytics.longestStreakDays}d", MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CultKpiChip("Total Hours", "${"%.1f".format(analytics.totalGymHours)}h", beast.lime, Modifier.weight(1f))
                    CultKpiChip("Plan Period", "${metrics.membershipPeriodVisits}", beast.gold, Modifier.weight(1f))
                    CultKpiChip("Top Gym", analytics.mostVisitedGym, MaterialTheme.colorScheme.onBackground, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Planned rest days, Sundays, and medical recovery days never penalize your attendance streak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
            }
        }

        // Weekly Attendance Bar Chart (Last 8 Weeks)
        item {
            BeastCard {
                Text("Weekly Visits (Last 8 Weeks)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val maxW = max(1, analytics.weeklySeries.maxOfOrNull { it.visits } ?: 1)
                val barColor = beast.lime
                val trackColor = beast.border
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val count = analytics.weeklySeries.size.coerceAtLeast(1)
                    val gap = 10.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
                    analytics.weeklySeries.forEachIndexed { idx, pt ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        val h = (pt.visits.toFloat() / maxW.toFloat()) * size.height
                        if (h > 0f) {
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    analytics.weeklySeries.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${pt.visits}", style = MaterialTheme.typography.labelSmall, color = beast.lime, fontWeight = FontWeight.Bold)
                            Text(pt.label.take(6), style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        }
                    }
                }
            }
        }

        // Monthly Bar Chart (Last 6 Months)
        item {
            BeastCard {
                Text("Monthly Visits (Last 6 Months)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val maxM = max(1, analytics.monthlySeries.maxOfOrNull { it.visits } ?: 1)
                val goldColor = beast.gold
                val trackColor = beast.border
                Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                    val count = analytics.monthlySeries.size.coerceAtLeast(1)
                    val gap = 12.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(12f)
                    analytics.monthlySeries.forEachIndexed { idx, pt ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        val h = (pt.visits.toFloat() / maxM.toFloat()) * size.height
                        if (h > 0f) {
                            drawRoundRect(
                                color = goldColor,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    analytics.monthlySeries.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${pt.visits}", style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.Bold)
                            Text(pt.label, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                        }
                    }
                }
            }
        }

        // Annual 52-Week Attendance Heatmap
        item {
            BeastCard {
                Text("Annual Attendance Heatmap (52 Weeks)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Dark = rest/no log · Lime = 1 visit · Bright Lime/Gold = 2+ visits", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                Spacer(Modifier.height(10.dp))
                val lime = beast.lime
                val gold = beast.gold
                val empty = beast.border
                Canvas(modifier = Modifier.fillMaxWidth().height(98.dp)) {
                    val cols = 52
                    val rows = 7
                    val gap = 2.dp.toPx()
                    val cellW = ((size.width - gap * (cols - 1)) / cols).coerceAtLeast(2f)
                    val cellH = ((size.height - gap * (rows - 1)) / rows).coerceAtLeast(2f)
                    analytics.annualHeatmap.forEachIndexed { i, cell ->
                        val col = i / 7
                        val row = i % 7
                        if (col < cols) {
                            val color = when {
                                cell.visits >= 2 -> gold
                                cell.visits == 1 -> lime
                                cell.isRestProtected -> empty.copy(alpha = 0.65f)
                                else -> empty.copy(alpha = 0.3f)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(col * (cellW + gap), row * (cellH + gap)),
                                size = Size(cellW, cellH),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // Visit History List
        item {
            BeastSectionHeader(title = "Recorded Local Gym Visits", subtitle = "${state.gymAttendance.size} entry(s)")
        }

        if (state.gymAttendance.isEmpty()) {
            item {
                BeastCard {
                    Text(
                        "No local gym visits recorded yet. Use Quick Local Check-In on Overview, tap + Log Visit above, or accept the post-workout attendance prompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }
        } else {
            items(state.gymAttendance, key = { it.id }) { visit ->
                BeastCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${DateUtils.friendlyDate(visit.localDate)} · ${visit.checkInTime}${if (visit.checkOutTime.isNotBlank()) "–${visit.checkOutTime}" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${visit.gymLocation.ifBlank { "Cult Gym" }} · ${visit.visitType} · ${if (visit.durationMin > 0) "${visit.durationMin} min" else "In progress"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                            if (visit.notes.isNotBlank()) {
                                Text(visit.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            }
                        }
                        Row {
                            IconButton(onClick = { editingEntry = visit }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit attendance", tint = beast.lime)
                            }
                            IconButton(onClick = { viewModel.deleteGymAttendance(visit) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete attendance", tint = beast.warning)
                            }
                        }
                    }
                    BeastBadge(text = visit.sourceLabel, color = beast.gold)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog || editingEntry != null) {
        AttendanceEditDialog(
            initial = editingEntry,
            defaultGym = state.cultMembership?.preferredGymName.orEmpty(),
            onDismiss = {
                showAddDialog = false
                editingEntry = null
            },
            onSave = { entry ->
                viewModel.saveGymAttendance(entry)
                showAddDialog = false
                editingEntry = null
            }
        )
    }
}

@Composable
private fun AttendanceEditDialog(
    initial: GymAttendanceEntity?,
    defaultGym: String,
    onDismiss: () -> Unit,
    onSave: (GymAttendanceEntity) -> Unit
) {
    var date by remember { mutableStateOf(initial?.localDate ?: DateUtils.todayIso()) }
    var checkIn by remember { mutableStateOf(initial?.checkInTime ?: CultCommandEngine.formatCurrentTime24h()) }
    var checkOut by remember { mutableStateOf(initial?.checkOutTime ?: "") }
    var duration by remember { mutableStateOf(if ((initial?.durationMin ?: 0) > 0) initial!!.durationMin.toString() else "60") }
    var gym by remember { mutableStateOf(initial?.gymLocation?.ifBlank { defaultGym } ?: defaultGym) }
    var visitType by remember { mutableStateOf(initial?.visitType ?: "STRENGTH") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Log Local Gym Visit" else "Edit Local Gym Visit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recorded locally in Beast Mode (never modifies official Cult.fit attendance).", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = checkIn, onValueChange = { checkIn = it }, label = { Text("Check-In (HH:mm)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = checkOut, onValueChange = { checkOut = it }, label = { Text("Check-Out") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Duration (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(value = gym, onValueChange = { gym = it }, label = { Text("Gym Location") }, modifier = Modifier.weight(1.3f), singleLine = true)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CultCommandEngine.VISIT_TYPES) { (code, label) ->
                        FilterChip(selected = visitType == code, onClick = { visitType = code }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    (initial ?: GymAttendanceEntity(localDate = date, checkInTime = checkIn)).copy(
                        localDate = date.trim().ifBlank { DateUtils.todayIso() },
                        checkInTime = checkIn.trim().ifBlank { "06:00" },
                        checkOutTime = checkOut.trim(),
                        durationMin = duration.toIntOrNull() ?: 0,
                        gymLocation = gym.trim(),
                        visitType = visitType,
                        sourceLabel = CultCommandEngine.SOURCE_LOCAL_ATTENDANCE,
                        notes = notes.trim()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =========================================================================
// TAB 4: CULT CLASS PLANNER & ON-DEVICE BOOKING SCREENSHOT OCR IMPORT
// =========================================================================

@Composable
internal fun CultClassesAndOcrTab(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onOpenCult: () -> Unit
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<CultClassPlanEntity?>(null) }
    var pendingOcrDraft by remember { mutableStateOf<CultCommandEngine.ParsedBookingOcr?>(null) }
    var ocrBusy by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker -> 100% on-device ML Kit OCR (zero cloud upload!)
    val screenshotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ocrBusy = true
            scope.launch {
                val result = CultIntegrationsHelper.extractBookingFromScreenshotOnDevice(context, uri)
                ocrBusy = false
                viewModel.notify(result.message)
                pendingOcrDraft = result.parsed
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                BeastSectionHeader(
                    title = "Cult Class Planner & OCR",
                    subtitle = "Manual planning · On-device OCR · Zero cloud upload"
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Plan Strength, Boxing, Yoga, Dance Fitness, Conditioning, or Mobility classes. Beast Mode checks each class against your active training split for recovery conflicts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPlanDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_cult_class_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Plan Class", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !ocrBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_cult_ocr_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = beast.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (ocrBusy) "Reading..." else "Import Screenshot", color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenCult,
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(16.dp), tint = beast.lime)
                        Spacer(Modifier.width(4.dp))
                        Text("Book in Cult.fit", color = beast.lime)
                    }
                    if (state.cultClassPlans.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                viewModel.exportCsv("CULT_CLASSES_ICS") { fileName, content ->
                                    val file = BackupExportManager.writeExportFile(context, fileName, content)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/calendar"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Export Planned Classes (.ics)"))
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = beast.gold)
                            Spacer(Modifier.width(4.dp))
                            Text("Export .ICS", color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }
        }

        if (state.cultClassPlans.isEmpty()) {
            item {
                BeastCard {
                    Text(
                        "No Cult classes scheduled yet. Tap 'Plan Class' or 'Import Screenshot' to parse a Cult.fit booking screenshot on-device with manual confirmation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                }
            }
        } else {
            items(state.cultClassPlans, key = { it.id }) { plan ->
                val recovery = remember(plan, state.templates, state.goals.activeProgramId) {
                    CultCommandEngine.assessClassRecovery(plan, state.templates, state.goals.activeProgramId)
                }
                val accent = when (recovery.severity) {
                    "CONFLICT" -> beast.warning
                    "CAUTION" -> beast.gold
                    else -> beast.lime
                }
                BeastCard(accentBorder = accent.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.className, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${DateUtils.friendlyDate(plan.localDate)} · ${plan.startTime} (${plan.durationMin}m) · ${plan.activityType}",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                            if (plan.gymLocation.isNotBlank() || plan.instructor.isNotBlank()) {
                                Text(
                                    listOfNotNull(
                                        plan.gymLocation.takeIf { it.isNotBlank() },
                                        plan.instructor.takeIf { it.isNotBlank() }?.let { "Trainer: $it" }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = beast.textMuted
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { editingPlan = plan }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit class", tint = beast.lime)
                            }
                            IconButton(onClick = { viewModel.deleteCultClassPlan(plan) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete class", tint = beast.warning)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BeastBadge(
                            text = CultCommandEngine.BOOKING_STATUSES.firstOrNull { it.first == plan.bookingStatus }?.second ?: plan.bookingStatus,
                            color = if (plan.bookingStatus == "BOOKED_EXTERNALLY") beast.lime else beast.gold
                        )
                        BeastBadge(text = plan.attendanceStatus, color = beast.textMuted)
                        BeastBadge(text = plan.sourceLabel, color = beast.textMuted)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${recovery.headline}: ${recovery.detail}", style = MaterialTheme.typography.bodySmall, color = accent)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showPlanDialog || editingPlan != null || pendingOcrDraft != null) {
        val ocr = pendingOcrDraft
        val initialPlan = editingPlan ?: if (ocr != null) {
            CultClassPlanEntity(
                localDate = ocr.localDate,
                startTime = ocr.startTime,
                durationMin = ocr.durationMin,
                activityType = ocr.activityType,
                className = ocr.className,
                gymLocation = ocr.gymLocation.ifBlank { state.cultMembership?.preferredGymName.orEmpty() },
                instructor = ocr.instructor,
                bookingStatus = "BOOKED_EXTERNALLY",
                sourceLabel = "Screenshot OCR Confirmed"
            )
        } else null

        CultClassPlanDialog(
            initial = initialPlan,
            ocrWarnings = ocr?.warnings.orEmpty(),
            defaultGym = state.cultMembership?.preferredGymName.orEmpty(),
            onDismiss = {
                showPlanDialog = false
                editingPlan = null
                pendingOcrDraft = null
            },
            onSave = { saved ->
                viewModel.saveCultClassPlan(saved)
                showPlanDialog = false
                editingPlan = null
                pendingOcrDraft = null
            }
        )
    }
}

@Composable
private fun CultClassPlanDialog(
    initial: CultClassPlanEntity?,
    ocrWarnings: List<String>,
    defaultGym: String,
    onDismiss: () -> Unit,
    onSave: (CultClassPlanEntity) -> Unit
) {
    val beast = LocalBeastColors.current
    var className by remember { mutableStateOf(initial?.className ?: "") }
    var activityType by remember { mutableStateOf(initial?.activityType ?: "Strength") }
    var date by remember { mutableStateOf(initial?.localDate ?: DateUtils.todayIso()) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "07:00") }
    var duration by remember { mutableStateOf((initial?.durationMin ?: 50).toString()) }
    var gym by remember { mutableStateOf(initial?.gymLocation?.ifBlank { defaultGym } ?: defaultGym) }
    var instructor by remember { mutableStateOf(initial?.instructor ?: "") }
    var bookingStatus by remember { mutableStateOf(initial?.bookingStatus ?: "PLANNED_LOCAL") }
    var attendanceStatus by remember { mutableStateOf(initial?.attendanceStatus ?: "UPCOMING") }
    var recoveryNote by remember { mutableStateOf(initial?.recoveryNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    ocrWarnings.isNotEmpty() || initial?.sourceLabel == "Screenshot OCR Confirmed" -> "Confirm OCR Imported Booking"
                    initial == null -> "Plan Cult Group Class"
                    else -> "Edit Planned Class"
                }
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ocrWarnings.isNotEmpty()) {
                    item {
                        Surface(color = beast.gold.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Please verify OCR fields before saving:", style = MaterialTheme.typography.labelSmall, color = beast.gold, fontWeight = FontWeight.Bold)
                                ocrWarnings.forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text("Class Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CultCommandEngine.CLASS_ACTIVITY_TYPES) { type ->
                            FilterChip(selected = activityType == type, onClick = { activityType = type }, label = { Text(type) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, modifier = Modifier.weight(1.2f), singleLine = true)
                        OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Time (HH:mm)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { duration = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Duration (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(value = instructor, onValueChange = { instructor = it }, label = { Text("Instructor") }, modifier = Modifier.weight(1.3f), singleLine = true)
                    }
                }
                item {
                    OutlinedTextField(value = gym, onValueChange = { gym = it }, label = { Text("Cult Centre / Gym") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Booking Status (Clearly distinguishes local plan vs external booking)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CultCommandEngine.BOOKING_STATUSES) { (code, label) ->
                            FilterChip(selected = bookingStatus == code, onClick = { bookingStatus = code }, label = { Text(label) })
                        }
                    }
                }
                item {
                    Text("Attendance Status", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CultCommandEngine.ATTENDANCE_STATUSES) { (code, label) ->
                            FilterChip(selected = attendanceStatus == code, onClick = { attendanceStatus = code }, label = { Text(label) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = recoveryNote, onValueChange = { recoveryNote = it }, label = { Text("Recovery Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val safeName = className.trim().ifBlank { "Cult $activityType Class" }
                onSave(
                    (initial ?: CultClassPlanEntity(localDate = date, startTime = startTime, className = safeName)).copy(
                        localDate = date.trim().ifBlank { DateUtils.todayIso() },
                        startTime = startTime.trim().ifBlank { "07:00" },
                        durationMin = (duration.toIntOrNull() ?: 50).coerceIn(15, 180),
                        activityType = activityType,
                        className = safeName,
                        gymLocation = gym.trim(),
                        instructor = instructor.trim(),
                        bookingStatus = bookingStatus,
                        attendanceStatus = attendanceStatus,
                        recoveryNote = recoveryNote.trim()
                    )
                )
            }) { Text("Save Class") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =========================================================================
// TAB 5: 18-EQUIPMENT GYM PROFILES & TRAINER FEEDBACK JOURNAL
// =========================================================================

@Composable
internal fun CultEquipmentAndTrainersTab(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    var showEquipmentDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<GymEquipmentProfileEntity?>(null) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    val activeProfile = state.gymEquipmentProfiles.firstOrNull { it.isPreferred } ?: state.gymEquipmentProfiles.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Gym Equipment Profiles Section
        item {
            BeastCard(accentBorder = beast.lime.copy(alpha = 0.4f)) {
                BeastSectionHeader(
                    title = "Gym Equipment Profiles",
                    subtitle = "All 18 Cult gym stations · Connected to exercise swap engine",
                    actionLabel = "+ Add Gym",
                    onAction = { showEquipmentDialog = true }
                )
                Spacer(Modifier.height(8.dp))
                if (state.gymEquipmentProfiles.isEmpty()) {
                    Text(
                        "Create an equipment profile for your Cult centre. When a machine is unavailable or marked busy, Beast Mode automatically recommends muscle-preserving alternatives during workouts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                } else {
                    state.gymEquipmentProfiles.forEach { prof ->
                        val availKeys = prof.equipmentCsv.split(",").filter { it.isNotBlank() }.toSet()
                        val busyKeys = prof.busyEquipmentCsv.split(",").filter { it.isNotBlank() }.toSet()
                        Surface(
                            color = beast.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(prof.gymName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (prof.isPreferred) BeastBadge("Preferred", beast.lime)
                                        }
                                        Text("${availKeys.size}/18 equipment available · ${busyKeys.size} marked busy", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                    }
                                    Row {
                                        IconButton(onClick = { editingProfile = prof }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit gym profile", tint = beast.lime)
                                        }
                                        IconButton(onClick = { viewModel.deleteEquipmentProfile(prof) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete gym profile", tint = beast.warning)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Tap any station to mark Busy / Free during rush hour:", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CultCommandEngine.EQUIPMENT_CATALOG.filter { it.key in availKeys }) { eq ->
                                        val isBusy = eq.key in busyKeys
                                        FilterChip(
                                            selected = isBusy,
                                            onClick = { viewModel.toggleEquipmentBusy(prof, eq.key) },
                                            label = { Text(if (isBusy) "${eq.label} (Busy)" else eq.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = beast.gold.copy(alpha = 0.25f),
                                                selectedLabelColor = beast.gold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Substitution Preview for Active Gym
        if (activeProfile != null) {
            val activeSwaps = state.exercises.mapNotNull { ex ->
                CultCommandEngine.findEquipmentSubstitution(ex, activeProfile, state.exercises)
            }.take(5)
            if (activeSwaps.isNotEmpty()) {
                item {
                    BeastCard(accentBorder = beast.gold.copy(alpha = 0.45f)) {
                        Text("Active Substitution Recommendations (${activeProfile.gymName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = beast.gold)
                        Spacer(Modifier.height(6.dp))
                        activeSwaps.forEach { sw ->
                            Text("• ${sw.originalExercise.name}: ${sw.reason}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            val alts = sw.suggestedAlternatives.joinToString(", ") { it.name }.ifBlank { sw.originalExercise.alternatives }
                            Text("  Swap with: $alts", style = MaterialTheme.typography.bodySmall, color = beast.lime)
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }

        // Trainer Feedback Journal
        item {
            BeastCard {
                BeastSectionHeader(
                    title = "Trainer Feedback Journal",
                    subtitle = "Form cues & technique reminders · Never auto-edits your program",
                    actionLabel = "+ Add Note",
                    onAction = { showFeedbackDialog = true }
                )
                Spacer(Modifier.height(8.dp))
                if (state.trainerFeedback.isEmpty()) {
                    Text(
                        "Record form corrections, technique cues, or trainer suggestions here. They also appear as helpful reminders on the linked exercise inside your workout tracker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                } else {
                    state.trainerFeedback.forEach { fb ->
                        Surface(
                            color = beast.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${fb.exerciseName.ifBlank { "General Technique" }} · Coach ${fb.trainerName.ifBlank { "Cult Trainer" }}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(DateUtils.friendlyDate(fb.localDate), style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                                    }
                                    IconButton(onClick = { viewModel.deleteTrainerFeedback(fb) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete note", tint = beast.warning)
                                    }
                                }
                                Text(fb.feedbackSummary, style = MaterialTheme.typography.bodySmall)
                                if (fb.formCorrections.isNotBlank()) {
                                    Text("Form cue: ${fb.formCorrections}", style = MaterialTheme.typography.bodySmall, color = beast.lime)
                                }
                                if (fb.techniqueReminders.isNotBlank()) {
                                    Text("Reminder: ${fb.techniqueReminders}", style = MaterialTheme.typography.bodySmall, color = beast.gold)
                                }
                                if (fb.suggestedAlternative.isNotBlank()) {
                                    Text("Suggested alternative: ${fb.suggestedAlternative}", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEquipmentDialog || editingProfile != null) {
        EquipmentProfileDialog(
            initial = editingProfile,
            defaultGymName = state.cultMembership?.preferredGymName.orEmpty(),
            onDismiss = {
                showEquipmentDialog = false
                editingProfile = null
            },
            onSave = { prof ->
                viewModel.saveEquipmentProfile(prof)
                showEquipmentDialog = false
                editingProfile = null
            }
        )
    }

    if (showFeedbackDialog) {
        TrainerFeedbackDialog(
            exercises = state.exercises,
            onDismiss = { showFeedbackDialog = false },
            onSave = { fb ->
                viewModel.saveTrainerFeedback(fb)
                showFeedbackDialog = false
            }
        )
    }
}

@Composable
private fun EquipmentProfileDialog(
    initial: GymEquipmentProfileEntity?,
    defaultGymName: String,
    onDismiss: () -> Unit,
    onSave: (GymEquipmentProfileEntity) -> Unit
) {
    var gymName by remember { mutableStateOf(initial?.gymName ?: defaultGymName) }
    var isPreferred by remember { mutableStateOf(initial?.isPreferred ?: true) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    val selectedKeys = remember {
        val seed = initial?.equipmentCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            ?: CultCommandEngine.EQUIPMENT_CATALOG.map { it.key }
        mutableStateListOf<String>().apply { addAll(seed) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Cult Gym Equipment Profile" else "Edit Equipment Profile") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    OutlinedTextField(value = gymName, onValueChange = { gymName = it }, label = { Text("Gym / Centre Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPreferred, onCheckedChange = { isPreferred = it })
                        Text("Preferred Cult Gym")
                    }
                }
                item {
                    Text("Check all available equipment (18 stations):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                items(CultCommandEngine.EQUIPMENT_CATALOG) { item ->
                    val checked = item.key in selectedKeys
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { if (it) selectedKeys.add(item.key) else selectedKeys.remove(item.key) }
                        )
                        Text("${item.label} (${item.category})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (peak hours, rack count)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    (initial ?: GymEquipmentProfileEntity(gymName = gymName)).copy(
                        gymName = gymName.trim().ifBlank { "Cult Gym" },
                        isPreferred = isPreferred,
                        equipmentCsv = selectedKeys.distinct().joinToString(","),
                        notes = notes.trim()
                    )
                )
            }) { Text("Save Profile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TrainerFeedbackDialog(
    exercises: List<ExerciseEntity>,
    onDismiss: () -> Unit,
    onSave: (TrainerFeedbackEntity) -> Unit
) {
    var trainerName by remember { mutableStateOf("") }
    var selectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var summary by remember { mutableStateOf("") }
    var formCorrections by remember { mutableStateOf("") }
    var techniqueReminders by remember { mutableStateOf("") }
    var suggestedAlternative by remember { mutableStateOf("") }
    var personalNotes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Trainer Feedback") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = trainerName, onValueChange = { trainerName = it }, label = { Text("Trainer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Link to Exercise (optional):", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedExercise == null, onClick = { selectedExercise = null }, label = { Text("General") })
                        }
                        items(exercises.take(20)) { ex ->
                            FilterChip(selected = selectedExercise?.id == ex.id, onClick = { selectedExercise = ex }, label = { Text(ex.name) })
                        }
                    }
                }
                item { OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Feedback Summary *") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = formCorrections, onValueChange = { formCorrections = it }, label = { Text("Form Corrections") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = techniqueReminders, onValueChange = { techniqueReminders = it }, label = { Text("Technique Reminders") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = suggestedAlternative, onValueChange = { suggestedAlternative = it }, label = { Text("Suggested Alternative (not auto-applied)") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = personalNotes, onValueChange = { personalNotes = it }, label = { Text("Personal Notes") }, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (summary.isNotBlank()) {
                    onSave(
                        TrainerFeedbackEntity(
                            localDate = DateUtils.todayIso(),
                            trainerName = trainerName.trim().ifBlank { "Cult Trainer" },
                            exerciseId = selectedExercise?.id.orEmpty(),
                            exerciseName = selectedExercise?.name.orEmpty(),
                            feedbackSummary = summary.trim(),
                            formCorrections = formCorrections.trim(),
                            techniqueReminders = techniqueReminders.trim(),
                            suggestedAlternative = suggestedAlternative.trim(),
                            personalNotes = personalNotes.trim()
                        )
                    )
                }
            }) { Text("Save Note") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
