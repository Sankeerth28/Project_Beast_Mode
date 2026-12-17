package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.QuickLogActivity
import com.example.core.AiNutritionEngine
import com.example.core.BeastCommandRouter
import com.example.core.BeastSmartSuggestionsEngine
import com.example.core.DateUtils
import com.example.core.FuelScannerIntelligence
import com.example.core.InBodyScannerEngine
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.ai.BeastAiInBodyService
import com.example.data.ai.BeastAiNutritionService
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.data.nutrition.BarcodeProductLookupService
import com.example.ui.components.AiMealReviewCard
import com.example.ui.scanner.FuelCaptureMode
import com.example.ui.scanner.FuelImagePipeline
import com.example.ui.scanner.FuelScannerActionStrip
import com.example.ui.scanner.FuelScannerCameraOverlay
import com.example.ui.scanner.InBodyDocumentPipeline
import com.example.ui.theme.LocalBeastColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLogScreen(
    initialMode: String,
    initialPrefill: String,
    sharedImageUri: Uri?,
    isUnlocked: Boolean,
    repository: BeastRepository,
    loggingService: BeastCentralLoggingService,
    aiNutritionService: BeastAiNutritionService,
    decodeBitmap: (Uri) -> Bitmap?,
    onRequestUnlock: () -> Unit,
    onOpenFullAppRoute: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalBeastColors.current
    val scope = rememberCoroutineScope()

    var activeMode by remember(initialMode) {
        mutableStateOf(
            if (initialMode == QuickLogActivity.MODE_SCAN_BARCODE) QuickLogActivity.MODE_SCAN_LABEL else initialMode
        )
    }
    var commandText by remember(initialPrefill) { mutableStateOf(initialPrefill) }
    var pendingReview by remember { mutableStateOf<AiNutritionEngine.ParsedMealReview?>(null) }
    var reviewStatus by remember { mutableStateOf("") }
    var barcodeLookupResult by remember { mutableStateOf<BarcodeProductLookupService.ProductLookupResult?>(null) }
    var detailedOcrPreview by remember { mutableStateOf<FuelScannerIntelligence.DetailedNutritionLabel?>(null) }
    var prefillBarcodeForOcr by remember { mutableStateOf("") }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var canUndo by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var pickPhotoPurpose by remember { mutableStateOf("MEAL") } // MEAL or OCR
    var cameraCaptureMode by remember { mutableStateOf<FuelCaptureMode?>(null) }
    var autoCameraTriggered by remember(initialMode) { mutableStateOf(false) }
    var showPhotoConsentDialog by remember { mutableStateOf(false) }
    var pendingConsentPhotoSource by remember { mutableStateOf<String?>(null) } // "CAMERA" or "GALLERY"

    val settings by repository.settings.collectAsStateWithLifecycle(initialValue = AppSettingsEntity())
    val profile by repository.profile.collectAsStateWithLifecycle(initialValue = null)
    val goals by repository.goals.collectAsStateWithLifecycle(initialValue = null)
    val personalization by repository.personalizationProfile.collectAsStateWithLifecycle(initialValue = null)
    val foods by repository.foods.collectAsStateWithLifecycle(initialValue = emptyList())
    val foodLogs by repository.foodLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val waterLogs by repository.waterLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val savedCombos by repository.savedMealCombos.collectAsStateWithLifecycle(initialValue = emptyList())
    val barcodes by repository.packagedFoodBarcodes.collectAsStateWithLifecycle(initialValue = emptyList())
    val recipes by repository.recipes.collectAsStateWithLifecycle(initialValue = emptyList())
    val draftSession by repository.activeDraftSession.collectAsStateWithLifecycle(initialValue = null)
    val allSets by repository.allSets.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by repository.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val supplements by repository.supplements.collectAsStateWithLifecycle(initialValue = emptyList())
    val suppLogs by repository.supplementLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val expenses by repository.expenses.collectAsStateWithLifecycle(initialValue = emptyList())
    val recoveryLogs by repository.recoveryLogs.collectAsStateWithLifecycle(initialValue = emptyList())
    val inBodyReports by repository.inBodyReports.collectAsStateWithLifecycle(initialValue = emptyList())
    val aiInBodyService = remember { BeastAiInBodyService() }
    val inBodyWorkflow = rememberInBodyScannerWorkflow(
        existingReports = inBodyReports,
        defaultHeightCm = profile?.heightCm,
        aiInBodyOptedIn = settings?.aiInBodyEnabled == true && settings?.aiInBodyConsent == true,
        onSetAiInBodyConsent = { enabled ->
            scope.launch(Dispatchers.IO) {
                val cur = repository.dao.getSettingsOnce() ?: AppSettingsEntity()
                repository.dao.upsertSettings(
                    cur.copy(
                        aiInBodyEnabled = enabled,
                        aiInBodyConsent = enabled,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        },
        onEnhanceWithAi = { rawOcrText, draft, onResult ->
            scope.launch {
                val redacted = InBodyScannerEngine.redactPiiForCloudAi(rawOcrText)
                val res = withContext(Dispatchers.IO) {
                    aiInBodyService.enhanceMissingFields(redacted, draft, repository.dao)
                }
                onResult(res.draft, res.statusMessage)
            }
        },
        onSaveScanAtomic = { report, attachBitmap, syncToMeasurements, replaceExistingId, onDone ->
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val photoPath = if (attachBitmap != null) {
                        BackupExportManager.saveCompressedPrivateBitmap(context, attachBitmap, folder = "inbody_scans")
                    } else null
                    val finalReport = if (photoPath != null) report.copy(photoPath = photoPath) else report
                    val saveRes = loggingService.saveInBodyScanAtomic(
                        report = finalReport,
                        syncToMeasurements = syncToMeasurements,
                        replaceExistingId = replaceExistingId
                    )
                    InBodyDocumentPipeline.clearAllTempCache(context)
                    saveRes
                }
                if (res.success && res.undoAvailable) {
                    canUndo = true
                }
                feedbackBanner = res.message
                onDone(res.success, res.message)
            }
        },
        onStatusMessage = { msg -> feedbackBanner = msg }
    )

    val today = remember { DateUtils.todayIso() }
    val diet = profile?.dietaryPreference.orEmpty()
    val allergies = listOf(profile?.allergies.orEmpty(), personalization?.allergiesCsv.orEmpty())
        .filter { it.isNotBlank() }.joinToString(",")
    val effectiveAge = PersonalizationEngine.computeAgeFromDob(personalization?.dateOfBirthIso.orEmpty()) ?: (profile?.age ?: 25)
    val safetyFlags = PersonalizationEngine.parseCsvSet(personalization?.safetyFlagsCsv.orEmpty())
    val safetyEval = PersonalizationEngine.evaluateSafetyGuardrails(effectiveAge, safetyFlags)
    val edSafety = safetyEval.blocksAutoCaloriePrescription || safetyEval.isUnder18
    val todayWaterMl = remember(waterLogs, today) { waterLogs.filter { it.localDate == today }.sumOf { it.amountMl } }
    val waterTargetMl = goals?.waterTargetMl ?: 3000
    val widgetCfg = remember(context) { WidgetPreferencesStore.loadConfig(context) }

    val focusedSet = remember(draftSession, allSets) {
        val id = draftSession?.id ?: return@remember null
        val s = allSets.filter { it.sessionId == id }.sortedWith(compareBy({ it.exerciseOrder }, { it.setNumber }))
        s.firstOrNull { !it.isCompleted } ?: s.lastOrNull()
    }
    val focusedExercise = remember(focusedSet, exercises) {
        focusedSet?.let { fs -> exercises.firstOrNull { it.id == fs.exerciseId } }
    }
    val previousPerfLabel = remember(focusedSet, focusedExercise, allSets, widgetCfg.weightUnit) {
        val fs = focusedSet ?: return@remember null
        val prev = allSets
            .filter { it.exerciseId == fs.exerciseId && it.isCompleted && !it.isWarmup && it.id != fs.id }
            .maxByOrNull { it.timestamp }
            ?: return@remember null
        com.example.widgets.BeastWidgetSnapshotLoader.formatSetSummary(prev, widgetCfg.weightUnit, focusedExercise)
    }

    val smartSuggestions = remember(foodLogs, savedCombos, foods, waterLogs, allSets, expenses, recoveryLogs, today, effectiveAge) {
        val todayProt = foodLogs.filter { it.localDate == today }.sumOf { it.proteinG }
        BeastSmartSuggestionsEngine.buildSuggestions(
            foodLogs = foodLogs,
            savedCombos = savedCombos,
            foods = foods,
            waterLogs = waterLogs,
            workoutSets = allSets,
            expenses = expenses,
            recoveryLogs = recoveryLogs,
            todayIso = today,
            dietaryPreference = diet,
            allergiesCsv = allergies,
            safetyFlagsCsv = personalization?.safetyFlagsCsv.orEmpty(),
            remainingProteinG = (goals?.proteinTargetG ?: 120) - todayProt,
            remainingWaterMl = (waterTargetMl - todayWaterMl).coerceAtLeast(0),
            ageYears = effectiveAge
        )
    }

    fun runCommandOrMealPreview(raw: String, preferCloudAi: Boolean = false) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        scope.launch {
            isBusy = true
            try {
                if (activeMode == QuickLogActivity.MODE_AI_MEAL || activeMode == QuickLogActivity.MODE_VOICE_MEAL || preferCloudAi) {
                    val res = withContext(Dispatchers.IO) {
                        aiNutritionService.analyzeMealText(
                            input = trimmed,
                            dao = repository.dao,
                            catalog = foods,
                            foodLogs = foodLogs,
                            savedCombos = savedCombos,
                            dietaryPreference = diet,
                            allergiesCsv = allergies,
                            preferCloudAi = preferCloudAi,
                            recipes = recipes,
                            packagedFoods = barcodes
                        )
                    }
                    pendingReview = res.review
                    reviewStatus = res.statusMessage
                } else {
                    val plan = BeastCommandRouter.route(
                        rawCommand = trimmed,
                        catalog = foods,
                        foodLogs = foodLogs,
                        savedCombos = savedCombos,
                        dietaryPreference = diet,
                        allergiesCsv = allergies,
                        todayIso = today,
                        recipes = recipes,
                        packagedFoods = barcodes
                    )
                    when (plan) {
                        is BeastCommandRouter.CommandPlan.LogWater -> {
                            val r = withContext(Dispatchers.IO) { loggingService.logHydration(plan.amountMl) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.LogWorkoutSet -> {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logCurrentActiveSet(plan.weightKg, plan.reps, plan.rir)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.StartWorkout -> {
                            val r = withContext(Dispatchers.IO) { loggingService.startOrResumeTodaysWorkout(plan.mode) }
                            feedbackBanner = r.message
                            activeMode = QuickLogActivity.MODE_WORKOUT_SET
                        }
                        is BeastCommandRouter.CommandPlan.LogSleep -> {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logSleepAndRecovery(sleepHours = plan.durationHours, sleepQuality = plan.quality)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.LogCardio -> {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logCardioQuick(plan.activityType, plan.minutes)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.LogSupplement -> {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.markSupplementTaken(queryName = plan.supplementQuery)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.LogExpense -> {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logExpenseQuick(plan.amountInr, plan.category, plan.description)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                        is BeastCommandRouter.CommandPlan.ReviewMeal -> {
                            pendingReview = plan.review
                            reviewStatus = "Parsed locally — review portions and confirm to save."
                        }
                        is BeastCommandRouter.CommandPlan.OpenQuickLogMode -> {
                            activeMode = plan.mode
                            feedbackBanner = plan.summary
                        }
                    }
                }
            } finally {
                isBusy = false
            }
        }
    }

    fun handleBitmap(bmp: Bitmap, purpose: String, ensurePhotoConsent: Boolean = false) {
        scope.launch {
            isBusy = true
            try {
                if (purpose == "OCR") {
                    val text = FuelImagePipeline.recognizeLabelTextOnDevice(bmp)
                    detailedOcrPreview = FuelScannerIntelligence.parseDetailedNutritionLabel(text)
                    activeMode = QuickLogActivity.MODE_SCAN_LABEL
                } else {
                    if (ensurePhotoConsent) {
                        withContext(Dispatchers.IO) {
                            val cur = repository.dao.getSettingsOnce() ?: AppSettingsEntity()
                            if (!cur.aiMealPhotoEnabled || !cur.aiMealPhotoConsent) {
                                repository.dao.upsertSettings(cur.copy(aiMealPhotoEnabled = true, aiMealPhotoConsent = true))
                            }
                        }
                    }
                    val res = withContext(Dispatchers.IO) {
                        aiNutritionService.analyzeMealPhoto(
                            bitmap = bmp,
                            optionalNote = commandText,
                            dao = repository.dao,
                            catalog = foods,
                            dietaryPreference = diet,
                            allergiesCsv = allergies
                        )
                    }
                    pendingReview = res.review
                    reviewStatus = res.statusMessage
                }
            } catch (e: Exception) {
                feedbackBanner = "Image scan failed: ${e.localizedMessage?.take(60) ?: "error"}"
            } finally {
                isBusy = false
            }
        }
    }

    fun handlePhotoUri(uri: Uri, purpose: String) {
        scope.launch {
            isBusy = true
            val bmp = withContext(Dispatchers.IO) { decodeBitmap(uri) }
            if (bmp == null) {
                isBusy = false
                feedbackBanner = "Could not open selected image."
                return@launch
            }
            handleBitmap(bmp, purpose)
        }
    }

    fun runBarcodeLookup(rawCode: String) {
        scope.launch {
            isBusy = true
            try {
                val lookup = BarcodeProductLookupService.lookupBarcode(
                    rawBarcode = rawCode,
                    dao = repository.dao,
                    allowExternalOpenFoodFacts = true
                )
                barcodeLookupResult = lookup
                prefillBarcodeForOcr = lookup.normalizedBarcode
                val found = lookup.product
                if (found != null) {
                    val item = AiNutritionEngine.reviewItemFromPackagedBarcode(
                        barcodeItem = found,
                        servings = 1.0,
                        dietaryPreference = diet,
                        allergiesCsv = allergies
                    )
                    pendingReview = AiNutritionEngine.ParsedMealReview(
                        originalInput = found.productName,
                        targetDateIso = today,
                        mealCategory = item.mealCategory,
                        items = listOf(item),
                        overallSource = AiNutritionEngine.NutritionDataSource.BARCODE_LOCAL
                    )
                    reviewStatus = lookup.message
                } else {
                    feedbackBanner = lookup.message
                }
            } finally {
                isBusy = false
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePhotoUri(uri, pickPhotoPurpose)
    }

    fun requestMealCameraCapture() {
        if (settings?.aiMealPhotoEnabled == true && settings?.aiMealPhotoConsent == true) {
            cameraCaptureMode = FuelCaptureMode.MEAL_PHOTO
        } else {
            pendingConsentPhotoSource = "CAMERA"
            showPhotoConsentDialog = true
        }
    }

    fun requestMealGalleryPick() {
        if (settings?.aiMealPhotoEnabled == true && settings?.aiMealPhotoConsent == true) {
            pickPhotoPurpose = "MEAL"
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            pendingConsentPhotoSource = "GALLERY"
            showPhotoConsentDialog = true
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                commandText = spoken
                runCommandOrMealPreview(spoken, preferCloudAi = false)
            }
        }
    }

    fun launchSystemVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak meal or command (e.g., 2 boiled eggs & 1 banana)")
        }
        runCatching { voiceLauncher.launch(i) }.onFailure {
            feedbackBanner = "System voice recognizer unavailable on this device. Type your command instead."
        }
    }

    // Handle shared image, widget camera deep-links, or initial prefill text cleanly once unlocked
    LaunchedEffect(sharedImageUri, isUnlocked) {
        if (isUnlocked && sharedImageUri != null) {
            handlePhotoUri(sharedImageUri, "MEAL")
        }
    }
    LaunchedEffect(initialMode, isUnlocked, sharedImageUri) {
        if (isUnlocked && !autoCameraTriggered && sharedImageUri == null) {
            when (initialMode) {
                QuickLogActivity.MODE_PHOTO_MEAL -> {
                    autoCameraTriggered = true
                    requestMealCameraCapture()
                }
                QuickLogActivity.MODE_SCAN_BARCODE -> {
                    autoCameraTriggered = true
                    cameraCaptureMode = FuelCaptureMode.BARCODE
                }
                QuickLogActivity.MODE_SCAN_LABEL -> {
                    autoCameraTriggered = true
                    cameraCaptureMode = FuelCaptureMode.NUTRITION_LABEL
                }
            }
        }
    }
    LaunchedEffect(initialPrefill, initialMode, isUnlocked) {
        if (isUnlocked && initialPrefill.isNotBlank() && pendingReview == null) {
            runCommandOrMealPreview(initialPrefill, preferCloudAi = false)
        }
    }

    if (!isUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Biometric Lock", tint = colors.gold, modifier = Modifier.size(44.dp))
                Text("Protected Quick Log", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Authenticate with device lock or biometrics to access protected health & personal logs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
                Button(onClick = onRequestUnlock) { Text("Unlock") }
                OutlinedButton(onClick = onClose) { Text("Close") }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("UNIVERSAL QUICK LOG", style = MaterialTheme.typography.labelSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                        Text("Less Logging. More Living.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("quick_log_close_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "Close Quick Log")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode pills
            val modeTabs = listOf(
                QuickLogActivity.MODE_COMMAND to "Command",
                QuickLogActivity.MODE_AI_MEAL to "AI Meal",
                QuickLogActivity.MODE_HYDRATION to "Water",
                QuickLogActivity.MODE_WORKOUT_SET to "Set",
                QuickLogActivity.MODE_SCAN_LABEL to "Scan",
                QuickLogActivity.MODE_SUPPLEMENTS to "Supps",
                QuickLogActivity.MODE_SLEEP_RECOVERY to "Recovery",
                QuickLogActivity.MODE_BODY to "Body",
                QuickLogActivity.MODE_INBODY to "InBody",
                QuickLogActivity.MODE_EXPENSE to "Expense",
                QuickLogActivity.MODE_CARDIO to "Cardio",
                QuickLogActivity.MODE_JOURNAL to "Journal"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modeTabs.forEach { (key, label) ->
                    FilterChip(
                        selected = activeMode == key,
                        onClick = { activeMode = key },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Instant feedback + universal 1-tap Undo banner
            feedbackBanner?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardElevated,
                    border = BorderStroke(1.dp, colors.lime.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (canUndo) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val r = withContext(Dispatchers.IO) { loggingService.undoLatestQuickLog() }
                                        feedbackBanner = r.message
                                        canUndo = false
                                    }
                                },
                                modifier = Modifier.testTag("quick_log_undo_btn")
                            ) {
                                Text("UNDO", color = colors.gold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Universal Natural Language / Voice / Photo Bar (shown on Command, AI Meal, Voice, Photo modes)
            if (activeMode in setOf(QuickLogActivity.MODE_COMMAND, QuickLogActivity.MODE_AI_MEAL, QuickLogActivity.MODE_VOICE_MEAL, QuickLogActivity.MODE_PHOTO_MEAL)) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    label = { Text("Type or speak meal / command") },
                    placeholder = { Text("e.g., 2 boiled eggs & 1 banana, or Log 500 ml water") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_log_command_input"),
                    trailingIcon = {
                        IconButton(
                            onClick = { runCommandOrMealPreview(commandText, preferCloudAi = false) },
                            modifier = Modifier.testTag("quick_log_submit_btn")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Parse command", tint = colors.gold)
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { launchSystemVoice() },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Voice", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = { runCommandOrMealPreview(commandText, preferCloudAi = true) },
                        enabled = commandText.isNotBlank() && !isBusy,
                        modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text("AI Parse", style = MaterialTheme.typography.labelSmall)
                    }
                }
                FuelScannerActionStrip(
                    isBusy = isBusy,
                    onCaptureMealPhoto = { requestMealCameraCapture() },
                    onScanBarcode = {
                        activeMode = QuickLogActivity.MODE_SCAN_LABEL
                        cameraCaptureMode = FuelCaptureMode.BARCODE
                    },
                    onScanNutritionLabel = {
                        activeMode = QuickLogActivity.MODE_SCAN_LABEL
                        cameraCaptureMode = FuelCaptureMode.NUTRITION_LABEL
                    },
                    onSelectFromGallery = { requestMealGalleryPick() }
                )
                Text(
                    "Camera buttons open live rear-camera capture directly; Gallery is separate and explicit. Offline parsing runs first before optional cloud AI.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }

            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Editable Meal Review Card (mandatory confirmation before saving!)
            pendingReview?.let { rev ->
                AiMealReviewCard(
                    review = rev,
                    statusMessage = reviewStatus,
                    edSafetyActive = edSafety,
                    onToggleItem = { itemId ->
                        pendingReview = rev.copy(items = rev.items.map {
                            if (it.itemId == itemId) it.copy(isSelected = !it.isSelected) else it
                        })
                    },
                    onScaleItemGrams = { itemId, grams ->
                        pendingReview = rev.copy(items = rev.items.map {
                            if (it.itemId == itemId) AiNutritionEngine.scaleReviewItemGrams(it, grams) else it
                        })
                    },
                    onApplyClarification = { itemId, opt ->
                        pendingReview = rev.copy(items = rev.items.map {
                            if (it.itemId == itemId) AiNutritionEngine.applyClarificationToItem(it, opt, foods) else it
                        })
                    },
                    onConfirmSave = { comboName ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.confirmMealReview(rev, saveAsComboName = comboName)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                            if (r.success) {
                                pendingReview = null
                                commandText = ""
                            }
                        }
                    },
                    onDismiss = { pendingReview = null },
                    onEditItemMacros = { itemId, kcal, prot, grams ->
                        pendingReview = rev.copy(items = rev.items.map {
                            if (it.itemId == itemId) {
                                AiNutritionEngine.updateItemMacrosInline(it, kcal = kcal, proteinG = prot, grams = grams)
                            } else it
                        })
                    }
                )
            }

            // Contextual panels
            when (activeMode) {
                QuickLogActivity.MODE_HYDRATION -> QuickHydrationPanel(
                    todayWaterMl = todayWaterMl,
                    waterTargetMl = waterTargetMl,
                    bottleSizeMl = widgetCfg.bottleSizeMl,
                    onAddWater = { ml ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.logHydration(ml) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onUndoWater = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.undoLastHydration() }
                            feedbackBanner = r.message
                            canUndo = false
                        }
                    }
                )
                QuickLogActivity.MODE_WORKOUT_SET, QuickLogActivity.MODE_WORKOUT_FINISH -> QuickWorkoutSetPanel(
                    draftSession = draftSession,
                    focusedSet = focusedSet,
                    focusedExercise = focusedExercise,
                    finishConfirmMode = activeMode == QuickLogActivity.MODE_WORKOUT_FINISH,
                    onStartWorkout = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.startOrResumeTodaysWorkout() }
                            feedbackBanner = r.message
                        }
                    },
                    onLogSet = { submission ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logCurrentActiveSet(
                                    weightOverrideKg = submission.weightKg,
                                    repsOverride = submission.reps,
                                    durationOverrideSec = submission.durationSec,
                                    distanceOverrideMeters = submission.distanceMeters,
                                    bandTensionOverride = submission.bandColorOrTension,
                                    leftRepsOverride = submission.leftReps,
                                    rightRepsOverride = submission.rightReps,
                                    leftDurationOverrideSec = submission.leftDurationSec,
                                    rightDurationOverrideSec = submission.rightDurationSec
                                )
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onUndoSet = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.undoLastActiveSet() }
                            feedbackBanner = r.message
                        }
                    },
                    onNextExercise = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.moveToNextExercise() }
                            feedbackBanner = r.message
                        }
                    },
                    onTogglePause = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.togglePauseActiveWorkout() }
                            feedbackBanner = r.message
                        }
                    },
                    onConfirmFinish = { notes ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.finishActiveWorkoutConfirmed(notes) }
                            feedbackBanner = r.message
                            if (r.success) activeMode = QuickLogActivity.MODE_COMMAND
                        }
                    },
                    previousPerfLabel = previousPerfLabel
                )
                QuickLogActivity.MODE_SCAN_LABEL -> QuickBarcodeAndLabelPanel(
                    barcodes = barcodes,
                    barcodeLookupResult = barcodeLookupResult,
                    detailedOcrPreview = detailedOcrPreview,
                    prefillBarcodeForOcr = prefillBarcodeForOcr,
                    onScanBarcodeCamera = { cameraCaptureMode = FuelCaptureMode.BARCODE },
                    onScanLabelCamera = { cameraCaptureMode = FuelCaptureMode.NUTRITION_LABEL },
                    onPickLabelFromGallery = {
                        pickPhotoPurpose = "OCR"
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onLookupBarcode = { rawCode -> runBarcodeLookup(rawCode) },
                    onStartManualCreateForBarcode = { code ->
                        prefillBarcodeForOcr = code
                        detailedOcrPreview = FuelScannerIntelligence.parseDetailedNutritionLabel("").copy(
                            productNameHint = "",
                            summary = "Enter the nutrition facts printed on the package to save barcode $code locally for instant future scans."
                        )
                    },
                    onDismissBarcodeLookup = { barcodeLookupResult = null },
                    onDismissDetailedOcr = { detailedOcrPreview = null },
                    onSavePackagedFood = { entity ->
                        scope.launch {
                            withContext(Dispatchers.IO) { loggingService.savePackagedFoodBarcode(entity) }
                            val item = AiNutritionEngine.reviewItemFromPackagedBarcode(entity, 1.0, dietaryPreference = diet, allergiesCsv = allergies)
                            pendingReview = AiNutritionEngine.ParsedMealReview(
                                originalInput = entity.productName,
                                targetDateIso = today,
                                mealCategory = item.mealCategory,
                                items = listOf(item),
                                overallSource = AiNutritionEngine.NutritionDataSource.LABEL_OCR
                            )
                            reviewStatus = "Saved '${entity.productName}' locally. Confirm to log to today's meals."
                            detailedOcrPreview = null
                            barcodeLookupResult = null
                        }
                    }
                )
                QuickLogActivity.MODE_PRIVATE_WELLNESS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Protected Private Wellness", style = MaterialTheme.typography.titleSmall, color = colors.gold, fontWeight = FontWeight.Bold)
                        Text(
                            "Sensitive wellness records are kept strictly inside the encrypted private module.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Button(
                            onClick = { onOpenFullAppRoute("womens_health") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Private Wellness Centre")
                        }
                    }
                }
                QuickLogActivity.MODE_INBODY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        InBodyAcquisitionRow(controller = inBodyWorkflow)
                        val latestScan = inBodyReports.firstOrNull()
                        if (latestScan != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.cardBg,
                                border = BorderStroke(1.dp, colors.border)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "LATEST SCAN: ${latestScan.deviceName} • ${latestScan.testDate}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.gold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Weight: ${latestScan.weightKg} kg • BF: ${latestScan.bodyFatPct ?: "—"}% • SMM: ${latestScan.skeletalMuscleKg ?: "—"} kg",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenFullAppRoute("inbody") },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("quick_log_open_observatory_btn")
                        ) {
                            Text("Open Evolution Observatory & Segmental Map")
                        }
                    }
                }
                QuickLogActivity.MODE_SUPPLEMENTS,
                QuickLogActivity.MODE_BODY,
                QuickLogActivity.MODE_SLEEP_RECOVERY,
                QuickLogActivity.MODE_EXPENSE,
                QuickLogActivity.MODE_CARDIO,
                QuickLogActivity.MODE_JOURNAL -> QuickSupplementsAndRecoveryPanel(
                    mode = activeMode,
                    activeSupplements = supplements.filter { it.isActive },
                    takenTodayIds = suppLogs.filter { it.localDate == today && it.taken }.map { it.supplementId }.toSet(),
                    onTakeSupplement = { id ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.markSupplementTaken(supplementId = id) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onLogSleepRecovery = { hrs, soreness, energy, restDay ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) {
                                loggingService.logSleepAndRecovery(sleepHours = hrs, soreness = soreness, energy = energy, markRestDay = restDay)
                            }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onLogBody = { w, waist ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.logBodyMeasurementQuick(w, waist) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onLogExpense = { amt, cat, note ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.logExpenseQuick(amt, cat, note) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onLogCardio = { act, mins ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.logCardioQuick(act, mins) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    },
                    onLogJournal = { note ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { loggingService.logJournalQuick(note) }
                            feedbackBanner = r.message
                            canUndo = r.undoAvailable
                        }
                    }
                )
            }

            // Smart Suggestions Strip (history-driven, diet/allergy/safety compliant, never auto-logs)
            if (smartSuggestions.isNotEmpty() && pendingReview == null) {
                Text(
                    "SMART SUGGESTIONS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.gold,
                    fontWeight = FontWeight.Bold
                )
                smartSuggestions.forEach { sug ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardBg,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sug.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(sug.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                            }
                            TextButton(
                                onClick = {
                                    if (sug.commandPayload.isNotBlank()) {
                                        commandText = sug.commandPayload
                                        runCommandOrMealPreview(sug.commandPayload, preferCloudAi = false)
                                    } else {
                                        activeMode = sug.quickLogMode
                                    }
                                }
                            ) {
                                Text(sug.actionLabel, color = colors.lime, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Live CameraX Fuel Scanner Overlay (Meal Photo / Live Barcode / Nutrition Label)
    cameraCaptureMode?.let { mode ->
        FuelScannerCameraOverlay(
            mode = mode,
            onImageConfirmed = { bmp ->
                cameraCaptureMode = null
                if (mode == FuelCaptureMode.NUTRITION_LABEL) {
                    handleBitmap(bmp, "OCR")
                } else {
                    handleBitmap(bmp, "MEAL", ensurePhotoConsent = true)
                }
            },
            onBarcodeDetected = { digits ->
                cameraCaptureMode = null
                activeMode = QuickLogActivity.MODE_SCAN_LABEL
                runBarcodeLookup(digits)
            },
            onSwitchToManualBarcode = {
                cameraCaptureMode = null
                activeMode = QuickLogActivity.MODE_SCAN_LABEL
            },
            onSelectFromGalleryExplicit = {
                cameraCaptureMode = null
                pickPhotoPurpose = if (mode == FuelCaptureMode.NUTRITION_LABEL) "OCR" else "MEAL"
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { cameraCaptureMode = null }
        )
    }

    if (showPhotoConsentDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoConsentDialog = false },
            title = { Text("Enable Optional AI Meal Photo?") },
            text = {
                Text(
                    "Meal photo analysis is OFF by default. When enabled, captured meal photos are analyzed transiently (temp files are deleted automatically) to estimate calories and macros for your review. You can keep barcode scanning and nutrition label OCR 100% on-device without enabling this.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    val src = pendingConsentPhotoSource
                    showPhotoConsentDialog = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val cur = repository.dao.getSettingsOnce() ?: AppSettingsEntity()
                            repository.dao.upsertSettings(cur.copy(aiMealPhotoEnabled = true, aiMealPhotoConsent = true))
                        }
                        if (src == "GALLERY") {
                            pickPhotoPurpose = "MEAL"
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            cameraCaptureMode = FuelCaptureMode.MEAL_PHOTO
                        }
                    }
                }) {
                    Text(if (pendingConsentPhotoSource == "GALLERY") "Enable & Open Gallery" else "Enable & Open Camera")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPhotoConsentDialog = false }) { Text("Keep Offline") }
            }
        )
    }
}
