package com.example.data.logging

import android.content.Context
import androidx.core.content.edit

/**
 * Phase 6B & 6F — Local SharedPreferences store for Widget System 2.0 & Quick Log preferences.
 * Kept intentionally lightweight so AppWidgetProviders and BroadcastReceivers can read/write
 * configuration synchronously without blocking UI or querying sensitive health tables.
 */
object WidgetPreferencesStore {

    private const val PREFS_NAME = "beast_widget_prefs_v6"
    private const val KEY_WEIGHT_INCREMENT_KG = "weight_increment_kg"
    private const val KEY_WEIGHT_UNIT = "weight_unit" // KG or LB
    private const val KEY_BOTTLE_SIZE_ML = "bottle_size_ml"
    private const val KEY_COMMAND_ACTIONS_CSV = "command_actions_csv"
    private const val KEY_WIDGET_QUICK_ACTIONS_ENABLED = "widget_quick_actions_enabled"
    private const val KEY_WIDGET_REQUIRE_UNLOCK_SENSITIVE = "widget_require_unlock_sensitive"
    private const val KEY_DISCREET_WELLNESS_SHORTCUT = "discreet_wellness_shortcut"
    private const val KEY_ACTIVE_EXERCISE_ORDER = "active_exercise_order"
    private const val KEY_LAST_WIDGET_FEEDBACK = "last_widget_feedback"

    const val DEFAULT_COMMAND_ACTIONS = "AI_MEAL,HYDRATION,WORKOUT,VOICE_MEAL,SUPPLEMENTS,SLEEP_RECOVERY"

    data class WidgetConfig(
        val weightIncrementKg: Double = 2.5,
        val weightUnit: String = "KG",
        val bottleSizeMl: Int = 750,
        val commandActions: List<String> = DEFAULT_COMMAND_ACTIONS.split(","),
        val widgetQuickActionsEnabled: Boolean = true,
        val requireUnlockForSensitive: Boolean = true,
        val showDiscreetWellnessShortcut: Boolean = false
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context): WidgetConfig {
        val p = prefs(context)
        val inc = p.getFloat(KEY_WEIGHT_INCREMENT_KG, 2.5f).toDouble().coerceIn(0.5, 10.0)
        val unit = p.getString(KEY_WEIGHT_UNIT, "KG")?.uppercase()?.takeIf { it == "KG" || it == "LB" } ?: "KG"
        val bottle = p.getInt(KEY_BOTTLE_SIZE_ML, 750).coerceIn(250, 2000)
        val csv = p.getString(KEY_COMMAND_ACTIONS_CSV, DEFAULT_COMMAND_ACTIONS).orEmpty()
        val actions = csv.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { DEFAULT_COMMAND_ACTIONS.split(",") }
        return WidgetConfig(
            weightIncrementKg = inc,
            weightUnit = unit,
            bottleSizeMl = bottle,
            commandActions = actions,
            widgetQuickActionsEnabled = p.getBoolean(KEY_WIDGET_QUICK_ACTIONS_ENABLED, true),
            requireUnlockForSensitive = p.getBoolean(KEY_WIDGET_REQUIRE_UNLOCK_SENSITIVE, true),
            showDiscreetWellnessShortcut = p.getBoolean(KEY_DISCREET_WELLNESS_SHORTCUT, false)
        )
    }

    fun setWeightIncrementKg(context: Context, incrementKg: Double) {
        val safe = incrementKg.coerceIn(0.5, 10.0).toFloat()
        prefs(context).edit { putFloat(KEY_WEIGHT_INCREMENT_KG, safe) }
    }

    fun setWeightUnit(context: Context, unit: String) {
        val safe = if (unit.equals("LB", ignoreCase = true)) "LB" else "KG"
        prefs(context).edit { putString(KEY_WEIGHT_UNIT, safe) }
    }

    fun setBottleSizeMl(context: Context, ml: Int) {
        prefs(context).edit { putInt(KEY_BOTTLE_SIZE_ML, ml.coerceIn(250, 2000)) }
    }

    fun setCommandActions(context: Context, actions: List<String>) {
        val csv = actions.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(6).joinToString(",")
        prefs(context).edit { putString(KEY_COMMAND_ACTIONS_CSV, csv.ifBlank { DEFAULT_COMMAND_ACTIONS }) }
    }

    fun setWidgetQuickActionsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_WIDGET_QUICK_ACTIONS_ENABLED, enabled) }
    }

    fun setRequireUnlockForSensitive(context: Context, required: Boolean) {
        prefs(context).edit { putBoolean(KEY_WIDGET_REQUIRE_UNLOCK_SENSITIVE, required) }
    }

    fun setDiscreetWellnessShortcut(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_DISCREET_WELLNESS_SHORTCUT, enabled) }
    }

    fun getActiveExerciseOrder(context: Context): Int =
        prefs(context).getInt(KEY_ACTIVE_EXERCISE_ORDER, -1)

    fun setActiveExerciseOrder(context: Context, order: Int) {
        prefs(context).edit { putInt(KEY_ACTIVE_EXERCISE_ORDER, order) }
    }

    fun setLastFeedback(context: Context, message: String) {
        prefs(context).edit { putString(KEY_LAST_WIDGET_FEEDBACK, message.take(80)) }
    }

    fun getLastFeedback(context: Context): String =
        prefs(context).getString(KEY_LAST_WIDGET_FEEDBACK, "").orEmpty()

    private const val KEY_ACTIVE_LIFECYCLE_PHASE = "active_lifecycle_phase"
    private const val KEY_ACTIVE_LIFECYCLE_EXERCISE_ID = "active_lifecycle_exercise_id"

    fun setActiveLifecyclePhase(context: Context, phase: String) {
        val allowed = setOf("READINESS", "PRIME", "RAMP_UP", "MAIN", "RESET", "RECOVER")
        val normalized = phase.uppercase().takeIf { it in allowed } ?: "MAIN"
        prefs(context).edit { putString(KEY_ACTIVE_LIFECYCLE_PHASE, normalized) }
    }

    fun getActiveLifecyclePhase(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_LIFECYCLE_PHASE, "MAIN").orEmpty().ifBlank { "MAIN" }

    fun setActiveLifecycleExerciseId(context: Context, exerciseId: String?) {
        prefs(context).edit { putString(KEY_ACTIVE_LIFECYCLE_EXERCISE_ID, exerciseId.orEmpty()) }
    }

    fun getActiveLifecycleExerciseId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_LIFECYCLE_EXERCISE_ID, "").orEmpty()

    private const val KEY_WARRIOR_HELMET_ENABLED = "warrior_helmet_enabled"

    fun isWarriorHelmetEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WARRIOR_HELMET_ENABLED, true)

    fun setWarriorHelmetEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_WARRIOR_HELMET_ENABLED, enabled) }
    }
}
