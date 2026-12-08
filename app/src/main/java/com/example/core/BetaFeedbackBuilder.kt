package com.example.core

import android.os.Build

/**
 * Phase 5.6 — Lightweight Local Friends Beta Feedback & Sanitized Diagnostics Builder.
 *
 * Strict privacy guarantees:
 * - Zero automatic upload or network transmission (user manually shares via Android Share Sheet).
 * - NEVER includes personal body metrics, weights, heights, food logs, menstrual/reproductive data,
 *   private photos, journal entries, AI prompts/chats, financial data, or credentials.
 */
object BetaFeedbackBuilder {

    val feedbackModules: List<String> = listOf(
        "Onboarding & Personalization",
        "Workouts & Active Tracker",
        "3D Exercise Viewer & Library",
        "Nutrition & Recipes",
        "Character Evolution & RPG",
        "Goddess Health (Opt-In)",
        "Backup, Export & Security",
        "Home Widgets & Reminders",
        "General / Other"
    )

    data class FeedbackInput(
        val appVersionName: String,
        val appVersionCode: Int,
        val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        val moduleName: String,
        val bugDescription: String,
        val reproductionSteps: String,
        val includeSanitizedDiagnostics: Boolean = true,
        val diagnostics: SanitizedDiagnostics? = null
    )

    data class SanitizedDiagnostics(
        val schemaVersion: Int = 5,
        val exerciseCatalogCount: Int = 96,
        val navigationDestinationCount: Int = 31,
        val widgetCount: Int = 12,
        val graphicsQualityTier: String = "STANDARD",
        val reducedMotionEnabled: Boolean = false,
        val themeId: String = "beast_lime",
        val activeTransformationPath: String = "FOUNDATION",
        val characterAppearanceStyle: String = "GOD_ASCENSION",
        val aiCoachEnabled: Boolean = false,
        val biometricLockEnabled: Boolean = false
    )

    fun buildShareableReport(input: FeedbackInput): String = buildString {
        appendLine("PROJECT BEAST MODE — FRIENDS BETA FEEDBACK REPORT")
        appendLine("=================================================")
        appendLine("App Version: ${input.appVersionName} (code ${input.appVersionCode})")
        appendLine("Device: ${input.deviceModel.ifBlank { "Unknown Android Device" }}")
        appendLine("OS: ${input.androidVersion}")
        appendLine("Module: ${input.moduleName.ifBlank { "General / Other" }}")
        appendLine()
        appendLine("ISSUE / FEEDBACK DESCRIPTION:")
        appendLine(input.bugDescription.trim().ifBlank { "(No description entered)" })
        appendLine()
        appendLine("STEPS TO REPRODUCE:")
        appendLine(input.reproductionSteps.trim().ifBlank { "(Not provided)" })

        if (input.includeSanitizedDiagnostics && input.diagnostics != null) {
            val d = input.diagnostics
            appendLine()
            appendLine("SANITIZED APP DIAGNOSTICS (NO PERSONAL HEALTH DATA):")
            appendLine("- Room Schema: v${d.schemaVersion}")
            appendLine("- Exercise Catalog Size: ${d.exerciseCatalogCount}")
            appendLine("- Navigation Destinations: ${d.navigationDestinationCount} | Widgets: ${d.widgetCount}")
            appendLine("- Graphics Tier: ${d.graphicsQualityTier} | Reduced Motion: ${d.reducedMotionEnabled}")
            appendLine("- Theme: ${d.themeId} | Path: ${d.activeTransformationPath} | Style: ${d.characterAppearanceStyle}")
            appendLine("- AI Coach Enabled: ${d.aiCoachEnabled} | Biometric UI Lock: ${d.biometricLockEnabled}")
        }

        appendLine()
        appendLine("Privacy Notice: Generated locally on device for manual sharing. Contains zero weight, food, menstrual, photo, journal, AI chat, or credential records.")
    }
}
