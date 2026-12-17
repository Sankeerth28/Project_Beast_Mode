package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.data.BeastRepository
import com.example.data.ai.BeastAiNutritionService
import com.example.data.configureAppCheck
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BeastDatabase
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.ui.screens.QuickLogScreen
import com.example.ui.theme.BeastModeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Phase 6C — Universal Quick Log Activity.
 * Lightweight contextual logging surface launched from widgets, app shortcuts,
 * ongoing notifications, Home Dashboard, and Android share sheet (text / image).
 */
class QuickLogActivity : FragmentActivity() {

    companion object {
        const val EXTRA_MODE = "quick_log_mode"
        const val EXTRA_PREFILL = "quick_log_prefill"

        const val MODE_COMMAND = "COMMAND"
        const val MODE_AI_MEAL = "AI_MEAL"
        const val MODE_VOICE_MEAL = "VOICE_MEAL"
        const val MODE_PHOTO_MEAL = "PHOTO_MEAL"
        const val MODE_SCAN_BARCODE = "SCAN_BARCODE"
        const val MODE_SCAN_LABEL = "SCAN_LABEL"
        const val MODE_HYDRATION = "HYDRATION"
        const val MODE_WORKOUT_SET = "WORKOUT_SET"
        const val MODE_WORKOUT_FINISH = "WORKOUT_FINISH"
        const val MODE_CARDIO = "CARDIO"
        const val MODE_SUPPLEMENTS = "SUPPLEMENTS"
        const val MODE_BODY = "BODY"
        const val MODE_INBODY = "INBODY"
        const val MODE_SLEEP_RECOVERY = "SLEEP_RECOVERY"
        const val MODE_HABITS = "HABITS"
        const val MODE_EXPENSE = "EXPENSE"
        const val MODE_JOURNAL = "JOURNAL"
        const val MODE_PRIVATE_WELLNESS = "PRIVATE_WELLNESS"

        private val SENSITIVE_MODES = setOf(
            MODE_PRIVATE_WELLNESS, MODE_BODY, MODE_INBODY, MODE_JOURNAL, MODE_EXPENSE
        )

        fun createIntent(context: Context, mode: String, prefill: String = ""): Intent {
            return Intent(context, QuickLogActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_MODE, mode)
                if (prefill.isNotBlank()) putExtra(EXTRA_PREFILL, prefill)
            }
        }
    }

    private val modeState = mutableStateOf(MODE_COMMAND)
    private val prefillState = mutableStateOf("")
    private val sharedImageUriState = mutableStateOf<Uri?>(null)
    private val unlockedState = mutableStateOf(false)
    private val settingsState = mutableStateOf(AppSettingsEntity())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before Compose/AI initialization
        configureAppCheck(this, intent)

        parseIncomingIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val db = BeastDatabase.getInstance(applicationContext)
        val repository = BeastRepository(db.dao(), db)
        val loggingService = BeastCentralLoggingService(applicationContext, repository)
        val aiNutritionService = BeastAiNutritionService()

        lifecycleScope.launch {
            withContext(Dispatchers.IO) { repository.ensureSeeded() }
            val loadedSettings = withContext(Dispatchers.IO) { db.dao().getSettingsOnce() ?: AppSettingsEntity() }
            settingsState.value = loadedSettings
            val cfg = WidgetPreferencesStore.loadConfig(applicationContext)
            val needsUnlock = loadedSettings.biometricLockEnabled &&
                (modeState.value in SENSITIVE_MODES || cfg.requireUnlockForSensitive)
            if (needsUnlock) {
                unlockedState.value = false
                triggerBiometricUnlock()
            } else {
                unlockedState.value = true
            }
        }

        setContent {
            val st by settingsState
            val isUnlocked by unlockedState
            val currentMode by modeState
            val currentPrefill by prefillState
            val sharedUri by sharedImageUriState

            BeastModeTheme(
                darkTheme = st.darkTheme,
                themeId = st.selectedThemeId,
                reducedMotion = st.reducedMotion
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    QuickLogScreen(
                        initialMode = currentMode,
                        initialPrefill = currentPrefill,
                        sharedImageUri = sharedUri,
                        isUnlocked = isUnlocked,
                        repository = repository,
                        loggingService = loggingService,
                        aiNutritionService = aiNutritionService,
                        decodeBitmap = { uri -> decodeUriBitmap(uri) },
                        onRequestUnlock = { triggerBiometricUnlock() },
                        onOpenFullAppRoute = { route ->
                            val i = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(com.example.notifications.BeastNotificationHelper.EXTRA_BEAST_ROUTE, route)
                            }
                            startActivity(i)
                            finish()
                        },
                        onClose = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIncomingIntent(intent)
        val loadedSettings = settingsState.value
        val cfg = WidgetPreferencesStore.loadConfig(applicationContext)
        val needsUnlock = loadedSettings.biometricLockEnabled &&
            (modeState.value in SENSITIVE_MODES || cfg.requireUnlockForSensitive)
        if (needsUnlock && !unlockedState.value) {
            triggerBiometricUnlock()
        } else if (loadedSettings.biometricLockEnabled && modeState.value in SENSITIVE_MODES) {
            unlockedState.value = false
            triggerBiometricUnlock()
        }
    }

    private fun parseIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                if (type.startsWith("text/")) {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
                    modeState.value = MODE_AI_MEAL
                    prefillState.value = sharedText.take(400)
                } else if (type.startsWith("image/")) {
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_STREAM)
                    }
                    modeState.value = MODE_PHOTO_MEAL
                    sharedImageUriState.value = uri
                }
            }
            else -> {
                modeState.value = intent.getStringExtra(EXTRA_MODE)?.ifBlank { MODE_COMMAND } ?: MODE_COMMAND
                prefillState.value = intent.getStringExtra(EXTRA_PREFILL).orEmpty().take(400)
            }
        }
    }

    private fun decodeUriBitmap(uri: Uri): Bitmap? =
        com.example.ui.scanner.FuelImagePipeline.decodeOrientedBitmap(applicationContext, uri, maxDimensionPx = 1280)

    private fun triggerBiometricUnlock() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // Device has no lock screen configured; fall back cleanly without blocking
            unlockedState.value = true
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlockedState.value = true
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Project Beast Mode")
            .setSubtitle("Authenticate to access protected Quick Log data")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}
