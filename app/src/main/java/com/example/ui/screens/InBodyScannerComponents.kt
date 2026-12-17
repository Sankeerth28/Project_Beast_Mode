package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.DateUtils
import com.example.core.InBodyScannerEngine
import com.example.core.InBodyScannerEngine.DataSource
import com.example.core.InBodyScannerEngine.DuplicateCheckResult
import com.example.core.InBodyScannerEngine.ParsedInBodyDraft
import com.example.core.InBodyScannerEngine.Provenance
import com.example.core.InBodyScannerEngine.SegmentalMetric
import com.example.core.InBodyScannerEngine.SegmentalRegion
import com.example.data.db.InBodyReportEntity
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.scanner.InBodyDocumentPipeline
import com.example.ui.scanner.InBodyScannerCameraOverlay
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Phase 6.3 — Shared InBody Scanner Workflow State & Dialogs.
 * Used by both Evolution Observatory (`InBodyScreen`) and Universal Quick Log (`MODE_INBODY`).
 */
@Stable
class InBodyScannerWorkflowController(
    private val launchCamera: () -> Unit,
    private val launchPhotoPicker: () -> Unit,
    private val launchScreenshotPicker: () -> Unit,
    private val launchPdfPicker: () -> Unit,
    private val launchManual: (InBodyReportEntity?) -> Unit
) {
    fun openCameraScan() = launchCamera()
    fun openPhotoImport() = launchPhotoPicker()
    fun openScreenshotImport() = launchScreenshotPicker()
    fun openPdfImport() = launchPdfPicker()
    fun openManualEntry(existing: InBodyReportEntity? = null) = launchManual(existing)
}

@Composable
fun rememberInBodyScannerWorkflow(
    existingReports: List<InBodyReportEntity>,
    defaultHeightCm: Double?,
    aiInBodyOptedIn: Boolean,
    onSetAiInBodyConsent: (Boolean) -> Unit,
    onEnhanceWithAi: (
        rawOcrText: String,
        draft: ParsedInBodyDraft,
        onResult: (ParsedInBodyDraft, String) -> Unit
    ) -> Unit,
    onSaveScanAtomic: (
        report: InBodyReportEntity,
        attachBitmap: Bitmap?,
        syncToMeasurements: Boolean,
        replaceExistingId: Long?,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onStatusMessage: (String) -> Unit
): InBodyScannerWorkflowController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCameraOverlay by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgressLabel by remember { mutableStateOf("Reading InBody report...") }
    var activeDraft by remember { mutableStateOf<ParsedInBodyDraft?>(null) }
    var editingReportId by remember { mutableStateOf(0L) }
    var existingPhotoPath by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isAiBusy by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }
    var showAiConsentDialog by remember { mutableStateOf(false) }
    var pendingAiTriggerDraft by remember { mutableStateOf<ParsedInBodyDraft?>(null) }
    var pendingConflict by remember { mutableStateOf<PendingConflictState?>(null) }

    fun recyclePreviewAndClearTemp() {
        previewBitmap = null
        scope.launch(Dispatchers.IO) {
            InBodyDocumentPipeline.clearAllTempCache(context)
        }
    }

    fun processBitmap(bmp: Bitmap, bytesSha256: String, source: DataSource) {
        scope.launch {
            isScanning = true
            scanProgressLabel = "Running on-device ML Kit OCR..."
            previewBitmap = bmp
            val rawText = runCatching {
                InBodyDocumentPipeline.recognizeLayoutAwareText(bmp)
            }.getOrDefault("")
            val parsed = withContext(Dispatchers.Default) {
                InBodyScannerEngine.parseOcrText(
                    rawText = rawText,
                    source = source,
                    documentBytesHash = bytesSha256,
                    fallbackDateIso = DateUtils.todayIso()
                ).let { draft ->
                    if (draft.heightCm == null && defaultHeightCm != null) {
                        InBodyScannerEngine.validateAndDerive(draft.copy(heightCm = defaultHeightCm))
                    } else draft
                }
            }
            editingReportId = 0L
            existingPhotoPath = null
            aiStatusNote = null
            activeDraft = parsed
            isScanning = false
        }
    }

    fun processImageUri(uri: Uri, source: DataSource) {
        scope.launch {
            isScanning = true
            scanProgressLabel = "Loading image on-device..."
            val (bmp, hash) = withContext(Dispatchers.IO) {
                InBodyDocumentPipeline.decodeOrientedBitmap(context, uri, maxDimensionPx = 2048)
            }
            if (bmp == null) {
                isScanning = false
                onStatusMessage("Could not read selected image.")
                return@launch
            }
            processBitmap(bmp, hash, source)
        }
    }

    fun processPdfUri(uri: Uri) {
        scope.launch {
            isScanning = true
            scanProgressLabel = "Extracting text & rendering PDF pages on-device..."
            when (val res = InBodyDocumentPipeline.extractPdfDocument(context, uri)) {
                is InBodyDocumentPipeline.PdfExtractionResult.Error -> {
                    isScanning = false
                    onStatusMessage(res.message)
                }
                is InBodyDocumentPipeline.PdfExtractionResult.Success -> {
                    previewBitmap = res.previewBitmap
                    val parsed = withContext(Dispatchers.Default) {
                        InBodyScannerEngine.parseOcrText(
                            rawText = res.extractedText,
                            source = DataSource.PDF_TEXT_OCR,
                            documentBytesHash = res.bytesSha256,
                            fallbackDateIso = DateUtils.todayIso()
                        ).let { draft ->
                            if (draft.heightCm == null && defaultHeightCm != null) {
                                InBodyScannerEngine.validateAndDerive(draft.copy(heightCm = defaultHeightCm))
                            } else draft
                        }
                    }
                    editingReportId = 0L
                    existingPhotoPath = null
                    aiStatusNote = "Extracted from ${res.pageCount} page PDF locally."
                    activeDraft = parsed
                    isScanning = false
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processImageUri(uri, DataSource.GALLERY_OCR)
    }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processImageUri(uri, DataSource.SCREENSHOT_OCR)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) processPdfUri(uri)
    }

    val controller = remember {
        InBodyScannerWorkflowController(
            launchCamera = { showCameraOverlay = true },
            launchPhotoPicker = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            launchScreenshotPicker = {
                screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            launchPdfPicker = {
                pdfPicker.launch(arrayOf("application/pdf"))
            },
            launchManual = { existing ->
                previewBitmap = null
                aiStatusNote = null
                if (existing != null) {
                    editingReportId = existing.id
                    existingPhotoPath = existing.photoPath
                    activeDraft = InBodyScannerEngine.entityToDraft(existing)
                } else {
                    editingReportId = 0L
                    existingPhotoPath = null
                    activeDraft = ParsedInBodyDraft(
                        testDate = DateUtils.todayIso(),
                        deviceName = "InBody 260",
                        dataSource = DataSource.MANUAL,
                        heightCm = defaultHeightCm
                    )
                }
            }
        )
    }

    fun executeAiEnhance(draftToEnhance: ParsedInBodyDraft) {
        isAiBusy = true
        aiStatusNote = "Sending PII-redacted OCR text to Gemini AI fallback..."
        onEnhanceWithAi(draftToEnhance.sanitizedOcrText, draftToEnhance) { updatedDraft, msg ->
            isAiBusy = false
            aiStatusNote = msg
            activeDraft = updatedDraft
        }
    }

    fun commitEntity(
        entity: InBodyReportEntity,
        saveThumbnail: Boolean,
        syncToMeasurements: Boolean,
        replaceId: Long?
    ) {
        val bmpToAttach = if (saveThumbnail) previewBitmap else null
        onSaveScanAtomic(entity, bmpToAttach, syncToMeasurements, replaceId) { ok, msg ->
            onStatusMessage(msg)
            if (ok) {
                activeDraft = null
                pendingConflict = null
                editingReportId = 0L
                existingPhotoPath = null
                recyclePreviewAndClearTemp()
            }
        }
    }

    // Busy scanning overlay dialog
    if (isScanning) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Scanning InBody Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(scanProgressLabel, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {}
        )
    }

    // Live CameraX Printout Capture Overlay
    if (showCameraOverlay) {
        InBodyScannerCameraOverlay(
            onDocumentCaptured = { bmp, sha256 ->
                showCameraOverlay = false
                processBitmap(bmp, sha256, DataSource.CAMERA_OCR)
            },
            onSwitchToGalleryExplicit = {
                showCameraOverlay = false
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showCameraOverlay = false }
        )
    }

    // Editable Review & Confirm Dialog
    activeDraft?.let { currentDraft ->
        InBodyReviewDialog(
            draft = currentDraft,
            isEditing = editingReportId > 0L,
            existingPhotoPath = existingPhotoPath,
            previewBitmap = previewBitmap,
            isAiBusy = isAiBusy,
            aiStatusNote = aiStatusNote,
            onDraftChange = { activeDraft = it },
            onRequestAiEnhance = {
                if (aiInBodyOptedIn) {
                    executeAiEnhance(currentDraft)
                } else {
                    pendingAiTriggerDraft = currentDraft
                    showAiConsentDialog = true
                }
            },
            onConfirmSave = { validatedDraft, saveThumbnail, syncToMeasurements ->
                val entity = InBodyScannerEngine.draftToEntity(
                    draft = validatedDraft,
                    existingId = editingReportId,
                    isConfirmed = true,
                    photoPath = existingPhotoPath
                )
                if (entity == null) {
                    onStatusMessage("Enter a valid Weight (kg) before saving.")
                    return@InBodyReviewDialog
                }
                if (editingReportId > 0L) {
                    commitEntity(entity, saveThumbnail, syncToMeasurements, editingReportId)
                } else {
                    when (val conflict = InBodyScannerEngine.detectDuplicateOrConflict(entity, existingReports, ignoreReportId = editingReportId)) {
                        DuplicateCheckResult.NoConflict -> {
                            commitEntity(entity, saveThumbnail, syncToMeasurements, null)
                        }
                        is DuplicateCheckResult.ExactDuplicate,
                        is DuplicateCheckResult.SameDateConflict -> {
                            pendingConflict = PendingConflictState(
                                entity = entity,
                                conflict = conflict,
                                saveThumbnail = saveThumbnail,
                                syncToMeasurements = syncToMeasurements
                            )
                        }
                    }
                }
            },
            onDismiss = {
                activeDraft = null
                editingReportId = 0L
                existingPhotoPath = null
                recyclePreviewAndClearTemp()
            }
        )
    }

    // Conflict / Duplicate Resolution Dialog
    pendingConflict?.let { pending ->
        InBodyConflictDialog(
            candidate = pending.entity,
            conflict = pending.conflict,
            onSkip = {
                pendingConflict = null
                activeDraft = null
                recyclePreviewAndClearTemp()
                onStatusMessage("Duplicate scan skipped.")
            },
            onReplace = { targetId ->
                commitEntity(pending.entity, saveThumbnail = pending.saveThumbnail, syncToMeasurements = pending.syncToMeasurements, replaceId = targetId)
            },
            onKeepBoth = {
                commitEntity(pending.entity, saveThumbnail = pending.saveThumbnail, syncToMeasurements = pending.syncToMeasurements, replaceId = null)
            },
            onDismiss = { pendingConflict = null }
        )
    }

    // Separate Opt-In Consent Dialog for InBody Cloud AI Fallback
    if (showAiConsentDialog) {
        InBodyAiConsentDialog(
            onConfirmEnable = {
                onSetAiInBodyConsent(true)
                showAiConsentDialog = false
                pendingAiTriggerDraft?.let { executeAiEnhance(it) }
                pendingAiTriggerDraft = null
            },
            onDecline = {
                showAiConsentDialog = false
                pendingAiTriggerDraft = null
            }
        )
    }

    return controller
}

private data class PendingConflictState(
    val entity: InBodyReportEntity,
    val conflict: DuplicateCheckResult,
    val saveThumbnail: Boolean,
    val syncToMeasurements: Boolean
)

@Composable
fun InBodyAcquisitionRow(
    controller: InBodyScannerWorkflowController,
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "AUTOMATIC INBODY REPORT SCANNER",
            style = MaterialTheme.typography.labelSmall,
            color = beast.lime,
            fontWeight = FontWeight.Bold
        )
        Text(
            "On-device OCR extracts InBody 260/270/570/770/970 sheets privately. Review every number before saving.",
            style = MaterialTheme.typography.bodySmall,
            color = beast.textMuted
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                AcquisitionActionButton(
                    icon = Icons.Default.PhotoCamera,
                    label = "Camera",
                    highlighted = true,
                    testTag = "inbody_acq_camera_btn",
                    onClick = { controller.openCameraScan() }
                )
            }
            item {
                AcquisitionActionButton(
                    icon = Icons.Default.PhotoLibrary,
                    label = "Photo",
                    highlighted = false,
                    testTag = "inbody_acq_photo_btn",
                    onClick = { controller.openPhotoImport() }
                )
            }
            item {
                AcquisitionActionButton(
                    icon = Icons.Default.Screenshot,
                    label = "Screenshot",
                    highlighted = false,
                    testTag = "inbody_acq_screenshot_btn",
                    onClick = { controller.openScreenshotImport() }
                )
            }
            item {
                AcquisitionActionButton(
                    icon = Icons.Default.PictureAsPdf,
                    label = "PDF",
                    highlighted = false,
                    testTag = "inbody_acq_pdf_btn",
                    onClick = { controller.openPdfImport() }
                )
            }
            item {
                AcquisitionActionButton(
                    icon = Icons.Default.EditNote,
                    label = "Manual",
                    highlighted = false,
                    testTag = "inbody_acq_manual_btn",
                    onClick = { controller.openManualEntry(null) }
                )
            }
        }
    }
}

@Composable
private fun AcquisitionActionButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val beast = LocalBeastColors.current
    if (highlighted) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.heightIn(min = 48.dp).testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.heightIn(min = 48.dp).testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    }
}

@Composable
fun InBodyAiConsentDialog(
    onConfirmEnable: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text("Enable Optional InBody Cloud AI?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Offline ML Kit OCR already works with zero internet calls. If a printout has complex columns or missing values, you can optionally send only PII-redacted OCR text (names, phones, emails, and IDs stripped) to Gemini via Firebase AI Logic.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "This consent is strictly separate from Meal Photo AI and AI Coach, and can be turned off anytime in Settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalBeastColors.current.gold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmEnable,
                modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_ai_consent_enable_btn")
            ) {
                Text("Enable & Extract")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDecline,
                modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_ai_consent_decline_btn")
            ) {
                Text("Keep 100% Offline")
            }
        }
    )
}

@Composable
fun InBodyConflictDialog(
    candidate: InBodyReportEntity,
    conflict: DuplicateCheckResult,
    onSkip: () -> Unit,
    onReplace: (Long) -> Unit,
    onKeepBoth: () -> Unit,
    onDismiss: () -> Unit
) {
    val beast = LocalBeastColors.current
    val isExact = conflict is DuplicateCheckResult.ExactDuplicate
    val targetExisting = when (conflict) {
        is DuplicateCheckResult.ExactDuplicate -> conflict.existing
        is DuplicateCheckResult.SameDateConflict -> conflict.existingOnDate.firstOrNull()
        DuplicateCheckResult.NoConflict -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isExact) "Duplicate InBody Scan Detected" else "Existing Scan on ${candidate.testDate}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isExact) {
                        "This scan matches an existing report (${targetExisting?.deviceName ?: "InBody"} • ${targetExisting?.weightKg ?: candidate.weightKg} kg on ${candidate.testDate})."
                    } else {
                        "You already have ${(conflict as DuplicateCheckResult.SameDateConflict).existingOnDate.size} scan(s) saved on ${candidate.testDate}. Choose how to resolve this scan:"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                targetExisting?.let { ex ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = beast.cardElevated,
                        border = BorderStroke(1.dp, beast.border)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("EXISTING: ${ex.deviceName} • ${ex.testDate}", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            Text(
                                "Weight: ${ex.weightKg} kg • BF: ${ex.bodyFatPct ?: "—"}% • SMM: ${ex.skeletalMuscleKg ?: "—"} kg",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (targetExisting != null) {
                    TextButton(
                        onClick = { onReplace(targetExisting.id) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_conflict_replace_btn")
                    ) {
                        Text("Replace", color = beast.gold)
                    }
                }
                Button(
                    onClick = onKeepBoth,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_conflict_keep_both_btn")
                ) {
                    Text("Keep Both")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_conflict_skip_btn")
            ) {
                Text("Skip")
            }
        }
    )
}

@Composable
fun InBodyReviewDialog(
    draft: ParsedInBodyDraft,
    isEditing: Boolean,
    existingPhotoPath: String?,
    previewBitmap: Bitmap?,
    isAiBusy: Boolean,
    aiStatusNote: String?,
    onDraftChange: (ParsedInBodyDraft) -> Unit,
    onRequestAiEnhance: () -> Unit,
    onConfirmSave: (validatedDraft: ParsedInBodyDraft, saveThumbnail: Boolean, syncToMeasurements: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val beast = LocalBeastColors.current

    var testDate by remember(draft.testDate, isEditing) { mutableStateOf(draft.testDate) }
    var testTime by remember(draft.testTime, isEditing) { mutableStateOf(draft.testTime) }
    var deviceName by remember(draft.deviceName, isEditing) { mutableStateOf(draft.deviceName) }
    var reportedAge by remember(draft.reportedAge, isEditing) { mutableStateOf(draft.reportedAge?.toString().orEmpty()) }
    var heightCm by remember(draft.heightCm, isEditing) { mutableStateOf(draft.heightCm?.toString().orEmpty()) }

    var weightKg by remember(draft.weightKg, isEditing) { mutableStateOf(draft.weightKg?.toString().orEmpty()) }
    var bodyFatPct by remember(draft.bodyFatPct, isEditing) { mutableStateOf(draft.bodyFatPct?.toString().orEmpty()) }
    var smmKg by remember(draft.skeletalMuscleKg, isEditing) { mutableStateOf(draft.skeletalMuscleKg?.toString().orEmpty()) }
    var fatMassKg by remember(draft.fatMassKg, isEditing) { mutableStateOf(draft.fatMassKg?.toString().orEmpty()) }
    var ffmKg by remember(draft.fatFreeMassKg, isEditing) { mutableStateOf(draft.fatFreeMassKg?.toString().orEmpty()) }
    var tbwL by remember(draft.totalBodyWaterL, isEditing) { mutableStateOf(draft.totalBodyWaterL?.toString().orEmpty()) }
    var proteinKg by remember(draft.bodyProteinKg, isEditing) { mutableStateOf(draft.bodyProteinKg?.toString().orEmpty()) }
    var mineralsKg by remember(draft.mineralsKg, isEditing) { mutableStateOf(draft.mineralsKg?.toString().orEmpty()) }

    var bmi by remember(draft.bmi, isEditing) { mutableStateOf(draft.bmi?.toString().orEmpty()) }
    var whr by remember(draft.waistHipRatio, isEditing) { mutableStateOf(draft.waistHipRatio?.toString().orEmpty()) }
    var visceralLvl by remember(draft.visceralFatLevel, isEditing) { mutableStateOf(draft.visceralFatLevel?.toString().orEmpty()) }
    var visceralArea by remember(draft.visceralFatAreaCm2, isEditing) { mutableStateOf(draft.visceralFatAreaCm2?.toString().orEmpty()) }
    var waistCm by remember(draft.waistCircumferenceCm, isEditing) { mutableStateOf(draft.waistCircumferenceCm?.toString().orEmpty()) }
    var bmrKcal by remember(draft.bmrKcal, isEditing) { mutableStateOf(draft.bmrKcal?.toString().orEmpty()) }
    var recCal by remember(draft.recommendedCalories, isEditing) { mutableStateOf(draft.recommendedCalories?.toString().orEmpty()) }
    var score by remember(draft.inBodyScore, isEditing) { mutableStateOf(draft.inBodyScore?.toString().orEmpty()) }
    var smi by remember(draft.smi, isEditing) { mutableStateOf(draft.smi?.toString().orEmpty()) }
    var ffmi by remember(draft.ffmi, isEditing) { mutableStateOf(draft.ffmi?.toString().orEmpty()) }

    var icwL by remember(draft.icwL, isEditing) { mutableStateOf(draft.icwL?.toString().orEmpty()) }
    var ecwL by remember(draft.ecwL, isEditing) { mutableStateOf(draft.ecwL?.toString().orEmpty()) }
    var ecwTbw by remember(draft.ecwTbwRatio, isEditing) { mutableStateOf(draft.ecwTbwRatio?.toString().orEmpty()) }
    var phaseAngle by remember(draft.wholeBodyPhaseAngleDeg, isEditing) { mutableStateOf(draft.wholeBodyPhaseAngleDeg?.toString().orEmpty()) }
    var bcmKg by remember(draft.bodyCellMassKg, isEditing) { mutableStateOf(draft.bodyCellMassKg?.toString().orEmpty()) }

    var lArmL by remember(draft.segmentalLean[SegmentalRegion.LEFT_ARM]?.kg) { mutableStateOf(draft.segmentalLean[SegmentalRegion.LEFT_ARM]?.kg?.toString().orEmpty()) }
    var rArmL by remember(draft.segmentalLean[SegmentalRegion.RIGHT_ARM]?.kg) { mutableStateOf(draft.segmentalLean[SegmentalRegion.RIGHT_ARM]?.kg?.toString().orEmpty()) }
    var trunkL by remember(draft.segmentalLean[SegmentalRegion.TRUNK]?.kg) { mutableStateOf(draft.segmentalLean[SegmentalRegion.TRUNK]?.kg?.toString().orEmpty()) }
    var lLegL by remember(draft.segmentalLean[SegmentalRegion.LEFT_LEG]?.kg) { mutableStateOf(draft.segmentalLean[SegmentalRegion.LEFT_LEG]?.kg?.toString().orEmpty()) }
    var rLegL by remember(draft.segmentalLean[SegmentalRegion.RIGHT_LEG]?.kg) { mutableStateOf(draft.segmentalLean[SegmentalRegion.RIGHT_LEG]?.kg?.toString().orEmpty()) }

    var lArmF by remember(draft.segmentalFat[SegmentalRegion.LEFT_ARM]?.kg) { mutableStateOf(draft.segmentalFat[SegmentalRegion.LEFT_ARM]?.kg?.toString().orEmpty()) }
    var rArmF by remember(draft.segmentalFat[SegmentalRegion.RIGHT_ARM]?.kg) { mutableStateOf(draft.segmentalFat[SegmentalRegion.RIGHT_ARM]?.kg?.toString().orEmpty()) }
    var trunkF by remember(draft.segmentalFat[SegmentalRegion.TRUNK]?.kg) { mutableStateOf(draft.segmentalFat[SegmentalRegion.TRUNK]?.kg?.toString().orEmpty()) }
    var lLegF by remember(draft.segmentalFat[SegmentalRegion.LEFT_LEG]?.kg) { mutableStateOf(draft.segmentalFat[SegmentalRegion.LEFT_LEG]?.kg?.toString().orEmpty()) }
    var rLegF by remember(draft.segmentalFat[SegmentalRegion.RIGHT_LEG]?.kg) { mutableStateOf(draft.segmentalFat[SegmentalRegion.RIGHT_LEG]?.kg?.toString().orEmpty()) }

    var targetWt by remember(draft.targetWeightKg, isEditing) { mutableStateOf(draft.targetWeightKg?.toString().orEmpty()) }
    var fatControl by remember(draft.suggestedFatReductionKg, isEditing) { mutableStateOf(draft.suggestedFatReductionKg?.toString().orEmpty()) }
    var muscleControl by remember(draft.suggestedMuscleAdjustmentKg, isEditing) { mutableStateOf(draft.suggestedMuscleAdjustmentKg?.toString().orEmpty()) }
    var notes by remember(draft.notes, isEditing) { mutableStateOf(draft.notes) }

    var saveThumbnailPrivately by remember(previewBitmap) { mutableStateOf(previewBitmap != null) }
    var syncToMeasurements by remember(isEditing) { mutableStateOf(!isEditing) }
    var verifiedConfirmed by remember { mutableStateOf(true) }
    var showRawOcrSnippet by remember { mutableStateOf(false) }

    fun buildCurrentDraft(): ParsedInBodyDraft {
        val updatedLean = draft.segmentalLean.toMutableMap()
        fun setSegLean(region: SegmentalRegion, raw: String) {
            val kg = raw.toDoubleOrNull()
            val cur = updatedLean[region]
            if (kg != null) updatedLean[region] = (cur ?: SegmentalMetric()).copy(kg = kg)
            else if (cur != null) updatedLean[region] = cur.copy(kg = null)
        }
        setSegLean(SegmentalRegion.LEFT_ARM, lArmL)
        setSegLean(SegmentalRegion.RIGHT_ARM, rArmL)
        setSegLean(SegmentalRegion.TRUNK, trunkL)
        setSegLean(SegmentalRegion.LEFT_LEG, lLegL)
        setSegLean(SegmentalRegion.RIGHT_LEG, rLegL)

        val updatedFat = draft.segmentalFat.toMutableMap()
        fun setSegFat(region: SegmentalRegion, raw: String) {
            val kg = raw.toDoubleOrNull()
            val cur = updatedFat[region]
            if (kg != null) updatedFat[region] = (cur ?: SegmentalMetric()).copy(kg = kg)
            else if (cur != null) updatedFat[region] = cur.copy(kg = null)
        }
        setSegFat(SegmentalRegion.LEFT_ARM, lArmF)
        setSegFat(SegmentalRegion.RIGHT_ARM, rArmF)
        setSegFat(SegmentalRegion.TRUNK, trunkF)
        setSegFat(SegmentalRegion.LEFT_LEG, lLegF)
        setSegFat(SegmentalRegion.RIGHT_LEG, rLegF)

        val prov = draft.fieldProvenance.toMutableMap()
        if (weightKg.toDoubleOrNull() != draft.weightKg) prov["weightKg"] = Provenance.USER_EDITED
        if (bodyFatPct.toDoubleOrNull() != draft.bodyFatPct) prov["bodyFatPct"] = Provenance.USER_EDITED
        if (smmKg.toDoubleOrNull() != draft.skeletalMuscleKg) prov["skeletalMuscleKg"] = Provenance.USER_EDITED

        return InBodyScannerEngine.validateAndDerive(
            draft.copy(
                testDate = testDate.ifBlank { DateUtils.todayIso() },
                testTime = testTime.trim(),
                deviceName = deviceName.ifBlank { "InBody" },
                reportedAge = reportedAge.toIntOrNull(),
                heightCm = heightCm.toDoubleOrNull(),
                weightKg = weightKg.toDoubleOrNull(),
                bodyFatPct = bodyFatPct.toDoubleOrNull(),
                skeletalMuscleKg = smmKg.toDoubleOrNull(),
                fatMassKg = fatMassKg.toDoubleOrNull(),
                fatFreeMassKg = ffmKg.toDoubleOrNull(),
                totalBodyWaterL = tbwL.toDoubleOrNull(),
                bodyProteinKg = proteinKg.toDoubleOrNull(),
                mineralsKg = mineralsKg.toDoubleOrNull(),
                bmi = bmi.toDoubleOrNull(),
                waistHipRatio = whr.toDoubleOrNull(),
                visceralFatLevel = visceralLvl.toIntOrNull(),
                visceralFatAreaCm2 = visceralArea.toDoubleOrNull(),
                waistCircumferenceCm = waistCm.toDoubleOrNull(),
                bmrKcal = bmrKcal.toIntOrNull(),
                recommendedCalories = recCal.toIntOrNull(),
                inBodyScore = score.toIntOrNull(),
                smi = smi.toDoubleOrNull(),
                ffmi = ffmi.toDoubleOrNull(),
                icwL = icwL.toDoubleOrNull(),
                ecwL = ecwL.toDoubleOrNull(),
                ecwTbwRatio = ecwTbw.toDoubleOrNull(),
                wholeBodyPhaseAngleDeg = phaseAngle.toDoubleOrNull(),
                bodyCellMassKg = bcmKg.toDoubleOrNull(),
                targetWeightKg = targetWt.toDoubleOrNull(),
                suggestedFatReductionKg = fatControl.toDoubleOrNull(),
                suggestedMuscleAdjustmentKg = muscleControl.toDoubleOrNull(),
                segmentalLean = updatedLean,
                segmentalFat = updatedFat,
                fieldProvenance = prov,
                notes = notes.trim()
            )
        )
    }

    val liveValidated = remember(
        weightKg, bodyFatPct, fatMassKg, ffmKg, smmKg, icwL, ecwL, tbwL, heightCm, bmi
    ) { buildCurrentDraft() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (isEditing) "Edit InBody Report" else "Review & Confirm InBody Scan")
                Text(
                    "${draft.dataSource.label} • ${if (draft.originalUnits == InBodyScannerEngine.UnitSystem.IMPERIAL) "Converted lb/in → kg/cm" else "Metric (kg/cm)"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = beast.lime
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .testTag("inbody_review_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Preview thumbnail (optional private storage)
                if (previewBitmap != null || !existingPhotoPath.isNullOrBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Captured InBody report preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else if (!existingPhotoPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(existingPhotoPath),
                                    contentDescription = "Saved InBody printout preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            if (previewBitmap != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Save printout thumbnail privately", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = saveThumbnailPrivately,
                                        onCheckedChange = { saveThumbnailPrivately = it },
                                        modifier = Modifier.testTag("inbody_save_thumbnail_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                // Discrepancy Warnings Banner
                if (liveValidated.discrepancies.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = beast.warning.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, beast.warning.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth().testTag("inbody_discrepancy_banner")
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("PHYSIOLOGICAL CROSS-CHECK", style = MaterialTheme.typography.labelSmall, color = beast.warning, fontWeight = FontWeight.Bold)
                                liveValidated.discrepancies.forEach { d ->
                                    Text("• ${d.message}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // Optional Cloud AI Fallback button (only when OCR text exists)
                if (draft.sanitizedOcrText.isNotBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onDraftChange(buildCurrentDraft())
                                    onRequestAiEnhance()
                                },
                                enabled = !isAiBusy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inbody_ai_enhance_btn")
                            ) {
                                if (isAiBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Extracting Missing Fields...")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = beast.gold)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enhance Missing Fields with AI (Redacted)")
                                }
                            }
                            aiStatusNote?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            }
                        }
                    }
                }

                // Section 1: Metadata
                item {
                    SectionHeader("1. REPORT METADATA")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(testDate, { testDate = it }, "Date (YYYY-MM-DD)", isText = true, modifier = Modifier.weight(1.3f))
                        NumTextField(testTime, { testTime = it }, "Time", isText = true, modifier = Modifier.weight(0.9f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(deviceName, { deviceName = it }, "Device", isText = true, modifier = Modifier.weight(1.4f))
                        NumTextField(reportedAge, { reportedAge = it }, "Age", modifier = Modifier.weight(0.8f))
                        NumTextField(heightCm, { heightCm = it }, "Ht cm", modifier = Modifier.weight(1f))
                    }
                }

                // Section 2: Core Body Composition
                item {
                    SectionHeader("2. CORE BODY COMPOSITION")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(weightKg, { weightKg = it }, "Weight kg*", modifier = Modifier.weight(1f).testTag("inbody_field_weight"))
                        NumTextField(bodyFatPct, { bodyFatPct = it }, "Body Fat %", modifier = Modifier.weight(1f).testTag("inbody_field_bf"))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(smmKg, { smmKg = it }, "SMM kg", modifier = Modifier.weight(1f).testTag("inbody_field_smm"))
                        NumTextField(fatMassKg, { fatMassKg = it }, "Fat Mass kg", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(ffmKg, { ffmKg = it }, "FFM kg", modifier = Modifier.weight(1f))
                        NumTextField(tbwL, { tbwL = it }, "TBW L", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(proteinKg, { proteinKg = it }, "Protein kg", modifier = Modifier.weight(1f))
                        NumTextField(mineralsKg, { mineralsKg = it }, "Minerals kg", modifier = Modifier.weight(1f))
                    }
                }

                // Section 3: Obesity & Metabolism
                item {
                    SectionHeader("3. OBESITY, VISCERAL & METABOLISM")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(bmi, { bmi = it }, "BMI", modifier = Modifier.weight(1f))
                        NumTextField(whr, { whr = it }, "WHR", modifier = Modifier.weight(1f))
                        NumTextField(score, { score = it }, "Score /100", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(visceralLvl, { visceralLvl = it }, "Visceral Lvl", modifier = Modifier.weight(1f))
                        NumTextField(visceralArea, { visceralArea = it }, "VFA cm²", modifier = Modifier.weight(1f))
                        NumTextField(waistCm, { waistCm = it }, "Waist cm", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(bmrKcal, { bmrKcal = it }, "BMR kcal", modifier = Modifier.weight(1f))
                        NumTextField(recCal, { recCal = it }, "Rec Cal", modifier = Modifier.weight(1f))
                        NumTextField(smi, { smi = it }, "SMI", modifier = Modifier.weight(1f))
                        NumTextField(ffmi, { ffmi = it }, "FFMI", modifier = Modifier.weight(1f))
                    }
                }

                // Section 4: Hydration & Research BIA
                item {
                    SectionHeader("4. HYDRATION & RESEARCH BIA")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(icwL, { icwL = it }, "ICW L", modifier = Modifier.weight(1f))
                        NumTextField(ecwL, { ecwL = it }, "ECW L", modifier = Modifier.weight(1f))
                        NumTextField(ecwTbw, { ecwTbw = it }, "ECW/TBW", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(phaseAngle, { phaseAngle = it }, "Phase Angle °", modifier = Modifier.weight(1f))
                        NumTextField(bcmKg, { bcmKg = it }, "Body Cell Mass kg", modifier = Modifier.weight(1f))
                    }
                }

                // Section 5: Segmental Breakdown
                item {
                    SectionHeader("5. SEGMENTAL LEAN & FAT (KG)")
                    Text("Segmental Lean (kg)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumTextField(lArmL, { lArmL = it }, "L Arm", modifier = Modifier.weight(1f))
                        NumTextField(rArmL, { rArmL = it }, "R Arm", modifier = Modifier.weight(1f))
                        NumTextField(trunkL, { trunkL = it }, "Trunk", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumTextField(lLegL, { lLegL = it }, "L Leg", modifier = Modifier.weight(1f))
                        NumTextField(rLegL, { rLegL = it }, "R Leg", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Segmental Fat (kg)", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumTextField(lArmF, { lArmF = it }, "L Arm", modifier = Modifier.weight(1f))
                        NumTextField(rArmF, { rArmF = it }, "R Arm", modifier = Modifier.weight(1f))
                        NumTextField(trunkF, { trunkF = it }, "Trunk", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumTextField(lLegF, { lLegF = it }, "L Leg", modifier = Modifier.weight(1f))
                        NumTextField(rLegF, { rLegF = it }, "R Leg", modifier = Modifier.weight(1f))
                    }
                }

                // Section 6: Control Targets (Recommendations Only)
                item {
                    SectionHeader("6. CONTROL TARGETS (RECOMMENDATIONS ONLY)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumTextField(targetWt, { targetWt = it }, "Target Wt kg", modifier = Modifier.weight(1f))
                        NumTextField(fatControl, { fatControl = it }, "Fat Ctrl kg", modifier = Modifier.weight(1f))
                        NumTextField(muscleControl, { muscleControl = it }, "Muscle Ctrl kg", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    NumTextField(notes, { notes = it }, "Notes (optional)", isText = true, modifier = Modifier.fillMaxWidth())
                }

                // Section 7: Historical Trend Table Preview (Isolated from Main Scan!)
                if (draft.historicalSeries.isNotEmpty()) {
                    item {
                        SectionHeader("7. PRINTED HISTORY TABLE (ISOLATED TREND PREVIEW)")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = beast.cardElevated,
                            border = BorderStroke(1.dp, beast.border)
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${draft.historicalSeries.size} historical column(s) isolated cleanly so past weights never overwrite this scan:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.textMuted
                                )
                                draft.historicalSeries.forEach { pt ->
                                    Text(
                                        "${pt.dateLabel}: Wt ${pt.weightKg ?: "—"} kg | SMM ${pt.skeletalMuscleKg ?: "—"} kg | BF ${pt.bodyFatPct ?: "—"}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                if (draft.sanitizedOcrText.isNotBlank()) {
                    item {
                        TextButton(
                            onClick = { showRawOcrSnippet = !showRawOcrSnippet },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (showRawOcrSnippet) "Hide Redacted OCR Text" else "Inspect Redacted OCR Text")
                        }
                        if (showRawOcrSnippet) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = beast.cardElevated,
                                border = BorderStroke(1.dp, beast.border)
                            ) {
                                Text(
                                    draft.sanitizedOcrText.take(1200),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                // Confirmation checkboxes / sync toggles
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Also log Weight / Waist to Body Measurements",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = syncToMeasurements,
                            onCheckedChange = { syncToMeasurements = it },
                            modifier = Modifier.testTag("inbody_sync_measurements_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = verifiedConfirmed,
                            onCheckedChange = { verifiedConfirmed = it },
                            modifier = Modifier.testTag("inbody_verified_checkbox")
                        )
                        Text("Verified against original InBody printout", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            val weightOk = (weightKg.toDoubleOrNull() ?: 0.0) > 0.0
            Button(
                onClick = {
                    val finalized = buildCurrentDraft()
                    onConfirmSave(finalized, saveThumbnailPrivately, syncToMeasurements)
                },
                enabled = weightOk && verifiedConfirmed && !isAiBusy,
                modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_confirm_save_btn")
            ) {
                Text(if (isEditing) "Update Scan" else "Save Confirmed Scan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("inbody_cancel_review_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelSmall,
        color = LocalBeastColors.current.gold,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun NumTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isText: Boolean = false,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isText) KeyboardType.Text else KeyboardType.Decimal
        ),
        modifier = modifier
    )
}
