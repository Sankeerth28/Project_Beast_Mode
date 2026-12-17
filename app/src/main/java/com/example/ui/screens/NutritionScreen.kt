package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.QuickLogActivity
import com.example.core.AiNutritionEngine
import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.core.DateUtils
import com.example.core.FuelScannerIntelligence
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedNutritionEngine
import com.example.data.ai.BeastCoachEngine
import com.example.data.db.FoodItemEntity
import com.example.data.db.RecipeEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.AiMealReviewCard
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastEmptyState
import com.example.ui.components.BeastMetricRing
import com.example.ui.scanner.BarcodeLookupStatusCard
import com.example.ui.scanner.DetailedNutritionLabelReviewCard
import com.example.ui.scanner.FuelCaptureMode
import com.example.ui.scanner.FuelScannerActionStrip
import com.example.ui.scanner.FuelScannerCameraOverlay
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private data class RecipeDraftIngredient(
    val food: FoodItemEntity,
    val grams: Double
)

@Composable
fun NutritionScreen(
    state: BeastAppState,
    viewModel: BeastViewModel
) {
    val beast = LocalBeastColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Today", "Indian Foods", "Recipes", "Meal Plans", "Protein & ₹ Budget")

    var activeDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var selectedMealCat by remember { mutableStateOf("Breakfast") }
    var foodSearch by remember { mutableStateOf("") }
    var householdOnlyFilter by remember { mutableStateOf(false) }
    val activeDiet = remember(state.profile.dietaryPreference) {
        state.profile.dietaryPreference.ifBlank { "Vegetarian" }
    }
    val activeAllergies = remember(state.personalizationProfile?.allergiesCsv, state.profile.allergies) {
        state.personalizationProfile?.allergiesCsv?.ifBlank { state.profile.allergies } ?: state.profile.allergies
    }
    var matchDietAndAllergies by remember { mutableStateOf(true) }

    var foodToLog by remember { mutableStateOf<FoodItemEntity?>(null) }
    var foodToEdit by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCustomFoodDialog by remember { mutableStateOf(false) }
    var showRecipeBuilder by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val pendingAiReview by viewModel.pendingAiMealReview.collectAsStateWithLifecycle()
    val pendingBarcodeLookup by viewModel.pendingBarcodeLookup.collectAsStateWithLifecycle()
    val pendingDetailedOcr by viewModel.pendingDetailedOcrLabel.collectAsStateWithLifecycle()
    val aiMealStatus by viewModel.aiMealStatusMessage.collectAsStateWithLifecycle()
    val aiMealLoading by viewModel.aiMealLoading.collectAsStateWithLifecycle()
    val quickUndoAvailable by viewModel.quickLogUndoAvailable.collectAsStateWithLifecycle()
    var aiMealInput by remember { mutableStateOf("") }
    var cameraCaptureMode by remember { mutableStateOf<FuelCaptureMode?>(null) }
    var galleryPickPurpose by remember { mutableStateOf("MEAL") } // "MEAL" or "OCR"
    var pendingConsentPhotoSource by remember { mutableStateOf<String?>(null) } // "CAMERA" or "GALLERY"
    var prefillBarcodeForOcr by remember { mutableStateOf("") }
    var manualBarcodeEntryDialog by remember { mutableStateOf(false) }
    var manualBarcodeInput by remember { mutableStateOf("") }

    val edSafetyActive = remember(state.personalizationProfile?.safetyFlagsCsv) {
        PersonalizationEngine.FLAG_ED_SUPPORT in PersonalizationEngine.parseCsvSet(
            state.personalizationProfile?.safetyFlagsCsv.orEmpty()
        )
    }
    val smartShortcuts = remember(
        state.foodLogs, state.savedMealCombos, activeDate, selectedMealCat, activeDiet, activeAllergies
    ) {
        AiNutritionEngine.buildSmartMealShortcuts(
            foodLogs = state.foodLogs,
            savedCombos = state.savedMealCombos,
            todayIso = activeDate,
            currentMealCategory = selectedMealCat,
            dietaryPreference = activeDiet,
            allergiesCsv = activeAllergies,
            limit = 5
        )
    }

    // Ascension 2.0 + Phase 6.2: Optional Voice Food Logging (zero RECORD_AUDIO permission via RecognizerIntent)
    var spokenTextDraft by remember { mutableStateOf<String?>(null) }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                aiMealInput = spoken
                viewModel.analyzeMealTextForReview(
                    input = spoken,
                    preferCloudAi = state.settings.aiCoachEnabled && state.settings.aiConsentGranted,
                    mealCategory = selectedMealCat,
                    targetDateIso = activeDate
                )
            }
        }
    }

    // Ascension 2.0 + Phase 6.2: Explicit Gallery Picker (separated strictly from live CameraX capture!)
    var showAiPhotoConsentDialog by remember { mutableStateOf(false) }
    var aiPhotoAnalyzing by remember { mutableStateOf(false) }
    var aiPhotoEstimate by remember { mutableStateOf<BeastCoachEngine.MealPhotoEstimate?>(null) }
    var aiPhotoError by remember { mutableStateOf<String?>(null) }
    val mealPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            aiPhotoError = null
            if (galleryPickPurpose == "OCR") {
                viewModel.parseNutritionLabelUriForReview(uri)
            } else {
                viewModel.analyzeMealPhotoForReview(
                    sourceUri = uri,
                    mealCategory = selectedMealCat,
                    targetDateIso = activeDate
                )
            }
        }
    }

    fun requestMealCameraCapture() {
        if (state.settings.aiMealPhotoEnabled && state.settings.aiMealPhotoConsent) {
            cameraCaptureMode = FuelCaptureMode.MEAL_PHOTO
        } else {
            pendingConsentPhotoSource = "CAMERA"
            showAiPhotoConsentDialog = true
        }
    }

    fun requestMealGalleryPick() {
        if (state.settings.aiMealPhotoEnabled && state.settings.aiMealPhotoConsent) {
            galleryPickPurpose = "MEAL"
            mealPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            pendingConsentPhotoSource = "GALLERY"
            showAiPhotoConsentDialog = true
        }
    }

    val dayLogs = remember(state.foodLogs, activeDate) {
        state.foodLogs.filter { it.localDate == activeDate }
    }
    val totalKcal = dayLogs.sumOf { it.kcal }
    val totalProt = dayLogs.sumOf { it.proteinG }
    val totalCarbs = dayLogs.sumOf { it.carbsG }
    val totalFat = dayLogs.sumOf { it.fatG }
    val totalFibre = dayLogs.sumOf { it.fibreG }

    // 7-day real nutrition averages ending on activeDate
    val sevenDayCutoff = remember(activeDate) { DateUtils.addDays(activeDate, -6) }
    val sevenDayGrouped = remember(state.foodLogs, activeDate) {
        state.foodLogs.filter { it.localDate in sevenDayCutoff..activeDate }.groupBy { it.localDate }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("HOUSEHOLD NUTRITION ENGINE", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                    Text(
                        "Fuel & Indian Protein",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("nutrition_heading")
                    )
                }
                TextButton(onClick = { viewModel.copyYesterdayMeals(activeDate) }) {
                    Text("Copy Yesterday", color = beast.lime)
                }
            }
            Spacer(Modifier.height(6.dp))
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.testTag("nutrition_tab_$idx")
                    )
                }
            }
        }

        when (selectedTab) {
            // TAB 0: DAILY TRACKER + 7-DAY AVERAGES
            0 -> {
                val mealCategories = listOf("Pre-Workout", "Breakfast", "Morning Snack", "Lunch", "Evening Snack", "Dinner", "Other")
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { activeDate = DateUtils.addDays(activeDate, -1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Day")
                            }
                            Text(DateUtils.friendlyDate(activeDate), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { activeDate = DateUtils.addDays(activeDate, 1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next Day")
                            }
                        }
                    }

                    // Phase 6A: Instant AI, Natural-Language, Voice, Barcode & Repeat Meal Logger
                    item(key = "phase6_instant_meal_logger") {
                        BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("INSTANT AI & NLP MEAL LOG", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                                if (quickUndoAvailable) {
                                    TextButton(
                                        onClick = { viewModel.undoLatestQuickLog() },
                                        modifier = Modifier.testTag("nutrition_quick_undo_btn")
                                    ) {
                                        Text("UNDO LAST", color = beast.warning, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = aiMealInput,
                                onValueChange = { aiMealInput = it },
                                placeholder = { Text("e.g. '2 boiled eggs, 1 katori dal & 2 chapatis' or 'same breakfast'") },
                                singleLine = false,
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("nutrition_ai_nlp_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.analyzeMealTextForReview(
                                            input = aiMealInput,
                                            preferCloudAi = false,
                                            mealCategory = selectedMealCat,
                                            targetDateIso = activeDate
                                        )
                                    },
                                    enabled = !aiMealLoading && aiMealInput.isNotBlank(),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("nutrition_nlp_parse_btn")
                                ) {
                                    Text(if (aiMealLoading) "Parsing..." else "Parse Meal")
                                }
                                if (state.settings.aiCoachEnabled && state.settings.aiConsentGranted) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.analyzeMealTextForReview(
                                                input = aiMealInput,
                                                preferCloudAi = true,
                                                mealCategory = selectedMealCat,
                                                targetDateIso = activeDate
                                            )
                                        },
                                        enabled = !aiMealLoading && aiMealInput.isNotBlank(),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("nutrition_ai_cloud_parse_btn")
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("AI")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { manualBarcodeEntryDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("nutrition_scan_label_btn")
                                ) {
                                    Icon(Icons.Default.Dialpad, contentDescription = "Enter barcode manually", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Code")
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            FuelScannerActionStrip(
                                isBusy = aiMealLoading || aiPhotoAnalyzing,
                                onCaptureMealPhoto = { requestMealCameraCapture() },
                                onScanBarcode = { cameraCaptureMode = FuelCaptureMode.BARCODE },
                                onScanNutritionLabel = { cameraCaptureMode = FuelCaptureMode.NUTRITION_LABEL },
                                onSelectFromGallery = { requestMealGalleryPick() }
                            )
                            if (smartShortcuts.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("1-TAP REPEAT & SAVED COMBOS", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
                                Spacer(Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(smartShortcuts, key = { it.id }) { shortcut ->
                                        AssistChip(
                                            onClick = {
                                                if (shortcut.comboId != null) {
                                                    viewModel.quickLogSavedShortcut(shortcut, targetDateIso = activeDate)
                                                } else {
                                                    viewModel.previewMealShortcut(shortcut, targetDateIso = activeDate)
                                                }
                                            },
                                            label = { Text(shortcut.title) },
                                            modifier = Modifier.testTag("nutrition_shortcut_${shortcut.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Phase 6.2 Barcode Lookup Feedback Card (Invalid / Unknown / Matched source)
                    pendingBarcodeLookup?.let { lookup ->
                        item(key = "phase62_barcode_lookup") {
                            BarcodeLookupStatusCard(
                                result = lookup,
                                onScanLabelForBarcode = { code ->
                                    prefillBarcodeForOcr = code
                                    cameraCaptureMode = FuelCaptureMode.NUTRITION_LABEL
                                },
                                onCreateManuallyForBarcode = { code ->
                                    prefillBarcodeForOcr = code
                                    viewModel.dismissBarcodeLookup()
                                    // Open editable detailed label form pre-filled with this barcode
                                    viewModel.setManualDetailedOcrForm(code)
                                },
                                onRetryScan = { cameraCaptureMode = FuelCaptureMode.BARCODE },
                                onDismiss = { viewModel.dismissBarcodeLookup() }
                            )
                        }
                    }

                    // Phase 6.2 Detailed Editable Nutrition Label OCR Review Card
                    pendingDetailedOcr?.let { label ->
                        item(key = "phase62_detailed_ocr") {
                            DetailedNutritionLabelReviewCard(
                                label = label,
                                prefillBarcode = prefillBarcodeForOcr,
                                onSavePackagedFood = { entity ->
                                    viewModel.saveScannedPackagedFoodAndPreview(
                                        entity = entity,
                                        mealCategory = selectedMealCat,
                                        targetDateIso = activeDate
                                    )
                                    prefillBarcodeForOcr = ""
                                },
                                onDismiss = { viewModel.dismissDetailedOcrLabel() }
                            )
                        }
                    }

                    // Inline Editable Meal Review & Confirmation Card (Zero auto-save!)
                    pendingAiReview?.let { review ->
                        item(key = "phase6_ai_meal_review") {
                            AiMealReviewCard(
                                review = review,
                                statusMessage = aiMealStatus,
                                edSafetyActive = edSafetyActive,
                                onToggleItem = { viewModel.togglePendingMealReviewItem(it) },
                                onScaleItemGrams = { id, grams -> viewModel.scalePendingMealReviewItemGrams(id, grams) },
                                onApplyClarification = { id, opt -> viewModel.applyPendingMealReviewClarification(id, opt) },
                                onConfirmSave = { comboName ->
                                    viewModel.confirmPendingMealReview(comboName)
                                    aiMealInput = ""
                                },
                                onDismiss = { viewModel.dismissPendingMealReview() },
                                onEditItemMacros = { id, kcal, prot, grams ->
                                    viewModel.updatePendingMealReviewItemMacros(id, kcal, prot, grams)
                                }
                            )
                        }
                    }

                    // Daily Macro Summary Ring + Remaining
                    item {
                        val remKcal = state.goals.dailyCalories - totalKcal.roundToInt()
                        val remProt = max(0.0, state.goals.proteinTargetG - totalProt)
                        BeastCard(accentBorder = beast.gold.copy(alpha = 0.4f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                BeastMetricRing(
                                    progress = (totalKcal / state.goals.dailyCalories.coerceAtLeast(1)).toFloat(),
                                    centerValue = if (edSafetyActive) "FUEL" else "${totalKcal.roundToInt()}",
                                    centerSubtitle = if (edSafetyActive) "balanced" else "kcal",
                                    ringColor = beast.lime,
                                    size = 90.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (edSafetyActive) "Nourishment logged cleanly (${dayLogs.size} entries)"
                                        else if (remKcal >= 0) "$remKcal kcal remaining"
                                        else "${-remKcal} kcal over estimate",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (remKcal >= 0 || edSafetyActive) beast.lime else beast.recovery,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!edSafetyActive) {
                                        Text(
                                            "Protein: ${BeastCalculations.round1(totalProt)}g / ${state.goals.proteinTargetG}g (Gap ${BeastCalculations.round1(remProt)}g)",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = beast.gold
                                        )
                                        Text(
                                            "Carbs ${totalCarbs.roundToInt()}g • Fat ${totalFat.roundToInt()}g • Fibre ${totalFibre.roundToInt()}g",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = beast.textMuted
                                        )
                                    } else {
                                        Text(
                                            "ED Support Mode active — calorie deficits hidden for safe nourishment.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = beast.textMuted
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { selectedTab = 1 },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("nutrition_add_food_cta")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Log Indian Household Food")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say meal e.g. '3 boiled eggs' or '100g soya chunks'")
                                            }
                                            voiceLauncher.launch(intent)
                                        }.onFailure {
                                            viewModel.notify("Android speech recognizer unavailable on this device.")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(44.dp).testTag("nutrition_voice_log_btn")
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Voice Log")
                                }
                                OutlinedButton(
                                    onClick = { requestMealCameraCapture() },
                                    enabled = !aiPhotoAnalyzing && !aiMealLoading,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("nutrition_ai_photo_btn")
                                ) {
                                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (aiPhotoAnalyzing || aiMealLoading) "Analyzing..." else "Capture Meal")
                                }
                            }
                            aiPhotoError?.let { err ->
                                Spacer(Modifier.height(6.dp))
                                Text(err, style = MaterialTheme.typography.labelSmall, color = beast.warning)
                            }
                        }
                    }

                    // Weekly Nutrition Averages Card (Real Logged Data Only)
                    item {
                        BeastCard {
                            Text("7-DAY NUTRITION AVERAGES (${sevenDayGrouped.size} LOGGED DAYS)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            Spacer(Modifier.height(4.dp))
                            if (sevenDayGrouped.isEmpty()) {
                                Text("Log meals across the week to unlock real 7-day calorie, protein, and fibre averages.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                            } else {
                                val avgKcal = sevenDayGrouped.values.map { d -> d.sumOf { it.kcal } }.average().roundToInt()
                                val avgProt = BeastCalculations.round1(sevenDayGrouped.values.map { d -> d.sumOf { it.proteinG } }.average())
                                val avgCarbs = sevenDayGrouped.values.map { d -> d.sumOf { it.carbsG } }.average().roundToInt()
                                val avgFat = sevenDayGrouped.values.map { d -> d.sumOf { it.fatG } }.average().roundToInt()
                                val avgFibre = sevenDayGrouped.values.map { d -> d.sumOf { it.fibreG } }.average().roundToInt()
                                Text(
                                    "$avgKcal kcal/d • ${avgProt}g P • ${avgCarbs}g C • ${avgFat}g F • ${avgFibre}g Fibre",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = beast.gold
                                )
                            }
                        }
                    }

                    // Logged Meals by Category
                    if (dayLogs.isEmpty()) {
                        item {
                            BeastEmptyState(
                                icon = Icons.Default.Restaurant,
                                title = "No Meals Logged on ${DateUtils.shortDate(activeDate)}",
                                description = "Tap 'Log Indian Household Food', use Recipes, or 1-tap Meal Plans to log your day in under 2 minutes.",
                                actionLabel = "Open Meal Templates",
                                onAction = { selectedTab = 3 }
                            )
                        }
                    } else {
                        mealCategories.forEach { cat ->
                            val catLogs = dayLogs.filter { it.mealCategory == cat }
                            if (catLogs.isNotEmpty()) {
                                item(key = "cat_$cat") {
                                    BeastCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(cat, style = MaterialTheme.typography.titleSmall, color = beast.lime, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${catLogs.sumOf { it.kcal }.roundToInt()} kcal • ${BeastCalculations.round1(catLogs.sumOf { it.proteinG })}g P",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = beast.gold
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        catLogs.forEach { log ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(log.foodName, style = MaterialTheme.typography.bodyMedium)
                                                    Text(
                                                        "${log.quantityAmount} ${log.unitLabel} • ${log.kcal.roundToInt()} kcal • ${log.proteinG}g P",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = beast.textMuted
                                                    )
                                                }
                                                IconButton(onClick = { viewModel.deleteFoodLog(log) }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Delete log", tint = beast.textMuted, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: INDIAN HOUSEHOLD FOOD DATABASE (With Edit Prices/Macros/Household Status!)
            1 -> {
                val filtered = state.foods.filter { f ->
                    (!matchDietAndAllergies || PersonalizedNutritionEngine.isFoodAllowed(f, activeDiet, activeAllergies)) &&
                        (!householdOnlyFilter || f.isHouseholdStaple || f.availabilityStatus in listOf("HOME", "FAMILY")) &&
                        (foodSearch.isBlank() || f.name.contains(foodSearch, ignoreCase = true) || f.category.contains(foodSearch, ignoreCase = true))
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = foodSearch,
                                onValueChange = { foodSearch = it },
                                placeholder = { Text("Search dal, paneer, tofu, rice, chana...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("food_search_input")
                            )
                            FilledTonalIconButton(
                                onClick = { showCustomFoodDialog = true },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Custom Food")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            item {
                                FilterChip(
                                    selected = matchDietAndAllergies,
                                    onClick = { matchDietAndAllergies = !matchDietAndAllergies },
                                    label = { Text("My Diet ($activeDiet)") },
                                    modifier = Modifier.testTag("filter_my_diet_chip")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = householdOnlyFilter,
                                    onClick = { householdOnlyFilter = !householdOnlyFilter },
                                    label = { Text("Household Staples Only") }
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (activeAllergies.isNotBlank() && matchDietAndAllergies) {
                                "Filtering for $activeDiet (excluding: $activeAllergies) • Tap card to log"
                            } else {
                                "Tap card to log • Edit icon adjusts local ₹/label"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.textMuted
                        )
                    }
                    items(filtered, key = { it.id }) { food ->
                        BeastCard(onClick = { foodToLog = food }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(food.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        BeastBadge(
                                            food.availabilityStatus,
                                            if (food.availabilityStatus in listOf("HOME", "FAMILY")) beast.lime else beast.gold
                                        )
                                    }
                                    Text(
                                        "Per 100g: ${food.kcalPer100g.roundToInt()} kcal • ${food.proteinPer100g}g P • ${food.carbsPer100g}g C • ${food.fatPer100g}g F",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = beast.textMuted
                                    )
                                    Text(
                                        "${food.sourceLabel} • ₹${food.pricePerKgInr.roundToInt()}/kg • ${if (food.isRawRef) "Raw ref (×${food.cookedYieldFactor})" else "Cooked/Ready"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = beast.textMuted
                                    )
                                }
                                Row {
                                    IconButton(onClick = { foodToEdit = food }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Food Label & Price", tint = beast.textMuted)
                                    }
                                    IconButton(onClick = { viewModel.toggleFoodFavourite(food) }) {
                                        Icon(
                                            if (food.isFavourite) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = "Favourite",
                                            tint = if (food.isFavourite) beast.gold else beast.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: CUSTOM RECIPE BUILDER & HOUSEHOLD RECIPES
            2 -> {
                val partitionedRecipes = remember(state.recipes, activeDiet, activeAllergies) {
                    PersonalizedNutritionEngine.partitionRecipesForUser(
                        recipes = state.recipes,
                        dietaryPreference = activeDiet,
                        allergiesCsv = activeAllergies
                    )
                }
                val hiddenStarterCount = (state.recipes.size - partitionedRecipes.size).coerceAtLeast(0)
                val proteinHint = remember(state.profile, state.personalizationProfile) {
                    AscensionEngine.practicalProteinExamples(state.profile, state.personalizationProfile)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("recipes_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                            Text("CUSTOM RECIPE BUILDER", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Combine household ingredients once, divide by servings, and log your exact home-cooked dish in 1 tap. Past food logs always retain historical macros.",
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                            if (hiddenStarterCount > 0 || activeAllergies.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    buildString {
                                        append("Filtered for $activeDiet")
                                        if (activeAllergies.isNotBlank()) append(" • Exclusions: $activeAllergies")
                                        if (hiddenStarterCount > 0) append(" ($hiddenStarterCount incompatible starter recipe${if (hiddenStarterCount == 1) "" else "s"} hidden; your custom recipes are always preserved)")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.gold,
                                    modifier = Modifier.testTag("recipes_filter_banner")
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { showRecipeBuilder = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_recipe_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Build Custom Recipe")
                            }
                        }
                    }
                    if (partitionedRecipes.isEmpty()) {
                        item {
                            BeastEmptyState(
                                icon = Icons.Default.MenuBook,
                                title = "No Compatible Starter Recipes",
                                description = "Create custom multi-ingredient recipes using your preferred staples ($proteinHint)."
                            )
                        }
                    } else {
                        items(partitionedRecipes, key = { (recipe, _) -> recipe.id }) { (recipe, compat) ->
                            val srv = max(1, recipe.servings)
                            BeastCard(
                                accentBorder = if (compat.requiresUserVerification) beast.warning.copy(alpha = 0.65f) else null
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(recipe.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${recipe.mealCategory} • $srv serving(s)", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                    }
                                    IconButton(onClick = { viewModel.deleteRecipe(recipe) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Recipe", tint = beast.textMuted)
                                    }
                                }
                                if (compat.requiresUserVerification) {
                                    Spacer(Modifier.height(6.dp))
                                    BeastBadge(
                                        text = if (!compat.isCompatible) "DIET / ALLERGY CONFLICT" else "UNVERIFIED INGREDIENTS",
                                        color = beast.warning,
                                        modifier = Modifier.testTag("recipe_warning_badge_${recipe.id}")
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        compat.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = beast.warning
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Per serving: ${(recipe.totalKcal / srv).roundToInt()} kcal • ${BeastCalculations.round1(recipe.totalProteinG / srv)}g P • ${(recipe.totalCarbsG / srv).roundToInt()}g C • ${(recipe.totalFatG / srv).roundToInt()}g F • ~₹${(recipe.totalCostInr / srv).roundToInt()}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.gold
                                )
                                if (recipe.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(recipe.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { viewModel.logRecipe(recipe, 1.0, recipe.mealCategory, activeDate) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(
                                        if (!compat.isCompatible) "Log Anyway (Check Ingredients)"
                                        else "Log 1 Serving to ${DateUtils.shortDate(activeDate)}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 3: PERSONALIZED HOUSEHOLD MEAL PLANS & TEMPLATES
            3 -> {
                var filterTag by remember { mutableStateOf("ALL") }
                var respectDietTemplates by remember { mutableStateOf(true) }
                val baseTemplates = remember(state.mealTemplates, activeDiet, activeAllergies, respectDietTemplates) {
                    if (respectDietTemplates) {
                        PersonalizedNutritionEngine.filterMealTemplates(state.mealTemplates, activeDiet, activeAllergies)
                    } else {
                        state.mealTemplates
                    }
                }
                val templates = baseTemplates.filter { t ->
                    when (filterTag) {
                        "WORKBOX" -> t.isOfficeFriendly
                        "NOCOOK" -> t.isNoCook
                        "VEG" -> t.dietType == "Veg"
                        else -> true
                    }
                }
                val dietBlueprint = remember(
                    state.foods, state.goals.dailyCalories, state.goals.proteinTargetG,
                    activeDiet, activeAllergies, state.personalizationProfile
                ) {
                    PersonalizedNutritionEngine.buildDailyMealBlueprint(
                        foods = state.foods,
                        calorieTarget = state.goals.dailyCalories,
                        proteinTargetG = state.goals.proteinTargetG,
                        dietaryPreference = activeDiet,
                        allergiesCsv = activeAllergies,
                        mealFrequency = state.personalizationProfile?.mealFrequency ?: 3,
                        mealPrepMinutes = state.personalizationProfile?.mealPrepMinutes ?: 30,
                        monthlyFoodBudgetInr = state.personalizationProfile?.monthlyFoodBudgetInr ?: state.profile.monthlyFitnessBudgetInr
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        BeastCard {
                            Text(
                                "HOUSEHOLD ROTATION (~${state.goals.dailyCalories} KCAL • ${state.goals.proteinTargetG}G PROTEIN)",
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.lime
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                buildString {
                                    append("Filtered for your $activeDiet preference")
                                    if (activeAllergies.isNotBlank()) append(" (excluding $activeAllergies)")
                                    append(". Scale portions to match your personal calorie and protein targets.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = respectDietTemplates,
                                        onClick = { respectDietTemplates = !respectDietTemplates },
                                        label = { Text("My Diet Safe") },
                                        modifier = Modifier.testTag("meal_plan_diet_safe_chip")
                                    )
                                }
                                items(listOf("ALL" to "All", "WORKBOX" to "Portable Box", "NOCOOK" to "No-Cook", "VEG" to "Veg")) { (k, l) ->
                                    FilterChip(selected = filterTag == k, onClick = { filterTag = k }, label = { Text(l) })
                                }
                            }
                        }
                    }
                    if (dietBlueprint.isNotEmpty()) {
                        item {
                            BeastCard(accentBorder = beast.gold.copy(alpha = 0.4f)) {
                                Text("PERSONALIZED DAILY MEAL BLUEPRINT ($activeDiet)", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                                Spacer(Modifier.height(6.dp))
                                dietBlueprint.forEach { slot ->
                                    Text(
                                        "${slot.slotTitle}: ${slot.itemsSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "~${slot.estimatedKcal} kcal • ~${slot.estimatedProteinG}g P • ~₹${slot.estimatedCostInr} • ${slot.prepNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = beast.textMuted
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                    if (templates.isEmpty()) {
                        item {
                            BeastEmptyState(
                                icon = Icons.Default.RestaurantMenu,
                                title = "No Pre-Built Templates Match All Filters",
                                description = "Your personalized daily blueprint above respects your exact diet & allergies, or toggle 'My Diet Safe' / build a custom recipe."
                            )
                        }
                    } else {
                        items(templates, key = { it.id }) { tpl ->
                            BeastCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    BeastBadge("${tpl.prepTimeMin}m", beast.hydration)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${tpl.totalKcal.roundToInt()} kcal • ${tpl.totalProteinG}g P • ${tpl.totalCarbsG.roundToInt()}g C • ${tpl.totalFatG.roundToInt()}g F • Est Extra ₹${tpl.estExtraCostInr.roundToInt()}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.gold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(tpl.notes, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { viewModel.logMealTemplate(tpl, activeDate) },
                                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("log_tpl_${tpl.id}")
                                ) {
                                    Text("Log This Meal to ${DateUtils.shortDate(activeDate)}")
                                }
                            }
                        }
                    }
                }
            }

            // TAB 4: PROTEIN GAP CALCULATOR & ₹ BUDGET SCENARIOS (Diet & Allergy Safe)
            4 -> {
                var selectedBudgetTier by remember { mutableIntStateOf(1000) }
                var customBudgetInput by remember { mutableStateOf("") }
                val activeBudgetInr = customBudgetInput.toIntOrNull() ?: selectedBudgetTier
                val gapGrams = max(0.0, state.goals.proteinTargetG - totalProt)
                val remainingKcal = max(250.0, state.goals.dailyCalories - totalKcal)
                val dietSafeGapClosers = remember(state.foods, gapGrams, remainingKcal, activeDiet, activeAllergies, activeBudgetInr) {
                    PersonalizedNutritionEngine.suggestProteinGapClosers(
                        foods = state.foods,
                        remainingProteinG = if (gapGrams > 2.0) gapGrams else 35.0,
                        remainingKcal = remainingKcal,
                        dietaryPreference = activeDiet,
                        allergiesCsv = activeAllergies,
                        monthlyFoodBudgetInr = activeBudgetInr.toDouble(),
                        limit = 5
                    )
                }
                val proteinFoods = remember(state.foods, activeDiet, activeAllergies) {
                    PersonalizedNutritionEngine.filterFoods(state.foods, activeDiet, activeAllergies)
                        .filter { it.proteinPer100g >= 3.0 && it.pricePerKgInr > 0 }
                        .map { f -> BeastCalculations.computeProteinAffordability(f.name, f.pricePerKgInr, f.proteinPer100g, f.kcalPer100g) }
                        .sortedBy { it.costPer25gProteinInr }
                }

                val dietLower = activeDiet.lowercase()
                val allergyLower = activeAllergies.lowercase()
                val allowEggs = ("non" in dietLower || "egg" in dietLower) && "egg" !in allergyLower
                val allowMeat = "non" in dietLower && "veg" !in dietLower.replace("non-veg", "").replace("non veg", "")
                val allowDairy = "vegan" !in dietLower && "dairy" !in allergyLower && "lactose" !in allergyLower && "milk" !in allergyLower
                val allowSoy = "soy" !in allergyLower
                val allowPeanuts = "nut" !in allergyLower && "peanut" !in allergyLower

                val staplePool = buildList {
                    add("family dal/lentils")
                    if (allowDairy) add("curd/milk/paneer")
                    if (allowSoy) add("soya chunks/tofu")
                    add("roasted chana/rajma/moong")
                    if (allowPeanuts) add("peanuts/seeds")
                    if (allowEggs) add("eggs")
                    if (allowMeat) add("lean poultry/fish")
                }.joinToString(", ")

                val optionalProteinSupplement = if (allowDairy) "budget whey or plant protein" else "budget plant protein (pea/rice blend)"

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                            Text("INTERACTIVE PROTEIN GAP CALCULATOR ($activeDiet)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (gapGrams > 1.0) "Today's Gap: ${state.goals.proteinTargetG}g − ${BeastCalculations.round1(totalProt)}g = ${BeastCalculations.round1(gapGrams)}g needed"
                                else "Target met today! Showing sample 35g diet-safe combinations:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (activeAllergies.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Strictly excluding: $activeAllergies",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = beast.gold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            if (dietSafeGapClosers.isEmpty()) {
                                Text(
                                    "Add custom foods matching your exact dietary needs in the Foods tab to generate personalized gap closers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = beast.textMuted
                                )
                            } else {
                                dietSafeGapClosers.forEach { opt ->
                                    Surface(
                                        color = beast.cardElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(opt.food.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                                BeastBadge("${opt.recommendedServings}x ${opt.food.defaultUnit}", beast.gold)
                                            }
                                            Text(
                                                "+${BeastCalculations.round1(opt.proteinGainG)}g P • ${opt.kcalAdded.roundToInt()} kcal • ~₹${opt.estimatedCostInr.roundToInt()}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = beast.lime
                                            )
                                            Text(opt.reason, style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Monthly Extra Spend Scenarios (₹0 / 1000 / 2000 / 3000 / 4000 + Custom ₹)
                    item {
                        BeastCard {
                            Text("MONTHLY EXTRA NUTRITION BUDGET SCENARIOS", style = MaterialTheme.typography.labelSmall, color = beast.gold)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(0, 1000, 2000, 3000, 4000)) { tier ->
                                    FilterChip(
                                        selected = customBudgetInput.isBlank() && selectedBudgetTier == tier,
                                        onClick = {
                                            customBudgetInput = ""
                                            selectedBudgetTier = tier
                                        },
                                        label = { Text("₹$tier") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customBudgetInput,
                                onValueChange = { customBudgetInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Or enter Custom Monthly Budget (₹)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            val dailyBudget = (activeBudgetInr / 30.0).roundToInt()
                            val scenarioDesc = when {
                                activeBudgetInr <= 0 -> "₹0/mo Extra (Household-Only): Maximize $staplePool already bought at home to reach your ${state.goals.proteinMinG}–${state.goals.proteinTargetG}g protein range without extra spending."
                                activeBudgetInr <= 1200 -> "₹$activeBudgetInr/mo (~₹$dailyBudget/day): Top up your highest-value $activeDiet staples ($staplePool) for an extra +25–35g/day toward ${state.goals.proteinTargetG}g."
                                activeBudgetInr <= 2500 -> "₹$activeBudgetInr/mo (~₹$dailyBudget/day): Dedicated weekly supply of $staplePool to hit ${state.goals.proteinTargetG}g/day reliably using whole foods without supplements."
                                activeBudgetInr <= 3500 -> "₹$activeBudgetInr/mo (~₹$dailyBudget/day): Full $activeDiet whole-food base ($staplePool) + optional $optionalProteinSupplement ONLY if schedule limits whole meals."
                                else -> "₹$activeBudgetInr/mo (~₹$dailyBudget/day): Maximum variety across $staplePool + optional 1 scoop $optionalProteinSupplement post-workout. Only spend after essential bills & savings are secured."
                            }
                            Text(
                                scenarioDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = beast.textMuted,
                                modifier = Modifier.testTag("budget_scenario_description")
                            )
                        }
                    }

                    item {
                        Text("COST PER 25g PROTEIN RANKING ($activeDiet)", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    }
                    items(proteinFoods) { row ->
                        BeastCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.foodName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${row.kcalPer25gProtein.roundToInt()} kcal per 25g P • ₹${row.costPerGramInr}/g P • ~₹${row.monthlyCostFor25gDailyInr.roundToInt()}/mo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = beast.textMuted
                                    )
                                }
                                BeastBadge("₹${row.costPer25gProteinInr}/25g", beast.lime)
                            }
                        }
                    }
                }
            }
        }
    }

    // LOG FOOD PORTION & RAW/COOKED CALCULATOR DIALOG (All 7 Meal Categories!)
    foodToLog?.let { food ->
        var qtyText by remember(food.id) { mutableStateOf(if (food.defaultUnit == "piece" || food.defaultUnit == "scoop") "2" else "100") }
        var entryIsRaw by remember(food.id) { mutableStateOf(food.isRawRef) }
        val mealCats = listOf("Pre-Workout", "Breakfast", "Morning Snack", "Lunch", "Evening Snack", "Dinner", "Other")
        val preview = BeastCalculations.computeFoodMacros(
            quantityAmount = qtyText.toDoubleOrNull() ?: 0.0,
            gramsPerUnit = food.gramsPerUnit,
            foodIsRawRef = food.isRawRef,
            entryIsRaw = entryIsRaw,
            cookedYieldFactor = food.cookedYieldFactor,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            carbsPer100g = food.carbsPer100g,
            fatPer100g = food.fatPer100g,
            fibrePer100g = food.fibrePer100g
        )
        AlertDialog(
            onDismissRequest = { foodToLog = null },
            title = { Text("Log ${food.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity (${food.defaultUnit})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (food.cookedYieldFactor != 1.0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = entryIsRaw, onClick = { entryIsRaw = true }, label = { Text("Weighed Raw/Dry") })
                            FilterChip(selected = !entryIsRaw, onClick = { entryIsRaw = false }, label = { Text("Weighed Cooked") })
                        }
                    }
                    Text("Meal Category (All 7)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(mealCats) { c ->
                            FilterChip(selected = selectedMealCat == c, onClick = { selectedMealCat = c }, label = { Text(c) })
                        }
                    }
                    Surface(color = beast.cardElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Preview: ${preview.kcal.roundToInt()} kcal • ${preview.proteinG}g P • ${preview.carbsG}g C • ${preview.fatG}g F • ${preview.fibreG}g Fibre",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = beast.lime,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = qtyText.toDoubleOrNull()
                    if (q != null && q > 0) {
                        viewModel.logFood(food, selectedMealCat, q, entryIsRaw, activeDate)
                        foodToLog = null
                    }
                }) { Text("Log Food") }
            },
            dismissButton = {
                TextButton(onClick = { foodToLog = null }) { Text("Cancel") }
            }
        )
    }

    // EDIT EXISTING FOOD / PACKAGE LABEL / LOCAL PRICE / AVAILABILITY DIALOG
    foodToEdit?.let { food ->
        var kcal by remember(food.id) { mutableStateOf(food.kcalPer100g.toString()) }
        var prot by remember(food.id) { mutableStateOf(food.proteinPer100g.toString()) }
        var carbs by remember(food.id) { mutableStateOf(food.carbsPer100g.toString()) }
        var fat by remember(food.id) { mutableStateOf(food.fatPer100g.toString()) }
        var fibre by remember(food.id) { mutableStateOf(food.fibrePer100g.toString()) }
        var price by remember(food.id) { mutableStateOf(food.pricePerKgInr.toString()) }
        var availability by remember(food.id) { mutableStateOf(food.availabilityStatus) }
        AlertDialog(
            onDismissRequest = { foodToEdit = null },
            title = { Text("Edit ${food.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Editing database values preserves all historical food logs untouched.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = kcal, onValueChange = { kcal = it }, label = { Text("kcal/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = prot, onValueChange = { prot = it }, label = { Text("Protein/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = carbs, onValueChange = { carbs = it }, label = { Text("Carbs/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("Fat/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fibre, onValueChange = { fibre = it }, label = { Text("Fibre/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price ₹/kg") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Household Availability", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("HOME", "FAMILY", "PERSONAL", "UNAVAILABLE")) { st ->
                            FilterChip(selected = availability == st, onClick = { availability = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCustomFood(
                        food.copy(
                            kcalPer100g = kcal.toDoubleOrNull() ?: food.kcalPer100g,
                            proteinPer100g = prot.toDoubleOrNull() ?: food.proteinPer100g,
                            carbsPer100g = carbs.toDoubleOrNull() ?: food.carbsPer100g,
                            fatPer100g = fat.toDoubleOrNull() ?: food.fatPer100g,
                            fibrePer100g = fibre.toDoubleOrNull() ?: food.fibrePer100g,
                            pricePerKgInr = price.toDoubleOrNull() ?: food.pricePerKgInr,
                            availabilityStatus = availability,
                            isHouseholdStaple = availability in listOf("HOME", "FAMILY"),
                            sourceLabel = "Edited User Label"
                        )
                    )
                    foodToEdit = null
                }) { Text("Save Changes") }
            },
            dismissButton = { TextButton(onClick = { foodToEdit = null }) { Text("Cancel") } }
        )
    }

    // CUSTOM FOOD / PACKAGE LABEL EDITOR DIALOG
    if (showCustomFoodDialog) {
        var name by remember { mutableStateOf("") }
        var kcal by remember { mutableStateOf("") }
        var prot by remember { mutableStateOf("") }
        var carbs by remember { mutableStateOf("") }
        var fat by remember { mutableStateOf("") }
        var fibre by remember { mutableStateOf("0") }
        var price by remember { mutableStateOf("150") }
        AlertDialog(
            onDismissRequest = { showCustomFoodDialog = false },
            title = { Text("Add Custom Food / Label") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = kcal, onValueChange = { kcal = it }, label = { Text("kcal/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = prot, onValueChange = { prot = it }, label = { Text("Protein/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = carbs, onValueChange = { carbs = it }, label = { Text("Carbs/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("Fat/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fibre, onValueChange = { fibre = it }, label = { Text("Fibre/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price ₹/kg") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && kcal.toDoubleOrNull() != null) {
                        viewModel.saveCustomFood(
                            FoodItemEntity(
                                id = "custom_${System.currentTimeMillis()}",
                                name = name.trim(),
                                category = "Custom",
                                isHouseholdStaple = true,
                                availabilityStatus = "FAMILY",
                                defaultUnit = "g",
                                gramsPerUnit = 1.0,
                                isRawRef = false,
                                kcalPer100g = kcal.toDouble(),
                                proteinPer100g = prot.toDoubleOrNull() ?: 0.0,
                                carbsPer100g = carbs.toDoubleOrNull() ?: 0.0,
                                fatPer100g = fat.toDoubleOrNull() ?: 0.0,
                                fibrePer100g = fibre.toDoubleOrNull() ?: 0.0,
                                pricePerKgInr = price.toDoubleOrNull() ?: 0.0,
                                sourceLabel = "User Package Label",
                                isCustom = true
                            )
                        )
                        showCustomFoodDialog = false
                    }
                }) { Text("Save Food") }
            },
            dismissButton = { TextButton(onClick = { showCustomFoodDialog = false }) { Text("Cancel") } }
        )
    }

    // MULTI-INGREDIENT RECIPE BUILDER DIALOG
    if (showRecipeBuilder) {
        var rName by remember { mutableStateOf("") }
        var rServings by remember { mutableStateOf("1") }
        var rMealCat by remember { mutableStateOf("Lunch") }
        var rNotes by remember { mutableStateOf("") }
        var ingSearch by remember { mutableStateOf("") }
        var ingGrams by remember { mutableStateOf("100") }
        val draftIngredients = remember { mutableStateListOf<RecipeDraftIngredient>() }

        val totalRcpKcal = draftIngredients.sumOf { (it.food.kcalPer100g * it.grams) / 100.0 }
        val totalRcpProt = draftIngredients.sumOf { (it.food.proteinPer100g * it.grams) / 100.0 }
        val totalRcpCarbs = draftIngredients.sumOf { (it.food.carbsPer100g * it.grams) / 100.0 }
        val totalRcpFat = draftIngredients.sumOf { (it.food.fatPer100g * it.grams) / 100.0 }
        val totalRcpFibre = draftIngredients.sumOf { (it.food.fibrePer100g * it.grams) / 100.0 }
        val totalRcpCost = draftIngredients.sumOf { (it.food.pricePerKgInr * it.grams) / 1000.0 }
        val srvCount = (rServings.toIntOrNull() ?: 1).coerceAtLeast(1)

        AlertDialog(
            onDismissRequest = { showRecipeBuilder = false },
            title = { Text("Build Custom Recipe") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Recipe Name (e.g. Soya Pulao)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = rServings, onValueChange = { rServings = it.filter { c -> c.isDigit() } }, label = { Text("Servings") }, singleLine = true, modifier = Modifier.weight(0.6f))
                            OutlinedTextField(value = ingGrams, onValueChange = { ingGrams = it }, label = { Text("Add Grams") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Breakfast", "Lunch", "Evening Snack", "Dinner")) { c ->
                                FilterChip(selected = rMealCat == c, onClick = { rMealCat = c }, label = { Text(c) })
                            }
                        }
                    }
                    item {
                        Surface(color = beast.cardElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Per Serving: ${(totalRcpKcal / srvCount).roundToInt()} kcal • ${BeastCalculations.round1(totalRcpProt / srvCount)}g P • ${(totalRcpCarbs / srvCount).roundToInt()}g C • ${(totalRcpFat / srvCount).roundToInt()}g F • ~₹${(totalRcpCost / srvCount).roundToInt()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = beast.lime,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    if (draftIngredients.isNotEmpty()) {
                        items(draftIngredients) { ing ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("• ${ing.food.name} (${ing.grams.roundToInt()}g)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = { draftIngredients.remove(ing) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove Ingredient", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = ingSearch,
                            onValueChange = { ingSearch = it },
                            placeholder = { Text("Search ingredient to add...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val matchingFoods = state.foods.filter {
                        ingSearch.isBlank() || it.name.contains(ingSearch, ignoreCase = true)
                    }.take(6)
                    items(matchingFoods) { food ->
                        TextButton(
                            onClick = {
                                val g = ingGrams.toDoubleOrNull() ?: 100.0
                                if (g > 0) draftIngredients.add(RecipeDraftIngredient(food, g))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("+ ${food.name} (${ingGrams}g)", modifier = Modifier.fillMaxWidth())
                        }
                    }
                    item {
                        OutlinedTextField(value = rNotes, onValueChange = { rNotes = it }, label = { Text("Prep Notes (optional)") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = rName.isNotBlank() && draftIngredients.isNotEmpty(),
                    onClick = {
                        val jsonArr = JSONArray().apply {
                            draftIngredients.forEach { ing ->
                                val f = ing.food
                                val factor = ing.grams / 100.0
                                put(JSONObject().apply {
                                    put("foodId", f.id); put("foodName", f.name); put("grams", ing.grams)
                                    put("kcal", BeastCalculations.round1(f.kcalPer100g * factor))
                                    put("protein", BeastCalculations.round1(f.proteinPer100g * factor))
                                    put("carbs", BeastCalculations.round1(f.carbsPer100g * factor))
                                    put("fat", BeastCalculations.round1(f.fatPer100g * factor))
                                    put("fibre", BeastCalculations.round1(f.fibrePer100g * factor))
                                    put("costInr", BeastCalculations.round1((f.pricePerKgInr * ing.grams) / 1000.0))
                                })
                            }
                        }
                        viewModel.saveRecipe(
                            RecipeEntity(
                                id = "rcp_${System.currentTimeMillis()}",
                                name = rName.trim(),
                                servings = srvCount,
                                mealCategory = rMealCat,
                                ingredientsJson = jsonArr.toString(),
                                totalKcal = BeastCalculations.round1(totalRcpKcal),
                                totalProteinG = BeastCalculations.round1(totalRcpProt),
                                totalCarbsG = BeastCalculations.round1(totalRcpCarbs),
                                totalFatG = BeastCalculations.round1(totalRcpFat),
                                totalFibreG = BeastCalculations.round1(totalRcpFibre),
                                totalCostInr = BeastCalculations.round1(totalRcpCost),
                                notes = rNotes.trim()
                            )
                        )
                        showRecipeBuilder = false
                    }
                ) { Text("Save Recipe") }
            },
            dismissButton = { TextButton(onClick = { showRecipeBuilder = false }) { Text("Cancel") } }
        )
    }

    // VOICE QUICK-LOG CONFIRMATION & EDIT DIALOG
    spokenTextDraft?.let { spoken ->
        val parsedQty = remember(spoken) {
            Regex("(\\d+(?:\\.\\d+)?)").find(spoken)?.groupValues?.get(1)?.toDoubleOrNull()
        }
        val matchedFood = remember(spoken, state.foods) {
            val lower = spoken.lowercase()
            state.foods.firstOrNull { f ->
                val tokens = f.name.lowercase().split(" ", "(", ")", "/").filter { it.length >= 3 }
                tokens.any { lower.contains(it) }
            }
        }
        var nameInput by remember(spoken) { mutableStateOf(matchedFood?.name ?: spoken) }
        var qtyInput by remember(spoken) {
            mutableStateOf(
                parsedQty?.toString()
                    ?: if (matchedFood?.defaultUnit == "piece") "2" else "100"
            )
        }
        var kcalInput by remember(spoken) {
            val qty = parsedQty ?: if (matchedFood?.defaultUnit == "piece") 2.0 else 100.0
            val est = matchedFood?.let { f ->
                BeastCalculations.computeFoodMacros(
                    qty, f.gramsPerUnit, f.isRawRef, f.isRawRef, f.cookedYieldFactor,
                    f.kcalPer100g, f.proteinPer100g, f.carbsPer100g, f.fatPer100g, f.fibrePer100g
                )
            }
            mutableStateOf(est?.kcal?.roundToInt()?.toString() ?: "200")
        }
        var protInput by remember(spoken) {
            val qty = parsedQty ?: if (matchedFood?.defaultUnit == "piece") 2.0 else 100.0
            val est = matchedFood?.let { f ->
                BeastCalculations.computeFoodMacros(
                    qty, f.gramsPerUnit, f.isRawRef, f.isRawRef, f.cookedYieldFactor,
                    f.kcalPer100g, f.proteinPer100g, f.carbsPer100g, f.fatPer100g, f.fibrePer100g
                )
            }
            mutableStateOf(est?.proteinG?.toString() ?: "15")
        }
        var carbsInput by remember(spoken) { mutableStateOf("20") }
        var fatInput by remember(spoken) { mutableStateOf("6") }

        AlertDialog(
            onDismissRequest = { spokenTextDraft = null },
            title = { Text("Confirm Voice Food Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Heard: \"$spoken\"", style = MaterialTheme.typography.labelSmall, color = beast.lime)
                    Text(
                        if (matchedFood != null) "Matched local DB item: ${matchedFood.name}. Review and edit before saving."
                        else "No exact local DB match — review and enter estimated macros before saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Food Name") }, singleLine = true)
                    if (matchedFood != null) {
                        OutlinedTextField(value = qtyInput, onValueChange = { qtyInput = it }, label = { Text("Quantity (${matchedFood.defaultUnit})") }, singleLine = true)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = kcalInput, onValueChange = { kcalInput = it }, label = { Text("Calories") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = protInput, onValueChange = { protInput = it }, label = { Text("Protein g") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = carbsInput, onValueChange = { carbsInput = it }, label = { Text("Carbs g") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = fatInput, onValueChange = { fatInput = it }, label = { Text("Fat g") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (matchedFood != null) {
                        val q = qtyInput.toDoubleOrNull() ?: 100.0
                        viewModel.logFood(matchedFood, selectedMealCat, q, matchedFood.isRawRef, activeDate)
                    } else {
                        viewModel.logCustomParsedFood(
                            foodName = nameInput.ifBlank { spoken },
                            mealCategory = selectedMealCat,
                            kcal = kcalInput.toDoubleOrNull() ?: 0.0,
                            proteinG = protInput.toDoubleOrNull() ?: 0.0,
                            carbsG = carbsInput.toDoubleOrNull() ?: 0.0,
                            fatG = fatInput.toDoubleOrNull() ?: 0.0,
                            fibreG = 0.0,
                            notes = "Voice quick-log ($activeDate)",
                            dateIso = activeDate
                        )
                    }
                    spokenTextDraft = null
                }) { Text("Save Log") }
            },
            dismissButton = { TextButton(onClick = { spokenTextDraft = null }) { Text("Cancel") } }
        )
    }

    // LIVE CAMERAX FUEL SCANNER OVERLAY (Meal Photo / Live Barcode / Nutrition Label)
    cameraCaptureMode?.let { mode ->
        FuelScannerCameraOverlay(
            mode = mode,
            onImageConfirmed = { bmp ->
                cameraCaptureMode = null
                if (mode == FuelCaptureMode.NUTRITION_LABEL) {
                    viewModel.parseNutritionLabelBitmapForReview(bmp)
                } else {
                    viewModel.analyzeMealPhotoBitmapForReview(
                        bitmap = bmp,
                        mealCategory = selectedMealCat,
                        targetDateIso = activeDate,
                        ensurePhotoConsentEnabled = true
                    )
                }
            },
            onBarcodeDetected = { digits ->
                cameraCaptureMode = null
                prefillBarcodeForOcr = digits
                viewModel.lookupPackagedBarcodeForReview(
                    rawBarcode = digits,
                    mealCategory = selectedMealCat,
                    targetDateIso = activeDate
                )
            },
            onSwitchToManualBarcode = {
                cameraCaptureMode = null
                manualBarcodeEntryDialog = true
            },
            onSelectFromGalleryExplicit = {
                cameraCaptureMode = null
                galleryPickPurpose = if (mode == FuelCaptureMode.NUTRITION_LABEL) "OCR" else "MEAL"
                mealPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { cameraCaptureMode = null }
        )
    }

    // MANUAL BARCODE ENTRY DIALOG
    if (manualBarcodeEntryDialog) {
        AlertDialog(
            onDismissRequest = { manualBarcodeEntryDialog = false },
            title = { Text("Enter Product Barcode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter an 8–14 digit EAN/UPC barcode. Checks local cache, offline Indian pack catalog, and optional Open Food Facts (ODbL v1.0).",
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    OutlinedTextField(
                        value = manualBarcodeInput,
                        onValueChange = { manualBarcodeInput = it.filter { c -> c.isDigit() }.take(18) },
                        label = { Text("Barcode digits (e.g. 8901262010016)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("nutrition_manual_barcode_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = manualBarcodeInput.trim()
                        if (code.isNotBlank()) {
                            prefillBarcodeForOcr = code
                            viewModel.lookupPackagedBarcodeForReview(
                                rawBarcode = code,
                                mealCategory = selectedMealCat,
                                targetDateIso = activeDate
                            )
                            manualBarcodeEntryDialog = false
                            manualBarcodeInput = ""
                        }
                    },
                    enabled = manualBarcodeInput.length >= 6
                ) { Text("Lookup Barcode") }
            },
            dismissButton = {
                TextButton(onClick = { manualBarcodeEntryDialog = false }) { Text("Cancel") }
            }
        )
    }

    // OPTIONAL AI MEAL PHOTO CONSENT DIALOG (OFF by default)
    if (showAiPhotoConsentDialog) {
        AlertDialog(
            onDismissRequest = { showAiPhotoConsentDialog = false },
            title = { Text("Enable Optional AI Meal Photo?") },
            text = {
                Text(
                    "AI Meal Photo Analysis is OFF by default. When enabled, a captured or selected meal photo is analyzed ephemerally (temp camera files are deleted automatically) to estimate calories and macros as an approximate range. Estimates can vary with hidden oils and portion sizes — always review and edit before logging. Private progress photos and vision board images are NEVER uploaded.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    val src = pendingConsentPhotoSource
                    viewModel.saveSettings(
                        state.settings.copy(aiMealPhotoEnabled = true, aiMealPhotoConsent = true)
                    )
                    showAiPhotoConsentDialog = false
                    if (src == "GALLERY") {
                        galleryPickPurpose = "MEAL"
                        mealPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } else {
                        cameraCaptureMode = FuelCaptureMode.MEAL_PHOTO
                    }
                }) {
                    Text(if (pendingConsentPhotoSource == "GALLERY") "Enable & Open Gallery" else "Enable & Open Camera")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiPhotoConsentDialog = false }) { Text("Keep Offline") }
            }
        )
    }

    // AI MEAL PHOTO ESTIMATE REVIEW & EDIT DIALOG
    aiPhotoEstimate?.let { est ->
        var nameEdit by remember(est) { mutableStateOf(est.foodName) }
        var kcalEdit by remember(est) { mutableStateOf(est.estimatedKcal.roundToInt().toString()) }
        var protEdit by remember(est) { mutableStateOf(est.estimatedProteinG.toString()) }
        var carbsEdit by remember(est) { mutableStateOf(est.estimatedCarbsG.toString()) }
        var fatEdit by remember(est) { mutableStateOf(est.estimatedFatG.toString()) }
        var fibreEdit by remember(est) { mutableStateOf(est.estimatedFibreG.toString()) }

        AlertDialog(
            onDismissRequest = { aiPhotoEstimate = null },
            title = { Text("Review AI Meal Estimate") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BeastBadge(est.kcalRangeLabel, beast.gold)
                    Text(
                        est.uncertaintyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = beast.textMuted
                    )
                    OutlinedTextField(value = nameEdit, onValueChange = { nameEdit = it }, label = { Text("Meal Description") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = kcalEdit, onValueChange = { kcalEdit = it }, label = { Text("Calories") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = protEdit, onValueChange = { protEdit = it }, label = { Text("Protein g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = carbsEdit, onValueChange = { carbsEdit = it }, label = { Text("Carbs g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fatEdit, onValueChange = { fatEdit = it }, label = { Text("Fat g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = fibreEdit, onValueChange = { fibreEdit = it }, label = { Text("Fibre g") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.logCustomParsedFood(
                        foodName = nameEdit.ifBlank { est.foodName },
                        mealCategory = selectedMealCat,
                        kcal = kcalEdit.toDoubleOrNull() ?: est.estimatedKcal,
                        proteinG = protEdit.toDoubleOrNull() ?: est.estimatedProteinG,
                        carbsG = carbsEdit.toDoubleOrNull() ?: est.estimatedCarbsG,
                        fatG = fatEdit.toDoubleOrNull() ?: est.estimatedFatG,
                        fibreG = fibreEdit.toDoubleOrNull() ?: est.estimatedFibreG,
                        notes = "AI meal photo estimate (user verified, $activeDate)",
                        dateIso = activeDate
                    )
                    aiPhotoEstimate = null
                }) { Text("Confirm & Log") }
            },
            dismissButton = {
                TextButton(onClick = { aiPhotoEstimate = null }) { Text("Discard") }
            }
        )
    }
}
