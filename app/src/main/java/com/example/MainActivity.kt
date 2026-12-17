package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.data.backup.BackupExportManager
import com.example.data.configureAppCheck
import com.example.data.db.BodyMeasurementEntity
import com.example.notifications.BeastNotificationHelper
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionNavigationSpec
import com.example.ui.components.AscensionPrimaryBottomBar
import com.example.ui.components.AscensionPrimaryNavigationRail
import com.example.ui.components.AscensionQuickAddFab
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastMoreMenuSheet
import com.example.ui.components.BeastQuickAddSheet
import com.example.ui.components.CharacterRankEmblem
import com.example.ui.screens.*
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.BeastModeTheme
import com.example.ui.theme.LocalBeastColors
import com.example.ui.three_d.Ascension3DCrashGuard
import com.example.ui.three_d.AscensionGraphicsPreferences

class MainActivity : FragmentActivity() {

    private val pendingRouteState = mutableStateOf<String?>(null)
    private val pending3DExerciseIdState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        // Evaluate local 3D renderer abnormal-exit diagnostics (never mutates user settings silently)
        Ascension3DCrashGuard.evaluatePreviousSessionOnStartup(this)

        pendingRouteState.value = extractRouteFromIntent(intent)
        pending3DExerciseIdState.value = extract3DExerciseIdFromIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val viewModel: BeastViewModel = viewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            val pendingRoute by pendingRouteState
            val pending3DExerciseId by pending3DExerciseIdState
            LaunchedEffect(Unit) { AscensionGraphicsPreferences.ensureLoaded(this@MainActivity) }
            val graphicsQuality by AscensionGraphicsPreferences.quality.collectAsStateWithLifecycle()

            LaunchedEffect(state.settings.darkTheme) {
                val barStyle = if (state.settings.darkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            BeastModeTheme(
                darkTheme = state.settings.darkTheme,
                themeId = state.settings.selectedThemeId,
                reducedMotion = state.settings.reducedMotion,
                graphicsQuality = graphicsQuality
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    BeastModeAppRoot(
                        activity = this,
                        viewModel = viewModel,
                        pendingRoute = pendingRoute,
                        onConsumePendingRoute = { pendingRouteState.value = null },
                        pending3DExerciseId = pending3DExerciseId,
                        onConsumePending3DExerciseId = { pending3DExerciseIdState.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = extractRouteFromIntent(intent)
        if (!route.isNullOrBlank()) {
            pendingRouteState.value = route
        }
        val demo3DId = extract3DExerciseIdFromIntent(intent)
        if (!demo3DId.isNullOrBlank()) {
            pending3DExerciseIdState.value = demo3DId
        }
    }

    private fun extractRouteFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        return intent.getStringExtra(BeastNotificationHelper.EXTRA_BEAST_ROUTE)
            ?: intent.getStringExtra("beast_route")
    }

    private fun extract3DExerciseIdFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        return intent.getStringExtra(com.example.widgets.BeastWidgetUpdater.EXTRA_3D_DEMO_EXERCISE_ID)
    }
}

@Composable
fun BeastModeAppRoot(
    activity: FragmentActivity,
    viewModel: BeastViewModel,
    pendingRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {},
    pending3DExerciseId: String? = null,
    onConsumePending3DExerciseId: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var isBiometricUnlocked by remember { mutableStateOf(false) }
    var biometricPromptTriggered by remember { mutableStateOf(false) }
    var biometricStatusMessage by remember { mutableStateOf<String?>(null) }

    val pendingRankUpTransition by viewModel.pendingRankUpTransition.collectAsStateWithLifecycle()
    val pendingAchievementReveal by viewModel.pendingAchievementReveal.collectAsStateWithLifecycle()
    val hapticsGate = remember { com.example.ui.character.AscensionHapticsGate() }
    val graphicsQuality = com.example.ui.theme.AscensionTheme.graphics.quality
    var dismissSplashForSession by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(pendingRankUpTransition?.eventId) {
        val transition = pendingRankUpTransition
        if (transition != null && hapticsGate.shouldTrigger(
                eventId = transition.eventId,
                kind = com.example.ui.character.AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = state.settings.rankUpHapticsEnabled,
                reducedMotion = state.settings.reducedMotion,
                graphicsQuality = graphicsQuality,
                isPreview = transition.isPreviewOnly
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(pendingAchievementReveal?.eventId) {
        val unlock = pendingAchievementReveal
        if (unlock != null && unlock.isHighPrestige && hapticsGate.shouldTrigger(
                eventId = unlock.eventId,
                kind = com.example.ui.character.AscensionHapticsGate.MilestoneKind.SIGNIFICANT_ACHIEVEMENT,
                hapticsEnabled = state.settings.rankUpHapticsEnabled,
                reducedMotion = state.settings.reducedMotion,
                graphicsQuality = graphicsQuality,
                isPreview = unlock.isPreview
            )
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    if (!state.isReady) {
        BeastStartupLoadingScreen()
        return
    }

    // BIOMETRIC / DEVICE CREDENTIAL APP LOCK GATE (UI access gate; local SQLite not encrypted)
    if (state.settings.biometricLockEnabled && !isBiometricUnlocked) {
        fun launchBiometricAuth() {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
            if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                // Gracefully allow unlock if device has no enrolled screen lock / biometrics
                isBiometricUnlocked = true
                biometricStatusMessage = null
                return
            }
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        isBiometricUnlocked = true
                        biometricStatusMessage = null
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        biometricStatusMessage = errString.toString()
                    }

                    override fun onAuthenticationFailed() {
                        biometricStatusMessage = "Authentication did not match. Try again."
                    }
                }
            )
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Project Beast Mode")
                .setSubtitle("Verify your identity to access your private transformation logs")
                .setAllowedAuthenticators(authenticators)
                .build()
            prompt.authenticate(promptInfo)
        }

        LaunchedEffect(state.settings.biometricLockEnabled) {
            if (!biometricPromptTriggered) {
                biometricPromptTriggered = true
                launchBiometricAuth()
            }
        }

        val beast = LocalBeastColors.current
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Fingerprint,
                    contentDescription = "App Lock",
                    tint = beast.lime,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "PROJECT BEAST MODE LOCKED",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .semantics { heading() }
                        .testTag("biometric_lock_heading")
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Biometric / Device Credential lock is active for your private health logs, photos, and journal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted,
                    textAlign = TextAlign.Center
                )
                biometricStatusMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = beast.warning, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { launchBiometricAuth() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("biometric_unlock_btn")
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock Now")
                }
            }
        }
        return
    }

    if (!state.profile.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { profile, goals, settings, weight, waist, inBody ->
                viewModel.completeOnboarding(profile, goals, settings, weight, waist, inBody)
            },
            onCompleteUniversal = { profile, personalization, goals, settings, weight, waist, inBody, enableGoddessHealth ->
                viewModel.completeUniversalOnboarding(
                    profile = profile,
                    personalization = personalization,
                    goals = goals,
                    settings = settings,
                    freshWeightKg = weight,
                    waistCm = waist,
                    optionalInBody = inBody,
                    enableGoddessHealthModule = enableGoddessHealth
                )
            }
        )
        return
    }

    var currentRoute by remember { mutableStateOf(BeastRoute.HOME) }
    var lastPrimaryTab by remember { mutableStateOf(BeastRoute.HOME) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showQuickAddSheet by remember { mutableStateOf(false) }

    val isPrimaryRoute = AscensionNavigationSpec.isPrimaryRoute(currentRoute)

    fun navigateTo(route: BeastRoute) {
        if (AscensionNavigationSpec.isPrimaryRoute(route)) {
            lastPrimaryTab = route
        }
        currentRoute = route
    }

    // Handle widget, notification & static app shortcut deep-links
    LaunchedEffect(pendingRoute, state.isReady, state.activeDraftSession) {
        val routeKey = pendingRoute ?: return@LaunchedEffect
        dismissSplashForSession = true // Never block direct shortcut/widget entry with a splash
        when (routeKey.lowercase()) {
            "quick_water_500" -> {
                viewModel.addWater(500)
                navigateTo(BeastRoute.HOME)
            }
            "workout" -> {
                if (state.activeDraftSession != null) {
                    navigateTo(BeastRoute.ACTIVE_WORKOUT)
                } else {
                    navigateTo(BeastRoute.TRAIN)
                }
            }
            "nutrition" -> navigateTo(BeastRoute.NUTRITION)
            "briefings" -> navigateTo(BeastRoute.BRIEFINGS)
            "body" -> navigateTo(BeastRoute.PROGRESS)
            "character" -> navigateTo(BeastRoute.CHARACTER)
            "trophies" -> navigateTo(BeastRoute.TROPHIES)
            "wrapped" -> navigateTo(BeastRoute.WRAPPED)
            "muscle_map" -> navigateTo(BeastRoute.MUSCLE_MAP)
            "vision_board" -> navigateTo(BeastRoute.VISION_BOARD)
            "journal" -> navigateTo(BeastRoute.JOURNAL)
            "photos" -> navigateTo(BeastRoute.PHOTOS)
            "recovery" -> navigateTo(BeastRoute.RECOVERY)
            "reports" -> navigateTo(BeastRoute.REPORTS)
            "backup" -> navigateTo(BeastRoute.BACKUP)
            "habits" -> navigateTo(BeastRoute.HABITS)
            "finance" -> navigateTo(BeastRoute.FINANCE)
            "cult" -> navigateTo(BeastRoute.CULT_HUB)
            "gym_prep" -> navigateTo(BeastRoute.GYM_PREP)
            "womens_health" -> navigateTo(BeastRoute.WOMENS_HEALTH)
            "inbody" -> navigateTo(BeastRoute.INBODY)
            "home" -> navigateTo(BeastRoute.HOME)
        }
        onConsumePendingRoute()
    }

    BackHandler(enabled = !isPrimaryRoute) {
        currentRoute = lastPrimaryTab
    }

    BackHandler(enabled = isPrimaryRoute && currentRoute != BeastRoute.HOME) {
        currentRoute = BeastRoute.HOME
        lastPrimaryTab = BeastRoute.HOME
    }

    fun shareExportFile(fileName: String, content: String) {
        runCatching {
            val file = BackupExportManager.writeExportFile(context, fileName, content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = if (fileName.endsWith(".json")) "application/json" else "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export $fileName"))
        }.onFailure {
            viewModel.notify("Saved export locally: $fileName")
        }
    }

    val beast = LocalBeastColors.current
    val motion = AscensionTheme.motion

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isPrimaryRoute) {
                AscensionPrimaryNavigationRail(
                    currentRoute = currentRoute,
                    onSelect = { navigateTo(it) },
                    onQuickAdd = { showQuickAddSheet = true }
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        com.example.ui.character.AscensionSystemNotification(snackbarData = data)
                    }
                },
                floatingActionButton = {
                    if (!useNavRail && AscensionNavigationSpec.shouldShowQuickAddFab(currentRoute)) {
                        AscensionQuickAddFab(onClick = { showQuickAddSheet = true })
                    }
                },
                bottomBar = {
                    if (!useNavRail && isPrimaryRoute) {
                        AscensionPrimaryBottomBar(
                            currentRoute = currentRoute,
                            onSelect = { navigateTo(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isPrimaryRoute) innerPadding.calculateTopPadding() else 0.dp,
                            bottom = if (isPrimaryRoute) innerPadding.calculateBottomPadding() else 0.dp
                        )
                ) {
                    Crossfade(
                        targetState = currentRoute,
                        animationSpec = motion.standardTween(motion.tabMs),
                        label = "ascension_route_transition"
                    ) { activeRoute ->
                        when (activeRoute) {
                BeastRoute.HOME -> HomeDashboardScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigate = { navigateTo(it) },
                    onOpenMore = { showMoreSheet = true },
                    onOpenQuickAdd = { showQuickAddSheet = true }
                )

                BeastRoute.TRAIN -> TrainScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenActiveWorkout = { navigateTo(BeastRoute.ACTIVE_WORKOUT) },
                    onNavigate = { navigateTo(it) }
                )

                BeastRoute.NUTRITION -> NutritionScreen(
                    state = state,
                    viewModel = viewModel
                )

                BeastRoute.PROGRESS -> ProgressScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigate = { navigateTo(it) }
                )

                BeastRoute.COACH -> CoachScreen(
                    state = state,
                    viewModel = viewModel
                )

                BeastRoute.ACTIVE_WORKOUT -> ActiveWorkoutScreen(
                    state = state,
                    viewModel = viewModel,
                    onExit = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.INBODY -> InBodyScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.PHOTOS -> ProgressPhotosScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.HABITS -> HabitsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.RECOVERY -> RecoveryScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.CHALLENGES -> ChallengesXpScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.ROADMAP -> RoadmapScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.FINANCE -> FinanceScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.SUPPLEMENTS -> SupplementsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.GROCERIES -> GroceriesAndPrepScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.SCHEDULE -> CorporateScheduleScreen(
                    state = state,
                    viewModel = viewModel,
                    onExportIcs = {
                        viewModel.exportCsv("ICS") { name, content -> shareExportFile(name, content) }
                    },
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.REPORTS -> ReportsScreen(
                    state = state,
                    viewModel = viewModel,
                    onExportMonthlyText = {
                        viewModel.exportCsv("MONTHLY_REPORT") { name, content -> shareExportFile(name, content) }
                    },
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.ACTION_PLAN -> ActionPlanScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab }
                )

                BeastRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { currentRoute = lastPrimaryTab },
                    onNavigate = ::navigateTo
                )

                BeastRoute.BACKUP -> BackupScreen(
                    state = state,
                    viewModel = viewModel,
                    onShareExportFile = { name, content -> shareExportFile(name, content) },
                    onBack = { currentRoute = lastPrimaryTab }
                )

                // ---- ASCENSION 2.0 MODULES ----
                BeastRoute.CHARACTER -> AscensionSubScreenScaffold(
                    title = "Character Evolution",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    CharacterEvolutionScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                BeastRoute.TROPHIES -> AscensionSubScreenScaffold(
                    title = "Hall of Legends",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    TrophyRoomScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                BeastRoute.MUSCLE_MAP -> AscensionSubScreenScaffold(
                    title = "Muscle Development Map",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    MuscleMapScreen(state = state)
                }

                BeastRoute.WRAPPED -> AscensionSubScreenScaffold(
                    title = "Beast Mode Wrapped",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    WrappedRecapScreen(
                        state = state,
                        viewModel = viewModel
                    )
                }

                BeastRoute.BRIEFINGS -> AscensionSubScreenScaffold(
                    title = "Briefings & Daily Missions",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    BriefingsAndMissionsScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                BeastRoute.VISION_BOARD -> AscensionSubScreenScaffold(
                    title = "Private Vision Board",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    VisionBoardScreen(
                        state = state,
                        viewModel = viewModel
                    )
                }

                BeastRoute.JOURNAL -> AscensionSubScreenScaffold(
                    title = "Future-Self Journal",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    FutureSelfJournalScreen(
                        state = state,
                        viewModel = viewModel
                    )
                }

                // ---- CULT COMMAND CENTRE COMPANION MODULES ----
                BeastRoute.CULT_HUB -> AscensionSubScreenScaffold(
                    title = "Cult Command Centre",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    CultCommandCentreScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                BeastRoute.GYM_PREP -> AscensionSubScreenScaffold(
                    title = "Gym Preparation & Arrival",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    GymPreparationScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                // ---- PHASE 5.5 UNIVERSAL PERSONALIZATION & OPT-IN WOMEN'S HEALTH ----
                BeastRoute.PERSONALIZATION -> AscensionSubScreenScaffold(
                    title = "Personalization Engine",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    PersonalizationCenterScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                BeastRoute.WOMENS_HEALTH -> AscensionSubScreenScaffold(
                    title = "Goddess Health & Performance",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    GoddessHealthScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigate = { navigateTo(it) }
                    )
                }

                // ---- PHASE 7D INTELLIGENT AUTOMATION CONTROL CENTRE ----
                BeastRoute.AUTOMATION_CENTRE -> AscensionSubScreenScaffold(
                    title = "Automation & Controls",
                    onBack = { currentRoute = lastPrimaryTab }
                ) {
                    AutomationControlCentreScreen(
                        state = state,
                        viewModel = viewModel
                    )
                }
                        }
                    }
                }
            }
        }
    }

    // OPTIONAL SKIPPABLE DAILY MOTIVATIONAL SPLASH (1x/day, never blocks direct actions)
    val today = remember { DateUtils.todayIso() }
    val shouldShowDailySplash = state.settings.dailySplashEnabled &&
        state.settings.motivationStyle != "Disabled" &&
        state.settings.lastSplashDate != today &&
        !dismissSplashForSession &&
        state.activeDraftSession == null

    if (shouldShowDailySplash) {
        val dayNum = DateUtils.transformationDayNumber(state.profile.transformationStartDate)
        val dow = DateUtils.dayOfWeekIso()
        val todayTpl = state.templates.find { it.programId == state.goals.activeProgramId && it.dayOfWeek == dow }
        val totalXp = state.xpTransactions.sumOf { it.xpAmount }
        val rankState = AscensionEngine.computeCharacterRank(totalXp, state.settings.customRankThresholdsCsv)
        val motivation = AscensionEngine.buildMotivation(
            style = state.settings.motivationStyle,
            hourOfDay = AscensionEngine.currentHourOfDay(),
            todayTemplate = todayTpl,
            completedTodayWorkout = state.sessions.any { it.localDate == today && it.isCompleted },
            hasRecentPrToday = state.personalRecords.any { it.localDate == today },
            streakDays = 0,
            transformationDay = dayNum,
            comebackActive = false,
            allPrimaryMissionsDone = false,
            isPlannedRest = todayTpl?.isRestDay == true
        )
        AlertDialog(
            onDismissRequest = {
                dismissSplashForSession = true
                viewModel.saveSettings(state.settings.copy(lastSplashDate = today))
            },
            containerColor = beast.cardElevated,
            titleContentColor = beast.textPrimary,
            textContentColor = beast.textMuted,
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CharacterRankEmblem(
                        rankIndex = rankState.currentRank.index,
                        accentColor = beast.lime,
                        goldColor = beast.gold,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    BeastBadge("DAY $dayNum • ${rankState.currentRank.name.uppercase()}", beast.gold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        motivation.title,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleLarge,
                        color = beast.textPrimary,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("daily_splash_heading")
                    )
                }
            },
            text = {
                Text(
                    motivation.message,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = beast.textMuted,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissSplashForSession = true
                        viewModel.saveSettings(state.settings.copy(lastSplashDate = today))
                    },
                    modifier = Modifier.testTag("daily_splash_enter_btn")
                ) {
                    Text("Enter Command Center")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dismissSplashForSession = true
                        viewModel.saveSettings(
                            state.settings.copy(dailySplashEnabled = false, lastSplashDate = today)
                        )
                    }
                ) {
                    Text("Disable Daily Splash")
                }
            }
        )
    }

    // NON-BLOCKING TOP-ANCHORED ACHIEVEMENT UNLOCK REVEAL (Never obscures workout controls or keyboards)
    Box(modifier = Modifier.fillMaxSize()) {
        com.example.ui.character.AscensionAchievementReveal(
            event = pendingAchievementReveal,
            onInspectHall = {
                pendingAchievementReveal?.let { viewModel.consumePendingAchievementReveal(it.eventId) }
                if (currentRoute != BeastRoute.TROPHIES) {
                    navigateTo(BeastRoute.TROPHIES)
                }
            },
            onDismiss = {
                pendingAchievementReveal?.let { viewModel.consumePendingAchievementReveal(it.eventId) }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    // CINEMATIC RANK-UP CEREMONY (Deduplicated in ViewModel; immediately skippable; read-only)
    pendingRankUpTransition?.let { transition ->
        com.example.ui.character.AscensionRankUpCeremony(
            event = transition,
            onInspectEvolution = {
                viewModel.consumePendingRankUpTransition(transition.eventId)
                navigateTo(BeastRoute.CHARACTER)
            },
            onContinue = {
                viewModel.consumePendingRankUpTransition(transition.eventId)
            }
        )
    }

    if (showMoreSheet) {
        BeastMoreMenuSheet(
            onDismiss = { showMoreSheet = false },
            onNavigate = { navigateTo(it) }
        )
    }

    if (showQuickAddSheet) {
        BeastQuickAddSheet(
            onDismiss = { showQuickAddSheet = false },
            onQuickWater = { ml -> viewModel.addWater(ml) },
            onQuickWeight = { w, waist ->
                viewModel.logMeasurement(
                    BodyMeasurementEntity(localDate = DateUtils.todayIso(), weightKg = w, waistCm = waist)
                )
            },
            onQuickSteps = { steps -> viewModel.saveSteps(steps) },
            onQuickSleep = { hrs, qual -> viewModel.logSleep("22:00", "05:30", hrs, qual, "") },
            onQuickExpense = { item, cat, amt -> viewModel.addExpense(item, cat, "", amt, false, "Personal", "") },
            onNavigate = { navigateTo(it) }
        )
    }

    // NON-DESTRUCTIVE 3D EXERCISE DEMO OVERLAY (Launched from Train Command Widget without resetting active workout state)
    pending3DExerciseId?.let { exId ->
        val ex = remember(exId, state.exercises) { state.exercises.firstOrNull { it.id == exId } }
        val prepMov = remember(exId) { com.example.core.PrepRecoveryCatalog.byId[exId] }
        com.example.ui.three_d.FullscreenExercise3DDialog(
            exerciseId = exId,
            exerciseName = ex?.name ?: prepMov?.displayName ?: exId.replace('_', ' '),
            primaryMuscle = ex?.primaryMuscle ?: prepMov?.targetMuscles?.firstOrNull() ?: "Full Body",
            secondaryMuscles = ex?.secondaryMuscles ?: prepMov?.targetMuscles?.drop(1)?.joinToString(", ").orEmpty(),
            equipment = ex?.equipment ?: prepMov?.requiredEquipment ?: "Bodyweight",
            techniqueCues = ex?.techniqueCues ?: prepMov?.coachingCue.orEmpty(),
            commonMistakes = ex?.commonMistakes.orEmpty(),
            safetyNotes = ex?.safetyNotes ?: prepMov?.safetyPrecaution.orEmpty(),
            onGraphicsQualityChange = { tier -> AscensionGraphicsPreferences.setQuality(context, tier) },
            onDismiss = onConsumePending3DExerciseId
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AscensionSubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = AscensionTheme.colors
    BackHandler { onBack() }
    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    titleContentColor = colors.textPrimary
                ),
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("subscreen_back_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                }
            )
        }
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            content()
        }
    }
}

@Composable
internal fun BeastStartupLoadingScreen() {
    val colors = AscensionTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("startup_loading_screen"),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BeastBadge("ASCENSION 3.0", colors.spartanGold)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "PROJECT BEAST MODE",
                style = MaterialTheme.typography.displaySmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("startup_loading_heading")
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Preparing your private offline training workspace…",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(
                color = colors.spartanGold,
                trackColor = colors.border
            )
        }
    }
}
