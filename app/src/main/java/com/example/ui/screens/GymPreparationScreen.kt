package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.example.cult.CultIntegrationsHelper
import com.example.data.db.CultMembershipEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastRoute
import com.example.ui.BeastViewModel
import com.example.ui.components.BeastBadge
import com.example.ui.components.BeastCard
import com.example.ui.components.BeastSectionHeader
import com.example.ui.theme.LocalBeastColors

/**
 * Dedicated Gym Preparation & Arrival Screen:
 * - Quick Open Cult.fit button
 * - Customizable Gym Bag Checklist (default essentials + custom items + reset)
 * - Optional Foreground-Only Gym Arrival Helper (OFF by default, NO background location tracking,
 *   NEVER automatically marks gym attendance, 100% functional manually).
 */
@Composable
fun GymPreparationScreen(
    state: BeastAppState,
    viewModel: BeastViewModel,
    onNavigate: (BeastRoute) -> Unit
) {
    val beast = LocalBeastColors.current
    val context = LocalContext.current

    var newBagItem by remember { mutableStateOf("") }
    var proximityStatus by remember { mutableStateOf<CultIntegrationsHelper.ProximityCheckResult?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.saveSettings(state.settings.copy(cultLocationReminderEnabled = true))
            val m = state.cultMembership
            proximityStatus = CultIntegrationsHelper.checkForegroundGymProximity(
                context, m?.preferredGymLat, m?.preferredGymLng, state.settings.cultLocationRadiusMeters
            )
            viewModel.notify("Foreground gym arrival helper enabled. Attendance is still always manual.")
        } else {
            viewModel.saveSettings(state.settings.copy(cultLocationReminderEnabled = false))
            viewModel.notify("Location permission declined. Gym Prep works 100% manually without location.")
        }
    }

    val checkedCount = state.gymBagItems.count { it.isChecked }
    val totalBagCount = state.gymBagItems.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Launch Card
        item {
            BeastCard(accentBorder = beast.lime.copy(alpha = 0.45f)) {
                BeastSectionHeader(
                    title = "Pre-Gym Launch Pad",
                    subtitle = state.cultMembership?.preferredGymName?.ifBlank { "Prepare bag, open Cult.fit, then crush your lift" }
                        ?: "Prepare bag, open Cult.fit, then crush your lift"
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val res = CultIntegrationsHelper.openCultAppOrFallback(context)
                            viewModel.notify(res.message)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("prep_open_cult_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Cult.fit", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(if (state.activeDraftSession != null) BeastRoute.ACTIVE_WORKOUT else BeastRoute.TRAIN) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("prep_start_workout_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = beast.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Workout", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        // Gym Bag Checklist
        item {
            BeastCard {
                BeastSectionHeader(
                    title = "Gym Bag Checklist",
                    subtitle = "$checkedCount / $totalBagCount packed",
                    actionLabel = "Reset",
                    onAction = { viewModel.resetGymBagChecklist() }
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (totalBagCount > 0) checkedCount.toFloat() / totalBagCount.toFloat() else 0f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = beast.lime,
                    trackColor = beast.border
                )
                Spacer(Modifier.height(8.dp))
                state.gymBagItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { viewModel.toggleGymBagItem(item) }
                            )
                            Text(
                                item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (item.isChecked) beast.textMuted else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (!item.isDefault) {
                            IconButton(onClick = { viewModel.deleteGymBagItem(item) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove bag item", tint = beast.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newBagItem,
                        onValueChange = { newBagItem = it },
                        label = { Text("Add custom item (e.g., lifting straps, chalk)") },
                        modifier = Modifier.weight(1f).testTag("gym_bag_custom_input"),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (newBagItem.isNotBlank()) {
                                viewModel.addGymBagItem(newBagItem)
                                newBagItem = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("gym_bag_add_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black)
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Optional Foreground-Only Gym Arrival Helper (OFF by default)
        item {
            BeastCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Optional Gym Arrival Helper", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Disabled by default · Foreground check only · Never tracks in background · Never auto-marks attendance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = beast.textMuted
                        )
                    }
                    Switch(
                        checked = state.settings.cultLocationReminderEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (CultIntegrationsHelper.hasLocationPermission(context)) {
                                    viewModel.saveSettings(state.settings.copy(cultLocationReminderEnabled = true))
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            } else {
                                viewModel.saveSettings(state.settings.copy(cultLocationReminderEnabled = false))
                                proximityStatus = null
                            }
                        },
                        modifier = Modifier.testTag("cult_location_toggle")
                    )
                }

                if (state.settings.cultLocationReminderEnabled) {
                    Spacer(Modifier.height(10.dp))
                    val m = state.cultMembership ?: CultMembershipEntity()
                    val hasCoords = m.preferredGymLat != null && m.preferredGymLng != null
                    BeastBadge(
                        text = if (hasCoords) "Gym Pin Saved (${"%.4f".format(m.preferredGymLat)}, ${"%.4f".format(m.preferredGymLng)})" else "No Gym Coordinates Saved",
                        color = if (hasCoords) beast.lime else beast.gold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val coords = CultIntegrationsHelper.getLastKnownCoordinates(context)
                                if (coords != null) {
                                    viewModel.saveCultMembership(
                                        m.copy(preferredGymLat = coords.first, preferredGymLng = coords.second)
                                    )
                                    viewModel.notify("Saved current location as your preferred Cult gym pin.")
                                } else {
                                    viewModel.notify("No cached GPS location available yet. Try again outdoors or at the gym.")
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp), tint = beast.gold)
                            Spacer(Modifier.width(4.dp))
                            Text("Pin Current Gym", color = MaterialTheme.colorScheme.onBackground)
                        }
                        Button(
                            onClick = {
                                proximityStatus = CultIntegrationsHelper.checkForegroundGymProximity(
                                    context, m.preferredGymLat, m.preferredGymLng, state.settings.cultLocationRadiusMeters
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = beast.lime, contentColor = Color.Black)
                        ) {
                            Text("Check Proximity", fontWeight = FontWeight.Bold)
                        }
                    }

                    proximityStatus?.let { res ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            res.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (res.isNearGym) beast.lime else beast.textMuted
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
