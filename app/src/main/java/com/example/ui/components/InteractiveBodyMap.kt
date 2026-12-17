package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.BeastGuardianSafetyEngine.BodyRegionVisualState
import kotlin.math.roundToInt

private data class RegionPin(
    val region: BodyMapRegion,
    val xFrac: Float,
    val yFrac: Float
)

private val FRONT_PINS = listOf(
    RegionPin(BodyMapRegion.NECK, 0.50f, 0.14f),
    RegionPin(BodyMapRegion.SHOULDERS, 0.27f, 0.22f),
    RegionPin(BodyMapRegion.CHEST, 0.50f, 0.27f),
    RegionPin(BodyMapRegion.ELBOWS, 0.20f, 0.36f),
    RegionPin(BodyMapRegion.WRISTS, 0.17f, 0.48f),
    RegionPin(BodyMapRegion.HIPS, 0.50f, 0.47f),
    RegionPin(BodyMapRegion.QUADS, 0.39f, 0.61f),
    RegionPin(BodyMapRegion.KNEES, 0.61f, 0.72f),
    RegionPin(BodyMapRegion.ANKLES, 0.39f, 0.86f),
    RegionPin(BodyMapRegion.FEET, 0.61f, 0.93f)
)

private val BACK_PINS = listOf(
    RegionPin(BodyMapRegion.NECK, 0.50f, 0.14f),
    RegionPin(BodyMapRegion.SHOULDERS, 0.73f, 0.22f),
    RegionPin(BodyMapRegion.UPPER_BACK, 0.50f, 0.27f),
    RegionPin(BodyMapRegion.ELBOWS, 0.80f, 0.36f),
    RegionPin(BodyMapRegion.LOWER_BACK, 0.50f, 0.41f),
    RegionPin(BodyMapRegion.WRISTS, 0.83f, 0.48f),
    RegionPin(BodyMapRegion.GLUTES, 0.50f, 0.51f),
    RegionPin(BodyMapRegion.HAMSTRINGS, 0.39f, 0.63f),
    RegionPin(BodyMapRegion.KNEES, 0.61f, 0.72f),
    RegionPin(BodyMapRegion.CALVES, 0.39f, 0.80f),
    RegionPin(BodyMapRegion.ANKLES, 0.61f, 0.87f),
    RegionPin(BodyMapRegion.FEET, 0.39f, 0.94f)
)

/**
 * Accessible Front & Back Interactive Body Map covering all 15 anatomical regions.
 *
 * Non-color-only visual state design:
 * - Unreported / Unknown (`?`): neutral matte graphite — NEVER green "medically cleared"
 * - Reported Soreness (`~`): amber border + `~` symbol + text label
 * - Reported Pain (`!`): crimson border + `!` symbol + text label
 * - Clinician Restriction (`R`): violet/gold border + `R` symbol + text label
 *
 * Always paired with a full 15-region accessible chip directory below the silhouette so every
 * region can be reached by visual tap, TalkBack, or keyboard navigation with 48dp touch targets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveBodyMap(
    regionStates: Map<BodyMapRegion, BodyRegionVisualState>,
    selectedRegion: BodyMapRegion?,
    onSelectRegion: (BodyMapRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    var showBackView by remember { mutableStateOf(false) }
    val pins = if (showBackView) BACK_PINS else FRONT_PINS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_body_map"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Front / Back view toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !showBackView,
                onClick = { showBackView = false },
                label = { Text("Front View") },
                modifier = Modifier.testTag("body_map_front_tab")
            )
            FilterChip(
                selected = showBackView,
                onClick = { showBackView = true },
                label = { Text("Back View") },
                modifier = Modifier.testTag("body_map_back_tab")
            )
        }

        // Non-color-only Legend (never green = cleared)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BodyMapLegendPill("?", "Unreported (Unknown)", Color(0xFF475569))
            BodyMapLegendPill("~", "Soreness", Color(0xFFF59E0B))
            BodyMapLegendPill("!", "Pain", Color(0xFFEF4444))
            BodyMapLegendPill("R", "Clinician Restriction", Color(0xFFA855F7))
        }

        // Interactive Silhouette Canvas with 48dp accessible hit targets
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val maxW = constraints.maxWidth.toFloat()
                val maxH = constraints.maxHeight.toFloat()
                val silhouetteColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val h = size.height
                    val w = size.width
                    // Head
                    drawCircle(silhouetteColor, radius = h * 0.055f, center = Offset(cx, h * 0.08f))
                    drawCircle(outlineColor, radius = h * 0.055f, center = Offset(cx, h * 0.08f), style = Stroke(2f))
                    // Torso
                    drawRoundRect(
                        color = silhouetteColor,
                        topLeft = Offset(cx - w * 0.14f, h * 0.16f),
                        size = Size(w * 0.28f, h * 0.34f),
                        cornerRadius = CornerRadius(24f, 24f)
                    )
                    drawRoundRect(
                        color = outlineColor,
                        topLeft = Offset(cx - w * 0.14f, h * 0.16f),
                        size = Size(w * 0.28f, h * 0.34f),
                        cornerRadius = CornerRadius(24f, 24f),
                        style = Stroke(2f)
                    )
                    // Arms
                    for (s in listOf(-1f, 1f)) {
                        val ax = if (s < 0) cx - w * 0.24f else cx + w * 0.15f
                        drawRoundRect(
                            color = silhouetteColor,
                            topLeft = Offset(ax, h * 0.19f),
                            size = Size(w * 0.09f, h * 0.31f),
                            cornerRadius = CornerRadius(18f, 18f)
                        )
                    }
                    // Legs
                    for (s in listOf(-1f, 1f)) {
                        val lx = if (s < 0) cx - w * 0.125f else cx + w * 0.025f
                        drawRoundRect(
                            color = silhouetteColor,
                            topLeft = Offset(lx, h * 0.51f),
                            size = Size(w * 0.10f, h * 0.42f),
                            cornerRadius = CornerRadius(18f, 18f)
                        )
                    }
                }

                // Tappable 48dp pins
                pins.forEach { pin ->
                    val state = regionStates[pin.region] ?: BodyRegionVisualState.UNKNOWN_UNREPORTED
                    val isSelected = selectedRegion == pin.region
                    val pinColor = visualColorForState(state)
                    val px = (pin.xFrac * maxW).roundToInt()
                    val py = (pin.yFrac * maxH).roundToInt()

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(px - 24.dp.roundToPx(), py - 24.dp.roundToPx()) }
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectRegion(pin.region) }
                            .testTag("body_map_pin_${pin.region.key.lowercase()}")
                            .semantics {
                                contentDescription = "${pin.region.displayName}: ${state.label}. Tap to log or update."
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (isSelected) 34.dp else 28.dp)
                                .clip(CircleShape)
                                .background(pinColor.copy(alpha = if (isSelected) 0.95f else 0.78f))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.5.dp,
                                    color = if (isSelected) Color.White else pinColor,
                                    shape = CircleShape
                                )
                        ) {
                            Text(
                                text = state.badgeSymbol,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Complete 15-Region Accessible Selector List (TalkBack + keyboard + small-screen precision)
        Text(
            text = "All 15 Body Regions (tap any region to report soreness, pain, or clinician restriction):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BodyMapRegion.entries.forEach { region ->
                val state = regionStates[region] ?: BodyRegionVisualState.UNKNOWN_UNREPORTED
                val isSelected = selectedRegion == region
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectRegion(region) },
                    label = {
                        Text(
                            text = "${state.badgeSymbol} ${region.displayName}",
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.testTag("body_map_chip_${region.key.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun BodyMapLegendPill(symbol: String, label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = symbol,
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 11.sp
        )
    }
}

private fun visualColorForState(state: BodyRegionVisualState): Color = when (state) {
    BodyRegionVisualState.UNKNOWN_UNREPORTED -> Color(0xFF475569)
    BodyRegionVisualState.REPORTED_SORENESS -> Color(0xFFF59E0B)
    BodyRegionVisualState.REPORTED_PAIN -> Color(0xFFEF4444)
    BodyRegionVisualState.CLINICIAN_RESTRICTION -> Color(0xFFA855F7)
}
